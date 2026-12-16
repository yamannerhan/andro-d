package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

/**
 * Audius (acik muzik agi) herkese acik API'si: anahtarsiz okuma, app_name ile tanimlama.
 * Calma yalnizca Audius'un verdigi stream adresinden; indirme yalnizca sanatcinin izin verdigi parcalarda.
 */
object Audius {
    private const val BASE = "https://api.audius.co/v1"
    const val APP = "EROAI"

    data class Track(val id: String, val title: String, val artist: String, val art: String, val duration: Int, val streamable: Boolean, val downloadable: Boolean, val genre: String = "") {
        fun toJson(): JSONObject = JSONObject().put("id", id).put("t", title).put("a", artist).put("art", art).put("d", duration).put("s", streamable).put("dl", downloadable).put("g", genre)
        val streamUrl get() = "$BASE/tracks/$id/stream?app_name=$APP"
        companion object {
            fun fromJson(o: JSONObject) = Track(o.optString("id"), o.optString("t"), o.optString("a"), o.optString("art"), o.optInt("d"), o.optBoolean("s", true), o.optBoolean("dl"), o.optString("g"))
        }
    }
    data class Artist(val id: String, val name: String, val handle: String, val pic: String, val tracks: Int)
    data class Album(val id: String, val name: String, val artist: String, val art: String, val count: Int, val isAlbum: Boolean)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun parseTrack(o: JSONObject): Track? {
        if (o.optBoolean("is_delete") || !o.optBoolean("is_available", true)) return null
        val acc = o.optJSONObject("access")
        val streamable = o.optBoolean("is_streamable", true) && !o.optBoolean("is_stream_gated") && (acc?.optBoolean("stream", true) ?: true)
        val dl = o.optBoolean("is_downloadable") && !o.optBoolean("is_download_gated") && (acc?.optBoolean("download", false) ?: false)
        return Track(o.optString("id"), o.optString("title"), o.optJSONObject("user")?.optString("name").orEmpty(),
            o.optJSONObject("artwork")?.optString("480x480").orEmpty().ifBlank { o.optJSONObject("artwork")?.optString("150x150").orEmpty() },
            o.optInt("duration"), streamable, dl, o.optString("genre"))
    }

    fun parseTracks(json: String): List<Track> = (JSONObject(json).optJSONArray("data") ?: JSONArray()).let { a -> (0 until a.length()).mapNotNull { parseTrack(a.getJSONObject(it)) } }

    private fun get(app: SariApp, path: String): String? = runCatching {
        app.http.newCall(Request.Builder().url(BASE + path + (if ('?' in path) "&" else "?") + "app_name=$APP").header("User-Agent", "EROAI-Android").build()).execute()
            .use { if (it.isSuccessful) it.body?.string() else null }
    }.getOrNull()

    suspend fun searchTracks(app: SariApp, q: String): List<Track>? = withContext(Dispatchers.IO) { get(app, "/tracks/search?query=${enc(q)}&limit=40")?.let { runCatching { parseTracks(it) }.getOrNull() } }
    suspend fun trending(app: SariApp, genre: String = ""): List<Track>? = withContext(Dispatchers.IO) { get(app, "/tracks/trending?limit=40" + if (genre.isNotBlank()) "&genre=${enc(genre)}" else "")?.let { runCatching { parseTracks(it) }.getOrNull() } }

    suspend fun searchArtists(app: SariApp, q: String): List<Artist>? = withContext(Dispatchers.IO) {
        get(app, "/users/search?query=${enc(q)}&limit=20")?.let { j -> runCatching {
            val a = JSONObject(j).optJSONArray("data") ?: JSONArray()
            (0 until a.length()).map { a.getJSONObject(it) }.map { Artist(it.optString("id"), it.optString("name"), it.optString("handle"), it.optJSONObject("profile_picture")?.optString("150x150").orEmpty(), it.optInt("track_count")) }
        }.getOrNull() }
    }
    suspend fun artistTracks(app: SariApp, id: String): List<Track>? = withContext(Dispatchers.IO) { get(app, "/users/$id/tracks?limit=50")?.let { runCatching { parseTracks(it) }.getOrNull() } }

