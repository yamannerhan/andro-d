package com.erhanyaman.sari.license

/**
 * license_tools.py::_status mantiginin Android karsiligi (ayni kurallar):
 *  - imza gecersizse lisans yok
 *  - ilk etkinlestirmede sure bu cihazda baslar; etkinlestirme son tarihi gecmisse reddedilir
 *  - GitHub licenses.json kayit defterinde anahtar "active" degilse gecersiz
 *  - kayit defteri yoksa (404) imza yeterli; cevrimdisi en fazla 7 gun tolerans
 *  - saat geri alinirsa gorulen en buyuk zaman kullanilir
 */
class LicenseEngine(
    private val store: KeyValueStore,
    private val registry: (String) -> RegistryResult,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
    /** Tek anahtar verilirse yalniz o (testler), verilmezse guvenilen tum anahtarlar (masaustu + yonetici). */
    private val publicKeyHex: String? = null,
) {
    private fun dec(key: String?) = if (publicKeyHex != null) LicenseCodec.decode(key, publicKeyHex) else LicenseCodec.decode(key)
    interface KeyValueStore {
        fun get(name: String): String?
        fun put(name: String, value: String)
        fun delete(name: String)
    }

    sealed class RegistryResult {
        data class Ok(val statuses: Map<String, String>) : RegistryResult()
        object Missing : RegistryResult()
        object Offline : RegistryResult()
    }

    data class Status(
        val valid: Boolean,
        val text: String,
        val plan: String = "",
        val id: String = "",
        val expires: Long = 0,
    ) {
        val tier: String get() = LicenseCodec.TIER[plan] ?: ""
    }

    companion object {
        const val KEY = "lisans_anahtar"
        const val ACT = "lisans_etkin"
        const val LAST = "lisans_son"
        const val SEEN = "lisans_gorulen"
        const val OFFLINE_GRACE = 7L * 86400
        const val RECHECK = 6L * 3600
    }

    private fun now(): Long {
        val t = clock()
        val seen = store.get(SEEN)?.toLongOrNull() ?: 0L
        if (seen - t > 3600) return seen
        if (t > seen) store.put(SEEN, t.toString())
        return t
    }

    private fun loadAct(): MutableMap<String, Long> =
        (store.get(ACT) ?: "").split(';').mapNotNull {
            val p = it.split('=')
            if (p.size == 2) p[1].toLongOrNull()?.let { v -> p[0] to v } else null
        }.toMap().toMutableMap()

    private fun saveAct(m: Map<String, Long>) = store.put(ACT, m.entries.joinToString(";") { "${it.key}=${it.value}" })

    private data class Last(val ts: Long, val ok: Boolean)

    private fun loadLast(): Last? = store.get(LAST)?.split('|')?.let {
        if (it.size == 2) it[0].toLongOrNull()?.let { ts -> Last(ts, it[1] == "1") } else null
    }

    private fun saveLast(l: Last) = store.put(LAST, "${l.ts}|${if (l.ok) 1 else 0}")

    fun status(repo: String, checkOnline: Boolean = false): Status {
        val key = store.get(KEY)
            ?: return Status(false, "Lisans yok. Ayarlar > Lisans bölümünden seri anahtarı gir.")
        val d = dec(key)
            ?: return Status(false, "Seri anahtar geçersiz (imza doğrulanamadı).")
        val plan = d.plan
        val now = now()
        val act = loadAct()
        if (d.id !in act) {
            if (d.activateBy != 0L && now > d.activateBy) {
                return Status(false, "Bu anahtarın etkinleştirme süresi geçmiş.", plan.name, d.id)
            }
            act[d.id] = now
            saveAct(act)
        }
        val exp = if (plan.days > 0) act.getValue(d.id) + plan.days * 86400L else 0L
        if (exp != 0L && now > exp) {
            return Status(false, "${plan.name.replaceFirstChar { it.uppercase() }} lisansın süresi doldu.", plan.name, d.id, exp)
        }
        val wall = clock()
        var last = loadLast()
        if (checkOnline || wall - (last?.ts ?: 0L) > RECHECK) {
            when (val r = if (repo.isBlank()) RegistryResult.Missing else registry(repo)) {
                is RegistryResult.Ok -> {
                    // Yonetici (telefon) anahtariyla imzalananlar kayit defterinde olmasa da gecerlidir; yalnizca iptal edilirse kapanir.
                    val mobileSigned = publicKeyHex == null && LicenseCodec.decode(key, LicenseCodec.PUBLIC_KEY_HEX) == null
                    val st = r.statuses[d.id]
                    val ok = if (mobileSigned) (st == null || st == "active") else st == "active"
                    last = Last(wall, ok)
                    saveLast(last)
                    if (!ok) return Status(false, "Bu anahtar lisans kayıt defterinde yok veya iptal edilmiş.", plan.name, d.id)
                }
                RegistryResult.Missing -> {
                    last = Last(wall, true)
                    saveLast(last)
                }
                RegistryResult.Offline -> {
                    if (last != null && wall - last.ts > OFFLINE_GRACE) {
                        return Status(false, "Lisans 7 gündür doğrulanamadı; internete bağlanıp tekrar dene.", plan.name, d.id)
                    }
                }
            }
        }
        if (last != null && !last.ok) return Status(false, "Bu anahtar iptal edilmiş.", plan.name, d.id)
        val left = if (exp == 0L) "sınırsız" else {
            val r = (exp - now).coerceAtLeast(0)
            "${r / 86400} gün ${r % 86400 / 3600} saat kaldı"
        }
        return Status(true, "${LicenseCodec.TIER[plan.name] ?: plan.name} lisansı (${plan.name}): $left.", plan.name, d.id, exp)
    }

    fun activate(key: String, repo: String): Status {
        if (dec(key) == null) {
            return Status(false, "Seri anahtar geçersiz (imza doğrulanamadı). Anahtarı eksiksiz yapıştır.")
        }
        store.put(KEY, key.trim())
        store.delete(LAST)
        val s = status(repo, checkOnline = true)
        if (!s.valid) store.delete(KEY)
        return s
    }

    fun remove(): String {
        store.delete(KEY)
        store.delete(LAST)
        return "Lisans anahtarı bu telefondan silindi."
    }
}
