package com.erhanyaman.sari.license

import com.erhanyaman.sari.security.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject

/** Etkin karakter/sureli erisim kartlari. Sure, etkinlestirildigi andan itibaren isler; kayit defterinden iptal edilebilir. */
class Passes(private val store: SecureStore, private val http: OkHttpClient, private val repo: String) {
    data class Active(val key: String, val pass: PassCodec.Pass, val activatedAt: Long) {
        val expiresAt: Long get() = if (pass.unlimited) Long.MAX_VALUE else activatedAt + pass.durationMs()
        fun valid(now: Long) = now < expiresAt
    }

    private val _list = MutableStateFlow(load())
    val list: StateFlow<List<Active>> = _list
    private val revoked = HashSet<String>()

    private fun load(): List<Active> = runCatching {
        val a = JSONArray(store.get("passes") ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            PassCodec.decode(o.getString("k"))?.let { Active(o.getString("k"), it, o.getLong("t")) }
        }
    }.getOrDefault(emptyList())

    private fun save(l: List<Active>) {
        _list.value = l
        store.put("passes", JSONArray().apply { l.forEach { put(JSONObject().put("k", it.key).put("t", it.activatedAt)) } }.toString())
    }

    /** Karakter bu cihazda bir kartla acik mi? */
    fun allows(chipId: String, now: Long = System.currentTimeMillis()): Boolean =
        _list.value.any { it.valid(now) && it.pass.id !in revoked && it.pass.opens(chipId) }

    /** Ozel (kilitli) karakter: yalnizca bu karakteri ACIKCA iceren kart acar ("tum karakterler" ve Premium acmaz). UZMAN ayrica SINIRSIZ ister. */
    fun allowsExclusive(chipId: String, now: Long = System.currentTimeMillis()): Boolean =
        _list.value.any { it.valid(now) && it.pass.id !in revoked && chipId in it.pass.chips && (chipId != "uzman" || it.pass.unlimited) }

    fun fullPremium(now: Long = System.currentTimeMillis()) = _list.value.any { it.valid(now) && it.pass.id !in revoked && it.pass.all }

    fun activate(key: String, registry: LicenseEngine.RegistryResult, now: Long = System.currentTimeMillis()): String {
        val p = PassCodec.decode(key) ?: return "Geçersiz kart anahtarı."
        if (p.activateBy != 0L && now / 1000 > p.activateBy) return "Bu kartın etkinleştirme süresi dolmuş."
        if (registry is LicenseEngine.RegistryResult.Ok) {
            // Imza gecerliyse kayit defterinde olmasi gerekmez; yalnizca iptal edilen kart reddedilir
            val st = registry.statuses[p.id]
            if (st != null && st != "active") return "Bu kart iptal edilmiş."
        }
        if (_list.value.any { it.pass.id == p.id }) return "Bu kart zaten etkin: ${p.label()}."
        save(_list.value.filter { it.valid(now) } + Active(key.trim(), p, now))
        return "Kart etkinleştirildi: ${p.label()}."
    }

    /** Kayit defterindeki iptalleri uygular. */
    suspend fun refresh(fetch: (String) -> LicenseEngine.RegistryResult) = withContext(Dispatchers.IO) {
        val r = fetch(repo)
        if (r is LicenseEngine.RegistryResult.Ok) {
            revoked.clear()
            _list.value.forEach { a -> val st = r.statuses[a.pass.id]; if (st != null && st != "active") revoked += a.pass.id }
        }
        save(_list.value.filter { it.valid(System.currentTimeMillis()) })
    }
}
