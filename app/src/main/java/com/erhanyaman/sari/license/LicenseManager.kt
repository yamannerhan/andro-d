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
}
