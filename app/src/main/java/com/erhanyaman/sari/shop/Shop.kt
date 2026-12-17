package com.erhanyaman.sari.shop

import com.erhanyaman.sari.SariApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * EROAİ Mağaza: karakterlere ozel kostum, arka plan ve giris sesi; elmasla alinir.
 * Elmaslari yalnizca yonetici yukler (erhann/wallet.json, cihaz kimligine gore). Harcamalar cihazda tutulur ve
 * yoneticiye bildirilir; yonetici panelinde cuzdana islenir. Gercek para burada islenmez: elmas paketleri
 * WhatsApp uzerinden yoneticiden alinir.
 */
object Shop {
    /** Nadirlik: renkleri magazada isimlere RGB olarak yansir; MITIK gokkusagi gibi akar. */
    enum class Rarity(val title: String, val color: Long, val color2: Long) {
        NADIR("Nadir", 0xFF2F9BFF, 0xFF00E5FF), DESTANSI("Destansı", 0xFFB45CFF, 0xFFFF5CF0), EFSANE("Efsane", 0xFFFFC107, 0xFFFF7A00), MITIK("Mitik", 0xFFFF3B5C, 0xFF00E5A8)
    }
    enum class Kind(val title: String) { KOSTUM("Kostüm"), ARKA("Arka plan"), SES("Giriş sesi") }
    /** look: cizim turu (Costumes.kt); onlyChip: yalnizca o karaktere ozel */
    data class Item(val id: String, val name: String, val kind: Kind, val rarity: Rarity, val price: Int, val emoji: String, val desc: String, val look: String = id, val onlyChip: String? = null)

    private val GENERAL = listOf(
        // Kostumler
        Item("k_gozluk", "Neon Gölge Gözlük", Kind.KOSTUM, Rarity.NADIR, 150, "🕶️", "Neon çerçeveli güneş gözlüğü", "gozluk"),
        Item("k_kulaklik", "Bas Kral Kulaklığı", Kind.KOSTUM, Rarity.NADIR, 150, "🎧", "Işıklı stüdyo kulaklığı", "kulaklik"),
        Item("k_kovboy", "Vahşi Batı Şapkası", Kind.KOSTUM, Rarity.NADIR, 180, "🤠", "Kovboy havası", "kovboy"),
        Item("k_bere", "Kar Tanesi Beresi", Kind.KOSTUM, Rarity.NADIR, 150, "🧶", "Ponponlu örgü bere", "bere"),
        Item("k_korsan", "Kara Kaptan Şapkası", Kind.KOSTUM, Rarity.DESTANSI, 420, "🏴‍☠️", "Kafatası amblemli korsan şapkası", "korsan"),
        Item("k_buyucu", "Yıldız Büyücüsü Külahı", Kind.KOSTUM, Rarity.DESTANSI, 450, "🧙", "Yıldızlı sihirbaz külahı", "buyucu"),
        Item("k_hale", "Kutsal Işık Halesi", Kind.KOSTUM, Rarity.DESTANSI, 400, "😇", "Parlayan altın hale", "hale"),
        Item("k_tac", "Sultan Tacı", Kind.KOSTUM, Rarity.EFSANE, 900, "👑", "Mücevherli altın taç", "tac"),
        Item("k_ejder", "Ejderha Boynuzları", Kind.KOSTUM, Rarity.EFSANE, 950, "🐉", "Alevli kara boynuzlar", "boynuz"),
        Item("k_ates", "Cehennem Aurası", Kind.KOSTUM, Rarity.MITIK, 1800, "🔥", "Portrenin etrafında yanan hareketli alev", "ates"),
        Item("k_galaksi", "Kozmik Galaksi Tacı", Kind.KOSTUM, Rarity.MITIK, 2000, "🌌", "Dönen yıldızlardan taç", "galaksi"),
        Item("k_rgb", "RGB Siber Aura", Kind.KOSTUM, Rarity.MITIK, 2200, "🌈", "Gökkuşağı gibi akan neon halka", "rgb"),
        // Arka planlar
        Item("a_gece", "Gece Mavisi", Kind.ARKA, Rarity.NADIR, 120, "🌃", "Derin mavi gece gökyüzü", "gece"),
        Item("a_gunbatimi", "Gün Batımı", Kind.ARKA, Rarity.NADIR, 120, "🌅", "Turuncu-mor ufuk", "gunbatimi"),
        Item("a_okyanus", "Derin Okyanus", Kind.ARKA, Rarity.NADIR, 130, "🌊", "Dalgalanan derin mavi", "okyanus"),
        Item("a_aurora", "Kuzey Işıkları", Kind.ARKA, Rarity.DESTANSI, 350, "🌠", "Hareketli aurora perdeleri", "aurora"),
        Item("a_sakura", "Sakura Bahçesi", Kind.ARKA, Rarity.DESTANSI, 350, "🌸", "Süzülen kiraz çiçekleri", "sakura"),
        Item("a_altin", "Altın Saray", Kind.ARKA, Rarity.EFSANE, 800, "🏰", "Işıldayan altın tozları", "altin"),
        Item("a_lav", "Lav Diyarı", Kind.ARKA, Rarity.EFSANE, 850, "🌋", "Kaynayan lav dalgaları", "lav"),
        Item("a_galaksi", "Sonsuz Galaksi", Kind.ARKA, Rarity.MITIK, 1600, "🪐", "Dönen yıldız kümeleri", "galaksi"),
        Item("a_matrix", "Matrix Yağmuru", Kind.ARKA, Rarity.MITIK, 1600, "💚", "Akan yeşil kod yağmuru", "matrix"),
        // Giris sesleri
        Item("s_lazer", "Lazer Girişi", Kind.SES, Rarity.NADIR, 100, "⚡", "Bilim kurgu lazer sesi", "lazer"),
        Item("s_gong", "Tapınak Gongu", Kind.SES, Rarity.NADIR, 100, "🥁", "Derin, yankılı gong", "gong"),
        Item("s_buyu", "Büyü Pırıltısı", Kind.SES, Rarity.DESTANSI, 300, "✨", "Sihirli çan pırıltısı", "buyu"),
        Item("s_fanfar", "Kraliyet Fanfarı", Kind.SES, Rarity.EFSANE, 600, "🎺", "Altın borazanlar", "fanfar"),
        Item("s_ejder", "Ejder Kükremesi", Kind.SES, Rarity.MITIK, 1200, "🐲", "Gök gürültüsü ve kükreme", "ejder"),
    )

