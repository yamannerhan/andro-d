package com.erhanyaman.sari

import com.erhanyaman.sari.data.Personal
import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.live.LiveProtocol
import com.erhanyaman.sari.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalUpdateTest {
    @Test fun profileRoundTripAndAddress() {
        val v = mapOf("name" to "Ali", "hitap" to "Abi", "age" to "35", "about" to "  ")
        val back = Personal.decode(Personal.encode(v))
        assertEquals(mapOf("name" to "Ali", "hitap" to "Abi", "age" to "35"), back)
        assertEquals("Ali abi", Personal.addressOf(back, "Erhan"))
        assertEquals("hocam", Personal.addressOf(mapOf("hitap" to "Hocam"), "Erhan"))
        assertEquals("Erhan", Personal.addressOf(emptyMap(), "Erhan"))
        assertTrue(Personal.decode("bozuk").isEmpty())
        assertNotNull(Personal.missingRequired(Personal.PROFILE_FIELDS, mapOf("name" to "Ali")))
        assertNull(Personal.missingRequired(Personal.PROFILE_FIELDS, mapOf("name" to "Ali", "gender" to "Erkek", "hitap" to "Adımla")))
    }

    @Test fun formsCoverRequestedCharacters() {
        listOf("sporcu", "diyetisyen", "ogretmen", "doktor", "lina", "dede", "avukat").forEach {
            assertTrue("form yok: $it", Personal.FORMS.containsKey(it))
            assertTrue(ChipDefaults.ALL.any { c -> c.id == it })
        }
        val doc = Personal.FORMS.getValue("doktor")
        // Doktor formu onay olmadan kaydedilemez
        assertNotNull(Personal.missingRequired(doc.fields, mapOf("age" to "40")))
        assertNull(Personal.missingRequired(doc.fields, mapOf("consent" to "evet")))
        val sp = Personal.FORMS.getValue("sporcu").fields.map { it.key }
        assertTrue(sp.containsAll(listOf("weight", "age", "height", "waist", "arm", "leg", "goal")))
        assertFalse(Personal.describe(doc.fields, mapOf("consent" to "evet", "allergy" to "Penisilin")).contains("onay"))
    }

    @Test fun updateShaParsing() {
        val h = "a".repeat(64)
        assertEquals(h, Updater.shaOf("Notlar\nSHA256: ${h.uppercase()}\n"))
        assertEquals(h, Updater.shaOf("x", "sha256:$h"))
        assertEquals("", Updater.shaOf("yok", "md5:1"))
        assertEquals("Yeni karakterler", Updater.cleanNotes("Yeni karakterler\nSHA256: $h"))
    }

    @Test fun updateManifest() {
        val h = "b".repeat(64)
        val base = "https://raw.githubusercontent.com/x/y/updates/"
        val r = Updater.parseManifest("""{"versionCode":13,"version":"1.0.13","notes":"n","apk":"ERHAN-AI-1.0.13.apk","size":5,"sha256":"$h"}""", base)!!
        assertEquals(13, r.versionCode); assertEquals("v1.0.13", r.tag); assertEquals(base + "ERHAN-AI-1.0.13.apk", r.apkUrl); assertEquals(h, r.sha256)
        assertNull(Updater.parseManifest("""{"versionCode":13,"apk":"a.apk"}""", base)) // ozet yoksa reddet
        assertNull(Updater.parseManifest("""{"versionCode":13,"apk":"../x.apk","sha256":"$h"}""", base))
        assertNull(Updater.parseManifest("bozuk", base))
    }

    @Test fun fastVadIsOptional() {
        val on = LiveProtocol.setup("m", "Achird", "s", org.json.JSONArray(), null, false, vad = true).getJSONObject("setup")
        assertFalse(on.has("realtimeInputConfig"))
        assertEquals(0, on.getJSONObject("generationConfig").getJSONObject("thinkingConfig").getInt("thinkingBudget"))
        val off = LiveProtocol.setup("m", "Achird", "s", org.json.JSONArray(), null, false).getJSONObject("setup")
        assertFalse(off.has("realtimeInputConfig"))
    }
}
