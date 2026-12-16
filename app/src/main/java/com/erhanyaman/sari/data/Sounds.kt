package com.erhanyaman.sari.data

import com.erhanyaman.sari.BuildConfig
import com.erhanyaman.sari.SariApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/**
 * Yoneticinin karakterlere yukledigi ozel ses efektleri: lisans deposundaki sounds.json + sounds/ klasoru.
 * Dosyalar bir kez indirilip cihazda saklanir; karakter 'ozel_ses' araciyla calar.
 */
object Sounds {
    data class Item(val id: String, val chip: String, val label: String, val file: String, val size: Long, val kind: String = "efekt")

    fun parse(json: String?): List<Item> = runCatching {
        val a = JSONObject(json ?: "").optJSONArray("sounds") ?: return emptyList()
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val f = o.optString("file")
            if (f.isBlank() || f.contains("..") || o.optString("status", "active") != "active") null
            else Item(o.optString("id"), o.optString("chip", "*"), o.optString("label"), f, o.optLong("size"), o.optString("kind", "efekt"))
        }
    }.getOrDefault(emptyList())

    fun list(app: SariApp): List<Item> = parse(app.settings.raw.getString("sounds_json", ""))
    fun forChip(app: SariApp, chip: String) = list(app).filter { it.kind != "giris" && (it.chip == chip || it.chip == "*") && local(app, it).exists() }
    /** Yoneticinin bu karakter icin yukledigi giris sesi (en yenisi). */
    fun introFor(app: SariApp, chip: String): File? = list(app).lastOrNull { it.kind == "giris" && it.chip == chip }?.let { local(app, it) }?.takeIf { it.exists() }
    fun local(app: SariApp, it: Item) = File(File(app.filesDir, "sounds"), it.file.substringAfterLast('/'))

    suspend fun sync(app: SariApp) = withContext(Dispatchers.IO) {
        val repo = BuildConfig.LICENSE_REPO
        val body = runCatching {
            app.http.newCall(Request.Builder().url("https://api.github.com/repos/$repo/contents/sounds.json")
                .header("Accept", "application/vnd.github.raw+json").header("User-Agent", "ERHAN-AI-Android").build()).execute()
                .use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null }
        }.getOrNull() ?: return@withContext
        app.settings.raw.edit().putString("sounds_json", body).apply()
        val dir = File(app.filesDir, "sounds").apply { mkdirs() }
        val items = parse(body)
        for (it in items) {
            val f = local(app, it)
            if (f.exists() && (it.size == 0L || f.length() == it.size)) continue
            runCatching {
                app.http.newCall(Request.Builder().url("https://raw.githubusercontent.com/$repo/main/${it.file}").build()).execute().use { r ->
                    if (r.isSuccessful) r.body?.bytes()?.takeIf { b -> b.size < 3_000_000 }?.let { b -> f.writeBytes(b) }
                }
            }
        }
        // silinenleri temizle
        val keep = items.map { local(app, it).name }.toSet()
        dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }
}
