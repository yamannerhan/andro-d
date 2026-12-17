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
    val keyKind: String get() = prefs.getString("seed_kind", "") ?: ""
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
        val which = when (pub) { BuildConfig.PUBLIC_KEY_HEX -> "masaüstü (SARI) anahtarı"; BuildConfig.MOBILE_PUBLIC_KEY_HEX -> "EROAİ yönetici anahtarı"; else -> null }
            ?: return "Bu anahtar EROAİ'nin tanıdığı anahtarlardan biri değil; bununla üretilen kodlar çalışmaz. Kaydedilmedi."
        secure.put("seed", h)
        prefs.edit().putString("seed_kind", which).apply()
        return "Özel anahtar doğrulandı ($which) ve şifreli kaydedildi."
    }

    /** Jetonu temizler (bosluk, tirnak, satir sonu) ve GitHub'da dogrular; gecerliyse kaydeder. */
    suspend fun setToken(raw: String): String = withContext(Dispatchers.IO) {
        val t = raw.trim().trim('"', '\'', ' ').replace(Regex("\\s"), "").removePrefix("Bearer").removePrefix("token")
        if (t.length < 20) return@withContext "Jeton çok kısa; GitHub'da \"Generate token\" sonrası çıkan ghp_… ile başlayan metnin tamamını kopyala."
        val old = secure.get("gh_token")
        secure.put("gh_token", t)
        val r = runCatching { gh.check() }
        if (r.isFailure || r.getOrNull()?.startsWith("Bağlantı tamam") != true) {
            if (old != null) secure.put("gh_token", old) else secure.delete("gh_token")
            return@withContext (r.exceptionOrNull()?.message ?: r.getOrNull() ?: "Doğrulanamadı") + " Jeton kaydedilmedi."
        }
        r.getOrNull()!!
    }

    private fun needGitHub(what: String) { if (!hasToken) throw IllegalStateException("$what için GitHub bağlantısı gerekli. ⚙ Ayarlar > \"GitHub'a bağlan\" ile bir kez bağla.") }

    /** Kayit defterine ekle; olmazsa anahtar yine de gecerlidir (imzali), sadece uyari doner. */
    private fun tryRegister(message: String, change: (String) -> String): String =
        if (!hasToken) "Kayıt defterine eklenmedi (GitHub bağlı değil). Anahtar yine de çalışır; iptal edebilmek için GitHub'ı bağla."
        else runCatching { gh.update("licenses.json", message, change); "" }.getOrElse { "Kayıt defterine eklenemedi: ${it.message}. Anahtar yine de çalışır." }
    private fun seed(): ByteArray = Crypto.unhex(secure.get("seed") ?: throw IllegalStateException("Önce Ayarlar'dan özel anahtarı gir."))

    // ---- uretilen anahtarlarin yerel kaydi (kodlar depoda acik yazilmaz, burada tutulur) ----
    data class Issued(val time: Long, val kind: String, val key: String, val id: String, val label: String, val code: String, val warn: String = "")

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
        val warn = tryRegister("Lisans ekle: $plan ${m.id}") { Registry.addKey(it, m.id, plan, note) }
        Issued(System.currentTimeMillis(), "Seri", m.key, m.id, "Seri · $plan", "", warn).also { remember(it) }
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

    /** Coklu karakter / sureli anahtar (ERHN v3). chips bos = tum karakterler. */
    suspend fun createMulti(unit: Int, amount: Int, chips: List<String>, note: String, activateDays: Int): Issued = withContext(Dispatchers.IO) {
        val m = Crypto.makeMulti(seed(), unit, amount, chips, activateDays)
        val plan = if (unit == 6) "sinirsiz" else "${amount}${listOf("", "saat", "gun", "hafta", "ay", "yil")[unit]}"
        val chipText = if (chips.isEmpty()) "*" else chips.joinToString(",")
        val warn = tryRegister("Anahtar ekle: $chipText $plan ${m.id}") {
            Registry.addKey(it, m.id, plan, note, mapOf("type" to "kart", "chip" to chipText, "unit" to unit, "amount" to amount))
        }
        val names = if (chips.isEmpty()) "Tüm karakterler" else chips.joinToString(", ") { Crypto.CHIP_NAMES[Crypto.CHIPS.indexOf(it)] }
        val label = "$names · " + (if (unit == 6) "Sınırsız" else "$amount " + listOf("", "saat", "gün", "hafta", "ay", "yıl")[unit])
        Issued(System.currentTimeMillis(), "Anahtar", m.key, m.id, label, "", warn).also { remember(it) }
    }

    /** Promosyon kodu: once kart/seri uretilir, sonra kod promos.json'a (ozet + sifreli) eklenir. */
    suspend fun createPromo(code: String, base: Issued, expires: String, note: String): Issued = withContext(Dispatchers.IO) {
        val c = code.trim().uppercase()
        require(c.length in 4..32 && c.all { it.isLetterOrDigit() || it == '-' }) { "Kod 4-32 karakter, harf/rakam/tire olmalı." }
        needGitHub("Promosyon kodu")
        gh.update("promos.json", "Promosyon ekle: ${base.label}") { Registry.addPromo(it, c, base.key, expires, note, base.label) }
        Issued(System.currentTimeMillis(), "Promosyon", base.key, base.id, base.label, c).also { remember(it) }
    }

    /** "Serbest mod": acikken PC + mobil HICBIR kullanicidan anahtar istemez (licenses.json "mode" alani,
     * masaustu Go panelindeki ayni ayarla PAYLASILIR). Kapaliyken WhatsApp numarasi anahtar istenince gosterilir. */
    suspend fun mode(): Registry.Mode = withContext(Dispatchers.IO) { Registry.mode(gh.read("licenses.json").text) }
    suspend fun setModes(pc: Registry.Side, android: Registry.Side, whatsapp: String): String = withContext(Dispatchers.IO) {
        needGitHub("Serbest modu ayarlamak")
        if ((!pc.serbest || !android.serbest || pc.until > 0 || android.until > 0) && whatsapp.isBlank())
            throw IllegalStateException("Lisans istenecekse önce bir WhatsApp numarası gir (lisanssız kullanıcılara gösterilir).")
        gh.update("licenses.json", "Serbest mod: PC ${if (pc.serbest) "serbest" else "lisanslı"}, Android ${if (android.serbest) "serbest" else "lisanslı"} (mobil panel)") { Registry.setModes(it, pc, android, whatsapp) }
        "Kaydedildi."
    }
    suspend fun setMode(serbest: Boolean, whatsapp: String): String = withContext(Dispatchers.IO) {
        needGitHub("Serbest modu ayarlamak")
        if (!serbest && whatsapp.isBlank()) throw IllegalStateException("Serbest modu kapatmadan once bir WhatsApp numarasi gir (lisanssiz kullanicilara gosterilecek).")
        gh.update("licenses.json", if (serbest) "Serbest mod ac (mobil panel)" else "Serbest mod kapat (mobil panel)") { Registry.setMode(it, serbest, whatsapp) }
        "Kaydedildi."
    }

    suspend fun revoke(id: String) = withContext(Dispatchers.IO) { gh.update("licenses.json", "İptal: $id") { Registry.setStatus(it, id, "revoked") } }
    suspend fun reactivate(id: String) = withContext(Dispatchers.IO) { gh.update("licenses.json", "Yeniden etkin: $id") { Registry.setStatus(it, id, "active") } }
    suspend fun disablePromo(code: String) = withContext(Dispatchers.IO) { gh.update("promos.json", "Promosyon kapat") { Registry.setPromoStatus(it, code, "disabled") } }
    suspend fun keys(): List<Registry.KeyRow> = withContext(Dispatchers.IO) { Registry.keys(gh.read("licenses.json").text) }

    /**
     * Duyuru: imzalanip aninda ntfy.sh uzerinden gonderilir (jeton gerekmez). GitHub bagliysa ayrica messages.json'a
     * yazilir (uzun sure cevrimdisi kalanlar icin). Kullanici uygulamasi yalnizca gecerli imzali duyurulari gosterir.
     */
    suspend fun sendMessage(title: String, body: String, chip: String, hours: Int, to: String = ""): String = withContext(Dispatchers.IO) {
        val id = "m" + System.currentTimeMillis().toString(36)
        val now = System.currentTimeMillis()
        val target = to.uppercase().replace(" ", "").trim(',')
        val signed = Push.sign(seed(), id, now, title, body, chip, target)
        Push.publish(signed)
        localMessages(Registry.MsgRow(id, title, body, now, chip, target))
        if (hasToken) runCatching { gh.update("messages.json", "Duyuru: $title") { Registry.addMessage(it, id, title, body, chip, 0, now, to = target) } }
        id
    }

    private fun localMessages(add: Registry.MsgRow? = null, removeId: String? = null): List<Registry.MsgRow> {
        val cur = Registry.messages(secure.get("sent") ?: "")
        val next = (listOfNotNull(add) + cur).filter { it.id != removeId }.take(100)
        if (add != null || removeId != null) secure.put("sent", Registry.messagesJson(next))
        return next
    }

    suspend fun messages(): List<Registry.MsgRow> = withContext(Dispatchers.IO) { localMessages() }
    suspend fun deleteMessage(id: String) = withContext(Dispatchers.IO) {
        localMessages(removeId = id)
        if (hasToken) runCatching { gh.update("messages.json", "Duyuru sil") { Registry.removeMessage(it, id) } }
    }

    suspend fun characters(): List<Registry.CharRow> = withContext(Dispatchers.IO) { Registry.characters(gh.read("characters.json").text) }
    suspend fun saveCharacter(c: Registry.CharRow) = withContext(Dispatchers.IO) {
        needGitHub("Karakter yayınlamak")
        gh.update("characters.json", "Karakter: ${c.name}") { Registry.putCharacter(it, c) }
    }
    suspend fun deleteCharacter(id: String) = withContext(Dispatchers.IO) {
        needGitHub("Karakter silmek")
        gh.update("characters.json", "Karakter sil: $id") { Registry.removeCharacter(it, id) }
    }

    suspend fun hideBuiltin(id: String) = withContext(Dispatchers.IO) {
        needGitHub("Karakter kaldırmak")
        gh.update("characters.json", "Hazır karakteri kaldır: $id") { Registry.hideBuiltin(it, id) }
    }

    suspend fun store(): Store.Config = withContext(Dispatchers.IO) { Store.parse(gh.read("config.json").text) }
    suspend fun saveStore(c: Store.Config) = withContext(Dispatchers.IO) {
        needGitHub("Mağaza ayarlarını yayınlamak")
        gh.update("config.json", "Mağaza ve WhatsApp ayarları") { Store.merge(it, Store.toJson(c)) }
    }
    suspend fun opening(): Store.Opening = withContext(Dispatchers.IO) { Store.parseOpening(gh.read("config.json").text) }
    suspend fun saveOpening(op: Store.Opening) = withContext(Dispatchers.IO) {
        needGitHub("Açılış müziklerini yayınlamak")
        gh.update("config.json", "Özel gün açılış müzikleri") { Store.merge(it, JSONObject().put("opening", Store.openingJson(op.copy(items = op.items.map { o -> o.copy(from = "", to = "") }))).toString()) }
    }

    /** Kullanim kayitlari: ntfy'den yenileri alinir ve cihazda kalici tutulur (12 saatten eski kayitlar kaybolmasin). */
    suspend fun usage(): List<Push.Use> = withContext(Dispatchers.IO) {
        val old = runCatching {
            val a = JSONArray(secure.get("usage") ?: "[]")
            (0 until a.length()).map { a.getJSONObject(it) }.map { Push.Use.fromJson(it) }
        }.getOrDefault(emptyList())
        val fresh = runCatching { Push.fetchUsage() }.getOrDefault(emptyList())
        val all = (old + fresh).distinctBy { it.id + it.device + it.time }.sortedByDescending { it.time }.take(1000)
        secure.put("usage", JSONArray().apply { all.forEach { put(it.toJson()) } }.toString())
        if (hasToken) runCatching { autoBind(all) }
        all
    }

    // ---- Cihazlar: her kod tek cihaza baglanir, cihaza isim verilir, cihaza ozel bildirim ve dogrudan lisans
    data class Device(val id: String, val brand: String, val model: String, val name: String, val android: String, val app: String, val lastSeen: Long,
                      val label: String, val codes: List<Push.Use>, val premium: Boolean, val elmas: Int = -1, val spent: Int = -1, val level: Int = -1)

    fun deviceNames(): MutableMap<String, String> = runCatching {
        val o = JSONObject(secure.get("dev_names") ?: "{}"); o.keys().asSequence().associateWith { o.getString(it) }.toMutableMap()
    }.getOrDefault(mutableMapOf())
    fun setDeviceName(id: String, label: String) {
        val m = deviceNames(); if (label.isBlank()) m.remove(id) else m[id] = label.trim()
        secure.put("dev_names", JSONObject(m as Map<*, *>).toString())
    }

    fun devices(uses: List<Push.Use>): List<Device> {
        val names = deviceNames()
        return uses.filter { it.device.isNotBlank() }.groupBy { it.device.uppercase() }.map { (id, l) ->
            val info = l.firstOrNull { it.model.isNotBlank() } ?: l.first()
            Device(id, info.brand, info.model, info.name, info.android, info.app, l.maxOf { it.time }, names[id].orEmpty(),
                l.filter { it.kind != "cihaz" && it.kind != "satin_al" && it.id.isNotBlank() }.distinctBy { it.id }, l.maxByOrNull { it.time }?.premium == true,
                l.filter { it.elmas >= 0 }.maxByOrNull { it.time }?.elmas ?: -1, l.filter { it.spent >= 0 }.maxByOrNull { it.time }?.spent ?: -1, l.filter { it.level >= 0 }.maxByOrNull { it.time }?.level ?: -1)
        }.sortedByDescending { it.lastSeen }
    }

    /** Etkinlestirilen her kodu ilk etkinlestiren cihaza baglar (baska cihazda gecersiz olur). */
    private fun autoBind(uses: List<Push.Use>) {
        val acts = uses.filter { it.kind != "cihaz" && it.id.isNotBlank() && it.device.isNotBlank() }.sortedBy { it.time }.distinctBy { it.id }
        if (acts.isEmpty()) return
        val f = gh.read("licenses.json")
        val names = deviceNames()
        val next = acts.fold(f.text) { t, u -> Registry.bindDevice(t, u.id, u.device, names[u.device.uppercase()].orEmpty(), u.label) }
        if (next != f.text) gh.write("licenses.json", next, f.sha, "Kodları cihazlara bağla")
    }

    /** Kisiye dogrudan lisans: anahtar uretilir, cihaza baglanir ve imzali mesajla o cihaza gonderilip otomatik etkinlesir. */
    suspend fun activateFor(device: String, plan: String, personName: String): Issued = withContext(Dispatchers.IO) {
        val dev = device.uppercase().trim()
        require(dev.length >= 4) { "Cihaz kimliği geçersiz." }
        val issued = when (plan) {
            "aylik" -> createMulti(4, 1, emptyList(), "Doğrudan: $personName", 30)
            else -> createSerial(plan, "Doğrudan: $personName", 30)
        }
        if (hasToken) runCatching { gh.update("licenses.json", "Cihaza bağla: ${issued.id}") { Registry.bindDevice(it, issued.id, dev, personName, issued.label) } }
        if (personName.isNotBlank()) setDeviceName(dev, personName)
        val id = "l" + System.currentTimeMillis().toString(36)
        Push.publish(Push.sign(seed(), id, System.currentTimeMillis(), "👑 Premium lisansın hazır", "${issued.label} lisansın bu cihazda etkinleştirildi. İyi kullanımlar!", "", dev, issued.key))
        issued
    }

    // ---- Karakterlere ozel ses efektleri (sounds.json + sounds/ klasoru)
    /** Elmas cuzdanlari (wallet.json): cihaz kimligi -> yoneticinin yukledigi toplam elmas. */
    suspend fun wallets(): Map<String, Int> = withContext(Dispatchers.IO) { Wallets.parse(gh.read("wallet.json").text) }
    suspend fun addDiamonds(device: String, delta: Int): Int = withContext(Dispatchers.IO) {
        needGitHub("Elmas yüklemek")
        var now = 0
        gh.update("wallet.json", "Elmas: $device ${if (delta >= 0) "+" else ""}$delta") { Wallets.add(it, device, delta).also { t -> now = Wallets.parse(t)[device.uppercase()] ?: 0 } }
        if (delta != 0) runCatching { sendMessage(if (delta > 0) "💎 $delta elmas yüklendi!" else "💎 Cüzdan güncellendi", if (delta > 0) "Cüzdanına $delta elmas eklendi. Mağaza'da kostüm, arka plan ve sandıkları keşfet!" else "Cüzdanından ${-delta} elmas düşüldü.", "", 0, device) }
        now
    }
    suspend fun sounds(): List<Registry.SoundRow> = withContext(Dispatchers.IO) { Registry.sounds(gh.read("sounds.json").text) }
    suspend fun uploadSound(chip: String, label: String, bytes: ByteArray, ext: String, kind: String = "efekt", replaceId: String? = null, mood: String = ""): String = withContext(Dispatchers.IO) {
        needGitHub("Ses yüklemek")
        if (kind == "fon") require(bytes.size in 1..10_000_000) { "Fon müziği en fazla 10 MB olabilir." }
        else require(bytes.size in 1..1_500_000) { "Ses dosyası en fazla 1,5 MB olabilir." }
        val e = ext.lowercase().takeIf { it in setOf("mp3", "ogg", "wav", "m4a", "aac") } ?: "mp3"
        val id = Registry.idOf(label).ifBlank { "ses" } + "_" + (System.currentTimeMillis() % 100000)
        val file = "sounds/$id.$e"
        gh.writeBytes(file, bytes, null, "Ses yükle: $label")
        gh.update("sounds.json", "Ses ekle: $label") { t -> Registry.addSound(if (replaceId != null) Registry.removeSound(t, replaceId) else t, id, chip, label, file, bytes.size.toLong(), kind, mood) }
        id
    }
    suspend fun deleteSound(id: String) = withContext(Dispatchers.IO) {
        needGitHub("Ses silmek")
        gh.update("sounds.json", "Ses sil: $id") { Registry.removeSound(it, id) }
    }
}
