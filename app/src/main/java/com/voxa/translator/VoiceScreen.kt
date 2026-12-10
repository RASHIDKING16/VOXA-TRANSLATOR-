package com.voxa.translator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

@Composable
fun VoiceScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = rememberSpeaker()
    val dao = remember { Db.get(ctx).dao() }
    var src by remember { mutableStateOf(if (Prefs.source == Langs.AUTO) "en" else Prefs.source) }
    var tgt by remember { mutableStateOf(Prefs.target) }
    var listening by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf("") }
    var heard by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun process(text: String) {
        scope.launch {
            try {
                val r = Engine.translate(text, src, tgt)
                out = r.text
                dao.insert(HistoryItem(src = src, tgt = tgt, input = text, output = r.text))
                if (Prefs.autoSpeak && !speaker.speak(r.text, tgt)) error = "A voice for ${Langs.name(tgt)} isn't installed on this device."
            } catch (e: Exception) { error = e.message ?: "Translation failed" }
        }
    }

    val recognizer = remember { if (SpeechRecognizer.isRecognitionAvailable(ctx)) SpeechRecognizer.createSpeechRecognizer(ctx) else null }
    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(b: Bundle?) {
                partial = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: partial
            }
            override fun onResults(b: Bundle?) {
                listening = false
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) { error = "Nothing was recognized. Please try again." } else { heard = t; partial = ""; process(t) }
            }
            override fun onError(code: Int) {
                listening = false
                error = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that. Tap the mic and try again."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a network connection for this language."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is missing."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer is busy. Try again in a moment."
                    12, 13 -> "${Langs.name(src)} isn't supported by this device's speech recognizer."
                    else -> "Speech recognition error ($code)."
                }
            }
        })
        onDispose { recognizer?.destroy() }
    }

    fun start() {
        if (recognizer == null) { error = "Speech recognition is not available on this device."; return }
        error = null; heard = ""; partial = ""; out = ""
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, src)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        listening = true
        recognizer.startListening(i)
    }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) start() else error = "Microphone permission is required for voice translation."
    }

    val pulse by rememberInfiniteTransition(label = "p").animateFloat(
        1f, 1.18f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s"
    )

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Voice Translator", style = MaterialTheme.typography.headlineSmall, color = Cyan, modifier = Modifier.align(Alignment.Start))
        Spacer(Modifier.height(12.dp))
        LangBar(src, tgt, false, { src = it }, { tgt = it }, { val s = src; src = tgt; tgt = s })
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(110.dp).scale(if (listening) pulse else 1f).clip(CircleShape).background(NeonBrush)
                .clickable {
                    if (listening) recognizer?.stopListening()
                    else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
                    else perm.launch(Manifest.permission.RECORD_AUDIO)
                },
            contentAlignment = Alignment.Center
        ) { Icon(if (listening) Icons.Default.Stop else Icons.Default.Mic, if (listening) "Stop listening" else "Start listening", tint = Color.White, modifier = Modifier.size(48.dp)) }
        Spacer(Modifier.height(10.dp))
        Text(if (listening) "Listening… tap to stop" else "Tap to speak ${Langs.name(src)}", color = Color(0xFFB8BEDB))
        Spacer(Modifier.height(20.dp))
        error?.let { Text(it, color = Color(0xFFFF6B6B)); Spacer(Modifier.height(10.dp)) }
        if (partial.isNotEmpty() || heard.isNotEmpty()) Glass(Modifier.fillMaxWidth()) {
            Text("Heard", color = Cyan, style = MaterialTheme.typography.labelMedium)
            Text(heard.ifEmpty { partial }, color = Color.White)
        }
        if (out.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Glass(Modifier.fillMaxWidth()) {
                Text(Langs.name(tgt), color = Purple, style = MaterialTheme.typography.labelMedium)
                Text(out, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Row {
                    IconButton({ if (!speaker.speak(out, tgt)) error = "A voice for ${Langs.name(tgt)} isn't installed on this device." }) { Icon(Icons.Default.VolumeUp, "Speak", tint = Cyan) }
                    IconButton({ copyText(ctx, out) }) { Icon(Icons.Default.ContentCopy, "Copy", tint = Cyan) }
                    IconButton({ shareText(ctx, out) }) { Icon(Icons.Default.Share, "Share", tint = Cyan) }
                }
            }
        }
    }
}
