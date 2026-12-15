package com.erhanyaman.sari.license

import com.erhanyaman.sari.security.SecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Lisans kayit defteri: https://github.com/yamannerhan/erhann/blob/main/licenses.json (masaustu ile ayni). */
class LicenseManager(
    private val store: SecureStore,
    private val http: OkHttpClient,
    val repo: String,
) {
    private val engine = LicenseEngine(store, this::fetchRegistry)
    private val _status = MutableStateFlow(LicenseEngine.Status(false, "Lisans kontrol ediliyor…"))
    val status: StateFlow<LicenseEngine.Status> = _status

    fun fetchRegistry(repo: String): LicenseEngine.RegistryResult {
        for (br in listOf("main", "master")) {
            val req = Request.Builder()
                .url("https://raw.githubusercontent.com/$repo/$br/licenses.json?t=${System.currentTimeMillis() / 60000}")
                .header("User-Agent", "SARI-Android")
                .apply { store.get("github_token")?.takeIf { it.isNotBlank() }?.let { header("Authorization", "Bearer $it") } }
                .build()
            val resp = try {
                http.newCall(req).execute()
            } catch (e: Exception) {
                return LicenseEngine.RegistryResult.Offline
            }
            resp.use { r ->
                if (r.code == 200) {
                    return try {
                        val keys = JSONObject(r.body?.string() ?: "{}").optJSONArray("keys")
                        val m = HashMap<String, String>()
                        if (keys != null) for (i in 0 until keys.length()) {
                            val k = keys.getJSONObject(i)
                            m[k.optString("id")] = k.optString("status", "active").lowercase()
                        }
                        LicenseEngine.RegistryResult.Ok(m)
                    } catch (e: Exception) {
                        LicenseEngine.RegistryResult.Offline
                    }
                }
                if (r.code != 404) return LicenseEngine.RegistryResult.Offline
            }
        }
        return LicenseEngine.RegistryResult.Missing
    }

    suspend fun refresh(online: Boolean = false): LicenseEngine.Status = withContext(Dispatchers.IO) {
        engine.status(repo, online).also { _status.value = it }
    }

    suspend fun activate(key: String): LicenseEngine.Status = withContext(Dispatchers.IO) {
        engine.activate(key, repo).also { refresh() }
    }

    suspend fun remove(): String = withContext(Dispatchers.IO) {
        engine.remove().also { refresh() }
    }

    val isValid: Boolean get() = _status.value.valid

    /**
     * Promosyon kodu: lisans deposundaki promos.json'da tanimli kisa kod, imzali bir SARI anahtarina karsilik gelir.
     * Ornek: {"codes": {"ERHAN2027": {"key": "SARI-....", "expires": "2027-01-31", "note": "1 haftalik deneme"}}}
     * Dogrudan SARI- ile baslayan seri anahtar da kabul edilir. Guvenlik imzali anahtardan gelir; kod yalnizca kisayoldur.
     */
    suspend fun redeemPromo(code: String): String = withContext(Dispatchers.IO) {
        val c = code.trim()
        if (c.isBlank()) return@withContext "Kod boş."
        if (c.uppercase().startsWith("SARI-")) return@withContext activate(c).text
        val json = fetchPromos() ?: return@withContext "Kod doğrulanamadı: internet bağlantısını kontrol et."
        when (val r = PromoCodes.resolve(json, c, System.currentTimeMillis())) {
            is PromoCodes.Result.Key -> activate(r.key).text.let { if (isValid) "Promosyon kodu kabul edildi. ${r.note}".trim() + "\n" + it else it }
            PromoCodes.Result.Expired -> "Bu promosyon kodunun süresi dolmuş."
            PromoCodes.Result.NotFound -> "Geçersiz promosyon kodu."
        }
    }

    private fun fetchPromos(): String? {
        for (br in listOf("main", "master")) {
            val req = Request.Builder().url("https://raw.githubusercontent.com/$repo/$br/promos.json?t=${System.currentTimeMillis() / 60000}")
                .header("User-Agent", "ERHAN-AI-Android").build()
            val r = runCatching { http.newCall(req).execute() }.getOrNull() ?: return null
            r.use { if (it.code == 200) return it.body?.string(); if (it.code != 404) return null }
        }
        return "{}"
    }
}

object PromoCodes {
    sealed class Result {
        data class Key(val key: String, val note: String) : Result()
        object Expired : Result()
        object NotFound : Result()
    }

    fun resolve(json: String, code: String, now: Long): Result {
        val codes = runCatching { JSONObject(json).optJSONObject("codes") }.getOrNull() ?: return Result.NotFound
        val name = codes.keys().asSequence().firstOrNull { it.equals(code.trim(), ignoreCase = true) } ?: return Result.NotFound
        val o = codes.optJSONObject(name) ?: return Result.NotFound
        val key = o.optString("key")
        if (!key.uppercase().startsWith("SARI-")) return Result.NotFound
        val exp = o.optString("expires")
        if (exp.isNotBlank()) {
            val end = runCatching { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(exp)!!.time + 86_400_000L }.getOrNull()
            if (end != null && now > end) return Result.Expired
        }
        return Result.Key(key, o.optString("note"))
    }
}
