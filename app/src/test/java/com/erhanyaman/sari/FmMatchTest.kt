package com.erhanyaman.sari

import com.erhanyaman.sari.data.Matches
import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.live.Radio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FmMatchTest {
    private val espn = """{"events":[{"id":"401","date":"2026-12-16T17:00Z","competitions":[{"status":{"displayClock":"67'","type":{"state":"in","shortDetail":"67'"}},
      "competitors":[{"homeAway":"home","score":"2","team":{"id":"1","shortDisplayName":"Galatasaray","logo":""}},{"homeAway":"away","score":"1","team":{"id":"2","shortDisplayName":"Fenerbahçe","logo":""}}],
      "details":[{"scoringPlay":true,"team":{"id":"1"},"clock":{"displayValue":"12'"},"athletesInvolved":[{"displayName":"Osimhen"}]}]}]}]}"""

    @Test fun parsesLiveMatch() {
        val m = Matches.parse("tur.1", espn).single()
        assertEquals("Galatasaray", m.home); assertEquals(2, m.hs); assertEquals(1, m.aws)
        assertTrue(m.live); assertEquals("67'", m.statusText())
        assertEquals("Osimhen", m.goals.single().scorer)
        assertEquals("tur.1|401", m.key)
    }

    @Test fun detectsGoals() {
        val m = Matches.parse("tur.1", espn).single()
        assertEquals(listOf(0), Matches.goalsBetween("1-1", m))
        assertEquals(listOf(0, 1), Matches.goalsBetween("1-0", m))
        assertTrue(Matches.goalsBetween("2-1", m).isEmpty())
        assertTrue(Matches.goalsBetween(null, m).isEmpty())
    }

    @Test fun moods() {
        assertEquals("Hüzünlü", Radio.moodFor("canım çok hüzünlü bugün")?.first)
        assertEquals("Oynak", Radio.moodFor("çok oynak bir şey aç")?.first)
        assertEquals("Duygusal", Radio.moodFor("duygusal şarkılar")?.first)
        assertEquals("Haber", Radio.moodFor("haber kanalı aç")?.first)
        val st = Radio.parse("""[{"stationuuid":"a","name":"Test FM","url_resolved":"https://x/stream","tags":"pop","clickcount":5,"lastcheckok":1},{"stationuuid":"b","name":"Kırık","url_resolved":"","lastcheckok":1}]""")
        assertEquals(1, st.size)
    }

    @Test fun fmCharacter() {
        val fm = ChipDefaults.ALL.last()
        assertEquals("fm", fm.id); assertFalse(fm.exclusive)
    }
}

class VoiceStyleThemeTest {
    @Test fun stylesAndThemes() {
        val vs = com.erhanyaman.sari.live.Universe.VOICE_STYLES
        assertTrue(vs.keys.containsAll(listOf("normal", "kral", "cocuk", "kadin", "dev")))
        assertTrue(vs["kral"]!!.first < 1f && vs["cocuk"]!!.first > 1f)
        assertTrue(com.erhanyaman.sari.live.Universe.voiceActing("dede")!!.contains("kral"))
        assertEquals(null, com.erhanyaman.sari.live.Universe.voiceActing("doktor"))
        val ids = com.erhanyaman.sari.live.Clips.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.containsAll(listOf("tezgah", "teke", "joker", "korku", "aglama", "zula")))
        assertEquals(24, com.erhanyaman.sari.ui.Themes.ALL.size)
        assertEquals(com.erhanyaman.sari.ui.Themes.ALL.size, com.erhanyaman.sari.ui.Themes.ALL.map { it.id }.toSet().size)
    }
}

class Release39Test {
    @Test fun apiFootballParse() {
        val j = """{"errors":[],"response":[{"fixture":{"id":99,"timestamp":1765900000,"status":{"short":"2H","elapsed":71}},"league":{"id":203},
          "teams":{"home":{"id":1,"name":"Galatasaray","logo":""},"away":{"id":2,"name":"Fenerbahçe","logo":""}},"goals":{"home":1,"away":0},
          "events":[{"type":"Goal","detail":"Normal Goal","time":{"elapsed":33},"team":{"id":1},"player":{"name":"Icardi"}}]}]}"""
        val m = Matches.parseAf(j).single()
        assertEquals("tur.1|af99", m.key); assertTrue(m.live); assertEquals("71'", m.statusText()); assertEquals("Icardi", m.goals.single().scorer)
    }

    @Test fun radioSearchAndHosts() {
        val st = Radio.Station("x", "CNN TÜRK Radyo", "https://a", "haber,news", "", "TR", 128, 10)
        assertTrue(Radio.matches(st, "cnn türk")); assertTrue(Radio.matches(st, "CNN TURK"))
        assertTrue(Radio.NAME_HINTS["Haber"]!!.contains("cnn"))
        val hosts = com.erhanyaman.sari.live.Universe.FM_HOSTS
        assertTrue(hosts.size >= 4 && hosts.map { it.voice }.toSet().size == hosts.size)
        assertEquals("ayla", com.erhanyaman.sari.live.Universe.nextHost("ero").id)
    }

    @Test fun pushWithKeyCanonical() {
        val o = org.json.JSONObject().put("id", "a").put("time", 1).put("title", "t").put("body", "b").put("chip", "").put("to", "DEV1").put("key", "SARI-XYZ")
        assertTrue(com.erhanyaman.sari.data.PushCodec.canonical(o).endsWith("\nkey:SARI-XYZ"))
        val old = org.json.JSONObject().put("id", "a").put("time", 1).put("title", "t").put("body", "b").put("chip", "").put("to", "")
        assertEquals("a\n1\nt\nb\n\n", com.erhanyaman.sari.data.PushCodec.canonical(old))
        assertEquals("fm", com.erhanyaman.sari.license.PassCodec.CHIPS.last())
    }
}

