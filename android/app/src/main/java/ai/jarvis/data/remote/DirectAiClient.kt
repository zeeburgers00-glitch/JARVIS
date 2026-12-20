package ai.jarvis.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AiProviderPreset(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val model: String,
    val keyPortalUrl: String
)

/**
 * Groq's GPT-OSS reasoning models should receive instructions in the first
 * user message rather than a system role. Keep the normal message structure
 * for other providers/models.
 */
internal fun prepareProviderMessages(
    messages: List<AiChatMessage>,
    preset: AiProviderPreset
): List<AiChatMessage> {
    if (preset.id != "groq" || !preset.model.startsWith("openai/gpt-oss")) {
        return messages
    }
    val instructions = messages
        .filter { it.role == "system" }
        .joinToString("\n\n") { it.content.trim() }
        .trim()
    val conversation = messages.filterNot { it.role == "system" }.toMutableList()
    if (instructions.isBlank()) return conversation

    val firstUserIndex = conversation.indexOfFirst { it.role == "user" }
    if (firstUserIndex < 0) {
        conversation.add(0, AiChatMessage("user", instructions))
        return conversation
    }
    val firstUser = conversation[firstUserIndex]
    conversation[firstUserIndex] = firstUser.copy(
        content = "Instructions for this conversation:\n$instructions\n\nUser request:\n${firstUser.content}"
    )
    return conversation
}

/**
 * Calls an OpenAI-compatible provider directly from the phone using the
 * user's own API key (stored encrypted in AiApiKeyStore, never in code).
 * This is the personal-use direct API mode: choose a supported provider,
 * save its own key in Android Keystore, and use voice/chat without a PC server.
 * Provider accounts, quotas, and pricing are controlled by each vendor; this
 * app does not embed keys or imply that a provider account is pre-authenticated.
 */
object DirectAiClient {
    val presets: List<AiProviderPreset> = listOf(
        AiProviderPreset(
            "groq",
            "Groq Cloud",
            "https://api.groq.com/openai/v1",
            "openai/gpt-oss-120b",
            "https://console.groq.com/keys"
        ),
        AiProviderPreset(
            "gemini",
            "Google Gemini",
            "https://generativelanguage.googleapis.com/v1beta/openai",
            "gemini-3.8-flash",
            "https://aistudio.google.com/app/apikey"
        ),
        AiProviderPreset(
            "openai",
            "OpenAI",
            "https://api.openai.com/v1",
            "gpt-6.2-sol",
            "https://platform.openai.com/api-keys"
        ),
        AiProviderPreset(
            "openrouter",
            "OpenRouter",
            "https://openrouter.ai/api/v1",
            "openai/gpt-oss-120b",
            "https://openrouter.ai/keys"
        ),
        AiProviderPreset(
            "deepseek",
            "DeepSeek",
            "https://api.deepseek.com",
            "deepseek-flash",
            "https://platform.deepseek.com/api_keys"
        )
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    fun presetById(id: String): AiProviderPreset =
        presets.firstOrNull { it.id == id } ?: presets.first()

    /** Blocking call — always invoke from Dispatchers.IO. */
    fun chat(apiKey: String, preset: AiProviderPreset, messages: List<AiChatMessage>): String {
        require(apiKey.isNotBlank()) { "API key is empty" }
        val jsonMessages = JSONArray()
        prepareProviderMessages(messages, preset).forEach { message ->
            jsonMessages.put(
                JSONObject()
                    .put("role", message.role)
                    .put("content", message.content)
            )
        }
        val body = JSONObject()
            .put("model", preset.model)
            .put("messages", jsonMessages)
            .apply {
                when {
                    preset.model.startsWith("openai/gpt-oss") && preset.id == "groq" -> {
                        put("reasoning_effort", "medium")
                        put("include_reasoning", false)
                        put("temperature", 0.4)
                        put("max_completion_tokens", 1200)
                    }
                    preset.id == "openai" -> {
                        put("reasoning_effort", "medium")
                        put("max_completion_tokens", 1600)
                    }
                    else -> {
                        put("temperature", 0.4)
                        put("max_tokens", 1200)
                    }
                }
            }
            .toString()
        val request = Request.Builder()
            .url(preset.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    "${preset.displayName} error ${response.code}: ${text.take(240)}"
                )
            }
            val message = JSONObject(text)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
            val content = message.optString("content").trim()
            if (content.isBlank()) {
                throw IOException("Provider returned no final text. Check the selected model and token limit.")
            }
            return content
        }
    }
}
