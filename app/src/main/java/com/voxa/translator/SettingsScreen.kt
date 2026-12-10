package com.voxa.translator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val tick = resumeTick()
    val scope = rememberCoroutineScope()
    val dao = remember { Db.get(ctx).dao() }
    var pick by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    val role = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val txt = Color(0xFFB8BEDB)

    @Composable fun PermRow(name: String, why: String, granted: Boolean, action: () -> Unit) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(name, color = Color.White); Text(why, color = txt, style = MaterialTheme.typography.bodySmall) }
            if (granted) Icon(Icons.Default.CheckCircle, "Granted", tint = Cyan) else TextButton(action) { Text("Grant") }
        }
    }

    key(tick) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, color = Cyan)

            SectionTitle("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Neon dark", "Light", "System").forEachIndexed { i, n ->
                    FilterChip(Prefs.theme == i, { Prefs.theme = i; Prefs.save() }, { Text(n) })
                }
            }

            SectionTitle("Default languages")
            LangBar(Prefs.source, Prefs.target, true, { Prefs.source = it; Prefs.save() }, { Prefs.target = it; Prefs.save() },
                { val s = Prefs.source; Prefs.source = Prefs.target; Prefs.target = s; Prefs.save() })
            Text("Tap a language to download or remove its offline model.", color = txt, style = MaterialTheme.typography.bodySmall)

            SectionTitle("Voice")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Speak translations automatically", color = Color.White, modifier = Modifier.weight(1f))
                Switch(Prefs.autoSpeak, { Prefs.autoSpeak = it; Prefs.save() })
            }
            Text("Speech rate: ${"%.1f".format(Prefs.speechRate)}x", color = Color.White)
            Slider(Prefs.speechRate, { Prefs.speechRate = (it * 10).toInt() / 10f }, valueRange = 0.5f..2f, onValueChangeFinished = { Prefs.save() })

            SectionTitle("Floating bubble")
            Text("Bubble size: ${Prefs.bubbleSize} dp (applies next time the bubble starts)", color = Color.White)
            Slider(Prefs.bubbleSize.toFloat(), { Prefs.bubbleSize = it.toInt() }, valueRange = 40f..90f, onValueChangeFinished = { Prefs.save() })

            SectionTitle("Screen translator")
            Text("Scan every ${Prefs.scanSeconds} seconds", color = Color.White)
            Slider(Prefs.scanSeconds.toFloat(), { Prefs.scanSeconds = it.toInt() }, valueRange = 2f..15f, onValueChangeFinished = { Prefs.save() })

            SectionTitle("Digital assistant")
            Glass(Modifier.fillMaxWidth()) {
                val held = AssistantRole.isHeld(ctx)
                Text(if (held) "VOXA is your default assistant." else "VOXA can be set as the default digital assistant so its translator opens from your assist gesture.", color = Color.White)
                Text("VOXA only opens its own translator; it cannot control other apps.", color = txt, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                if (!held) NeonButton("Set as default assistant", Icons.Default.Mic) {
                    val i = AssistantRole.requestIntent(ctx)
                    if (i != null) role.launch(i) else {
                        info = "This device doesn't offer the in-app role dialog. In the page that opens, choose Default digital assistant app → VOXA."
                        AssistantRole.openSettings(ctx)
                    }
                }
            }
            info?.let { Text(it, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 8.dp)) }

            SectionTitle("Permissions (requested only when you use a feature)")
            PermRow("Microphone", "Voice translator speech input",
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { micPerm.launch(Manifest.permission.RECORD_AUDIO) }
            PermRow("Notifications", "Shows the required notice while the bubble or screen translator runs", notificationsGranted(ctx)) {
                notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            PermRow("Display over other apps", "Floating bubble and screen-translation panel", overlayGranted(ctx)) { openOverlaySettings(ctx) }
            Text("Screen capture consent is asked by Android each time you start the screen translator.", color = txt, style = MaterialTheme.typography.bodySmall)
            TextButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))) }) { Text("Open Android app settings") }

            SectionTitle("Privacy")
            Glass(Modifier.fillMaxWidth()) {
                Text("• Translation and OCR run on-device using Google ML Kit; the internet is used only to download language models.\n" +
                    "• History is stored only on this phone (Room database).\n" +
                    "• Screen captures are processed in memory and never saved or uploaded.\n" +
                    "• Speech recognition is performed by your device's speech service, which may use its own network processing.\n" +
                    "• VOXA collects no accounts, analytics or personal data.", color = txt)
                Spacer(Modifier.height(8.dp))
                OutlinedButton({ confirm = true }) { Icon(Icons.Default.DeleteForever, null); Spacer(Modifier.width(6.dp)); Text("Delete all history") }
            }

            SectionTitle("About")
            Glass(Modifier.fillMaxWidth()) {
                Text("VOXA – Translator", color = Color.White)
                Text("Version 1.0.0 • Type · Speak · Translate", color = txt)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete all history?") }, text = { Text("This permanently removes every saved translation from this device.") },
        confirmButton = { TextButton({ scope.launch { dao.clear() }; confirm = false }) { Text("Delete all") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
    )
}
