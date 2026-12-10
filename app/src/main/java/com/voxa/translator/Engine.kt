package com.voxa.translator

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class Lang(val code: String, val name: String)
data class TResult(val text: String, val sourceUsed: String)

object Langs {
    const val AUTO = "auto"

    /** Every language genuinely supported by ML Kit On-Device Translation. */
    val all: List<Lang> by lazy {
        TranslateLanguage.getAllLanguages().map {
            Lang(it, Locale.forLanguageTag(it).getDisplayName(Locale.ENGLISH).replaceFirstChar { c -> c.uppercase() })
        }.sortedBy { it.name }
    }

    fun name(code: String) =
        if (code == AUTO) "Detect language" else all.firstOrNull { it.code == code }?.name ?: code
}

object Engine {
    private val translators = HashMap<String, Translator>()
    private val ready = HashSet<String>()

    suspend fun detect(text: String): String {
        val tag = LanguageIdentification.getClient().identifyLanguage(text).await()
        val mapped = if (tag == "und") null else TranslateLanguage.fromLanguageTag(tag)
        return mapped ?: throw IllegalStateException("Could not detect the language. Please choose it manually.")
    }

    suspend fun translate(text: String, src: String, tgt: String): TResult {
        val s = if (src == Langs.AUTO) detect(text) else src
        if (s == tgt) return TResult(text, s)
        val key = "$s>$tgt"
        val t = synchronized(translators) {
            translators.getOrPut(key) {
                Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(s).setTargetLanguage(tgt).build())
            }
        }
        if (key !in ready) {
            try {
                t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            } catch (e: Exception) {
                throw IllegalStateException("Language model download failed. Connect to the internet once to download it.")
            }
            ready.add(key)
        }
        return TResult(t.translate(text).await(), s)
    }

    suspend fun downloaded(): Set<String> =
        RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).await()
            .map { it.language }.toSet() + TranslateLanguage.ENGLISH

    suspend fun download(code: String) {
        RemoteModelManager.getInstance()
            .download(TranslateRemoteModel.Builder(code).build(), DownloadConditions.Builder().build()).await()
    }

    suspend fun delete(code: String) {
        RemoteModelManager.getInstance().deleteDownloadedModel(TranslateRemoteModel.Builder(code).build()).await()
        synchronized(translators) { ready.removeAll { it.startsWith("$code>") || it.endsWith(">$code") } }
    }

    /** Pick the OCR script model that matches the source language (Latin by default). */
    fun recognizer(lang: String): TextRecognizer = when (lang) {
        "hi", "mr", "ne" -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        "zh" -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        "ja" -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        "ko" -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        else -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
}

class Speaker(ctx: Context) {
    private var ready = false
    private val tts = TextToSpeech(ctx) { ready = it == TextToSpeech.SUCCESS }

    /** Returns false if the voice for this language is unavailable. */
    fun speak(text: String, lang: String): Boolean {
        if (!ready) return false
        val r = tts.setLanguage(Locale.forLanguageTag(lang))
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
        tts.setSpeechRate(Prefs.speechRate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voxa")
        return true
    }

    fun shutdown() { tts.stop(); tts.shutdown() }
}

@Composable
fun rememberSpeaker(): Speaker {
    val c = LocalContext.current.applicationContext
    val s = remember { Speaker(c) }
    DisposableEffect(Unit) { onDispose { s.shutdown() } }
    return s
}
