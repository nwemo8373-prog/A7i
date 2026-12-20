package com.example.ai

import com.example.model.ConversationMessage
import com.example.model.PocketPalCheckResult
import com.example.model.ServerStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

class PocketPalConnector {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val testClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .build()

    private val chatClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return "http://127.0.0.1:8080/v1"
        val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(trimmed)
        val withScheme = if (hasScheme) trimmed else "http://$trimmed"
        return withScheme.trimEnd('/')
    }

    fun isValidUrl(rawUrl: String): Boolean {
        return try {
            val normalized = normalizeBaseUrl(rawUrl)
            val uri = URI(normalized)
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun testConnection(baseUrl: String): PocketPalCheckResult = withContext(Dispatchers.IO) {
        if (!isValidUrl(baseUrl)) {
            return@withContext PocketPalCheckResult(
                status = ServerStatus.ERROR,
                message = "عنوان الخادم غير صالح. استخدم صيغة مثل http://127.0.0.1:8080/v1",
            )
        }

        val cleanBase = normalizeBaseUrl(baseUrl)
        val modelsUrl = if (cleanBase.endsWith("/v1")) "$cleanBase/models" else "$cleanBase/v1/models"
        val start = System.currentTimeMillis()

        try {
            val request = Request.Builder()
                .url(modelsUrl)
                .get()
                .header("Accept", "application/json")
                .build()

            testClient.newCall(request).execute().use { response ->
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext PocketPalCheckResult(
                        status = ServerStatus.ERROR,
                        latencyMs = latency,
                        message = "الخادم رد بحالة HTTP ${response.code}. تأكد أن PocketPal مفعّل عليه خادم API المحلي.",
                    )
                }

                val models = parseModelsResponse(body)
                return@withContext PocketPalCheckResult(
                    status = ServerStatus.ONLINE,
                    models = models,
                    latencyMs = latency,
                    message = if (models.isNotEmpty()) {
                        "متصل بخادم PocketPal (${latency}ms) — تم اكتشاف ${models.size} نموذج."
                    } else {
                        "متصل بالخادم (${latency}ms) لكن لم يرجع قائمة نماذج واضحة."
                    },
                )
            }
        } catch (e: IOException) {
            val hint = if (cleanBase.contains("127.0.0.1") || cleanBase.contains("localhost")) {
                "تعذّر الوصول إلى 127.0.0.1. شغّل PocketPal على نفس الهاتف الحقيقي وفعّل الخادم المحلي على المنفذ 8080 (في المحاكي استخدم عنوان IP الهاتف)."
            } else {
                "تعذّر الاتصال بالخادم المحلي: ${e.localizedMessage ?: "انتهت المهلة"}"
            }
            PocketPalCheckResult(
                status = ServerStatus.OFFLINE,
                message = hint,
            )
        } catch (e: Exception) {
            PocketPalCheckResult(
                status = ServerStatus.ERROR,
                message = "خطأ أثناء اختبار PocketPal: ${e.localizedMessage ?: e.javaClass.simpleName}",
            )
        }
    }

    suspend fun chatCompletion(
        baseUrl: String,
        model: String,
        systemPrompt: String,
        history: List<ConversationMessage>,
        userPrompt: String,
    ): String = withContext(Dispatchers.IO) {
        if (!isValidUrl(baseUrl)) {
            throw IOException("عنوان PocketPal غير صالح.")
        }

        val cleanBase = normalizeBaseUrl(baseUrl)
        val endpoint = if (cleanBase.endsWith("/v1")) {
            "$cleanBase/chat/completions"
        } else {
            "$cleanBase/v1/chat/completions"
        }

        val messagesArray = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
            }
            history.takeLast(12).forEach { msg ->
                val role = when (msg.role) {
                    "assistant" -> "assistant"
                    "system" -> "system"
                    else -> "user"
                }
                put(JSONObject().apply {
                    put("role", role)
                    put("content", msg.content)
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        val payload = JSONObject().apply {
            if (model.isNotBlank()) put("model", model)
            put("messages", messagesArray)
            put("temperature", 0.55)
            put("max_tokens", 512)
            put("stream", false)
        }

        val request = Request.Builder()
            .url(endpoint)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        chatClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("PocketPal HTTP ${response.code}: ${body.take(180)}")
            }
            val parsed = parseCompletionText(body)
            if (parsed.isBlank()) {
                throw IOException("PocketPal رجّع رد فاضي.")
            }
            parsed
        }
    }

    internal fun parseModelsResponse(rawJson: String): List<String> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(rawJson)
            val data = root.optJSONArray("data") ?: JSONArray()
            buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseCompletionText(rawJson: String): String {
        val root = JSONObject(rawJson)
        val choices = root.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val first = choices.optJSONObject(0)
            val messageObj = first?.optJSONObject("message")
            val messageContent = messageObj?.optString("content").orEmpty()
            if (messageContent.isNotBlank()) return messageContent.trim()

            val textField = first?.optString("text").orEmpty()
            if (textField.isNotBlank()) return textField.trim()
        }
        return root.optString("content").ifBlank { root.optString("response") }.trim()
    }
}