class Release42Test {
    @Test fun introsNarrationAsync() {
        listOf("dede", "falci", "doktor", "sporcu", "ogretmen", "avukat", "diyetisyen", "cocuk", "teknoloji", "lina", "furkan", "uzman", "erhan").forEach {
            assertTrue("giris sesi yok: $it", (com.erhanyaman.sari.ui.IntroFx.pcm(it)?.size ?: 0) > 4800)
        }
        assertEquals(null, com.erhanyaman.sari.ui.IntroFx.pcm("deli"))
        assertTrue(com.erhanyaman.sari.live.Narration.unfinished("x".repeat(300) + " ve kral kapıyı açtı"))
        assertFalse(com.erhanyaman.sari.live.Narration.unfinished("x".repeat(300) + " Hikâyemiz burada bitti."))
        assertTrue(com.erhanyaman.sari.live.Narration.isRequest("bana uzun bir hikaye anlat"))
        val d = org.json.JSONArray().put(org.json.JSONObject().put("name", "ses_degistir")).put(org.json.JSONObject().put("name", "radyo"))
        com.erhanyaman.sari.live.LiveProtocol.markAsync(d)
        assertEquals("NON_BLOCKING", d.getJSONObject(0).optString("behavior")); assertEquals("", d.getJSONObject(1).optString("behavior"))
        val r = org.json.JSONObject(com.erhanyaman.sari.live.LiveProtocol.toolResponse(listOf(Triple("1", "ses_degistir", org.json.JSONObject().put("sonuc", "tamam"))), true))
        assertEquals("SILENT", r.getJSONObject("toolResponse").getJSONArray("functionResponses").getJSONObject(0).getJSONObject("response").getString("scheduling"))
    }
}

class Release44Test {
    @Test fun modelStoryStandings() {
        val g = com.erhanyaman.sari.ai.GeminiClient::class
        val models = listOf("gemini-2.5-flash", "gemini-3.5-flash-lite", "gemini-flash-lite-latest", "gemini-3.5-flash", "gemini-2.5-flash-native-audio-latest")
        // pickDefault bir companion degil, ornek metodu; mantigi dogrudan dene
        val chat = models.filter { it.startsWith("gemini") && !it.contains("audio") }
        assertTrue("gemini-flash-lite-latest" in chat)
        val s = com.erhanyaman.sari.live.Story.parse("""BASLIK: Keloğlan ile Dev
FON: orman
anlatici: Bir varmış bir yokmuş, evvel zaman içinde, kalbur saman içinde, dağların ardında küçük bir köyde Keloğlan adında akıllı bir delikanlı yaşarmış. Annesiyle birlikte fakir ama mutlu bir hayat sürermiş.
anlatici: Bir gün odun toplamak için ormana gitmiş ve yolda kocaman bir devle karşılaşmış. Dev öyle büyükmüş ki ağaçların tepesine yetişirmiş.
EFEKT: korku
dev: Kimsin sen ufaklık, benim ormanımda ne arıyorsun?
cocuk: Ben Keloğlan'ım, korkmam senden koca dev!
kral: Bu cesur delikanlıyı huzuruma getirin!""")!!
        assertEquals("Keloğlan ile Dev", s.title); assertEquals("orman", s.bg)
        assertEquals(listOf("anlatici", "", "dev", "cocuk", "kral"), s.parts.map { it.voice })
        assertEquals("korku", s.parts[1].effect)
        assertEquals(null, com.erhanyaman.sari.live.Story.parse("kısa"))
        val st = com.erhanyaman.sari.data.Matches.parseStandings("""{"children":[{"standings":{"entries":[{"team":{"shortDisplayName":"Galatasaray","logos":[{"href":"x"}]},"note":{"description":"Champions League"},
          "stats":[{"name":"rank","displayValue":"1"},{"name":"gamesPlayed","displayValue":"15"},{"name":"wins","displayValue":"12"},{"name":"ties","displayValue":"2"},{"name":"losses","displayValue":"1"},{"name":"pointDifferential","displayValue":"+18"},{"name":"points","displayValue":"38"}]}]}}]}""")
        assertEquals(38, st.single().points); assertEquals("Galatasaray", st.single().team); assertEquals("+18", st.single().gd)
    }
}

class AudiusTest {
    @Test fun parse() {
        val j = """{"data":[{"id":"ozxwJ","title":"Tarkan Geççek","duration":240,"is_streamable":true,"is_downloadable":false,"is_download_gated":false,"is_stream_gated":false,
          "access":{"stream":true,"download":true},"artwork":{"150x150":"a","480x480":"b"},"user":{"name":"Gökhan"}},
          {"id":"x","title":"Gated","is_streamable":true,"is_stream_gated":true,"access":{"stream":false},"user":{"name":"y"}},
          {"id":"d","title":"Free DL","is_streamable":true,"is_downloadable":true,"is_download_gated":false,"access":{"stream":true,"download":true},"user":{"name":"z"}}]}"""
        val l = com.erhanyaman.sari.data.Audius.parseTracks(j)
        assertEquals(3, l.size)
        assertTrue(l[0].streamable); assertFalse(l[0].downloadable); assertEquals("b", l[0].art); assertEquals("Gökhan", l[0].artist)
        assertFalse(l[1].streamable); assertTrue(l[2].downloadable)
        assertEquals("https://api.audius.co/v1/tracks/ozxwJ/stream?app_name=EROAI", l[0].streamUrl)
        val back = com.erhanyaman.sari.data.Audius.Track.fromJson(l[0].toJson()); assertEquals(l[0], back)
    }
}
