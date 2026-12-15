package com.erhanyaman.sari.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.util.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Konuma gore anlik hava durumu (Open-Meteo, anahtarsiz ucretsiz servis) ve tehlikeli hava uyarilari.
 * Konum yalnizca hava durumu sorgusu icin kullanilir; enlem/boylam 2 basamaga yuvarlanarak gonderilir.
 */
object Weather {
    data class Now(val temp: Double, val feels: Double, val humidity: Int, val code: Int, val wind: Double, val gust: Double)
    data class Hour(val time: String, val temp: Double, val code: Int, val rain: Double, val pop: Int, val gust: Double)
    data class Day(val date: String, val code: Int, val max: Double, val min: Double, val pop: Int, val rain: Double, val gust: Double)
    data class Alert(val key: String, val title: String, val detail: String)
    data class Report(val place: String, val now: Now, val hours: List<Hour>, val days: List<Day>) {
        val alerts: List<Alert> get() = alertsFor(hours.take(12))
    }

    /** Ana ekran seridi icin son rapor (30 dk'da bir yenilenir). */
    val latest = kotlinx.coroutines.flow.MutableStateFlow<Report?>(null)
    @Volatile var latestAt = 0L

    fun codeText(c: Int): String = when (c) {
        0 -> "açık"; 1 -> "çoğunlukla açık"; 2 -> "parçalı bulutlu"; 3 -> "kapalı"
        45, 48 -> "sisli"
        51, 53, 55 -> "çiseleyen yağmur"; 56, 57 -> "dondurucu çisenti"
        61 -> "hafif yağmurlu"; 63 -> "yağmurlu"; 65 -> "kuvvetli yağmurlu"; 66, 67 -> "dondurucu yağmur"
        71 -> "hafif kar yağışlı"; 73 -> "kar yağışlı"; 75 -> "yoğun kar yağışlı"; 77 -> "kar taneli"
        80 -> "hafif sağanak"; 81 -> "sağanak yağışlı"; 82 -> "şiddetli sağanak"
        85, 86 -> "kar sağanaklı"
        95 -> "gök gürültülü sağanak"; 96, 99 -> "dolulu gök gürültülü fırtına"
        else -> "değişken"
    }

    fun emoji(c: Int): String = when (c) {
        0, 1 -> "☀️"; 2 -> "⛅"; 3 -> "☁️"; 45, 48 -> "🌫️"
        in 51..67, in 80..82 -> "🌧️"; in 71..77, 85, 86 -> "❄️"; in 95..99 -> "⛈️"; else -> "🌤️"
    }

    /** Onumuzdeki saatlerde tehlikeli hava var mi? Ayni turden yalnizca ilk saat bildirilir. */
    fun alertsFor(hours: List<Hour>): List<Alert> {
        val out = LinkedHashMap<String, Alert>()
        fun at(h: Hour) = h.time.substringAfter('T').take(5)
        for (h in hours) {
            if (h.code in 95..99 && "firtina" !in out) out["firtina"] = Alert("firtina", "Gök gürültülü fırtına", "Saat ${at(h)} civarı ${codeText(h.code)} bekleniyor. Açık alanda kalma, elektrikli aletleri fişten çek.")
            if ((h.rain >= 7.0 || h.code == 65 || h.code == 82) && "saganak" !in out) out["saganak"] = Alert("saganak", "Kuvvetli yağış", "Saat ${at(h)} civarı saatte ${fmt(h.rain)} mm yağış bekleniyor. Su baskını ve sel riskine dikkat.")
            if ((h.code in 71..77 || h.code == 85 || h.code == 86) && "kar" !in out) out["kar"] = Alert("kar", "Kar yağışı", "Saat ${at(h)} civarı kar bekleniyor. Yollarda buzlanmaya dikkat.")
            if ((h.code in 56..57 || h.code in 66..67) && "buz" !in out) out["buz"] = Alert("buz", "Dondurucu yağmur", "Saat ${at(h)} civarı buzlanma riski var.")
            if (h.gust >= 60 && "ruzgar" !in out) out["ruzgar"] = Alert("ruzgar", "Kuvvetli rüzgâr", "Saat ${at(h)} civarı rüzgâr hamlesi ${h.gust.roundToInt()} km/s'ye ulaşabilir. Balkondaki eşyaları sabitle.")
            if (h.temp >= 38 && "sicak" !in out) out["sicak"] = Alert("sicak", "Aşırı sıcak", "Saat ${at(h)} civarı ${h.temp.roundToInt()}°C. Güneşte kalma, bol su iç.")
            if (h.temp <= -5 && "don" !in out) out["don"] = Alert("don", "Don ve buzlanma", "Saat ${at(h)} civarı ${h.temp.roundToInt()}°C. Su borularını ve yolları kontrol et.")
        }
        return out.values.toList()
    }

