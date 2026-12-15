package com.erhanyaman.sari

import com.erhanyaman.sari.command.ActionProtocol
import com.erhanyaman.sari.command.Command
import com.erhanyaman.sari.command.CommandParser
import com.erhanyaman.sari.command.Matcher
import com.erhanyaman.sari.command.TurkishText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {
    @Test fun normalize() {
        assertEquals("youtube ac", TurkishText.normalize("YouTube'u AÇ!"))
        assertEquals("gosb guvenlik", TurkishText.normalize("GOSB GÜVENLİK"))
        assertEquals("isik", TurkishText.normalize("IŞIK"))
    }

    @Test fun openApps() {
        assertEquals(Command.OpenApp("YouTube"), CommandParser.parse("SARI, YouTube'u aç."))
        assertEquals(Command.OpenApp("WhatsApp"), CommandParser.parse("SARI, WhatsApp'ı aç."))
        assertEquals(Command.OpenApp("instagram"), CommandParser.parse("instagram uygulamasını aç"))
    }

    @Test fun deviceInfo() {
        assertEquals(Command.DeviceInfo("pil"), CommandParser.parse("SARI, telefonumun pil durumunu göster."))
        assertEquals(Command.DeviceInfo("ram"), CommandParser.parse("Telefonumda ne kadar RAM var?"))
        assertEquals(Command.DeviceInfo("depolama"), CommandParser.parse("Depolamamda ne kadar boş alan var?"))
        assertEquals(Command.DeviceInfo("isi"), CommandParser.parse("Telefonum neden ısınıyor?"))
        assertEquals(Command.DeviceInfo("uygulamalar"), CommandParser.parse("Hangi uygulamalar çok pil tüketiyor?"))
        assertEquals(Command.DeviceInfo("performans"), CommandParser.parse("Telefonumun performansını analiz et."))
        assertEquals(Command.DeviceInfo("pil"), CommandParser.parse("Batarya sağlığım hakkında erişilebilir bilgileri göster."))
    }

    @Test fun settings() {
        assertEquals(Command.OpenSettings("wifi"), CommandParser.parse("Wi-Fi ayarlarını aç."))
        assertEquals(Command.OpenSettings("bluetooth"), CommandParser.parse("Bluetooth ayarlarını aç."))
        assertEquals(Command.OpenSettings("izinler"), CommandParser.parse("Uygulama izinlerimi göster."))
    }

    @Test fun callAndMessage() {
        assertEquals(Command.Call("Ahmet"), CommandParser.parse("SARI, Ahmet'i ara."))
        assertTrue(CommandParser.parse("SARI, GOSB güvenlik grubuna mesaj hazırla.") is Command.SendMessage)
        assertTrue(CommandParser.parse("Güvenlik grubuna haber ver.") is Command.SendMessage)
        assertTrue(CommandParser.parse("SARI, Grup 1'e yarın saat 08.00'de toplantı olduğunu yaz.") is Command.SendMessage)
    }

    @Test fun researchAndStore() {
        val r = CommandParser.parse("SARI, en iyi oyun telefonunu bul.")
        assertTrue(r is Command.Research && r.product)
        assertTrue(CommandParser.parse("SARI, internette araştırma yap.") is Command.Research)
        assertTrue(CommandParser.parse("Xiaomi 13T ile yeni çıkan modelleri karşılaştır") is Command.Research)
        val b = CommandParser.parse("30 bin TL bütçem var, oyun için telefon öner.")
        assertTrue(b is Command.Research && b.product)
        assertEquals(Command.PlayStore("WhatsApp"), CommandParser.parse("SARI, WhatsApp indir."))
    }

    @Test fun mailScreenMisc() {
        assertEquals(Command.Email("kontrol"), CommandParser.parse("SARI, son maillerimi kontrol et."))
        assertEquals(Command.ReadScreen, CommandParser.parse("SARI, ekranda ne yazıyor?"))
        assertEquals(Command.ClickOnScreen("Kaydet"), CommandParser.parse("Kaydet butonuna bas"))
        assertEquals(Command.Confirm, CommandParser.parse("Evet gönder."))
        assertEquals(Command.Deny, CommandParser.parse("İptal"))
        val rem = CommandParser.parse("10 dakika sonra ilacı içmeyi hatırlat")
        assertTrue(rem is Command.Reminder && rem.minutes == 10)
    }

    @Test fun teach() {
        assertEquals(Command.Teach("Grup 1", "GOSB GÜVENLİK", "group"), CommandParser.parse("Grup 1 dediğimde GOSB GÜVENLİK grubunu kullan."))
        val t = CommandParser.parse("YT dediğimde YouTube Vanced aç")
        assertTrue(t is Command.Teach && t.kind == "app" && t.target == "YouTube Vanced")
    }

    @Test fun splitGroupMessage() {
        val names = listOf("Grup 1", "GOSB GÜVENLİK", "Grup 2", "GOSB GÜVENLİK GEBKİM", "Tisan", "TİSAN GÜVENLİK")
        val (who, msg) = CommandParser.splitMessage("SARI, Grup 1'e yarın saat 08.00'de toplantı olduğunu yaz.", names)!!
        assertEquals("Grup 1", who)
        assertEquals("Yarın saat 08.00'de toplantı var.", msg)
        val (who2, msg2) = CommandParser.splitMessage("GOSB Güvenlik Gebkim grubuna nöbet değişti yaz", names)!!
        assertEquals("GOSB GÜVENLİK GEBKİM", who2)
        assertEquals("Nöbet değişti.", msg2)
        val (who3, msg3) = CommandParser.splitMessage("GOSB güvenlik grubuna mesaj hazırla", names)!!
        assertEquals("GOSB GÜVENLİK", who3)
        assertEquals("", msg3)
    }

    @Test fun matcherDoesNotAutoPickBetweenSimilarNames() {
        val c = listOf(
            Matcher.Candidate("a", listOf("Ahmet Yılmaz"), "Ahmet Yılmaz"),
            Matcher.Candidate("b", listOf("Ahmet Kaya"), "Ahmet Kaya"),
        )
        assertTrue(Matcher.best("Ahmet", c) is Matcher.Result.Ambiguous)
        val single = Matcher.best("Ahmet Kaya", c)
        assertTrue(single is Matcher.Result.Single && single.item == "b")
    }

    @Test fun matcherSuffixTolerance() {
        val c = listOf(Matcher.Candidate("yt", listOf("YouTube"), "YouTube"), Matcher.Candidate("wa", listOf("WhatsApp"), "WhatsApp"))
        val r = Matcher.best("youtubeu", c)
        assertTrue(r is Matcher.Result.Single && r.item == "yt")
        assertTrue(Matcher.best("telegram", c) is Matcher.Result.None)
    }

    @Test fun actionProtocol() {
        assertEquals(Command.OpenApp("YouTube"), ActionProtocol.parse("ACTION:{\"type\":\"open_app\",\"target\":\"YouTube\"}"))
        assertEquals(Command.SendMessage("Grup 1", "Merhaba"), ActionProtocol.parse("ACTION: {\"type\":\"send_message\",\"target\":\"Grup 1\",\"message\":\"Merhaba\"}"))
        assertNull(ActionProtocol.parse("ACTION:{\"type\":\"format_phone\"}"))
        assertNull(ActionProtocol.parse("Merhaba, nasılsın?"))
    }
}