    /** Her karaktere ozel Mitik imza kostumu. */
    private val SIGNATURE = listOf(
        Triple("erhan", "Siber Komutan Tacı", "galaksi"), Triple("lina", "Paris Gecesi Halesi", "hale"), Triple("dede", "Kadim Bilge Tacı", "tac"),
        Triple("doktor", "Şifa Işığı Aurası", "rgb"), Triple("diyetisyen", "Taze Yaprak Tacı", "hale"), Triple("sporcu", "Şampiyon Alevi", "ates"),
        Triple("ogretmen", "Bilgelik Külahı", "buyucu"), Triple("avukat", "Adalet Tacı", "tac"), Triple("falci", "Ay Kahini Galaksisi", "galaksi"),
        Triple("cocuk", "Şeker Diyarı Aurası", "rgb"), Triple("teknoloji", "Kuantum Neon Aura", "rgb"), Triple("uzman", "Evren Bilgesi Tacı", "galaksi"),
        Triple("furkan", "Kalp Ateşi Aurası", "ates"), Triple("deli", "Kaos Ejderi Boynuzu", "boynuz"), Triple("fm", "Altın Plak Kulaklığı", "kulaklik"),
    ).map { (c, n, l) -> Item("m_$c", n, Kind.KOSTUM, Rarity.MITIK, 2500, "💠", "Yalnızca bu karaktere özel imza kostüm", l, onlyChip = c) }

    val ITEMS = GENERAL + SIGNATURE
    fun itemsFor(chip: String, kind: Kind) = ITEMS.filter { it.kind == kind && (it.onlyChip == null || it.onlyChip == chip) }
    fun item(id: String) = ITEMS.firstOrNull { it.id == id }

