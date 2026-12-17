package com.erhanyaman.sari

import com.erhanyaman.sari.data.InboxCodec
import com.erhanyaman.sari.data.InboxItem
import com.erhanyaman.sari.data.Personal
import com.erhanyaman.sari.data.Progress
import com.erhanyaman.sari.license.PromoCodes
import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.live.Narration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V14Test {
    @Test fun childAddressByAgeAndGender() {
        assertEquals("abi", Personal.childAddress(mapOf("age" to "25", "gender" to "Erkek")))
        assertEquals("abla", Personal.childAddress(mapOf("age" to "20", "gender" to "Kadın")))
        assertEquals("teyze", Personal.childAddress(mapOf("age" to "45", "gender" to "Kadın")))
        assertEquals("amca", Personal.childAddress(mapOf("age" to "50", "gender" to "Erkek")))
        assertEquals("nene", Personal.childAddress(mapOf("age" to "70", "gender" to "Kadın")))
        val p = mapOf("name" to "Ayşe", "age" to "45", "gender" to "Kadın", "hitap" to "Adımla")
        assertEquals("Ayşe teyze", Personal.addressFor(p, emptyMap(), "cocuk", "Erhan"))
        assertEquals("Ayşe", Personal.addressFor(p, emptyMap(), "dede", "Erhan"))
        assertEquals("Reis", Personal.addressFor(p, mapOf("hitap" to "Özel", "hitapCustom" to "Reis"), "sporcu", "Erhan"))
        assertEquals("Kaptan", Personal.addressOf(mapOf("name" to "Ali", "hitap" to "Özel", "hitapCustom" to "Kaptan"), "Erhan"))
    }

    @Test fun everyCharacterHasPersonalForm() {
        ChipDefaults.ALL.forEach { c ->
            val f = Personal.FORMS[c.id]
            assertTrue("form yok: ${c.id}", f != null)
            if (c.id != "dayi") assertEquals("hitap", f!!.fields.first().key) // DAYI herkese "Gardaş" der, hitap sormaz
        }
    }

    @Test fun progressMonthlyComparison() {
        val day = 86_400_000L
        val jan = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse("2026-11-05")!!.time
        val list = listOf(
            Progress.Entry(jan, "", mapOf("kilo" to 85.0, "bel" to 95.0)),
            Progress.Entry(jan + 35 * day, "Koşu 5 km", mapOf("kilo" to 82.5, "bel" to 92.0)),
        )
        val s = Progress.summary(Progress.decode(Progress.encode(list)))
        assertTrue(s, s.contains("kilo -2,5"))
        assertTrue(s, s.contains("Koşu 5 km"))
        assertEquals(mapOf("kilo" to 82.5, "bel" to 90.0), Progress.parseValues("Kilo=82,5; bel: 90"))
    }

    @Test fun narrationRules() {
        assertTrue(Narration.isRequest("Dede bana Kırmızı Başlıklı Kız masalını anlat"))
        assertFalse(Narration.isRequest("saat kaç"))
        assertTrue(Narration.wantsContinue("…ve kurt kapıyı çaldı. Devam ediyorum."))
        assertFalse(Narration.wantsContinue("Hikâyemiz burada bitti."))
    }

    @Test fun promoCodes() {
        val json = """{"codes":{"ERHAN2027":{"key":"SARI-ABC","expires":"2027-01-31","note":"Deneme"},"ESKI":{"key":"SARI-X","expires":"2020-01-01"}}}"""
        val now = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse("2026-12-15")!!.time
        assertEquals(PromoCodes.Result.Key("SARI-ABC", "Deneme"), PromoCodes.resolve(json, " erhan2027 ", now))
        assertEquals(PromoCodes.Result.Expired, PromoCodes.resolve(json, "ESKI", now))
        assertEquals(PromoCodes.Result.NotFound, PromoCodes.resolve(json, "YOK", now))
        assertEquals(PromoCodes.Result.NotFound, PromoCodes.resolve("{}", "ERHAN2027", now))
    }

    @Test fun inboxDoesNotRepeatDeletedOrDuplicate() {
        val a = InboxItem(1, "mesaj", "guncelleme", "Yeni sürüm", "", 1000, key = "upd:v1.0.13")
        // silinmis ama daha once gosterilmis anahtar tekrar gelmez
        assertTrue(InboxCodec.add(emptyList(), a, setOf("upd:v1.0.13")).isEmpty())
        val b = InboxItem(2, "bildirim", "hata", "Bağlantı yok", "x", 1000)
        val l = InboxCodec.add(emptyList(), b, emptySet())
        assertEquals(1, InboxCodec.add(l, b.copy(id = 3, time = 5000), emptySet()).size)
        assertEquals(2, InboxCodec.add(l, b.copy(id = 4, time = 1000 + 13 * 3_600_000L), emptySet()).size)
    }
}
