package com.erhanyaman.sari

import com.erhanyaman.sari.data.Feed
import com.erhanyaman.sari.license.LicenseCodec
import com.erhanyaman.sari.license.PassCodec
import com.erhanyaman.sari.license.PromoCodes
import com.erhanyaman.sari.live.Narration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Yonetici uygulamasinin (ve masaustu ed25519.py'nin) urettigi anahtarlarin kullanici uygulamasinda dogrulanmasi. */
class PassTest {
    private val testPub = "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a"
    private val sari = "SARI-AECKD-MWD2T-S7MAA-AAAAG-O56UM-IKS7Q-2HRME-DOFNY-QZNBL-HZCVS-X2KFM-SUJTX-FO6GG-QH6PQ-RE2E6-IB3VT-5EGA2-WTIOR-E4CRE-S2JLU-ZVMNJ-JWMB7-PDUEM-EYL5B-A4"
    private val pass = "ERHN-AIAQA-AYBAI-BQIBP-7BEAA-AAAAD-ST5YS-G6H4H-GX2PY-ONDET-L4GUV-MW265-RCO4Q-PNUMR-G6NOG-LZ6WP-PACS6-5LGDB-JLC3K-BQXIZ-LCWHQ-NQAR2-53K72-CI4OD-SNZCX-XMQ4U-CQ"

    @Test fun serialFromAdminDecodes() {
        val d = LicenseCodec.decode(sari, testPub)!!
        assertEquals("sinirsiz", d.plan.name); assertEquals("a1b2c3d4e5f6", d.id)
    }

    @Test fun passDecodes() {
        val p = PassCodec.decode(pass, testPub)!!
        assertEquals(1, p.unit); assertEquals(3, p.amount); assertEquals("falci", p.chip); assertEquals("0102030405ff", p.id)
        assertEquals(3 * 3_600_000L, p.durationMs())
        assertNull(PassCodec.decode(pass)) // gercek acik anahtarla eslesmez
        assertNull(PassCodec.decode(pass.replace("ERHN-AIAQA", "ERHN-AIAQB"), testPub))
    }

    @Test fun multiCharacterCard() {
        val p = PassCodec.decode("ERHN-AMBAA-AQKBM-GA2DQ-PAECA-AAAAA-BGZPY-RR5PJ-DBHE4-BMR75-HEFX6-ALFZG-AGK6N-LRTMX-G44O2-CKDJI-C2FEC-XMZWQ-NSFPL-UYIJM-CTSJR-6LE3M-BIJKA-LX3TY-GDGBZ-7W3RI-FQG", testPub)!!
        assertEquals(listOf("dede", "falci"), p.chips)
        assertTrue(p.opens("dede") && p.opens("falci") && !p.opens("doktor"))
        assertEquals(2 * 86_400_000L, p.durationMs())
        assertTrue(Feed.forMe("", "ERH-AAAAAA"))
        assertTrue(Feed.forMe("erh-aaaaaa, ERH-BBBBBB", "ERH-AAAAAA"))
        assertFalse(Feed.forMe("ERH-BBBBBB", "ERH-AAAAAA"))
        assertEquals(2, LicenseCodec.TRUSTED.size)
    }

    @Test fun signedPushMessage() {
        val keys = listOf(testPub)
        val good = """{"id": "m1", "time": 1234, "title": "Başlık", "body": "Gövde ğüş", "chip": "", "to": "ERH-AAAAAA", "sig": "7ef5371674156536710444ae1ff18b494144cca00854c4d7d569a49bd3968b9cad0d8691aba43d787babee9be3a05384f383185d2af04ba338bfc34035be6602"}"""
        val m = com.erhanyaman.sari.data.PushCodec.verify(good, keys)!!
        assertEquals("Başlık", m.title); assertEquals("ERH-AAAAAA", m.to)
        assertNull(com.erhanyaman.sari.data.PushCodec.verify(good.replace("Gövde", "Sahte"), keys))
        assertNull(com.erhanyaman.sari.data.PushCodec.verify(good, LicenseCodec.TRUSTED))
        assertEquals(good, com.erhanyaman.sari.data.PushCodec.fromNtfyLine(org.json.JSONObject().put("event", "message").put("message", good).toString()))
        assertNull(com.erhanyaman.sari.data.PushCodec.fromNtfyLine("{\"event\":\"keepalive\"}"))
    }

    @Test fun hashedPromo() {
        val salt = "0011223344556677"
        val data = PromoCodes.encrypt("ERHAN-ABC123", salt, pass)
        val json = """{"promos":[{"h":"${PromoCodes.hash("ERHAN-ABC123", salt)}","salt":"$salt","data":"$data","expires":"","note":"Falcı 3 saat"}]}"""
        assertEquals(PromoCodes.Result.Key(pass, "Falcı 3 saat"), PromoCodes.resolve(json, "erhan-abc123", 0))
        assertEquals(PromoCodes.Result.NotFound, PromoCodes.resolve(json, "ERHAN-XXXXXX", 0))
    }

    @Test fun feedParse() {
        val l = Feed.parse("""{"messages":[{"id":"m1","title":"Merhaba","body":"x","time":5,"chip":"","expires":0},{"title":"idsiz"}]}""")
        assertEquals(1, l.size); assertEquals("Merhaba", l[0].title)
    }

    @Test fun narrationOnlyForStories() {
        assertTrue(Narration.isRequest("Dede bana bir masal anlatır mısın"))
        assertTrue(Narration.isRequest("bunu uzun uzun anlat"))
        assertFalse(Narration.isRequest("okula gidiyorum"))
        assertFalse(Narration.isRequest("bana kısaca bir hikaye anlat"))
        assertNotNull(PassCodec.UNITS[6])
    }
}

class ExclusiveTest {
    @Test fun uzmanLockedAndRemoteChars() {
        val uzman = com.erhanyaman.sari.live.ChipDefaults.UZMAN
        assertTrue(uzman.exclusive)
        val sinirsiz = com.erhanyaman.sari.license.LicenseEngine.Status(true, "ok", "sinirsiz", "x", 0)
        assertFalse(com.erhanyaman.sari.premium.PremiumRules.canUse(uzman, sinirsiz))
        assertTrue(com.erhanyaman.sari.premium.PremiumRules.canUse(com.erhanyaman.sari.live.ChipDefaults.DEDE, sinirsiz))
        val r = com.erhanyaman.sari.live.RemoteChars.decode("""{"characters":[{"id":"y_sef","name":"şef","title":"Yemek","voice":"Puck","color":4294198070,"persona":"neşeli","premium":false},{"id":"dede","name":"X"}]}""")
        assertEquals(1, r.size); assertEquals("ŞEF", r[0].name); assertFalse(r[0].builtin)
        assertTrue(com.erhanyaman.sari.live.MediaIntent.match("müziği durdur") == "duraklat")
        assertTrue(com.erhanyaman.sari.live.MediaIntent.match("sonraki") == "sonraki")
        assertNull(com.erhanyaman.sari.live.MediaIntent.match("bana bugünkü hava durumunu söyle"))
    }
}

class AdminCharactersTest {
    @Test fun builtinOverridesAndRemoval() {
        val l = com.erhanyaman.sari.live.RemoteChars.apply("""{"characters":[{"id":"dede","name":"büyükbaba","voice":"Puck","persona":"","status":"active"},{"id":"falci","status":"removed"},{"id":"y_sef","name":"ŞEF","persona":"x","premium":false}]}""")
        val dede = l.first { it.id == "dede" }
        assertEquals("BÜYÜKBABA", dede.name); assertEquals("Puck", dede.voice)
        assertEquals(com.erhanyaman.sari.live.ChipDefaults.DEDE.persona, dede.persona)
        assertTrue(l.none { it.id == "falci" })
        assertTrue(l.any { it.id == "y_sef" })
        assertEquals(16, com.erhanyaman.sari.live.RemoteChars.apply("").size)
    }
}

class DeliTest {
    @Test fun deliCharacterAndEffects() {
        val d = com.erhanyaman.sari.live.ChipDefaults.DELI
        assertTrue(d.exclusive && d.premium)
        val vip = com.erhanyaman.sari.license.LicenseEngine.Status(true, "ok", "sinirsiz", "x", 0)
        assertFalse(com.erhanyaman.sari.premium.PremiumRules.canUse(d, vip))
        com.erhanyaman.sari.live.DeliSfx.KINDS.forEach { k ->
            val pcm = com.erhanyaman.sari.live.DeliSfx.pcm(k)
            assertTrue("efekt yok: $k", pcm != null && pcm.size > 4800)
        }
        assertNull(com.erhanyaman.sari.live.DeliSfx.pcm("yok"))
        assertTrue(com.erhanyaman.sari.live.Universe.deliAwareness("dede").contains("çay"))
        assertTrue(com.erhanyaman.sari.live.Universe.NAME_RULE.contains("Ero-ey-ay"))
        assertEquals(14, com.erhanyaman.sari.license.PassCodec.CHIPS.indexOf("deli"))
    }
}

class SpellingTest {
    @Test fun nameShownAsEroai() {
        assertEquals("EROAİ hazır", com.erhanyaman.sari.live.Spelling.display("Eroeyay hazır"))
        assertEquals("Ben EROAİ.", com.erhanyaman.sari.live.Spelling.display("Ben Ero-ey-ay."))
        assertEquals("EROAİ'yi seviyorum", com.erhanyaman.sari.live.Spelling.display("EROEYAY'yi seviyorum"))
        assertEquals("Bugün hava güzel", com.erhanyaman.sari.live.Spelling.display("Bugün hava güzel"))
        assertTrue(com.erhanyaman.sari.live.DeliSfx.KINDS.size >= 25)
    }
}
