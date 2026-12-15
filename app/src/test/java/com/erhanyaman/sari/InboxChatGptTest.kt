package com.erhanyaman.sari

import com.erhanyaman.sari.ai.ChatGptAccount
import com.erhanyaman.sari.data.InboxCodec
import com.erhanyaman.sari.data.InboxItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxChatGptTest {
    @Test fun inboxDedupesByKeyAndRoundTrips() {
        val a = InboxItem(1, "mesaj", "guncelleme", "ERHAN AI için yeni güncelleme hazır", "1.0.9", 10, key = "upd:v1.0.9", action = "update")
        var l = InboxCodec.add(emptyList(), a)
        l = InboxCodec.add(l, a.copy(id = 2))
        assertEquals(1, l.size)
        l = InboxCodec.add(l, InboxItem(3, "bildirim", "hata", "x", "", 11))
        assertEquals(2, l.size)
        assertEquals(l, InboxCodec.fromJson(InboxCodec.toJson(l)))
        assertEquals(emptyList<InboxItem>(), InboxCodec.fromJson("bozuk"))
    }

    @Test fun pkceMatchesRfc7636Example() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", ChatGptAccount.challengeOf("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
    }

    @Test fun authorizeUrlAndCallbackParsing() {
        val u = ChatGptAccount.authorizeUrl("dynamic_agent_client", "host-1", true, "st", "no", "ch")
        assertTrue(u.startsWith("https://auth.openai.com/api/accounts/authorize?"))
        assertTrue("redirect_uri=http%3A%2F%2F127.0.0.1%3A1455%2Fauth%2Fcallback" in u)
        assertTrue("chatgpt.tokens.use.direct" in java.net.URLDecoder.decode(u, "UTF-8"))
        assertTrue("code_challenge_method=S256" in u && "agent_name_hint=ERHAN+AI" in u)
        val q = ChatGptAccount.parseQuery("/auth/callback?code=abc%2B1&state=st&client_id=oaiapp_x")
        assertEquals("abc+1", q["code"]); assertEquals("oaiapp_x", q["client_id"])
    }

    @Test fun sseCollectsTextAndMapsLimitErrors() {
        val ok = sequenceOf(
            "event: response.output_text.delta", "data: {\"type\":\"response.output_text.delta\",\"delta\":\"Merhaba \"}",
            "data: {\"type\":\"response.output_text.delta\",\"delta\":\"Erhan\"}", "data: {\"type\":\"response.completed\"}",
        )
        assertEquals("Merhaba Erhan", ChatGptAccount.collectSse(ok))
        val limit = sequenceOf("data: {\"type\":\"response.failed\",\"response\":{\"error\":{\"code\":\"subscription_sharing_usage_limit_exceeded\"}}}")
        val e = runCatching { ChatGptAccount.collectSse(limit) }.exceptionOrNull()
        assertTrue(e?.message?.contains("sınır") == true)
    }
}
