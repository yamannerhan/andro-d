package com.erhanyaman.sari.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.ai.TextAI
import com.erhanyaman.sari.live.Chip
import com.erhanyaman.sari.memory.ChatMessage
import com.erhanyaman.sari.premium.PremiumRules
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val app = application as SariApp

    var chatBusy by mutableStateOf(false)
    var chatError by mutableStateOf("")
    /** Yazili sohbette alan disi soru: onerilen karakter. */
    var suggested by mutableStateOf<Chip?>(null)
    var pendingPrompt by mutableStateOf("")

    init {
        // Karakter degisince ortam sesi de degisir; asistan konusurken kisilir
        viewModelScope.launch {
            app.chips.active.collect { c -> if (app.inForeground || app.voice.active) app.ambience.playForChip(c.id) }
        }
        viewModelScope.launch {
            app.voice.state.collect { st -> app.ambience.duck(st == com.erhanyaman.sari.live.LiveState.SPEAKING) }
        }
    }

    fun canUse(c: Chip) = app.canUse(c)
    val isPremium: Boolean get() = com.erhanyaman.sari.license.FreeMode.active || PremiumRules.isPremium(app.license.status.value) || app.passes.fullPremium()

    /** Karakter sec (gerekirse takma animasyonu). Premium kilitliyse Premium kartini acar ve false doner. */
    /** Ilk secimde gosterilecek karakter formu (null = yok). */
    /** Yazili cevap gelirken akan metin (anlik gosterim). */
    var streaming by androidx.compose.runtime.mutableStateOf("")
    var lastTypedAt by androidx.compose.runtime.mutableStateOf(0L)

    var pendingForm by androidx.compose.runtime.mutableStateOf<String?>(null)

    fun selectCharacter(c: Chip, handoff: String? = null): Boolean {
        if (!canUse(c)) { app.tools.premiumPrompt.value = c; return false }
        val cur = app.chips.active.value
        if (cur.id == c.id) return true
        if (app.voice.active) app.voice.switchTo(c, handoff)
        else {
            app.voice.transition.value = cur to c; app.chips.select(c.id)
            // Konusma kapaliyken yeni karakter kendi sesiyle selam verir (animasyonun goz acilisina denk gelir)
            viewModelScope.launch { kotlinx.coroutines.delay(1100); if (app.chips.active.value.id == c.id && !app.voice.active) app.voice.greet(c) }
        }
        // Ilk secimde karakterin kisisellestirme formu
        if (com.erhanyaman.sari.data.Personal.FORMS.containsKey(c.id) && c.id != "dayi" && !com.erhanyaman.sari.data.Personal.formAsked(app, c.id)) pendingForm = c.id
        return true
    }

    /** Uzman ekranlarindan: karakteri tak ve yazili sohbete hazir istemle gec. */
    fun openExpert(id: String, prompt: String): Boolean {
        val c = app.chips.byId(id) ?: return false
        if (!selectCharacter(c)) return false
        pendingPrompt = prompt
        return true
    }

    fun sendChat(text: String) {
        val t = text.trim()
        if (t.isEmpty() || chatBusy) return
        val chip = app.chips.active.value
        if (!canUse(chip)) { app.tools.premiumPrompt.value = chip; return }
        chatError = ""
        suggested = null
        chatBusy = true
        lastTypedAt = System.currentTimeMillis()
        viewModelScope.launch {
            val dao = app.db.dao()
            dao.insertMessage(ChatMessage(role = "user", text = t, chipId = chip.id))
            try {
                val system = app.voice.systemPrompt(chip, withHistory = false) + "\nŞu an YAZILI sohbettesin: okunaklı ve samimi yaz, yerinde emoji kullan 🙂 (resmî belgelerde emoji kullanma). Gerekirse # başlık, **kalın** ve madde kullan. " +
                    "Dilekçe, sözleşme, ihtarname, CV, mektup, rapor gibi bir BELGE istenirse kopyalanıp doğrudan yazdırılabilecek EKSİKSİZ bir metin yaz: başlık/muhatap, taraf bilgileri için [AD SOYAD] gibi doldurulacak yerler, numaralı açıklamalar, hukuki sebepler, deliller, sonuç ve istem, tarih ve imza bölümleri. Belgeyi yarıda kesme ve özetleme. " +
                    "Hikâye veya uzun anlatım istenirse baştan sona eksiksiz yaz. " +
                    "Alanının dışındaki bir soruda cevabın sonuna yalnızca uygun karakterin kimliğiyle [[UZMAN:kimlik]] ekle (ör. [[UZMAN:diyetisyen]])."
                val hist = dao.lastMessages(chip.id, 16).reversed().filter { it.role != "system" }.map { TextAI.Turn(it.role == "user", it.text) }
                    .dropWhile { !it.user }
                streaming = ""
                val ans = app.textAI.chat(system, hist, search = app.textAI.active() == TextAI.Provider.GEMINI && needsSearch(t)) { partial ->
                    streaming = com.erhanyaman.sari.live.Spelling.display(partial.replace(Regex("\\[\\[UZMAN:[^]]*]]?"), ""))
                }
                val m = Regex("\\[\\[UZMAN:([a-zA-Z0-9_]+)]]").find(ans.text)
                val clean = com.erhanyaman.sari.live.Spelling.display(ans.text.replace(Regex("\\[\\[UZMAN:[^]]*]]"), "").trim())
                dao.insertMessage(ChatMessage(role = "sari", text = clean, chipId = chip.id, sources = ans.sources.joinToString("\n") { "${it.title}\t${it.url}" }))
                if (app.settings.expertRouting) m?.groupValues?.get(1)?.let { id -> app.chips.byId(id)?.takeIf { it.id != chip.id }?.let { suggested = it } }
            } catch (e: Exception) {
                chatError = (e.message ?: "").let { m -> if (m.isBlank() || listOf("kota", "quota", "429", "exhausted", "yoğun", "rate").any { m.contains(it, true) }) "Şu an cevap veremedim, birazdan tekrar dener misin?" else m }
            } finally { chatBusy = false; streaming = "" }
        }
    }

    /** Mikrofon kapaliyken/oturum yokken: fotografi Gemini ile yorumla, sohbete yaz. */
    fun analyzeImage(jpeg: ByteArray, prompt: String? = null) {
        if (chatBusy) return
        chatBusy = true; chatError = ""
        viewModelScope.launch {
            val dao = app.db.dao()
            dao.insertMessage(ChatMessage(role = "user", text = "📷 Fotoğraf gönderdim.", chipId = app.chips.active.value.id))
            try {
                val chip = app.chips.active.value
                val r = app.gemini.generate(app.voice.systemPrompt(chip, withHistory = false) + "\nKullanıcı bir fotoğraf gönderdi; kendi karakterinle yorumla.",
                    listOf(com.erhanyaman.sari.ai.GeminiClient.Turn("user", prompt ?: "Bu fotoğrafta ne var?")), imagePng = jpeg, inlineMime = "image/jpeg")
                dao.insertMessage(ChatMessage(role = "sari", text = r.text, chipId = app.chips.active.value.id))
            } catch (e: Exception) { chatError = e.message ?: "Hata"; app.inbox.notify("hata", "Fotoğraf yorumlanamadı", chatError) }
            finally { chatBusy = false }
        }
    }

    fun analyzeFileToChat(ctx: android.content.Context, uri: android.net.Uri) {
        if (chatBusy) return
        chatBusy = true; chatError = ""
        viewModelScope.launch {
            val dao = app.db.dao()
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "dosya"
            dao.insertMessage(ChatMessage(role = "user", text = "📄 Dosya gönderdim: $name", chipId = app.chips.active.value.id))
            try {
                val r = analyzeFile(ctx, this@MainViewModel, uri, "Bu dosyayı özetle ve önemli noktaları çıkar.")
                dao.insertMessage(ChatMessage(role = "sari", text = r, chipId = app.chips.active.value.id))
                app.inbox.message("dosya", "Dosya analizi tamamlandı", name, action = "chat")
            } catch (e: Exception) { chatError = e.message ?: "Hata"; app.inbox.notify("hata", "Dosya incelenemedi", chatError) }
            finally { chatBusy = false }
        }
    }

    private fun needsSearch(t: String): Boolean {
        val n = com.erhanyaman.sari.command.TurkishText.normalize(t)
        return listOf("guncel", "bugun", "haber", "fiyat", "kac tl", "son dakika", "hava", "mevzuat", "kanun", "yonetmelik", "2026", "su an", "simdi").any { it in n }
    }
}
