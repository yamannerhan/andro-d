package com.erhanyaman.erhanadmin

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Yonetici islemleri: anahtar/kart/promosyon uretimi ve GitHub'a push, duyuru gonderme. */
class Admin(context: Context) {
    val secure = Secure(context)
    private val prefs = context.getSharedPreferences("admin", Context.MODE_PRIVATE)
    var repo: String
        get() = prefs.getString("repo", BuildConfig.DEFAULT_REPO) ?: BuildConfig.DEFAULT_REPO
        set(v) = prefs.edit().putString("repo", v.trim()).apply()
    val gh = GitHub({ secure.get("gh_token") }, { repo })

    // ---- kurulum ----
    val hasKey: Boolean get() = secure.get("seed") != null
    val hasToken: Boolean get() = !secure.get("gh_token").isNullOrBlank()
    val hasPin: Boolean get() = prefs.getString("pin_h", null) != null

    private fun pinHash(pin: String) = Crypto.hex(java.security.MessageDigest.getInstance("SHA-256").digest(("erhan-admin:" + pin).toByteArray()))
    fun setPin(pin: String) = prefs.edit().putString("pin_h", pinHash(pin)).apply()
    fun checkPin(pin: String) = prefs.getString("pin_h", null) == pinHash(pin)

    /** Ozel anahtar (64 hex = 32 bayt tohum) masaustundeki sari_yonetici ile ayni olmali: acik anahtar eslesmezse kabul edilmez. */
    fun setSeed(hex: String): String {
        val h = hex.trim().lowercase().filter { it in '0'..'9' || it in 'a'..'f' }
        if (h.length != 64) return "Özel anahtar 64 karakterlik hex olmalı (masaüstündeki gizli anahtar dosyasının içeriği)."
        val pub = runCatching { Crypto.publicKey(h) }.getOrNull() ?: return "Anahtar okunamadı."
        if (pub != BuildConfig.PUBLIC_KEY_HEX) return "Bu anahtar ERHAN AI'nin açık anahtarıyla eşleşmiyor; bununla üretilen seriler çalışmaz. Kaydedilmedi."
        secure.put("seed", h)
        return "Özel anahtar doğrulandı ve şifreli kaydedildi."
    }

    fun setToken(t: String) = secure.put("gh_token", t.trim())
    private fun seed(): ByteArray = Crypto.unhex(secure.get("seed") ?: throw IllegalStateException("Önce Ayarlar'dan özel anahtarı gir."))

    // ---- uretilen anahtarlarin yerel kaydi (kodlar depoda acik yazilmaz, burada tutulur) ----
    data class Issued(val time: Long, val kind: String, val key: String, val id: String, val label: String, val code: String)

    fun issued(): List<Issued> = runCatching {
        val a = JSONArray(secure.get("issued") ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it) }.map { Issued(it.getLong("t"), it.getString("k"), it.getString("key"), it.getString("id"), it.optString("l"), it.optString("c")) }
    }.getOrDefault(emptyList())

    private fun remember(i: Issued) {
        val a = JSONArray(); (listOf(i) + issued()).take(500).forEach {
            a.put(JSONObject().put("t", it.time).put("k", it.kind).put("key", it.key).put("id", it.id).put("l", it.label).put("c", it.code))
        }
        secure.put("issued", a.toString())
    }

    // ---- islemler ----
    suspend fun createSerial(plan: String, note: String, activateDays: Int): Issued = withContext(Dispatchers.IO) {
        val m = Crypto.makeSari(seed(), plan, activateDays)
        gh.update("licenses.json", "Lisans ekle: $plan ${m.id}") { Registry.addKey(it, m.id, plan, note) }
        Issued(System.currentTimeMillis(), "Seri", m.key, m.id, "Seri · $plan", "").also { remember(it) }
    }

    suspend fun createPass(unit: Int, amount: Int, chipIndex: Int, note: String, activateDays: Int): Issued = withContext(Dispatchers.IO) {
        val m = Crypto.makePass(seed(), unit, amount, chipIndex, activateDays)
        val plan = if (unit == 6) "sinirsiz" else "${amount}${listOf("", "saat", "gun", "hafta", "ay", "yil")[unit]}"
        gh.update("licenses.json", "Kart ekle: ${Crypto.CHIPS[chipIndex]} $plan ${m.id}") {
            Registry.addKey(it, m.id, plan, note, mapOf("type" to "kart", "chip" to Crypto.CHIPS[chipIndex], "unit" to unit, "amount" to amount))
        }
        val label = "${Crypto.CHIP_NAMES[chipIndex]} · " + (if (unit == 6) "Sınırsız" else "$amount " + listOf("", "saat", "gün", "hafta", "ay", "yıl")[unit])
        Issued(System.currentTimeMillis(), "Kart", m.key, m.id, label, "").also { remember(it) }
    }

    /** Promosyon kodu: once kart/seri uretilir, sonra kod promos.json'a (ozet + sifreli) eklenir. */
    suspend fun createPromo(code: String, base: Issued, expires: String, note: String): Issued = withContext(Dispatchers.IO) {
        val c = code.trim().uppercase()
        require(c.length in 4..32 && c.all { it.isLetterOrDigit() || it == '-' }) { "Kod 4-32 karakter, harf/rakam/tire olmalı." }
        gh.update("promos.json", "Promosyon ekle: ${base.label}") { Registry.addPromo(it, c, base.key, expires, note, base.label) }
        Issued(System.currentTimeMillis(), "Promosyon", base.key, base.id, base.label, c).also { remember(it) }
    }

    suspend fun revoke(id: String) = withContext(Dispatchers.IO) { gh.update("licenses.json", "İptal: $id") { Registry.setStatus(it, id, "revoked") } }
    suspend fun reactivate(id: String) = withContext(Dispatchers.IO) { gh.update("licenses.json", "Yeniden etkin: $id") { Registry.setStatus(it, id, "active") } }
    suspend fun disablePromo(code: String) = withContext(Dispatchers.IO) { gh.update("promos.json", "Promosyon kapat") { Registry.setPromoStatus(it, code, "disabled") } }
    suspend fun keys(): List<Registry.KeyRow> = withContext(Dispatchers.IO) { Registry.keys(gh.read("licenses.json").text) }

    suspend fun sendMessage(title: String, body: String, chip: String, hours: Int): String = withContext(Dispatchers.IO) {
        val id = "m" + System.currentTimeMillis().toString(36)
        val exp = if (hours > 0) System.currentTimeMillis() + hours * 3_600_000L else 0L
        gh.update("messages.json", "Duyuru: $title") { Registry.addMessage(it, id, title, body, chip, exp) }
        id
    }

    suspend fun messages(): List<Registry.MsgRow> = withContext(Dispatchers.IO) { Registry.messages(gh.read("messages.json").text) }
    suspend fun deleteMessage(id: String) = withContext(Dispatchers.IO) { gh.update("messages.json", "Duyuru sil") { Registry.removeMessage(it, id) } }
}
