package com.example.data

import com.example.model.AiEngineMode
import com.example.model.AssistantSettings
import com.example.model.ConversationMessage
import com.example.model.DEFAULT_NEGM_SYSTEM_PROMPT
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ConversationRepository(private val dao: NegmDao) {

    val messages: Flow<List<ConversationMessage>> = dao.observeMessages().map { list ->
        list.map { it.toModel() }
    }

    suspend fun getRecentMessages(limit: Int = 12): List<ConversationMessage> {
        return dao.getRecentMessages(limit).reversed().map { it.toModel() }
    }

    suspend fun addMessage(message: ConversationMessage): Long {
        return dao.insertMessage(
            ConversationMessageEntity(
                role = message.role,
                content = message.content,
                intentType = message.intentType,
                engineUsed = message.engineUsed,
                actionStatus = message.actionStatus,
                timestamp = message.timestamp,
            ),
        )
    }

    suspend fun deleteMessage(id: Long) = dao.deleteMessageById(id)

    suspend fun clearAll() = dao.clearMessages()

    val settingsFlow: Flow<AssistantSettings> = dao.observeAllSettings().map { rows ->
        decodeSettings(rows)
    }

    suspend fun loadSettings(): AssistantSettings {
        return decodeSettings(dao.getAllSettings())
    }

    suspend fun saveSettings(settings: AssistantSettings) {
        val entries = listOf(
            AssistantSettingEntity(KEY_POCKETPAL_URL, settings.pocketPalBaseUrl.trim()),
            AssistantSettingEntity(KEY_POCKETPAL_MODEL, settings.pocketPalModel.trim()),
            AssistantSettingEntity(KEY_AI_MODE, settings.aiEngineMode.name),
            AssistantSettingEntity(KEY_SPEECH_LOCALE, settings.speechLocale),
            AssistantSettingEntity(KEY_TTS_RATE, settings.ttsRate.toString()),
            AssistantSettingEntity(KEY_TTS_PITCH, settings.ttsPitch.toString()),
            AssistantSettingEntity(KEY_TTS_VOLUME, settings.ttsVolume.toString()),
            AssistantSettingEntity(KEY_TTS_VOICE, settings.ttsVoiceName),
            AssistantSettingEntity(KEY_AUTO_SPEAK, settings.autoSpeakReplies.toString()),
            AssistantSettingEntity(KEY_CONTINUE_CONV, settings.continueConversation.toString()),
            AssistantSettingEntity(KEY_WAKE_WORD, settings.wakeWordEnabled.toString()),
            AssistantSettingEntity(KEY_CHIME, settings.playChimeSound.toString()),
            AssistantSettingEntity(KEY_WEB_SEARCH, settings.allowWebSearch.toString()),
            AssistantSettingEntity(KEY_SCREEN_READ, settings.screenReadingEnabled.toString()),
            AssistantSettingEntity(KEY_WAKE_SENSITIVITY, settings.wakeSensitivity.toString()),
            AssistantSettingEntity(KEY_SYSTEM_PROMPT, settings.systemPrompt),
        )
        dao.upsertSettings(entries)
    }

    private fun decodeSettings(rows: List<AssistantSettingEntity>): AssistantSettings {
        val map = rows.associate { it.key to it.value }
        return AssistantSettings(
            pocketPalBaseUrl = map[KEY_POCKETPAL_URL].orEmpty().ifBlank { "http://127.0.0.1:8080/v1" },
            pocketPalModel = map[KEY_POCKETPAL_MODEL].orEmpty(),
            aiEngineMode = runCatching {
                AiEngineMode.valueOf(map[KEY_AI_MODE].orEmpty())
            }.getOrDefault(AiEngineMode.AUTO_FALLBACK),
            speechLocale = map[KEY_SPEECH_LOCALE].orEmpty().ifBlank { "ar-EG" },
            ttsRate = map[KEY_TTS_RATE]?.toFloatOrNull()?.coerceIn(0.6f, 1.8f) ?: 1.0f,
            ttsPitch = map[KEY_TTS_PITCH]?.toFloatOrNull()?.coerceIn(0.6f, 1.5f) ?: 1.0f,
            ttsVolume = map[KEY_TTS_VOLUME]?.toFloatOrNull()?.coerceIn(0.1f, 1.0f) ?: 1.0f,
            ttsVoiceName = map[KEY_TTS_VOICE].orEmpty(),
            autoSpeakReplies = map[KEY_AUTO_SPEAK]?.toBooleanStrictOrNull() ?: true,
            continueConversation = map[KEY_CONTINUE_CONV]?.toBooleanStrictOrNull() ?: true,
            wakeWordEnabled = map[KEY_WAKE_WORD]?.toBooleanStrictOrNull() ?: false,
            playChimeSound = map[KEY_CHIME]?.toBooleanStrictOrNull() ?: true,
            allowWebSearch = map[KEY_WEB_SEARCH]?.toBooleanStrictOrNull() ?: false,
            screenReadingEnabled = map[KEY_SCREEN_READ]?.toBooleanStrictOrNull() ?: true,
            wakeSensitivity = map[KEY_WAKE_SENSITIVITY]?.toFloatOrNull()?.coerceIn(0.2f, 0.9f) ?: 0.55f,
            systemPrompt = map[KEY_SYSTEM_PROMPT].orEmpty().ifBlank { DEFAULT_NEGM_SYSTEM_PROMPT },
        )
    }

    private fun ConversationMessageEntity.toModel() = ConversationMessage(
        id = id,
        role = role,
        content = content,
        intentType = intentType,
        engineUsed = engineUsed,
        actionStatus = actionStatus,
        timestamp = timestamp,
    )

    companion object {
        private const val KEY_POCKETPAL_URL = "pocketpal_url"
        private const val KEY_POCKETPAL_MODEL = "pocketpal_model"
        private const val KEY_AI_MODE = "ai_mode"
        private const val KEY_SPEECH_LOCALE = "speech_locale"
        private const val KEY_TTS_RATE = "tts_rate"
        private const val KEY_TTS_PITCH = "tts_pitch"
        private const val KEY_TTS_VOLUME = "tts_volume"
        private const val KEY_TTS_VOICE = "tts_voice"
        private const val KEY_AUTO_SPEAK = "auto_speak"
        private const val KEY_CONTINUE_CONV = "continue_conv"
        private const val KEY_WAKE_WORD = "wake_word"
        private const val KEY_CHIME = "chime"
        private const val KEY_WEB_SEARCH = "web_search"
        private const val KEY_SCREEN_READ = "screen_read"
        private const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
        private const val KEY_SYSTEM_PROMPT = "system_prompt"
    }
}