    /** Sandiklar: olasiliklar magazada acikca yazar; karakterde olmayan bir esya cikar. */
    data class Chest(val id: String, val name: String, val price: Int, val emoji: String, val odds: Map<Rarity, Int>)
    val CHESTS = listOf(
        Chest("c_nadir", "Nadir Sandık", 200, "🎁", mapOf(Rarity.NADIR to 75, Rarity.DESTANSI to 20, Rarity.EFSANE to 4, Rarity.MITIK to 1)),
        Chest("c_destansi", "Destansı Sandık", 500, "💜", mapOf(Rarity.DESTANSI to 70, Rarity.EFSANE to 25, Rarity.MITIK to 5)),
        Chest("c_efsane", "Efsane Sandık", 1000, "🏆", mapOf(Rarity.EFSANE to 80, Rarity.MITIK to 20)),
        Chest("c_mitik", "Mitik Karakter Sandığı", 2000, "❤️‍🔥", mapOf(Rarity.EFSANE to 40, Rarity.MITIK to 60)),
    )

    /** Elmas paketleri (yonetici config.json "diamonds" ile degistirebilir). */
    data class Pack(val elmas: Int, val price: String, val badge: String = "")
    val DEFAULT_PACKS = listOf(Pack(100, "49,99 TL"), Pack(550, "199 TL", "+%10"), Pack(1200, "399 TL", "EN POPÜLER"), Pack(2600, "799 TL", "+%30"), Pack(7000, "1.999 TL", "EN AVANTAJLI"))
    fun packs(app: SariApp): List<Pack> = runCatching {
        val a = JSONObject(app.settings.storeConfig.ifBlank { "{}" }).optJSONArray("diamonds") ?: return DEFAULT_PACKS
        (0 until a.length()).map { a.getJSONObject(it) }.map { Pack(it.optInt("elmas"), it.optString("price"), it.optString("badge")) }.filter { it.elmas > 0 }.ifEmpty { DEFAULT_PACKS }
    }.getOrDefault(DEFAULT_PACKS)

    /** Yakinda gelecek karakterler: satin alinamaz. */
    data class Soon(val name: String, val title: String, val emoji: String, val color: Long, val desc: String)
    val SOON = listOf(
        Soon("NİNNİ ANNE", "Ninni ve Uyku", "🌙", 0xFF9C8CFF, "Tatlı sesiyle ninniler söyler, çocukları uyutur, uyku masalları anlatır."),
        Soon("ŞAİR", "Şiir ve Edebiyat", "🪶", 0xFFFFC85C, "Duygulu sesiyle şiir okur, sana özel şiir yazar, edebiyatı sevdirir."),
        Soon("REMİX ADAM", "Remix ve Ritim", "🎛️", 0xFF00E5A8, "Sözlerini ritme çevirir, beatbox yapar, partiyi coşturur."),
    )

    // ---------------------------------------------------------------- cuzdan
    data class Purchase(val item: String, val chip: String, val price: Int, val time: Long, val sent: Boolean = false) {
        val key get() = "$chip/$item"
        fun json() = JSONObject().put("i", item).put("c", chip).put("p", price).put("t", time).put("s", sent)
        companion object { fun of(o: JSONObject) = Purchase(o.optString("i"), o.optString("c"), o.optInt("p"), o.optLong("t"), o.optBoolean("s")) }
    }
    data class Wallet(val granted: Int = 0, val purchases: List<Purchase> = emptyList(), val bonus: Int = 0) {
        val spent get() = purchases.sumOf { it.price }
        val balance get() = (granted + bonus - spent).coerceAtLeast(0)
        fun owns(chip: String, item: String) = purchases.any { it.chip == chip && it.item == item }
    }
    val wallet = MutableStateFlow(Wallet())
    /** Karakter -> takili esya (tur basina): "dede" -> {KOSTUM: k_tac, ARKA: a_galaksi} */
    val equipped = MutableStateFlow<Map<String, Map<Kind, String>>>(emptyMap())
    private var prefs: android.content.SharedPreferences? = null
    private var remote = Wallet()

