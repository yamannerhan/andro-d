package com.erhanyaman.sari.live

import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.command.TurkishText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder

/**
 * ERO FM: Radio Browser (radio-browser.info, ucretsiz ve anahtarsiz acik radyo dizini) uzerinden
 * gercek internet radyolarini bulur ve uygulamanin icinde calar. Ruh haline / ture gore kanal secer.
 */
class Radio(private val app: SariApp) {
    data class Station(val id: String, val name: String, val url: String, val tags: String, val favicon: String, val country: String, val bitrate: Int, val votes: Int)
    data class State(val station: Station? = null, val playing: Boolean = false, val buffering: Boolean = false, val label: String = "", val error: String = "", val list: List<Station> = emptyList())

    companion object {
        private val SERVERS = listOf("de1", "de2", "fi1", "nl1", "at1").map { "https://$it.api.radio-browser.info" }

        /** Ruh hali / tur -> Radio Browser etiketleri. Ilk eslesen kullanilir. */
        val MOODS: List<Triple<String, List<String>, List<String>>> = listOf(
            Triple("Hüzünlü", listOf("huzun", "uzgun", "huzunlu", "kotu", "agla", "dertli", "kirgin", "yalniz"), listOf("arabesk", "türk sanat müziği", "slow", "fantezi")),
            Triple("Damar / Arabesk", listOf("damar", "arabesk", "fantezi"), listOf("arabesk", "fantezi")),
            Triple("Duygusal", listOf("duygusal", "romantik", "ask", "sevgili", "slow"), listOf("slow", "türkçe slow", "romantic", "love songs")),
            Triple("Oynak", listOf("oynak", "neseli", "eglen", "oyna", "dans", "parti", "coskulu", "mutlu", "kopmak"), listOf("oyun havası", "oyun havasi", "turkish pop", "dance", "pop")),
            Triple("Roman / Oyun havası", listOf("roman", "oyun havasi", "ciftetelli", "ankara", "halay", "dugun"), listOf("oyun havası", "oyun havasi", "roman", "roman havası", "türk halk müziği", "turkish folk")),
            Triple("Türkü", listOf("turku", "halk", "bozlak", "saz"), listOf("türkü", "turku", "türk halk müziği", "turkish folk", "folk")),
            Triple("Türk Sanat", listOf("sanat", "tsm", "klasik turk", "fasil"), listOf("türk sanat müziği", "turkish classical", "fasıl")),
            Triple("Pop", listOf("pop", "turkce pop", "hit"), listOf("türkçe pop", "turkish pop", "pop", "hits")),
            Triple("Rock", listOf("rock", "metal"), listOf("rock", "turkish rock")),
            Triple("Rap", listOf("rap", "hip hop", "hiphop"), listOf("hip hop", "rap", "turkish rap")),
            Triple("Enerjik", listOf("enerji", "spor yap", "kosu", "antrenman", "motivasyon"), listOf("dance", "electronic", "rock")),
            Triple("Sakin", listOf("sakin", "rahat", "huzur", "dinlen", "uyku", "odak", "calis"), listOf("chillout", "lounge", "jazz", "ambient")),
            Triple("Caz", listOf("caz", "jazz", "blues"), listOf("jazz", "blues")),
            Triple("Klasik", listOf("klasik", "senfoni", "piyano"), listOf("classical")),
            Triple("Haber", listOf("haber", "gundem", "news"), listOf("haber", "news")),
            Triple("Spor", listOf("spor", "mac", "futbol"), listOf("spor", "sports")),
            Triple("Dini", listOf("ilahi", "dini", "kuran"), listOf("dini", "islamic", "religious")),
            Triple("Çocuk", listOf("cocuk", "masal"), listOf("çocuk", "children", "kids")),
        )

        /** Kanal adinda gecen ipuclari (ornegin haber kanallari etiketsiz olabilir). */
        val NAME_HINTS = mapOf(
            "Haber" to listOf("haber", "cnn", "ntv", "trt haber", "tgrt", "sozcu", "halk tv", "tele1", "bloomberg", "a haber", "ekol"),
            "Spor" to listOf("spor", "sport", "fenerbahce", "galatasaray", "besiktas", "trabzonspor"),
            "Damar / Arabesk" to listOf("arabesk", "damar", "fantezi"), "Hüzünlü" to listOf("arabesk", "damar", "slow"),
            "Türkü" to listOf("turku", "halk", "turkuvaz"), "Pop" to listOf("pop", "hit"), "Rock" to listOf("rock"), "Rap" to listOf("rap"),
            "Dini" to listOf("ilahi", "diyanet", "kuran", "dini"), "Çocuk" to listOf("cocuk", "kids"), "Türk Sanat" to listOf("sanat", "tsm", "fasil"),
            "Duygusal" to listOf("slow", "romantik", "ask"), "Oynak" to listOf("dans", "oyun havasi", "pop"), "Roman / Oyun havası" to listOf("roman", "oyun havasi"),
            "Caz" to listOf("jazz", "caz"), "Klasik" to listOf("klasik", "classic"),
        )

        /** Kanal adi/etiketi aramasi (Turkce harf duyarsiz). */
        fun matches(st: Station, q: String): Boolean {
            val n = TurkishText.normalize(st.name + " " + st.tags)
            return TurkishText.normalize(q).split(' ').filter { it.isNotBlank() }.all { n.contains(it) }
        }

        fun moodFor(text: String): Triple<String, List<String>, List<String>>? {
            val n = TurkishText.normalize(text)
            return MOODS.firstOrNull { m -> m.second.any { n.contains(it) } }
        }

        fun parse(json: String): List<Station> {
            val a = JSONArray(json)
            return (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val url = o.optString("url_resolved").ifBlank { o.optString("url") }
                if (!url.startsWith("http") || o.optInt("lastcheckok", 1) == 0) null
                else Station(o.optString("stationuuid"), o.optString("name").trim(), url, o.optString("tags"), o.optString("favicon"),
                    o.optString("countrycode"), o.optInt("bitrate"), o.optInt("clickcount") + o.optInt("votes"))
            }.distinctBy { it.name.lowercase() }
        }
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state
    private var player: ExoPlayer? = null
    private var index = 0
    private var server = 0

    private suspend fun get(path: String): String? = withContext(Dispatchers.IO) {
        repeat(SERVERS.size) {
            val base = SERVERS[(server + it) % SERVERS.size]
            val body = runCatching {
                app.http.newCall(Request.Builder().url(base + path).header("User-Agent", "EROAI-Android/1.0").build()).execute()
                    .use { r -> if (r.isSuccessful) r.body?.string() else null }
            }.getOrNull()
            if (body != null) { server = (server + it) % SERVERS.size; return@withContext body }
        }
        null
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun byTags(tags: List<String>, turkey: Boolean = true): List<Station> {
        val out = ArrayList<Station>()
        for (t in tags) {
            val q = "/json/stations/search?tag=${enc(t)}&hidebroken=true&order=clickcount&reverse=true&limit=25" + if (turkey) "&countrycode=TR" else ""
            get(q)?.let { runCatching { out += parse(it) } }
            if (out.size >= 25) break
        }
        return out.distinctBy { it.name.lowercase() }.sortedByDescending { it.votes }
    }

    suspend fun byName(name: String): List<Station> =
        get("/json/stations/search?name=${enc(name)}&hidebroken=true&order=clickcount&reverse=true&limit=25")?.let { runCatching { parse(it) }.getOrNull() } ?: emptyList()

    private var allTr: List<Station> = emptyList()
    private var allTrAt = 0L
    /** Turkiye'deki tum calisan radyolar (bir kez indirilir, 6 saat saklanir). */
    suspend fun allTurkey(): List<Station> {
        if (allTr.isNotEmpty() && System.currentTimeMillis() - allTrAt < 6 * 3600_000L) return allTr
        val l = get("/json/stations/bycountrycodeexact/TR?hidebroken=true&order=clickcount&reverse=true&limit=1500")?.let { runCatching { parse(it) }.getOrNull() }.orEmpty()
        if (l.isNotEmpty()) { allTr = l; allTrAt = System.currentTimeMillis() }
        return allTr
    }

    suspend fun popularTurkey(): List<Station> =
        get("/json/stations/search?countrycode=TR&hidebroken=true&order=clickcount&reverse=true&limit=40")?.let { runCatching { parse(it) }.getOrNull() } ?: emptyList()

    /** Ruh hali, tur veya kanal adina gore kanal bulup calar. Sonuc metni asistana gider. */
    suspend fun find(query: String): String {
        val mood = moodFor(query)
        _state.value = _state.value.copy(buffering = true, error = "", label = mood?.first ?: query)
        val all = allTurkey()
        var list = when {
            mood != null -> {
                val hints = NAME_HINTS[mood.first].orEmpty()
                val byHint = all.filter { s -> TurkishText.normalize(s.name + " " + s.tags).let { n -> hints.any { n.contains(it) } } }
                (byHint + byTags(mood.third)).distinctBy { it.id }.ifEmpty { byTags(mood.third, turkey = false) }
            }
            query.isBlank() -> all.take(60).ifEmpty { popularTurkey() }
            else -> all.filter { matches(it, query) }.ifEmpty { byName(query) }.ifEmpty { byTags(listOf(TurkishText.normalize(query))) }
        }
        if (list.isEmpty() && mood == null && query.isNotBlank()) list = popularTurkey()
        if (list.isEmpty()) { _state.value = _state.value.copy(buffering = false, error = "Kanal bulunamadı. İnternet bağlantını kontrol et."); return "Uygun radyo kanalı bulunamadı." }
        _state.value = _state.value.copy(list = list)
        index = 0
        play(list[0])
        return "ERO FM: \"${list[0].name}\" açılıyor (${mood?.first ?: "seçilen kanal"}). Listede ${list.size} kanal var; \"sonraki kanal\" denirse radyo aracıyla değiştir."
    }

    /** Acilis jingle'i calar, ardindan yayini yumusakca acar. */
    fun play(st: Station) {
        app.scope.launch {
            stopPlayer()
            runCatching { if (app.music.player.isPlaying) app.music.player.pause() }
            _state.value = _state.value.copy(station = st, buffering = true, playing = false, error = "")
            val p = ExoPlayer.Builder(app).build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
                volume = 0f
                setMediaItem(MediaItem.fromUri(st.url))
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(s: Int) {
                        _state.value = _state.value.copy(buffering = s == Player.STATE_BUFFERING, playing = s == Player.STATE_READY && playWhenReady)
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) { _state.value = _state.value.copy(playing = isPlaying) }
                    override fun onPlayerError(error: PlaybackException) {
                        _state.value = _state.value.copy(error = "Bu kanal açılamadı, sıradakine geçiliyor.", playing = false)
                        app.scope.launch { delay(800); next(auto = true) }
                    }
                })
                prepare(); playWhenReady = true
            }
            player = p
            app.ambience.stop()
            // Jingle bitene kadar yayin sessiz; sonra yumusak giris
            val jingle = app.clips.play("radyo_acilis")
            delay(if (jingle) 3000 else 0)
            for (i in 1..15) { if (player !== p) return@launch; p.volume = i / 15f; delay(60) }
            app.scope.launch(Dispatchers.IO) { runCatching { get("/json/url/${st.id}") } } // dizine "dinlendi" bildirimi
        }
    }

    fun next(auto: Boolean = false): String {
        val l = _state.value.list
        if (l.isEmpty()) return "Önce bir kanal aç."
        index = (index + 1) % l.size
        play(l[index])
        return if (auto) "" else "Sıradaki kanal: ${l[index].name}."
    }

    fun pause() { player?.pause() }
    fun resume() { player?.play() ?: _state.value.station?.let { play(it) } }

    /** Medya ses seviyesi (telefonun muzik sesi). */
    fun volume(cmd: String, percent: Int?): String {
        val am = app.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        when {
            percent != null -> am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * percent.coerceIn(0, 100) / 100f).toInt(), 0)
            cmd == "ses_ac" -> repeat(2) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0) }
            else -> repeat(2) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0) }
        }
        val now = am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max.coerceAtLeast(1)
        return "Radyo sesi %$now."
    }

    private fun stopPlayer() { player?.let { runCatching { it.stop() }; runCatching { it.release() } }; player = null }

    fun stop() {
        stopPlayer()
        _state.value = _state.value.copy(playing = false, buffering = false)
    }

    val isOn: Boolean get() = player != null
}
