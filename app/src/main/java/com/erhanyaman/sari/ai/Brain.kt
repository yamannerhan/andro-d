package com.erhanyaman.sari.ai

import kotlinx.coroutines.launch
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.command.ActionProtocol
import com.erhanyaman.sari.command.TurkishText

/**
 * ZEKA MOTORU (beyin): ChatGPT / Gemini / Claude arasinda secilebilir.
 * SES MOTORU her zaman Gemini Live'dir: konusmayi duyar, metne cevirir; beynin cevabini karakterin sesiyle okur.
 * Gemini secili oldugunda beyin de dogrudan Gemini Live'dir (en dusuk gecikme). Baska motor secildiginde
 * Gemini Live "seslendirici" moduna gecer: kullanicinin sozunu 'beyin' aracina iletir, gelen cevabi aynen okur.
 */
class Brain(private val app: SariApp) {
    /** Sesli konusmada ayri bir beyin kullanilacak mi? (ChatGPT veya Claude secili ve bagli) */
    fun relayProvider(): TextAI.Provider? {
        // Hizli mod: sesli konusmada ara beyin kullanilmaz, cevap aninda gelir (secilen beyin yazili sohbette kullanilir)
        if (app.settings.fastVoice) return null
        val sel = app.settings.textProvider
        val p = TextAI.Provider.values().firstOrNull { it.id == sel } ?: return null
        // Hata veren (kotasi biten vb.) beyin gecici olarak devreden cikar: ses dogrudan hizli yerlesik zekayla calisir
        return if (p != TextAI.Provider.GEMINI && app.textAI.connected(p) && app.textAI.healthy(p)) p else null
    }

    val engineName: String get() = relayProvider()?.title ?: "EROAİ"

    private fun yes(t: String): Boolean {
        val w = TurkishText.normalize(t).split(' ')
        return w.any { it in setOf("evet", "gonder", "onayla", "onayliyorum", "tamam", "olur", "ara", "yap", "aynen", "tabii", "tabi") } &&
            w.none { it in setOf("hayir", "iptal", "gonderme", "yapma", "vazgec") }
    }

    private fun no(t: String) = TurkishText.normalize(t).split(' ').any { it in setOf("hayir", "iptal", "vazgec", "gonderme", "yapma", "istemiyorum") }

    /** Kullanicinin sozune beynin cevabi (sesli okunacak duz metin). */
    suspend fun answer(userText: String): String {
        val text = userText.trim()
        if (text.isEmpty()) return "Seni tam duyamadım, tekrar söyler misin?"
        app.tools.lastUserUtterance = text
        app.tools.lastUserUtteranceAt = System.currentTimeMillis()

        // Bekleyen onayli islem (mesaj, arama, karakter degisimi)
        app.tools.pending.value?.let { p ->
            if (yes(text)) return app.tools.confirmFromUi() ?: "Tamam."
            if (no(text)) { app.tools.cancelFromUi(); return "Tamam, iptal ettim." }
            app.tools.cancelFromUi()
        }

        val chip = app.chips.active.value
        val p = relayProvider() ?: TextAI.Provider.GEMINI
        val system = app.voice.systemPrompt(chip, withHistory = false) + """

ŞU AN: Cevabın karakterin sesiyle yüksek sesle OKUNACAK. Kısa, doğal, konuşur gibi yaz; markdown, liste, emoji, link kullanma.
Telefonda bir İŞLEM gerekiyorsa (uygulama açma, arama, mesaj, Play Store, cihaz bilgisi, ayar, ekran okuma, hatırlatma, hafızaya kaydetme, e-posta, web araştırması) cevabın SADECE tek satır olsun:
ACTION:{"type":"...","target":"...","message":"...","query":"...","topic":"...","page":"...","minutes":0,"product":false}
type: open_app, call, send_message, research, play_store, device_info, open_settings, read_screen, reminder, remember, email_compose, email_inbox.
Alanının dışında bir soru gelirse kısa bir cümle söyle ve sonuna [[UZMAN:kimlik]] ekle."""
        val hist = app.db.dao().lastMessages(app.chips.active.value.id, 12).reversed().filter { it.role != "system" }
            .map { TextAI.Turn(it.role == "user", it.text) }.dropWhile { !it.user }
            .let { h -> if (h.lastOrNull()?.text == text && h.lastOrNull()?.user == true) h else h + TextAI.Turn(true, text) }
        val reply = try { app.textAI.chat(system, hist, p).text } catch (e: Exception) {
            return "Şu an bağlantıda bir aksaklık var, bir daha söyler misin?"
        } finally {
            // Secilen beyin hata verip dinlenmeye alindiysa ses oturumunu hizli yerlesik zekaya gecir
            if (!app.textAI.healthy(p)) app.scope.launch { kotlinx.coroutines.delay(4000); if (app.voice.active) app.voice.restartForChip() }
        }
        Regex("\\[\\[UZMAN:([a-zA-Z0-9_]+)]]").find(reply)?.groupValues?.get(1)?.let { id ->
            val r = app.tools.execute("uzmana_gec", org.json.JSONObject().put("karakter", id))
            val clean = reply.replace(Regex("\\[\\[UZMAN:[^]]*]]"), "").trim()
            return listOf(clean, toSpeech(r)).filter { it.isNotBlank() }.joinToString(" ")
        }
        ActionProtocol.parse(reply)?.let { cmd -> return app.tools.runCommand(cmd) }
        return reply.replace(Regex("[*#`_>|]"), "").trim()
    }

    private fun toSpeech(o: org.json.JSONObject): String =
        if (o.optString("durum") == "onay_bekliyor") "${o.optString("ozet")}. Onaylıyor musun?" else o.optString("sonuc")
}
