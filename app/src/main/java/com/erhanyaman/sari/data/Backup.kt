package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.memory.ChatMessage
import com.erhanyaman.sari.memory.MemoryNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * "Beyin yedegi": hafiza notlari, karakter sohbet gecmisleri, ayarlar, muzik favorileri/listeleri, anlatilan hikayeler
 * ve telefona indirilen muzikler tek bir .zip dosyasina yazilir; yeni telefonda geri yuklenir.
 * Guvenlik geregi API anahtarlari, lisans ve cihaz kimligi yedege GIRMEZ (yeni cihazda yeniden girilir).
 */
object Backup {
    private val SKIP = setOf("install_id", "hb_day", "mig_044", "wx_lat", "wx_lon")

    suspend fun export(app: SariApp, out: OutputStream): String = withContext(Dispatchers.IO) {
        val dao = app.db.dao()
        val prefs = JSONObject()
        app.settings.raw.all.forEach { (k, v) ->
            if (k in SKIP || v == null) return@forEach
            prefs.put(k, JSONObject().put("t", when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "s"; else -> "str" })
                .put("v", if (v is Set<*>) JSONArray(v.map { it.toString() }) else v))
        }
        val notes = JSONArray().apply { dao.allNotes().forEach { put(JSONObject().put("kind", it.kind).put("text", it.text).put("at", it.createdAt)) } }
        val msgs = JSONArray().apply { dao.lastMessages(5000).reversed().forEach { put(JSONObject().put("role", it.role).put("text", it.text).put("src", it.sources).put("time", it.time).put("chip", it.chipId)) } }
        val music = Audius.downloaded(app)
        ZipOutputStream(out).use { z ->
            z.putNextEntry(ZipEntry("eroai-beyin.json"))
            val shopP = app.getSharedPreferences("shop", 0); val lvlP = app.getSharedPreferences("level", 0)
            val shop = JSONObject().put("local", shopP.getString("local", "[]")).put("equip", shopP.getString("equip", "{}")).put("bonus", shopP.getInt("bonus", 0)).put("xp", lvlP.getInt("xp", 0))
            z.write(JSONObject().put("v", 1).put("time", System.currentTimeMillis()).put("prefs", prefs).put("notes", notes).put("messages", msgs).put("shop", shop).toString().toByteArray())
            z.closeEntry()
            music.forEach { t ->
                val f = Audius.localFile(app, t)
                if (f.exists()) { z.putNextEntry(ZipEntry("music/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
            }
        }
        "Yedek hazır: ${notes.length()} hafıza notu, ${msgs.length()} mesaj, ${music.size} müzik."
    }

    suspend fun import(app: SariApp, input: InputStream): String = withContext(Dispatchers.IO) {
        var json: JSONObject? = null; var songs = 0
        ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                when {
                    e.name == "eroai-beyin.json" -> json = JSONObject(z.readBytes().toString(Charsets.UTF_8))
                    e.name.startsWith("music/") && !e.name.contains("..") -> { File(Audius.musicDir(app), e.name.substringAfter('/')).outputStream().use { z.copyTo(it) }; songs++ }
                }
            }
        }
        val j = json ?: return@withContext "Bu dosya EROAİ beyin yedeği değil."
        // Magaza esyalari, takilanlar, seviye: yeni telefona tasinir (yoneticinin yukledigi elmaslar cihaz kimligine baglidir)
        j.optJSONObject("shop")?.let { sh ->
            app.getSharedPreferences("shop", 0).edit().putString("local", sh.optString("local", "[]")).putString("equip", sh.optString("equip", "{}")).putInt("bonus", sh.optInt("bonus")).apply()
            app.getSharedPreferences("level", 0).edit().putInt("xp", sh.optInt("xp")).apply()
            withContext(Dispatchers.Main) { com.erhanyaman.sari.shop.Shop.init(app); com.erhanyaman.sari.shop.Level.init(app) }
        }
        val ed = app.settings.raw.edit()
        j.optJSONObject("prefs")?.let { p ->
            p.keys().forEach { k ->
                if (k in SKIP) return@forEach
                val o = p.getJSONObject(k)
                when (o.optString("t")) {
                    "b" -> ed.putBoolean(k, o.getBoolean("v")); "i" -> ed.putInt(k, o.getInt("v")); "l" -> ed.putLong(k, o.getLong("v"))
                    "f" -> ed.putFloat(k, o.getDouble("v").toFloat())
                    "s" -> ed.putStringSet(k, o.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
                    else -> ed.putString(k, o.optString("v"))
                }
            }
        }
        ed.apply()
        val dao = app.db.dao()
        val existing = dao.allNotes().map { it.text }.toSet()
        var n = 0
        j.optJSONArray("notes")?.let { a -> for (i in 0 until a.length()) a.getJSONObject(i).let { if (it.optString("text") !in existing) { dao.insertNote(MemoryNote(kind = it.optString("kind"), text = it.optString("text"), createdAt = it.optLong("at"))); n++ } } }
        var m = 0
        if (dao.lastMessages(1).isEmpty()) j.optJSONArray("messages")?.let { a ->
            for (i in 0 until a.length()) a.getJSONObject(i).let { dao.insertMessage(ChatMessage(role = it.optString("role"), text = it.optString("text"), sources = it.optString("src"), time = it.optLong("time"), chipId = it.optString("chip"))); m++ }
        }
        "Geri yüklendi: $n hafıza notu, $m mesaj, $songs müzik ve tüm ayarlar. Uygulamayı yeniden başlatman önerilir."
    }
}
