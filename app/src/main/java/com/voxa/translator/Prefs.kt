package com.voxa.translator

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Local-only settings. Nothing leaves the device. */
object Prefs {
    private lateinit var sp: SharedPreferences
    var source by mutableStateOf("auto")
    var target by mutableStateOf("hi")
    var theme by mutableIntStateOf(0)          // 0 Neon dark, 1 Light, 2 System
    var speechRate by mutableFloatStateOf(1f)
    var autoSpeak by mutableStateOf(true)
    var bubbleSize by mutableIntStateOf(56)    // dp
    var scanSeconds by mutableIntStateOf(4)

    fun init(c: Context) {
        sp = c.getSharedPreferences("voxa", Context.MODE_PRIVATE)
        source = sp.getString("source", "auto")!!
        target = sp.getString("target", "hi")!!
        theme = sp.getInt("theme", 0)
        speechRate = sp.getFloat("rate", 1f)
        autoSpeak = sp.getBoolean("autoSpeak", true)
        bubbleSize = sp.getInt("bubble", 56)
        scanSeconds = sp.getInt("scan", 4)
    }

    fun save() {
        sp.edit().putString("source", source).putString("target", target).putInt("theme", theme)
            .putFloat("rate", speechRate).putBoolean("autoSpeak", autoSpeak)
            .putInt("bubble", bubbleSize).putInt("scan", scanSeconds).apply()
    }
}