    private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(Locale("tr"), "%.1f", d)

    fun parse(json: String, place: String): Report {
        val o = JSONObject(json)
        val c = o.getJSONObject("current")
        val now = Now(c.optDouble("temperature_2m"), c.optDouble("apparent_temperature"), c.optInt("relative_humidity_2m"), c.optInt("weather_code"),
            c.optDouble("wind_speed_10m"), c.optDouble("wind_gusts_10m", 0.0))
        val h = o.getJSONObject("hourly"); val ht = h.getJSONArray("time")
        val nowKey = c.optString("time").take(13)
        val hours = (0 until ht.length()).map { i ->
            Hour(ht.getString(i), h.getJSONArray("temperature_2m").optDouble(i), h.getJSONArray("weather_code").optInt(i),
                h.getJSONArray("precipitation").optDouble(i, 0.0), h.optJSONArray("precipitation_probability")?.optInt(i) ?: 0,
                h.optJSONArray("wind_gusts_10m")?.optDouble(i, 0.0) ?: 0.0)
        }.filter { it.time.take(13) >= nowKey }
        val d = o.getJSONObject("daily"); val dt = d.getJSONArray("time")
        val days = (0 until dt.length()).map { i ->
            Day(dt.getString(i), d.getJSONArray("weather_code").optInt(i), d.getJSONArray("temperature_2m_max").optDouble(i), d.getJSONArray("temperature_2m_min").optDouble(i),
                d.optJSONArray("precipitation_probability_max")?.optInt(i) ?: 0, d.optJSONArray("precipitation_sum")?.optDouble(i, 0.0) ?: 0.0,
                d.optJSONArray("wind_gusts_10m_max")?.optDouble(i, 0.0) ?: 0.0)
        }
        return Report(place, now, hours, days)
    }

    fun nowText(r: Report): String {
        val n = r.now
        return "${r.place}: şu an ${n.temp.roundToInt()}°C, ${codeText(n.code)}; hissedilen ${n.feels.roundToInt()}°C, nem %${n.humidity}, rüzgâr ${n.wind.roundToInt()} km/s."
    }

    fun dayText(d: Day, label: String): String =
        "$label ${codeText(d.code)}, en yüksek ${d.max.roundToInt()}°C, en düşük ${d.min.roundToInt()}°C" +
            (if (d.pop >= 20) ", yağış ihtimali %${d.pop}" else "") + (if (d.gust >= 50) ", rüzgâr hamlesi ${d.gust.roundToInt()} km/s" else "") + "."