    fun init(app: SariApp) {
        prefs = app.getSharedPreferences("shop", 0)
        remote = Wallet(prefs!!.getInt("granted", 0), parseList(prefs!!.getString("remote", "[]")))
        recompute()
        equipped.value = runCatching {
            val o = JSONObject(prefs!!.getString("equip", "{}")!!)
            o.keys().asSequence().associateWith { c -> val e = o.getJSONObject(c); Kind.values().mapNotNull { k -> e.optString(k.name).takeIf { it.isNotBlank() }?.let { k to it } }.toMap() }
        }.getOrDefault(emptyMap())
    }

    private fun parseList(s: String?): List<Purchase> = runCatching { val a = JSONArray(s ?: "[]"); (0 until a.length()).map { Purchase.of(a.getJSONObject(it)) } }.getOrDefault(emptyList())
    private fun local() = parseList(prefs?.getString("local", "[]"))
    private fun saveLocal(l: List<Purchase>) { prefs?.edit()?.putString("local", JSONArray().apply { l.forEach { put(it.json()) } }.toString())?.apply() }

    private fun recompute() {
        val all = (remote.purchases + local()).distinctBy { it.time.toString() + it.key }
        wallet.value = Wallet(remote.granted, all, prefs?.getInt("bonus", 0) ?: 0)
    }

    /** wallet.json'u yukler: {"devices": {"<cihaz>": {"granted": 500, "purchases": [...]}}} */
    suspend fun sync(app: SariApp) = withContext(Dispatchers.IO) {
        val repo = com.erhanyaman.sari.BuildConfig.LICENSE_REPO
        val body = runCatching {
            app.http.newCall(Request.Builder().url("https://raw.githubusercontent.com/$repo/main/wallet.json?t=${System.currentTimeMillis() / 60000}").header("User-Agent", "EROAI").build())
                .execute().use { if (it.code == 200) it.body?.string() else if (it.code == 404) "{}" else null }
        }.getOrNull() ?: return@withContext
        val d = runCatching { val devs = JSONObject(body).optJSONObject("devices"); devs?.keys()?.asSequence()?.firstOrNull { it.equals(app.settings.installId, true) }?.let { devs.optJSONObject(it) } }.getOrNull()
        remote = Wallet(d?.optInt("granted") ?: 0, parseList(d?.optJSONArray("purchases")?.toString()))
        prefs?.edit()?.putInt("granted", remote.granted)?.putString("remote", JSONArray().apply { remote.purchases.forEach { put(it.json()) } }.toString())?.apply()
        recompute()
        resendPending(app)
    }

    private fun report(app: SariApp, p: Purchase) =
        com.erhanyaman.sari.data.Usage.report(app, "satin_al", p.chip + "/" + p.item, "${p.price}|${p.time}")

    private fun resendPending(app: SariApp) {
        val l = local(); if (l.none { !it.sent }) return
        l.filter { !it.sent }.forEach { report(app, it) }
        saveLocal(l.map { it.copy(sent = true) })
    }

    /** Seviye odulu gibi uygulama ici elmas. */
    fun addBonus(n: Int) { prefs?.edit()?.putInt("bonus", (prefs?.getInt("bonus", 0) ?: 0) + n)?.apply(); recompute() }

    sealed class Result { data class Ok(val msg: String, val item: Item? = null) : Result(); data class Fail(val msg: String) : Result() }

    fun buy(app: SariApp, chip: String, it: Item): Result {
        val w = wallet.value
        if (w.owns(chip, it.id)) return Result.Fail("Bu karakterde zaten var.")
        if (w.balance < it.price) return Result.Fail("Yeterli elmasın yok (${w.balance} 💎). Elmas sekmesinden yükleyebilirsin.")
        record(app, Purchase(it.id, chip, it.price, System.currentTimeMillis()))
        equip(chip, it)
        Level.add(app, it.price / 4 + 10, "satın alma")
        return Result.Ok("${it.name} alındı ve takıldı!", it)
    }

