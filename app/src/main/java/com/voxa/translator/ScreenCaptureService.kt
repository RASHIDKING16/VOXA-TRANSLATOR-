package com.voxa.translator

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

/**
 * Captures the screen only after the user grants the system MediaProjection consent dialog.
 * OCR and translation run on-device; frames are never saved or uploaded.
 */
class ScreenCaptureService : Service() {
    companion object {
        var running by mutableStateOf(false)
        var paused by mutableStateOf(false)
    }

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private lateinit var wm: WindowManager
    private var root: LinearLayout? = null
    private lateinit var status: TextView
    private lateinit var result: TextView
    private lateinit var pauseBtn: Button
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var w = 0
    private var h = 0

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "STOP" -> { stopSelf(); return START_NOT_STICKY }
            "PAUSE" -> { togglePause(); return START_NOT_STICKY }
        }
        if (running) return START_NOT_STICKY
        val code = intent?.getIntExtra("code", 0) ?: 0
        val data = intent?.let { IntentCompat.getParcelableExtra(it, "data", Intent::class.java) }
        if (data == null || !android.provider.Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        ServiceCompat.startForeground(
            this, 2, Notif.build(this, "VOXA screen translator", "Screen translation is active", ScreenCaptureService::class.java),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
        try {
            wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)
            projection!!.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopSelf() }
            }, Handler(Looper.getMainLooper()))
            val (rw, rh) = if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
            else DisplayMetrics().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
            val scale = if (rw > 1080) 1080f / rw else 1f
            w = (rw * scale).toInt(); h = (rh * scale).toInt()
            reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            display = projection!!.createVirtualDisplay("voxa-capture", w, h, resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null)
            buildPanel()
            running = true; paused = false
            job = scope.launch {
                while (isActive) {
                    if (!paused) runCatching { scanOnce() }.onFailure { status.text = it.message ?: "Scan failed" }
                    delay(Prefs.scanSeconds * 1000L)
                }
            }
        } catch (e: Exception) { stopSelf() }
        return START_NOT_STICKY
    }

    private fun buildPanel() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundBg(0xEE0C1020.toInt(), dp(18).toFloat(), 0xFF00D9FF.toInt())
        }
        status = TextView(this).apply { setTextColor(0xFF00D9FF.toInt()); textSize = 12f; text = "VOXA screen translator ready" }
        result = TextView(this).apply { setTextColor(Color.WHITE); textSize = 15f }
        val sv = ScrollView(this).apply { addView(result) }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun lp() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(3), dp(6), dp(3), 0) }
        row.addView(overlayButton("Scan now") { scope.launch { runCatching { scanOnce() }.onFailure { status.text = it.message ?: "Scan failed" } } }, lp())
        pauseBtn = overlayButton("Pause") { togglePause() }
        row.addView(pauseBtn, lp())
        row.addView(overlayButton("Stop") { stopSelf() }, lp())
        box.addView(status); box.addView(sv, LinearLayout.LayoutParams(-1, dp(190))); box.addView(row)
        val params = overlayParams(-1, -2, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
            .apply { gravity = Gravity.BOTTOM; y = dp(8); horizontalMargin = 0.02f }
        wm.addView(box, params); root = box
    }

    private fun togglePause() {
        paused = !paused
        if (::pauseBtn.isInitialized) { pauseBtn.text = if (paused) "Resume" else "Pause"; status.text = if (paused) "Paused" else "Resumed" }
    }

    private suspend fun scanOnce() {
        val r = reader ?: return
        status.text = "Scanning…"
        root?.visibility = View.INVISIBLE            // keep VOXA's own panel out of the captured frame
        delay(350)
        val img = r.acquireLatestImage()
        root?.visibility = View.VISIBLE
        if (img == null) { status.text = "No new frame yet. Tap Scan now again."; return }
        val bmp = try { toBitmap(img) } finally { img.close() }
        val rec = Engine.recognizer(Prefs.source)
        val text = try { rec.process(InputImage.fromBitmap(bmp, 0)).await() } finally { rec.close() }
        bmp.recycle()
        val blocks = text.textBlocks.map { it.text.replace('\n', ' ').trim() }.filter { it.length > 1 }.take(25)
        if (blocks.isEmpty()) { result.text = ""; status.text = "No text found on screen"; return }
        val sb = StringBuilder()
        var used = Prefs.source
        for (b in blocks) {
            val t = runCatching { Engine.translate(b, Prefs.source, Prefs.target) }.getOrNull() ?: continue
            used = t.sourceUsed
            sb.append("• ").append(t.text).append("\n\n")
        }
        result.text = if (sb.isEmpty()) "Could not translate the recognized text." else sb.toString()
        status.text = "${Langs.name(used)} → ${Langs.name(Prefs.target)} • ${blocks.size} text blocks"
    }

    private fun toBitmap(img: Image): Bitmap {
        val p = img.planes[0]
        val rowPad = p.rowStride - p.pixelStride * img.width
        val bmp = Bitmap.createBitmap(img.width + rowPad / p.pixelStride, img.height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(p.buffer)
        return if (rowPad == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, img.width, img.height)
    }

    override fun onDestroy() {
        job?.cancel(); scope.cancel()
        runCatching { display?.release() }
        runCatching { reader?.close() }
        runCatching { projection?.stop() }
        runCatching { root?.let { wm.removeView(it) } }
        root = null; running = false; paused = false
        super.onDestroy()
    }
}
