package com.voxa.translator

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

fun overlayGranted(c: Context) = Settings.canDrawOverlays(c)
fun openOverlaySettings(c: Context) =
    c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}")))

fun notificationsGranted(c: Context) =
    Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

@Composable
fun ScreenTranslatorScreen() {
    val ctx = LocalContext.current
    resumeTick()
    var msg by remember { mutableStateOf<String?>(null) }
    val capture = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK && r.data != null) {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, ScreenCaptureService::class.java).putExtra("code", r.resultCode).putExtra("data", r.data)
            )
            msg = null
        } else msg = "Screen capture was not allowed, so nothing is being captured."
    }
    fun launchCapture() {
        capture.launch(ctx.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { launchCapture() }

    fun start() {
        if (!overlayGranted(ctx)) { msg = "Allow \"Display over other apps\" so VOXA can show translations, then tap Start again."; openOverlaySettings(ctx); return }
        if (!notificationsGranted(ctx)) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else launchCapture()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Live Screen Translator", style = MaterialTheme.typography.headlineSmall, color = Cyan)
        Spacer(Modifier.height(12.dp))
        LangBar(Prefs.source, Prefs.target, true, { Prefs.source = it; Prefs.save() }, { Prefs.target = it; Prefs.save() },
            { val s = Prefs.source; Prefs.source = Prefs.target; Prefs.target = s; Prefs.save() })
        Spacer(Modifier.height(12.dp))
        Glass(Modifier.fillMaxWidth()) {
            Text(
                "VOXA reads the text on your screen with on-device OCR and shows the translation in a panel. " +
                "Android asks for your consent before any capture starts. Frames stay in memory, are never saved or uploaded, " +
                "and capture stops when you press Stop.", color = Color(0xFFB8BEDB)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Tip: for best OCR, set the source language explicitly (Hindi, Chinese, Japanese and Korean use dedicated models). " +
                "Arabic, Urdu and Bengali translate fine but ML Kit cannot read them from the screen. " +
                "Apps that block screenshots (banking, DRM video) appear blank.", color = Color(0xFFB8BEDB)
            )
        }
        Spacer(Modifier.height(16.dp))
        if (ScreenCaptureService.running) {
            Text(if (ScreenCaptureService.paused) "Status: paused" else "Status: running", color = Cyan)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonButton(if (ScreenCaptureService.paused) "Resume" else "Pause",
                    if (ScreenCaptureService.paused) Icons.Default.PlayArrow else Icons.Default.Pause) {
                    ctx.startService(Intent(ctx, ScreenCaptureService::class.java).setAction("PAUSE"))
                }
                NeonButton("Stop", Icons.Default.Stop) { ctx.startService(Intent(ctx, ScreenCaptureService::class.java).setAction("STOP")) }
            }
        } else NeonButton("Start screen translation", Icons.Default.ScreenShare) { start() }
        msg?.let { Text(it, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 12.dp)) }
    }
}

@Composable
fun FloatingScreen() {
    val ctx = LocalContext.current
    resumeTick()
    var msg by remember { mutableStateOf<String?>(null) }
    fun launch() { ContextCompat.startForegroundService(ctx, Intent(ctx, FloatingService::class.java)) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { launch() }

    fun start() {
        if (!overlayGranted(ctx)) { msg = "Allow \"Display over other apps\" for VOXA, then come back and tap Start."; openOverlaySettings(ctx); return }
        if (!notificationsGranted(ctx)) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else launch()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Floating Translator", style = MaterialTheme.typography.headlineSmall, color = Cyan)
        Spacer(Modifier.height(12.dp))
        LangBar(Prefs.source, Prefs.target, true, { Prefs.source = it; Prefs.save() }, { Prefs.target = it; Prefs.save() },
            { val s = Prefs.source; Prefs.source = Prefs.target; Prefs.target = s; Prefs.save() })
        Spacer(Modifier.height(12.dp))
        Glass(Modifier.fillMaxWidth()) {
            Text("A draggable VOXA bubble stays on top of other apps. Tap it to open a compact translator, " +
                "paste copied text (Android only allows clipboard reading while the panel is focused) and translate it. " +
                "Drag the bubble to reposition it; stop it here or from the notification.", color = Color(0xFFB8BEDB))
        }
        Spacer(Modifier.height(16.dp))
        if (FloatingService.running) {
            Text("Bubble is active", color = Cyan); Spacer(Modifier.height(8.dp))
            NeonButton("Stop bubble", Icons.Default.Stop) { ctx.startService(Intent(ctx, FloatingService::class.java).setAction("STOP")) }
        } else NeonButton("Start floating bubble", Icons.Default.BubbleChart) { start() }
        msg?.let { Text(it, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 12.dp)) }
    }
}