    fun openChest(app: SariApp, chip: String, c: Chest): Result {
        val w = wallet.value
        if (w.balance < c.price) return Result.Fail("Yeterli elmasın yok (${w.balance} 💎).")
        val pool = ITEMS.filter { (it.onlyChip == null || it.onlyChip == chip) && !w.owns(chip, it.id) && (c.odds[it.rarity] ?: 0) > 0 }
        if (pool.isEmpty()) return Result.Fail("Bu karakterde bu sandıktan çıkabilecek her şey zaten var!")
        val avail = c.odds.filterKeys { r -> pool.any { it.rarity == r } }
        var roll = kotlin.random.Random.nextInt(avail.values.sum()); var rar = avail.keys.first()
        for ((r, p) in avail) { if (roll < p) { rar = r; break }; roll -= p }
        val won = pool.filter { it.rarity == rar }.random()
        // Sandik: harcanan elmas sandik fiyati, kazanilan esya karaktere eklenir
        record(app, Purchase(won.id, chip, c.price, System.currentTimeMillis()))
        equip(chip, won)
        Level.add(app, c.price / 4 + 10, "sandık")
        return Result.Ok("${c.name} açıldı: ${won.emoji} ${won.name} (${won.rarity.title})!", won)
    }

    private fun record(app: SariApp, p: Purchase) {
        val l = local() + p
        saveLocal(l); recompute()
        report(app, p)
        saveLocal(local().map { if (it.time == p.time && it.key == p.key) it.copy(sent = true) else it })
    }

    fun equip(chip: String, it: Item?) = equipKind(chip, it?.kind, it?.id)
    fun unequip(chip: String, kind: Kind) = equipKind(chip, kind, null)
    private fun equipKind(chip: String, kind: Kind?, id: String?) {
        kind ?: return
        val m = equipped.value.toMutableMap()
        val e = (m[chip] ?: emptyMap()).toMutableMap()
        if (id == null) e.remove(kind) else e[kind] = id
        m[chip] = e; equipped.value = m
        prefs?.edit()?.putString("equip", JSONObject().apply { m.forEach { (c, mm) -> put(c, JSONObject().apply { mm.forEach { (k, v) -> put(k.name, v) } }) } }.toString())?.apply()
    }
    fun equippedOf(chip: String, kind: Kind) = equipped.value[chip]?.get(kind)
}


/**
 * Seviye sistemi: uygulamada kaldikca (dakikada 2 XP, gunde en fazla 240), sesli konustukca (sira basina 3 XP, gunde en fazla 150)
 * ve magazadan aldikca XP kazanilir. Seviye atlayinca efekt, karakterin tebrigi ve elmas odulu (seviye x 10).
 */
object Level {
    val xp = MutableStateFlow(0)
    val levelUp = MutableStateFlow<Int?>(null)
    private var prefs: android.content.SharedPreferences? = null
    fun init(app: SariApp) { prefs = app.getSharedPreferences("level", 0); xp.value = prefs!!.getInt("xp", 0) }
    fun levelOf(x: Int) = kotlin.math.floor(kotlin.math.sqrt(x / 50.0)).toInt() + 1
    fun need(level: Int) = (level - 1) * (level - 1) * 50          // bu seviyeye gelmek icin toplam XP
    val level get() = levelOf(xp.value)
    fun title(l: Int) = when { l >= 50 -> "Mitik"; l >= 30 -> "Efsane"; l >= 15 -> "Destansı"; l >= 5 -> "Nadir"; else -> "Çaylak" }

    fun add(app: SariApp, n: Int, why: String, dailyKey: String? = null, dailyCap: Int = 0) {
        val p = prefs ?: return
        var amount = n
        if (dailyKey != null) {
            val day = System.currentTimeMillis() / 86_400_000L
            val k = "d_${dailyKey}_$day"; val used = p.getInt(k, 0)
            amount = minOf(n, dailyCap - used); if (amount <= 0) return
            p.edit().putInt(k, used + amount).apply()
        }
        val before = levelOf(xp.value)
        xp.value += amount; p.edit().putInt("xp", xp.value).apply()
        val after = levelOf(xp.value)
        if (after > before) {
            Shop.addBonus(after * 10)
            levelUp.value = after
            app.voice.announceLevel(after)
        }
    }
}
