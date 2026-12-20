package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.manager.AssistantRuntimeState
import com.example.manager.ConversationManager
import com.example.model.AssistantSettings
import com.example.model.ConversationMessage
import com.example.model.PermissionItemStatus
import com.example.voice.VoiceOption
import kotlinx.coroutines.flow.StateFlow

class NegmViewModel(application: Application) : AndroidViewModel(application) {

    private val manager = ConversationManager.getInstance(application)

    val runtimeState: StateFlow<AssistantRuntimeState> = manager.runtimeState
    val messages: StateFlow<List<ConversationMessage>> = manager.messages
    val settings: StateFlow<AssistantSettings> = manager.settings
    val permissions: StateFlow<List<PermissionItemStatus>> = manager.permissions
    val audioLevel: StateFlow<Float> = manager.audioLevel
    val partialTranscript: StateFlow<String> = manager.partialTranscript
    val availableVoices: StateFlow<List<VoiceOption>> = manager.availableVoices
    val isSpeaking: StateFlow<Boolean> = manager.isSpeaking
    val isWakeServiceRunning: StateFlow<Boolean> = manager.isWakeServiceRunning
    val wakeServiceStatus: StateFlow<String> = manager.wakeServiceStatus

    fun onOrbClick() = manager.toggleListeningOrInterrupt()

    fun submitCommand(text: String) = manager.submitUserInput(text)

    fun stopSpeaking() = manager.stopSpeakingOnly()

    fun toggleWakeWord(enable: Boolean) = manager.toggleWakeWordService(enable)

    fun refreshPermissions() = manager.refreshPermissions()

    fun openPermissionSetting(key: String) = manager.permissionManager.openSystemSettingFor(key)

    fun testPocketPal(urlOverride: String? = null) = manager.testPocketPalConnection(urlOverride)

    fun saveSettings(updated: AssistantSettings) = manager.saveSettings(updated)

    fun testVoice() = manager.testTtsVoice()

    fun confirmPendingAction() = manager.executePendingConfirmation()

    fun cancelPendingAction() = manager.cancelPendingConfirmation()

    fun clearHistory() = manager.clearHistory()

    fun deleteMessage(id: Long) = manager.deleteMessage(id)
}
