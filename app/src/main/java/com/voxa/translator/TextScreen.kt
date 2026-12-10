package com.voxa.translator

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun TextScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { Db.get(ctx).dao() }
    val speaker = rememberSpeaker()
    var input by rememberSaveable { mutableStateOf("") }
    var output by rememberSaveable { mutableStateOf("") }
    var detected by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun go() {
        if (input.isBlank() || loading) return
        loading = true; error = null
        scope.launch {
            try {
                val r = Engine.translate(input.trim(), Prefs.source, Prefs.target)
                output = r.text
                detected = if (Prefs.source == Langs.AUTO) r.sourceUsed else null
                dao.insert(HistoryItem(src = r.sourceUsed, tgt = Prefs.target, input = input.trim(), output = r.text))
            } catch (e: Exception) {
                error = e.message ?: "Translation failed"
            } finally { loading = false }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Text Translator", style = MaterialTheme.typography.headlineSmall, color = Cyan)
        Spacer(Modifier.height(12.dp))
        LangBar(Prefs.source, Prefs.target, true,
            { Prefs.source = it; Prefs.save() }, { Prefs.target = it; Prefs.save() },
            {
                val s = Prefs.source; Prefs.source = Prefs.target; Prefs.target = s; Prefs.save()
                input = output.also { output = input }
            })
        Spacer(Modifier.height(12.dp))
        Glass {
            OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth().heightIn(min = 140.dp),
                placeholder = { Text("Enter text") })
            detected?.let { Text("Detected: ${Langs.name(it)}", color = Cyan, style = MaterialTheme.typography.bodySmall) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton({ input = ""; output = ""; error = null; detected = null }, enabled = input.isNotEmpty() || output.isNotEmpty()) {
                    Icon(Icons.Default.Clear, null); Spacer(Modifier.width(6.dp)); Text("Clear")
                }
                NeonButton("Translate", Icons.Default.Translate, enabled = input.isNotBlank() && !loading) { go() }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cyan)
        error?.let { Text(it, color = Color(0xFFFF6B6B), modifier = Modifier.padding(vertical = 8.dp)) }
        if (output.isNotEmpty()) Glass {
            Text(output, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Row {
                IconButton({ copyText(ctx, output) }) { Icon(Icons.Default.ContentCopy, "Copy", tint = Cyan) }
                IconButton({ shareText(ctx, output) }) { Icon(Icons.Default.Share, "Share", tint = Cyan) }
                IconButton({
                    if (!speaker.speak(output, Prefs.target)) error = "A voice for ${Langs.name(Prefs.target)} isn't available on this device."
                }) { Icon(Icons.Default.VolumeUp, "Speak", tint = Cyan) }
            }
        }
    }
}
