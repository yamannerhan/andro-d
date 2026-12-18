package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlinx.coroutines.async
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Ozel gun acilis muzigi: yonetici config.json "opening" ile ozel gunleri ve muziklerini belirler.
 * Tarih "AA-GG" (her yil) veya "YYYY-AA-GG" (o yil). Muzik "builtin:<id>" (uygulamaya gomulu, kisa) ya da
 * yoneticinin yukledigi "acilis" sesinin kimligi. Uygulama acilirken o gune denk gelen ilk etkin ozel gunun
 * muzigi bir kez, kisa calar.
 */
object Occasions {
    data class Item(val id: String, val name: String, val from: String, val to: String, val music: String, val on: Boolean = true)

    /** Varsayilanlar: yonetici hic ayar yapmadiysa bunlar gecerli (simdilik Yilbasi aktif). */
    val DEFAULTS = listOf(
        Item("noel", "Noel", "", "", "builtin:noel", on = false),
        Item("yilbasi", "Yılbaşı", "", "", "builtin:yilbasi", on = true),
        Item("ramazan", "Ramazan Bayramı", "", "", "builtin:bayram", on = false),
        Item("kurban", "Kurban Bayramı", "", "", "builtin:bayram", on = false),
        Item("23nisan", "23 Nisan Ulusal Egemenlik ve Çocuk Bayramı", "", "", "builtin:cocuk", on = false),
        Item("19mayis", "19 Mayıs Gençlik ve Spor Bayramı", "", "", "builtin:milli", on = false),
        Item("30agustos", "30 Ağustos Zafer Bayramı", "", "", "builtin:milli", on = false),
        Item("29ekim", "29 Ekim Cumhuriyet Bayramı", "", "", "builtin:milli", on = false),
        Item("sevgililer", "Sevgililer Günü", "", "", "builtin:sevgi", on = false),
    )
    val BUILTINS = listOf("noel" to "Noel çanları", "yilbasi" to "Yılbaşı", "bayram" to "Bayram (davul-zil)", "milli" to "Milli bayram marşı (özgün)",
        "cocuk" to "Çocuk bayramı neşesi", "sevgi" to "Sevgi melodisi")

    data class Config(val on: Boolean, val items: List<Item>)

    fun parse(json: String?): Config = runCatching {
        val o = JSONObject(json?.ifBlank { "{}" } ?: "{}").optJSONObject("opening") ?: return Config(true, DEFAULTS)
        val arr = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map {
            Item(it.optString("id"), it.optString("name"), it.optString("from"), it.optString("to"), it.optString("music", "builtin:bayram"), it.optBoolean("on", true))
        }
        Config(o.optBoolean("on", true), if (o.has("items")) items else DEFAULTS)
    }.getOrDefault(Config(true, DEFAULTS))

