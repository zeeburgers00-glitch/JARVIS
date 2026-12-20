package ai.jarvis.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectAiClientMessageTest {
    private val groqGptOss = AiProviderPreset(
        id = "groq",
        displayName = "Groq Cloud",
        baseUrl = "https://api.groq.com/openai/v1",
        model = "openai/gpt-oss-120b",
        keyPortalUrl = "https://console.groq.com/keys"
    )

    @Test
    fun movesSystemInstructionsIntoFirstUserMessageForGroqGptOss() {
        val prepared = prepareProviderMessages(
            listOf(
                AiChatMessage("system", "Reply in English. Be concise."),
                AiChatMessage("user", "What is an API?"),
                AiChatMessage("assistant", "An API lets software communicate."),
                AiChatMessage("user", "Give me an example.")
            ),
            groqGptOss
        )

        assertEquals(listOf("user", "assistant", "user"), prepared.map { it.role })
        assertTrue(prepared.first().content.contains("Reply in English. Be concise."))
        assertTrue(prepared.first().content.contains("What is an API?"))
        assertEquals("Give me an example.", prepared.last().content)
    }

    @Test
    fun preservesSystemMessagesForOtherProviders() {
        val messages = listOf(
            AiChatMessage("system", "Reply in English."),
            AiChatMessage("user", "Hello.")
        )
        val gemini = groqGptOss.copy(id = "gemini", model = "gemini-2.5-flash")

        assertEquals(messages, prepareProviderMessages(messages, gemini))
    }

    @Test
    fun gptOssWithoutSystemMessageKeepsConversationUnchanged() {
        val messages = listOf(AiChatMessage("user", "Hello."))

        assertEquals(messages, prepareProviderMessages(messages, groqGptOss))
    }
}


    @Test
    fun exposesFiveDistinctProviderProfilesWithKeyPortals() {
        val presets = DirectAiClient.presets

        assertEquals(setOf("groq", "gemini", "openai", "openrouter", "deepseek"), presets.map { it.id }.toSet())
        assertTrue(presets.all { it.baseUrl.startsWith("https://") })
        assertTrue(presets.all { it.keyPortalUrl.startsWith("https://") })
        assertEquals(5, presets.map { it.id }.distinct().size)
    }

    @Test
    fun doesNotShipInventedOpenAiModelIdentifier() {
        assertEquals("gpt-4.1-mini", DirectAiClient.presetById("openai").model)
    }
