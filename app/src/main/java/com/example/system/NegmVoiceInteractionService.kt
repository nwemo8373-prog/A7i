package com.example.system

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.example.AssistantOverlayActivity

/**
 * Official Android VoiceInteractionService registration enabling users to pick
 * NEGM AI as their Default Digital Assistant App on supported devices/OS versions.
 */
class NegmVoiceInteractionService : VoiceInteractionService()

class NegmVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return NegmVoiceInteractionSession(this)
    }
}

class NegmVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val overlayIntent = Intent(context, AssistantOverlayActivity::class.java).apply {
            action = Intent.ACTION_ASSIST
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { context.startActivity(overlayIntent) }
        hide()
    }
}