    suspend fun searchAlbums(app: SariApp, q: String): List<Album>? = withContext(Dispatchers.IO) {
        get(app, "/playlists/search?query=${enc(q)}&limit=20")?.let { j -> runCatching {
            val a = JSONObject(j).optJSONArray("data") ?: JSONArray()
            (0 until a.length()).map { a.getJSONObject(it) }.map { Album(it.optString("id"), it.optString("playlist_name"), it.optJSONObject("user")?.optString("name").orEmpty(),
                it.optJSONObject("artwork")?.optString("480x480").orEmpty(), it.optInt("track_count"), it.optBoolean("is_album")) }
        }.getOrNull() }
    }
    suspend fun albumTracks(app: SariApp, id: String): List<Track>? = withContext(Dispatchers.IO) { get(app, "/playlists/$id/tracks")?.let { runCatching { parseTracks(it) }.getOrNull() } }

    // ---- Favoriler, calma listeleri, indirilenler (telefonda saklanir, yedege girer)
    fun favorites(app: SariApp): List<Track> = runCatching { JSONArray(app.settings.raw.getString("music_favs", "[]")).let { a -> (0 until a.length()).map { Track.fromJson(a.getJSONObject(it)) } } }.getOrDefault(emptyList())
    fun isFav(app: SariApp, t: Track) = favorites(app).any { it.id == t.id }
    fun toggleFav(app: SariApp, t: Track) {
        val l = favorites(app).toMutableList(); if (l.removeAll { it.id == t.id }.not()) l.add(0, t)
        app.settings.raw.edit().putString("music_favs", JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()).apply()
    }

    fun playlists(app: SariApp): Map<String, List<Track>> = runCatching {
        val o = JSONObject(app.settings.raw.getString("music_lists", "{}")!!)
        o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> (0 until a.length()).map { Track.fromJson(a.getJSONObject(it)) } } }
    }.getOrDefault(emptyMap())
    private fun saveLists(app: SariApp, m: Map<String, List<Track>>) =
        app.settings.raw.edit().putString("music_lists", JSONObject().apply { m.forEach { (k, v) -> put(k, JSONArray().apply { v.forEach { put(it.toJson()) } }) } }.toString()).apply()
    fun addToList(app: SariApp, name: String, t: Track) { val m = playlists(app).toMutableMap(); m[name] = (m[name].orEmpty().filter { it.id != t.id } + t); saveLists(app, m) }
    fun removeFromList(app: SariApp, name: String, t: Track) { val m = playlists(app).toMutableMap(); m[name] = m[name].orEmpty().filter { it.id != t.id }; saveLists(app, m) }
    fun deleteList(app: SariApp, name: String) { saveLists(app, playlists(app) - name) }

    fun musicDir(app: SariApp) = File(app.filesDir, "music").apply { mkdirs() }
    fun localFile(app: SariApp, t: Track) = File(musicDir(app), "${t.id}.mp3")
    fun downloaded(app: SariApp): List<Track> = runCatching { JSONArray(app.settings.raw.getString("music_dl", "[]")).let { a -> (0 until a.length()).map { Track.fromJson(a.getJSONObject(it)) } } }
        .getOrDefault(emptyList()).filter { localFile(app, it).exists() }

    /** Yalnizca sanatcinin indirmeye izin verdigi parcalar telefona kaydedilir. */
    suspend fun download(app: SariApp, t: Track): String = withContext(Dispatchers.IO) {
        if (!t.downloadable) return@withContext "Bu parçanın sanatçısı indirmeye izin vermiyor; yalnızca çevrimiçi dinlenebilir (favorilere ekleyebilirsin)."
        val ok = runCatching {
            app.http.newCall(Request.Builder().url("$BASE/tracks/${t.id}/download?app_name=$APP").build()).execute().use { r ->
                if (!r.isSuccessful) false else { localFile(app, t).outputStream().use { out -> r.body!!.byteStream().copyTo(out) }; true }
            }
        }.getOrDefault(false)
        if (!ok) return@withContext "İndirme başarısız oldu."
        val l = (downloaded(app).filter { it.id != t.id } + t)
        app.settings.raw.edit().putString("music_dl", JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()).apply()
        "Telefona kaydedildi: ${t.title}"
    }
    fun deleteDownload(app: SariApp, t: Track) {
        localFile(app, t).delete()
        app.settings.raw.edit().putString("music_dl", JSONArray().apply { downloaded(app).forEach { put(it.toJson()) } }.toString()).apply()
    }
}
