package com.erhanyaman.sari

import com.erhanyaman.sari.ai.GeminiClient
import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiParseTest {
    @Test fun parsesTextAndGroundingSources() {
        val json = """
        {"candidates":[{"content":{"parts":[{"text":"Merhaba "},{"text":"Erhan."}],"role":"model"},"finishReason":"STOP",
          "groundingMetadata":{"webSearchQueries":["xiaomi 13t fiyat"],"groundingChunks":[
            {"web":{"uri":"https://a.example/1","title":"a.example"}},
            {"web":{"uri":"https://b.example/2","title":"b.example"}},
            {"web":{"uri":"https://a.example/1","title":"a.example"}}]}}]}
        """.trimIndent()
        val r = GeminiClient.parseReply(json)
        assertEquals("Merhaba Erhan.", r.text)
        assertEquals(2, r.sources.size)
        assertEquals("xiaomi 13t fiyat", r.searchQueries.first())
    }

    @Test(expected = GeminiClient.GeminiException::class)
    fun blockedPromptThrows() {
        GeminiClient.parseReply("""{"promptFeedback":{"blockReason":"SAFETY"}}""")
    }
}