    /** Yoneticinin AKTIF yaptigi ozel gun (tarih yok: hangisi aktifse o calar). Eski kayitlarda tarih varsa yalnizca o tarihte. */
    fun today(cfg: Config, cal: Calendar = Calendar.getInstance()): Item? {
        if (!cfg.on) return null
        val y = cal.get(Calendar.YEAR); val md = (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
        return cfg.items.firstOrNull { it.on && (it.from.isBlank() || inRange(it.from, it.to, y, md)) }
    }

    fun inRange(from: String, to: String, y: Int, md: Int): Boolean {
        fun p(s: String): Pair<Int?, Int>? {
            val parts = s.trim().split('-').mapNotNull { it.toIntOrNull() }
            return when (parts.size) { 2 -> null to parts[0] * 100 + parts[1]; 3 -> parts[0] to parts[1] * 100 + parts[2]; else -> null }
        }
        val a = p(from) ?: return false; val b = p(to) ?: a
        if (a.first != null) {
            // Belirli yil: yil + gun karsilastirmasi
            val now = y * 10000 + md; val s = a.first!! * 10000 + a.second; val e = (b.first ?: a.first!!) * 10000 + b.second
            return now in s..e
        }
        return if (a.second <= b.second) md in a.second..b.second else md >= a.second || md <= b.second // yil donumu (27 Ara - 2 Oca)
    }

    @Volatile private var playedThisRun = false

    /** Yoneticinin yukledigi acilis sesi: once aktif ozel gunun sectigi, yoksa en son yuklenen "acilis" sesi. */
    fun uploadedItem(app: SariApp): Sounds.Item? {
        val cfg = parse(app.settings.storeConfig)
        if (!cfg.on) return null
        val all = Sounds.list(app).filter { it.kind == "acilis" }
        val day = today(cfg)
        return day?.music?.takeIf { !it.startsWith("builtin:") }?.let { id -> all.firstOrNull { it.id == id } } ?: all.lastOrNull()
    }

    /**
     * Uygulama acilirken bir kez: yoneticinin yukledigi acilis sesi (dosya henuz inmediyse en fazla ~2,5 sn indirilmesi beklenir),
     * yoksa o gunun gomulu muzigi calar. Hicbiri calamazsa false doner (cagiran standart acilis sesini calar).
     */
    suspend fun playOnLaunch(app: SariApp): Boolean {
        if (playedThisRun || !app.settings.sfxOn || !app.settings.openingMusic) return false
        val vol = app.settings.introVolume
        var item = uploadedItem(app)
        if (item == null) {
            // Ses listesi henuz inmemis olabilir (ilk acilis ya da yeni yukleme): arka planda indir, en fazla 2,5 sn bekle
            val job = app.scope.async { runCatching { app.feed.syncStore() }; runCatching { Sounds.sync(app) } }
            kotlinx.coroutines.withTimeoutOrNull(2500) { job.await() }
            item = uploadedItem(app)
        }
        if (item != null && !Sounds.local(app, item).exists()) {
            val it0 = item
            val job = app.scope.async { Sounds.fetchOne(app, it0) }
            kotlinx.coroutines.withTimeoutOrNull(2500) { job.await() }
        }
        if (item != null) {
            val f = Sounds.local(app, item)
            if (f.exists() && app.clips.playFile(f, volume = vol)) { playedThisRun = true; return true }
        }
        val day = today(parse(app.settings.storeConfig)) ?: return false
        if (day.music.startsWith("builtin:")) OpeningMusic.pcm(day.music.removePrefix("builtin:"))?.let { app.sfx.playPcm24(it, vol); playedThisRun = true; return true }
        return false
    }
}

/**
 * Uygulamaya gomulu kisa acilis muzikleri (~5-7 sn, 24 kHz PCM16), cihazda sentezlenir.
 * Noel: "Jingle Bells" (1857, kamu malı). Yılbaşı: "Auld Lang Syne" (geleneksel, kamu malı).
 * Bayram, milli bayram, çocuk bayramı ve sevgi melodileri bu uygulama icin yazilmis ozgun motiflerdir.
 */
object OpeningMusic {
    private const val RATE = 24000
    private val cache = HashMap<String, ByteArray>()
    private val N = mapOf("C4" to 261.63, "D4" to 293.66, "E4" to 329.63, "F4" to 349.23, "G4" to 392.0, "A4" to 440.0, "B4" to 493.88,
        "C5" to 523.25, "D5" to 587.33, "E5" to 659.25, "F5" to 698.46, "G5" to 783.99, "A5" to 880.0, "Bb4" to 466.16, "G3" to 196.0, "C3" to 130.81, "F3" to 174.61)

    fun pcm(id: String): ByteArray? = synchronized(cache) { cache.getOrPut(id) { synth(id) ?: return null } }

