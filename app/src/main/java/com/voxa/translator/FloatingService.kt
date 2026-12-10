package com.voxa.translator

import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*
import kotlin.math.abs

class FloatingService : Service() {
    companion object { var running by mutableStateOf(false) }

    private lateinit var wm: WindowManager
    private var bubble: ImageView? = null
    private var panel: View? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var bubbleLp: WindowManager.LayoutParams

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP" || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        ServiceCompat.startForeground(
            this, 1, Notif.build(this, "VOXA floating translator", "Tap the bubble to translate", FloatingService::class.java),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (bubble == null) addBubble()
        running = true
        return START_NOT_STICKY
    }

    private fun addBubble() {
        val size = dp(Prefs.bubbleSize)
        val v = ImageView(this).apply {
            setImageResource(R.drawable.voxa_logo); scaleType = ImageView.ScaleType.CENTER_CROP
            background = roundBg(Color.BLACK, size / 2f, 0xFF00D9FF.toInt())
            clipToOutline = true; outlineProvider = ViewOutlineProvider.BACKGROUND
            contentDescription = "VOXA bubble"
        }
        bubbleLp = overlayParams(size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE).apply {
            gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(200)
        }
        v.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0; var sy = 0; var tx = 0f; var ty = 0f; var moved = false
            override fun onTouch(view: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = bubbleLp.x; sy = bubbleLp.y; tx = e.rawX; ty = e.rawY; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                        if (abs(dx) > 12 || abs(dy) > 12) moved = true
                        if (moved) { bubbleLp.x = sx + dx; bubbleLp.y = sy + dy; wm.updateViewLayout(view, bubbleLp) }
                    }
                    MotionEvent.ACTION_UP -> if (!moved) togglePanel()
                }
                return true
            }
        })
        wm.addView(v, bubbleLp); bubble = v
    }

    private fun togglePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; return }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundBg(0xFF0C1020.toInt(), dp(20).toFloat(), 0xFF9D4EDD.toInt())
        }
        val title = TextView(this).apply {
            text = "VOXA  •  ${Langs.name(Prefs.source)} → ${Langs.name(Prefs.target)}"
            setTextColor(0xFF00D9FF.toInt()); textSize = 14f
        }
        val input = EditText(this).apply {
            hint = "Type or paste text"; setHintTextColor(0xFF8890B5.toInt()); setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE; minLines = 2; maxLines = 4
        }
        val out = TextView(this).apply { setTextColor(Color.WHITE); textSize = 16f; setPadding(0, dp(8), 0, dp(8)) }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun add(b: Button) { row.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(3), 0, dp(3), 0) }) }
        add((overlayButton("Paste") {
            val clip = (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
            val t = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
            if (t.isNullOrBlank()) Toast.makeText(this, "Clipboard is empty or not readable right now", Toast.LENGTH_SHORT).show() else input.setText(t)
        }))
        add((overlayButton("Translate") {
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) {
                out.text = "Translating…"
                scope.launch {
                    try {
                        val r = Engine.translate(t, Prefs.source, Prefs.target)
                        out.text = r.text
                        Db.get(applicationContext).dao().insert(HistoryItem(src = r.sourceUsed, tgt = Prefs.target, input = t, output = r.text))
                    } catch (e: Exception) { out.text = e.message ?: "Translation failed" }
                }
            }
        }))
        add((overlayButton("Copy") {
            if (out.text.isNotBlank()) copyText(this, out.text.toString())
        }))
        add((overlayButton("Close") { panel?.let { wm.removeView(it) }; panel = null }))
        box.addView(title); box.addView(input); box.addView(out); box.addView(row)
        val lp = overlayParams(dp(320), WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(90)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        wm.addView(box, lp); panel = box
    }

    override fun onDestroy() {
        scope.cancel()
        runCatching { bubble?.let { wm.removeView(it) } }
        runCatching { panel?.let { wm.removeView(it) } }
        bubble = null; panel = null; running = false
        super.onDestroy()
    }
}
