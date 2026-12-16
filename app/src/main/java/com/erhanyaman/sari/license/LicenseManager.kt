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
    /** Bu cihazin kimligi (kod-cihaz baglama icin). */
    @Volatile var deviceId: String = ""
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
                        val body = r.body?.string() ?: "{}"
                        FreeMode.update(body)
                        val keys = JSONObject(body).optJSONArray("keys")
                        val m = HashMap<String, String>()
                        if (keys != null) for (i in 0 until keys.length()) {
                            val k = keys.getJSONObject(i)
                            val dev = k.optString("device")
                            // Her kod tek cihaza baglidir: baska cihaza bagli kod burada gecersiz sayilir
                            m[k.optString("id")] = if (dev.isNotBlank() && deviceId.isNotBlank() && !dev.equals(deviceId, true)) "baska_cihaz" else k.optString("status", "active").lowercase()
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
        engine.activate(key, repo).also { refresh(); if (it.valid) onActivated?.invoke("seri", it.id, "Seri · ${it.plan}") }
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
        if (c.uppercase().startsWith("ERHN-")) return@withContext activatePass(c)
        val json = fetchPromos() ?: return@withContext "Kod doğrulanamadı: internet bağlantısını kontrol et."
        when (val r = PromoCodes.resolve(json, c, System.currentTimeMillis())) {
            is PromoCodes.Result.Key -> if (r.key.uppercase().startsWith("ERHN-")) "Promosyon kodu: " + activatePass(r.key) + (if (r.note.isNotBlank()) "\n" + r.note else "")
                else activate(r.key).text.let { if (isValid) "Promosyon kodu kabul edildi. ${r.note}".trim() + "\n" + it else it }
            PromoCodes.Result.Expired -> "Bu promosyon kodunun süresi dolmuş."
            PromoCodes.Result.NotFound -> "Geçersiz promosyon kodu."
        }
    }

    /** Karakter/sureli kart etkinlestir (ERHN-). */
    var passes: Passes? = null
    /** Kullanim takibi: basarili etkinlestirme yoneticiye bildirilir (anahtar kimligi + cihaz kimligi). */
    var onActivated: ((kind: String, id: String, label: String) -> Unit)? = null
    suspend fun activatePass(key: String): String = withContext(Dispatchers.IO) {
        val p = passes ?: return@withContext "Kart sistemi hazır değil."
        val r = p.activate(key, fetchRegistry(repo))
        if (r.startsWith("Kart etkinleştirildi")) PassCodec.decode(key)?.let { onActivated?.invoke("kart", it.id, it.label()) }
        r
    }

    private fun fetchPromos(): String? {
        // Once onbelleksiz GitHub API: yoneticinin yeni urettigi kod aninda gecerli olur
        runCatching {
            val api = Request.Builder().url("https://api.github.com/repos/$repo/contents/promos.json")
                .header("Accept", "application/vnd.github.raw+json").header("User-Agent", "ERHAN-AI-Android").build()
            http.newCall(api).execute().use { r -> if (r.isSuccessful) return r.body?.string() }
        }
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

    /** Kodun kendisi depoda gorunmez: sha256(tuz+KOD) ile bulunur, anahtar KOD'dan turetilen AES anahtariyla sifrelidir. */
    fun hash(code: String, salt: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest((salt + code.trim().uppercase()).toByteArray()).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    fun aesKey(code: String, salt: String): javax.crypto.spec.SecretKeySpec {
        val f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val k = f.generateSecret(javax.crypto.spec.PBEKeySpec(code.trim().uppercase().toCharArray(), salt.toByteArray(), 20000, 256)).encoded
        return javax.crypto.spec.SecretKeySpec(k, "AES")
    }

    fun decrypt(code: String, salt: String, data: String): String? = runCatching {
        val all = java.util.Base64.getDecoder().decode(data)
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.DECRYPT_MODE, aesKey(code, salt), javax.crypto.spec.GCMParameterSpec(128, all, 0, 12))
        String(c.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    }.getOrNull()

    fun encrypt(code: String, salt: String, plain: String): String {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, aesKey(code, salt), javax.crypto.spec.GCMParameterSpec(128, iv))
        return java.util.Base64.getEncoder().encodeToString(iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    private fun expired(exp: String, now: Long): Boolean {
        if (exp.isBlank()) return false
        val end = runCatching { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(exp)!!.time + 86_400_000L }.getOrNull() ?: return false
        return now > end
    }

    fun resolve(json: String, code: String, now: Long): Result {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return Result.NotFound
        // Yeni bicim: {"promos":[{"h":..,"salt":..,"data":..,"expires":..,"note":..}]}
        root.optJSONArray("promos")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val salt = o.optString("salt")
                if (hash(code, salt) != o.optString("h")) continue
                if (o.optString("status", "active") != "active") return Result.NotFound
                if (expired(o.optString("expires"), now)) return Result.Expired
                val key = decrypt(code, salt, o.optString("data")) ?: return Result.NotFound
                return Result.Key(key, o.optString("note"))
            }
        }
        val codes = root.optJSONObject("codes") ?: return Result.NotFound
        val name = codes.keys().asSequence().firstOrNull { it.equals(code.trim(), ignoreCase = true) } ?: return Result.NotFound
        val o = codes.optJSONObject(name) ?: return Result.NotFound
        val key = o.optString("key")
        if (!key.uppercase().startsWith("SARI-") && !key.uppercase().startsWith("ERHN-")) return Result.NotFound
        val exp = o.optString("expires")
        if (exp.isNotBlank()) {
            val end = runCatching { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(exp)!!.time + 86_400_000L }.getOrNull()
            if (end != null && now > end) return Result.Expired
        }
        return Result.Key(key, o.optString("note"))
    }
}
