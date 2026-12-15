package com.erhanyaman.sari

import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.live.ChipRules
import com.erhanyaman.sari.live.LiveProtocol
import com.erhanyaman.sari.live.LiveProtocol.Event
import com.erhanyaman.sari.live.Voices
import com.erhanyaman.sari.util.Settings
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class LiveProtocolTest {
    @Test fun setupHasVoiceModelToolsAndTranscription() {
        val s = LiveProtocol.setup(Settings.DEFAULT_LIVE_MODEL, "Leda", "sistem", JSONArray().put(JSONObject().put("name", "uygulama_ac")), null, true)
            .getJSONObject("setup")
        assertEquals("models/gemini-2.5-flash-native-audio-latest", s.getString("model"))
        val gc = s.getJSONObject("generationConfig")
        assertEquals("AUDIO", gc.getJSONArray("responseModalities").getString(0))
        assertEquals("Leda", gc.getJSONObject("speechConfig").getJSONObject("voiceConfig").getJSONObject("prebuiltVoiceConfig").getString("voiceName"))
        assertTrue(s.has("inputAudioTranscription") && s.has("outputAudioTranscription"))
        assertTrue(s.has("contextWindowCompression") && s.has("sessionResumption"))
        assertEquals(2, s.getJSONArray("tools").length())
        val noSearch = LiveProtocol.setup("x", "Puck", "s", JSONArray(), "h1", false).getJSONObject("setup")
        assertEquals(1, noSearch.getJSONArray("tools").length())
        assertEquals("h1", noSearch.getJSONObject("sessionResumption").getString("handle"))
    }

    @Test fun parsesServerContent() {
        val pcm = byteArrayOf(1, 2, 3, 4)
        val msg = JSONObject().put("serverContent", JSONObject()
            .put("inputTranscription", JSONObject().put("text", "merhaba"))
            .put("modelTurn", JSONObject().put("parts", JSONArray().put(JSONObject().put("inlineData",
                JSONObject().put("mimeType", "audio/pcm;rate=24000").put("data", Base64.getEncoder().encodeToString(pcm))))))
            .put("outputTranscription", JSONObject().put("text", "Selam"))
            .put("turnComplete", true)).toString()
        val ev = LiveProtocol.parse(msg)
        assertEquals(Event.InputText("merhaba"), ev[0])
        assertTrue((ev[1] as Event.Audio).pcm.contentEquals(pcm))
        assertEquals(Event.OutputText("Selam"), ev[2])
        assertTrue(ev.last() == Event.TurnComplete)
    }

    @Test fun parsesToolCallsInterruptAndResumption() {
        val tc = LiveProtocol.parse("""{"toolCall":{"functionCalls":[{"id":"a1","name":"uygulama_ac","args":{"ad":"YouTube"}}]}}""")
        val call = (tc[0] as Event.ToolCall).calls[0]
        assertEquals("uygulama_ac", call.name)
        assertEquals("YouTube", call.args.getString("ad"))
        assertTrue(LiveProtocol.parse("""{"serverContent":{"interrupted":true}}""").contains(Event.Interrupted))
        assertTrue(LiveProtocol.parse("""{"setupComplete":{}}""").contains(Event.SetupComplete))
        assertEquals(Event.Resumption("H", true), LiveProtocol.parse("""{"sessionResumptionUpdate":{"newHandle":"H","resumable":true}}""")[0])
        val resp = JSONObject(LiveProtocol.toolResponse(listOf(Triple("a1", "uygulama_ac", JSONObject().put("sonuc", "ok")))))
        assertEquals("a1", resp.getJSONObject("toolResponse").getJSONArray("functionResponses").getJSONObject(0).getString("id"))
    }

    @Test fun picksBestLiveModelFromList() {
        val models = JSONObject().put("models", JSONArray()
            .put(JSONObject().put("name", "models/gemini-2.5-flash").put("supportedGenerationMethods", JSONArray().put("generateContent")))
            .put(JSONObject().put("name", "models/gemini-live-2.5-flash-preview").put("supportedGenerationMethods", JSONArray().put("bidiGenerateContent")))
            .put(JSONObject().put("name", "models/gemini-2.5-flash-native-audio-preview-12-2025").put("supportedGenerationMethods", JSONArray().put("bidiGenerateContent")))
            .put(JSONObject().put("name", "models/gemini-2.5-flash-native-audio-latest").put("supportedGenerationMethods", JSONArray().put("bidiGenerateContent").put("countTokens"))))
        val picked = LiveProtocol.pickLiveModels(models)
        assertEquals("gemini-2.5-flash-native-audio-latest", picked.first())
        assertFalse(picked.contains("gemini-2.5-flash"))
    }

    @Test fun closeReasonsAreTurkishAndClassified() {
        assertTrue(LiveProtocol.isAuthProblem("API key not valid. Please pass a valid API key."))
        assertTrue(LiveProtocol.isModelProblem("models/foo is not found for API version v1beta"))
        assertTrue(LiveProtocol.closeReason(1011, "You exceeded your current quota").contains("kota"))
    }

    @Test fun chipDefaultsAndNameRules() {
        assertEquals(listOf("ERHANAİ", "LİNA", "ŞERAFETTİN"), ChipDefaults.ALL.map { it.name })
        ChipDefaults.ALL.forEach { assertNotNull("ses bulunamadı: ${it.voice}", Voices.find(it.voice)) }
        assertNull(ChipRules.nameError("Lina"))
        assertNull(ChipRules.nameError("ŞERAFETTİN"))
        assertNotNull(ChipRules.nameError("A"))
        assertNotNull(ChipRules.nameError("COKUZUNBIRAD"))
        assertNotNull(ChipRules.nameError("iki kelime"))
        assertEquals("LİNA", ChipRules.normalizeName("lina"))
        val round = ChipRules.fromJson(ChipRules.toJson(ChipDefaults.ALL))
        assertEquals(ChipDefaults.ALL, round)
        // eski/bozuk kayit: varsayilanlara don
        assertEquals(ChipDefaults.ALL, ChipRules.fromJson("bozuk"))
    }
}
