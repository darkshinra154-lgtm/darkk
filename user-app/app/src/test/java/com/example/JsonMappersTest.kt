package com.example

import com.example.data.toChatMessage
import com.example.data.toConversation
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JsonMappersTest {

    @Test
    fun toConversation_readsAiEnabledFlag() {
        val disabled = JSONObject()
            .put("id", "c1")
            .put("conversationType", "group")
            .put("title", "Team")
            .put("aiEnabled", false)
        assertFalse(disabled.toConversation().aiEnabled)

        val defaultEnabled = JSONObject()
            .put("id", "c2")
            .put("conversationType", "group")
            .put("title", "Team 2")
        assertTrue(defaultEnabled.toConversation().aiEnabled)
    }

    @Test
    fun toChatMessage_readsAssistantFieldsAndFallback() {
        val explicit = JSONObject()
            .put("id", "m1")
            .put("conversationId", "c1")
            .put("senderUid", "assistant")
            .put("senderName", "Digital Chat AI")
            .put("body", "مرحباً")
            .put("isAssistant", true)
            .put("aiModel", "gemini-3.5-flash-lite")
            .put("aiErrorCode", "")

        val parsed = explicit.toChatMessage()
        assertTrue(parsed.isAssistant)
        assertEquals("Digital Chat AI", parsed.senderName)
        assertEquals("gemini-3.5-flash-lite", parsed.aiModel)

        val fallback = JSONObject()
            .put("id", "m2")
            .put("conversationId", "c1")
            .put("senderUid", "assistant")
            .put("body", "Fallback")
        assertTrue(fallback.toChatMessage().isAssistant)
    }
}
