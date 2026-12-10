package com.voxa.translator

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier

/** Required for VOXA to appear in Settings > Default digital assistant app. */
class VoxaInteractionService : VoiceInteractionService()

class VoxaSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = VoxaSession(this)
}

class VoxaSession(private val ctx: Context) : VoiceInteractionSession(ctx) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        startAssistantActivity(Intent(ctx, AssistActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Handles ACTION_ASSIST: opens a compact translator. VOXA does not control other apps. */
class AssistActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { VoxaTheme { androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(Bg)) { TextScreen() } } }
    }
}

object AssistantRole {
    fun isHeld(c: Context): Boolean =
        Build.VERSION.SDK_INT >= 29 && c.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT)

    fun requestIntent(c: Context): Intent? =
        if (Build.VERSION.SDK_INT >= 29) c.getSystemService(RoleManager::class.java).let {
            if (it.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !it.isRoleHeld(RoleManager.ROLE_ASSISTANT))
                it.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT) else null
        } else null

    fun openSettings(c: Context) {
        try { c.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) {
            runCatching { c.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