    /** notes: "NOTA:vurus" (vurus = sekizlik sayisi); "R" sus. */
    private fun melody(seq: String, beat: Double, timbre: String, drum: Boolean = false, bells: Boolean = false): ByteArray {
        val notes = seq.trim().split(Regex("\\s+")).map { val (n, d) = it.split(':'); n to d.toDouble() * beat }
        val total = notes.sumOf { it.second } + 1.2
        val n = (total * RATE).toInt(); val mix = DoubleArray(n)
        var t0 = 0.0
        for ((note, dur) in notes) {
            val f = N[note]
            if (f != null) {
                val s = (t0 * RATE).toInt(); val len = ((dur + 0.5) * RATE).toInt()
                for (i in 0 until len) {
                    val idx = s + i; if (idx >= n) break
                    val t = i.toDouble() / RATE
                    val env = when (timbre) {
                        "bell" -> exp(-t * 3.2) * (if (t < 0.005) t / 0.005 else 1.0)
                        "brass" -> (if (t < 0.03) t / 0.03 else 1.0) * (if (t > dur) exp(-(t - dur) * 12) else 1.0)
                        else -> (if (t < 0.02) t / 0.02 else 1.0) * exp(-t * 1.6)
                    }
                    val w = 2 * PI * f * t
                    val v = when (timbre) {
                        "bell" -> sin(w) + 0.45 * sin(2.76 * w) + 0.25 * sin(5.4 * w)
                        "brass" -> sin(w) + 0.6 * sin(2 * w) + 0.4 * sin(3 * w) + 0.2 * sin(4 * w)
                        else -> sin(w) + 0.3 * sin(2 * w) + 0.1 * sin(3 * w)
                    }
                    mix[idx] += v * env * 0.32
                }
            }
            t0 += dur
        }
        val rnd = java.util.Random(11)
        if (drum) { // davul: her vuruşta pes "dum", aralarda "tek"
            var t = 0.0; var k = 0
            while (t < total - 1.0) {
                val s = (t * RATE).toInt()
                for (i in 0 until (0.25 * RATE).toInt()) {
                    val idx = s + i; if (idx >= n) break
                    val tt = i.toDouble() / RATE
                    mix[idx] += if (k % 2 == 0) sin(2 * PI * (70 - 30 * tt) * tt) * exp(-tt * 14) * 0.7 else (rnd.nextDouble() * 2 - 1) * exp(-tt * 40) * 0.25
                }
                t += beat * 2; k++
            }
        }
        if (bells) { // kizak zilleri
            var t = 0.0
            while (t < total - 1.0) {
                val s = (t * RATE).toInt()
                for (i in 0 until (0.12 * RATE).toInt()) { val idx = s + i; if (idx >= n) break; val tt = i.toDouble() / RATE; mix[idx] += (rnd.nextDouble() * 2 - 1) * exp(-tt * 30) * 0.12 * (1 + sin(2 * PI * 6000 * tt)) }
                t += beat
            }
        }
        val peak = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6)
        val out = ByteArray(n * 2)
        for (i in 0 until n) {
            val fade = if (i > n - RATE / 2) (n - i).toDouble() / (RATE / 2) else 1.0
            val v = (mix[i] / peak * 0.8 * fade * 32767).toInt()
            out[2 * i] = (v and 0xFF).toByte(); out[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun synth(id: String): ByteArray? = when (id) {
        // Jingle Bells nakarati (kamu malı)
        "noel" -> melody("E5:2 E5:2 E5:4 E5:2 E5:2 E5:4 E5:2 G5:2 C5:3 D5:1 E5:8 F5:2 F5:2 F5:3 F5:1 F5:2 E5:2 E5:2 E5:1 E5:1 G5:2 G5:2 F5:2 D5:2 C5:8", 0.13, "bell", bells = true)
        // Auld Lang Syne ilk cumle (geleneksel, kamu malı)
        "yilbasi" -> melody("C4:2 F4:3 F4:1 F4:2 A4:2 G4:3 F4:1 G4:2 A4:2 F4:3 F4:1 A4:2 C5:2 D5:6", 0.2, "bell")
        // Ozgun bayram motifi (davul + zurna benzeri)
        "bayram" -> melody("G4:1 A4:1 Bb4:2 A4:1 G4:1 F4:2 G4:1 A4:1 Bb4:1 C5:1 D5:4 C5:1 Bb4:1 A4:2 G4:4", 0.16, "brass", drum = true)
        // Ozgun milli bayram fanfari
        "milli" -> melody("C4:2 E4:1 G4:1 C5:4 G4:2 C5:1 E5:1 G5:6 E5:2 C5:2 G4:2 C5:6", 0.17, "brass", drum = true)
        // Ozgun cocuk bayrami nesesi
        "cocuk" -> melody("C5:1 E5:1 G5:2 E5:1 C5:1 D5:2 F5:1 A5:1 G5:2 E5:2 C5:1 D5:1 E5:1 F5:1 G5:4", 0.13, "bell")
        // Ozgun sevgi melodisi
        "sevgi" -> melody("E4:2 G4:2 C5:4 B4:2 A4:2 G4:4 F4:2 A4:2 D5:4 C5:6", 0.18, "soft")
        else -> null
    }
}
