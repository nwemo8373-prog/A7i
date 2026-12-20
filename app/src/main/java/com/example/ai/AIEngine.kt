package com.example.ai

import com.example.model.AiEngineMode
import com.example.model.AssistantSettings
import com.example.model.ConversationMessage
import kotlinx.coroutines.CancellationException

data class AiReplyResult(
    val text: String,
    val engineLabel: String,
    val usedFallback: Boolean = false,
)

class AIEngine(
    val pocketPal: PocketPalConnector,
    val gemini: GeminiConnector,
) {
    suspend fun generateResponse(
        settings: AssistantSettings,
        history: List<ConversationMessage>,
        prompt: String,
        onPartialText: (String) -> Unit = {},
    ): Result<AiReplyResult> {
        return when (settings.aiEngineMode) {
            AiEngineMode.POCKETPAL_LOCAL -> {
                runCatching {
                    val reply = pocketPal.chatCompletion(
                        baseUrl = settings.pocketPalBaseUrl,
                        model = settings.pocketPalModel,
                        systemPrompt = settings.systemPrompt,
                        history = history,
                        userPrompt = prompt,
                    )
                    AiReplyResult(text = reply, engineLabel = "PocketPal")
                }.onFailure { if (it is CancellationException) throw it }
            }

            AiEngineMode.GEMINI_CLOUD -> {
                runCatching {
                    val reply = gemini.generateReply(
                        systemPrompt = settings.systemPrompt,
                        history = history,
                        userPrompt = prompt,
                        onChunk = onPartialText,
                    )
                    AiReplyResult(text = reply, engineLabel = "Gemini")
                }.onFailure { if (it is CancellationException) throw it }
            }

            AiEngineMode.AUTO_FALLBACK -> {
                val localResult = runCatching {
                    pocketPal.chatCompletion(
                        baseUrl = settings.pocketPalBaseUrl,
                        model = settings.pocketPalModel,
                        systemPrompt = settings.systemPrompt,
                        history = history,
                        userPrompt = prompt,
                    )
                }.onFailure { if (it is CancellationException) throw it }

                if (localResult.isSuccess) {
                    return Result.success(
                        AiReplyResult(text = localResult.getOrThrow(), engineLabel = "PocketPal"),
                    )
                }

                if (!gemini.isAvailable()) {
                    return Result.failure(
                        localResult.exceptionOrNull()
                            ?: IllegalStateException("PocketPal غير متصل و Gemini غير مهيأ."),
                    )
                }

                runCatching {
                    val cloudReply = gemini.generateReply(
                        systemPrompt = settings.systemPrompt,
                        history = history,
                        userPrompt = prompt,
                        onChunk = onPartialText,
                    )
                    AiReplyResult(
                        text = cloudReply,
                        engineLabel = "Gemini (بديل)",
                        usedFallback = true,
                    )
                }.onFailure { if (it is CancellationException) throw it }
            }
        }
    }
}
