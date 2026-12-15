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

    fun canUse(c: Chip) = PremiumRules.canUse(c, app.license.status.value)
    val isPremium: Boolean get() = PremiumRules.isPremium(app.license.status.value)

    /** Karakter sec (gerekirse takma animasyonu). Premium kilitliyse Premium kartini acar ve false doner. */
    fun selectCharacter(c: Chip, handoff: String? = null): Boolean {
        if (!canUse(c)) { app.tools.premiumPrompt.value = c; return false }
        val cur = app.chips.active.value
        if (cur.id == c.id) return true
        if (app.voice.active) app.voice.switchTo(c, handoff)
        else { app.voice.transition.value = cur to c; app.chips.select(c.id) }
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
        viewModelScope.launch {
            val dao = app.db.dao()
            dao.insertMessage(ChatMessage(role = "user", text = t))
            try {
                val system = app.voice.systemPrompt(chip) + "\nŞu an YAZILI sohbettesin: okunaklı yaz, gerekirse kısa başlık ve madde kullanabilirsin. " +
                    "Alanının dışındaki bir soruda cevabın sonuna yalnızca uygun karakterin kimliğiyle [[UZMAN:kimlik]] ekle (ör. [[UZMAN:diyetisyen]])."
                val hist = dao.lastMessages(16).reversed().filter { it.role != "system" }.map { TextAI.Turn(it.role == "user", it.text) }
                    .dropWhile { !it.user }
                val ans = app.textAI.chat(system, hist, search = app.textAI.active() == TextAI.Provider.GEMINI && needsSearch(t))
                val m = Regex("\\[\\[UZMAN:([a-zA-Z0-9_]+)]]").find(ans.text)
                val clean = ans.text.replace(Regex("\\[\\[UZMAN:[^]]*]]"), "").trim()
                dao.insertMessage(ChatMessage(role = "sari", text = clean, sources = ans.sources.joinToString("\n") { "${it.title}\t${it.url}" }))
                if (app.settings.expertRouting) m?.groupValues?.get(1)?.let { id -> app.chips.byId(id)?.takeIf { it.id != chip.id }?.let { suggested = it } }
            } catch (e: Exception) {
                chatError = e.message ?: "Bilinmeyen hata"
            } finally { chatBusy = false }
        }
    }

    private fun needsSearch(t: String): Boolean {
        val n = com.erhanyaman.sari.command.TurkishText.normalize(t)
        return listOf("guncel", "bugun", "haber", "fiyat", "kac tl", "son dakika", "hava", "mevzuat", "kanun", "yonetmelik", "2026", "su an", "simdi").any { it in n }
    }
}
