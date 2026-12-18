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
        assertTrue("bos arac listesi gonderilmez", !noSearch.has("tools"))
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
        assertTrue(LiveProtocol.closeReason(1011, "You exceeded your current quota").contains("yedek"))
    }

    @Test fun chipDefaultsAndNameRules() {
        assertEquals(listOf("ASİSTAN", "DİL HOCASI", "DEDE"), ChipDefaults.FREE.map { it.name })
        assertEquals(16, ChipDefaults.ALL.size)
        assertTrue(ChipDefaults.ALL.filter { it.premium }.map { it.id }.containsAll(listOf("diyetisyen", "falci", "ogretmen", "cocuk", "sporcu", "doktor", "avukat", "teknoloji", "uzman", "furkan")))
        assertEquals(setOf("erhan", "uzman"), ChipDefaults.ALL.filter { it.general }.map { it.id }.toSet())
        assertEquals(ChipDefaults.ALL.size, ChipDefaults.ALL.map { it.id }.toSet().size)
        assertTrue(ChipDefaults.COCUK.pitch > 1.1f && ChipDefaults.DEDE.pitch < 1f)
        assertTrue(ChipDefaults.COCUK.persona.contains("abi") && ChipDefaults.COCUK.persona.contains("teyze"))
        ChipDefaults.ALL.forEach { assertNull("ad kurali: ${it.name}", ChipRules.nameError(it.name)) }
        ChipDefaults.ALL.forEach { assertNotNull("ses bulunamadı: ${it.voice}", Voices.find(it.voice)) }
        assertNull(ChipRules.nameError("Lina"))
        assertNull(ChipRules.nameError("ŞERAFETTİN"))
        assertNotNull(ChipRules.nameError("A"))
        assertNotNull(ChipRules.nameError("COKUZUNBIRADVEDAHA"))
        assertNull(ChipRules.nameError("YARAMAZ ÇOCUK"))
        assertNotNull(ChipRules.nameError("A-B"))
        assertEquals("YARAMAZ ÇOCUK", ChipRules.normalizeName("  yaramaz   çocuk "))
        assertEquals("LİNA", ChipRules.normalizeName("lina"))
        val round = ChipRules.fromJson(ChipRules.toJson(ChipDefaults.ALL))
        assertEquals(ChipDefaults.ALL, round)
        // eski/bozuk kayit: varsayilanlara don
        assertEquals(ChipDefaults.ALL, ChipRules.fromJson("bozuk"))
        // v1 kaydi: eski yerlesik ciplar (ERHANAİ/ŞERAFETTİN) atilir, kullanicinin ozel cipi korunur
        val v1 = JSONArray()
            .put(JSONObject().put("id", "erhanai").put("name", "ERHANAİ").put("voice", "Achird").put("color", 1L).put("persona", "x").put("builtin", true))
            .put(JSONObject().put("id", "ozel_1").put("name", "KAPTAN").put("voice", "Puck").put("color", 2L).put("persona", "y").put("builtin", false))
        val migrated = ChipRules.fromJson(v1.toString())
        assertTrue(migrated.none { it.id == "erhanai" })
        assertTrue(migrated.any { it.id == "ozel_1" && it.name == "KAPTAN" })
        assertEquals("erhan", migrated.first().id)
    }
}