    fun dayLabel(date: String, index: Int): String = when (index) {
        0 -> "Bugün"; 1 -> "Yarın"
        else -> runCatching { SimpleDateFormat("EEEE", Locale("tr")).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)!!).replaceFirstChar { it.uppercase() } }.getOrDefault(date)
    }

    fun toolText(r: Report, when_: String): String = buildString {
        when (when_) {
            "yarin" -> r.days.getOrNull(1)?.let { append(r.place + ": " + dayText(it, "Yarın")) }
            "hafta" -> append(r.place + ": " + r.days.mapIndexed { i, d -> dayText(d, dayLabel(d.date, i)) }.joinToString(" "))
            else -> { append(nowText(r)); r.days.firstOrNull()?.let { append(" " + dayText(it, "Bugün")) } }
        }
        val a = r.alerts
        if (a.isNotEmpty()) append(" UYARI: " + a.joinToString(" ") { "${it.title}: ${it.detail}" })
        else append(" Önümüzdeki saatlerde tehlikeli hava beklenmiyor.")
    }

    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Son bilinen konum; eskiyse (3 saatten fazla) yeni konum ister. Izin yoksa kayitli son konum. */
    @android.annotation.SuppressLint("MissingPermission")
    suspend fun location(app: SariApp): Pair<Double, Double>? {
        if (hasPermission(app)) {
            val lm = app.getSystemService(LocationManager::class.java)
            val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
            var best: Location? = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            if (best == null || System.currentTimeMillis() - best.time > 3 * 3600_000L) {
                val p = listOf(LocationManager.NETWORK_PROVIDER, "fused", LocationManager.GPS_PROVIDER).firstOrNull { it in providers }
                if (p != null && android.os.Build.VERSION.SDK_INT >= 30) withTimeoutOrNull(12_000) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cs = CancellationSignal(); cont.invokeOnCancellation { cs.cancel() }
                        runCatching { lm.getCurrentLocation(p, cs, app.mainExecutor) { l -> if (cont.isActive) cont.resume(l) } }
                            .onFailure { if (cont.isActive) cont.resume(null) }
                    }
                }?.let { best = it }
            }
            best?.let {
                app.settings.raw.edit().putFloat("wx_lat", it.latitude.toFloat()).putFloat("wx_lon", it.longitude.toFloat()).apply()
                return it.latitude to it.longitude
            }
        }
        val p = app.settings.raw
        return if (p.contains("wx_lat")) p.getFloat("wx_lat", 0f).toDouble() to p.getFloat("wx_lon", 0f).toDouble() else null
    }

    @Suppress("DEPRECATION")
    private fun placeName(app: SariApp, lat: Double, lon: Double): String = runCatching {
        val a = Geocoder(app, Locale("tr")).getFromLocation(lat, lon, 1)?.firstOrNull()
        listOfNotNull(a?.subAdminArea ?: a?.locality, a?.adminArea).distinct().joinToString(", ")
    }.getOrNull()?.ifBlank { null } ?: app.settings.city.ifBlank { "Bulunduğun yer" }

    fun url(lat: Double, lon: Double): String {
        fun r(d: Double) = String.format(Locale.US, "%.2f", d)
        return "https://api.open-meteo.com/v1/forecast?latitude=${r(lat)}&longitude=${r(lon)}" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_gusts_10m" +
            "&hourly=temperature_2m,weather_code,precipitation,precipitation_probability,wind_gusts_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,wind_gusts_10m_max" +
            "&timezone=auto&forecast_days=7&wind_speed_unit=kmh"
    }

    sealed class Result { data class Ok(val r: Report) : Result(); data class Err(val msg: String) : Result() }

    suspend fun fetch(app: SariApp): Result = withContext(Dispatchers.IO) {
        val loc = location(app) ?: return@withContext Result.Err(
            if (hasPermission(app)) "Konum alınamadı. Telefonun konum servisini (GPS) aç." else "Konum izni yok. Araçlar › Hava Durumu'ndan konum iznini ver.")
        val body = runCatching {
            app.http.newCall(Request.Builder().url(url(loc.first, loc.second)).header("User-Agent", "EROAI-Android").build()).execute()
                .use { if (it.isSuccessful) it.body?.string() else null }
        }.getOrNull() ?: return@withContext Result.Err("Hava durumu servisine ulaşılamadı. İnternet bağlantını kontrol et.")
        runCatching { Result.Ok(parse(body, placeName(app, loc.first, loc.second)).also { latest.value = it; latestAt = System.currentTimeMillis() }) }.getOrElse { Result.Err("Hava durumu okunamadı.") }
    }

    /** Yeni uyarilari bildirir (ayni gun ayni uyari bir kez). */
    suspend fun checkAlerts(app: SariApp, foreground: Boolean) {
        if (!app.settings.weatherAlerts) return
        val r = (fetch(app) as? Result.Ok)?.r ?: return
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val sent = app.settings.raw.getStringSet("wx_sent", emptySet())!!.filter { it.startsWith(day) }.toMutableSet()
        val fresh = r.alerts.filter { "$day|${it.key}" !in sent }
        if (fresh.isEmpty()) return
        fresh.forEachIndexed { i, a ->
            sent += "$day|${a.key}"
            Notifier.show(app, 7100 + i, "⚠️ ${a.title} · ${r.place}", a.detail)
            app.inbox.notify("hata", "⚠️ ${a.title}", "${r.place}: ${a.detail}", key = "wx-$day-${a.key}")
        }
        app.settings.raw.edit().putStringSet("wx_sent", sent).apply()
        if (app.settings.weatherVoice && (foreground || app.voice.active)) withContext(Dispatchers.Main) {
            app.voice.announce("Hava durumu uyarısı. ${r.place} için " + fresh.joinToString(" ") { "${it.title}. ${it.detail}" })
        }
    }

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<WeatherWorker>(1, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("eroai_weather", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class WeatherWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        val app = applicationContext as SariApp
        runCatching { Weather.checkAlerts(app, app.inForeground) }
        return androidx.work.ListenableWorker.Result.success()
    }
}
