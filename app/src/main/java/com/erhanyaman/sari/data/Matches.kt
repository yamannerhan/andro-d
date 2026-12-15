package com.erhanyaman.sari.data

import android.content.Context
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Canli mac sonuclari (ESPN'in herkese acik skor servisi, anahtarsiz). Favori maclar ana ekranda sirayla gosterilir;
 * favori macta gol olunca gol sesi + bildirim + sesli duyuru yapilir.
 */
object Matches {
    data class League(val id: String, val name: String)
    data class Goal(val side: Int, val minute: String, val scorer: String)
    data class Match(
        val league: String, val id: String, val home: String, val away: String, val hs: Int, val aws: Int,
        val state: String, val clock: String, val detail: String, val timeMs: Long, val homeLogo: String, val awayLogo: String, val goals: List<Goal>, val day: String = "",
    ) {
        val key get() = "$league|$id"
        val live get() = state == "in"
        val score get() = "$hs-$aws"
        fun statusText(): String = when (state) {
            "pre" -> SimpleDateFormat("HH:mm", Locale("tr")).format(Date(timeMs))
            "post" -> "MS"
            else -> when {
                detail.contains("half", true) && detail.contains("time", true) -> "İY"
                clock.isNotBlank() -> clock
                else -> "Canlı"
            }
        }
        fun line(): String = if (state == "pre") "$home - $away ${statusText()}" else "$home $hs-$aws $away (${statusText()})"
    }
    data class GoalEvent(val match: Match, val side: Int, val scorer: String, val minute: String, val at: Long)

    val LEAGUES = listOf(
        League("tur.1", "Süper Lig"), League("tur.2", "1. Lig"), League("tur.cup", "Türkiye Kupası"),
        League("uefa.champions", "Şampiyonlar Ligi"), League("uefa.europa", "Avrupa Ligi"), League("uefa.europa.conf", "Konferans Ligi"),
        League("eng.1", "Premier Lig"), League("esp.1", "La Liga"), League("ita.1", "Serie A"), League("ger.1", "Bundesliga"), League("fra.1", "Ligue 1"),
        League("fifa.world", "Dünya Kupası"), League("uefa.nations", "Uluslar Ligi"), League("fifa.friendly", "Hazırlık Maçları"),
    )
    fun leagueName(id: String) = LEAGUES.firstOrNull { it.id == id }?.name ?: id

    val favMatches = MutableStateFlow<List<Match>>(emptyList())
    val lastGoal = MutableStateFlow<GoalEvent?>(null)
    private var job: Job? = null

    fun dayKey(offsetDays: Int = 0): String {
        val f = SimpleDateFormat("yyyyMMdd", Locale.US); f.timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        return f.format(Date(System.currentTimeMillis() + offsetDays * 86_400_000L))
    }

    fun parse(league: String, json: String): List<Match> {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val ev = JSONObject(json).optJSONArray("events") ?: return emptyList()
        return (0 until ev.length()).mapNotNull { i ->
            runCatching {
                val e = ev.getJSONObject(i)
                val comp = e.getJSONArray("competitions").getJSONObject(0)
                val cs = comp.getJSONArray("competitors")
                var home: JSONObject? = null; var away: JSONObject? = null
                for (k in 0 until cs.length()) { val c = cs.getJSONObject(k); if (c.optString("homeAway") == "home") home = c else away = c }
                val h = home ?: cs.getJSONObject(0); val a = away ?: cs.getJSONObject(1)
                val st = (comp.optJSONObject("status") ?: e.optJSONObject("status"))!!
                val type = st.getJSONObject("type")
                val homeId = h.getJSONObject("team").optString("id")
                val details = comp.optJSONArray("details")
                val goals = if (details == null) emptyList() else (0 until details.length()).mapNotNull { d ->
                    val g = details.getJSONObject(d)
                    if (!g.optBoolean("scoringPlay", g.optJSONObject("type")?.optString("text").orEmpty().contains("Goal", true))) null
                    else Goal(if (g.optJSONObject("team")?.optString("id") == homeId) 0 else 1, g.optJSONObject("clock")?.optString("displayValue").orEmpty(),
                        g.optJSONArray("athletesInvolved")?.optJSONObject(0)?.optString("displayName").orEmpty())
                }
                fun name(c: JSONObject) = c.getJSONObject("team").let { t -> t.optString("shortDisplayName").ifBlank { t.optString("displayName") } }
                Match(league, e.getString("id"), name(h), name(a), h.optString("score", "0").toIntOrNull() ?: 0, a.optString("score", "0").toIntOrNull() ?: 0,
                    type.optString("state"), st.optString("displayClock").let { if (it == "0'" || it == "0:00") "" else it }, type.optString("shortDetail"),
                    runCatching { iso.parse(e.getString("date"))!!.time }.getOrDefault(0L),
                    h.getJSONObject("team").optString("logo"), a.getJSONObject("team").optString("logo"), goals)
            }.getOrNull()
        }
    }

    suspend fun fetch(app: SariApp, league: String, day: String = dayKey()): List<Match>? = withContext(Dispatchers.IO) {
        runCatching {
            app.http.newCall(Request.Builder().url("https://site.api.espn.com/apis/site/v2/sports/soccer/$league/scoreboard?dates=$day&lang=tr").build()).execute()
                .use { if (it.isSuccessful) parse(league, it.body!!.string()).map { m -> m.copy(day = day) } else null }
        }.getOrNull()
    }

    // ---- Favoriler
    fun favorites(app: SariApp): Set<String> = app.settings.raw.getStringSet("match_favs", emptySet())!!.toSet()
    fun isFav(app: SariApp, m: Match) = m.key in favorites(app)
    fun toggleFav(app: SariApp, m: Match) {
        val f = favorites(app).toMutableSet()
        if (!f.remove(m.key)) f += m.key
        app.settings.raw.edit().putStringSet("match_favs", f).apply()
        val cur = favMatches.value.filter { it.key in f }.toMutableList()
        if (m.key in f && cur.none { it.key == m.key }) cur += m
        favMatches.value = cur.sortedBy { it.timeMs }
        rememberScore(app, m)
        if (m.day.isNotBlank()) app.settings.raw.edit().putString("md_${m.key}", m.day).apply()
        start(app)
    }

    private fun rememberScore(app: SariApp, m: Match) = app.settings.raw.edit().putString("ms_${m.key}", m.score).apply()

    /** Skor artisi = gol. Saf fonksiyon (test icin). */
    fun goalsBetween(old: String?, m: Match): List<Int> {
        val (oh, oa) = old?.split('-')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { it[0] to it[1] } ?: return emptyList()
        return List((m.hs - oh).coerceAtLeast(0)) { 0 } + List((m.aws - oa).coerceAtLeast(0)) { 1 }
    }

    /** Favorileri yeniler, gol varsa haber verir. Donus: canli mac var mi. */
    suspend fun tick(app: SariApp): Boolean {
        val favs = favorites(app)
        if (favs.isEmpty()) { favMatches.value = emptyList(); return false }
        val pairs = favs.flatMap { k ->
            val d = app.settings.raw.getString("md_$k", null)
            if (d != null) listOf(k.substringBefore('|') to d) else listOf(-1, 0, 1).map { k.substringBefore('|') to dayKey(it) }
        }.toSet()
        val found = ArrayList<Match>()
        for ((lg, d) in pairs) fetch(app, lg, d)?.let { l -> found += l.filter { it.key in favs } }
        found.forEach { if (it.day.isNotBlank()) app.settings.raw.edit().putString("md_${it.key}", it.day).apply() }
        val fresh = found.distinctBy { it.key }.sortedBy { it.timeMs }
        if (fresh.isNotEmpty() || favMatches.value.isEmpty()) favMatches.value = fresh
        for (m in fresh) {
            val old = app.settings.raw.getString("ms_${m.key}", null)
            val sides = goalsBetween(old, m)
            rememberScore(app, m)
            sides.forEachIndexed { i, side ->
                val g = m.goals.filter { it.side == side }.lastOrNull()
                announce(app, GoalEvent(m, side, g?.scorer.orEmpty(), g?.minute ?: m.clock, System.currentTimeMillis() + i))
            }
        }
        // 2 gunden eski biten favorileri temizle
        val stale = fresh.filter { it.state == "post" && System.currentTimeMillis() - it.timeMs > 2 * 86_400_000L }.map { it.key }.toSet()
        if (stale.isNotEmpty()) app.settings.raw.edit().putStringSet("match_favs", favs - stale).apply()
        return fresh.any { it.live || (it.state == "pre" && it.timeMs - System.currentTimeMillis() < 15 * 60_000L) }
    }

    private suspend fun announce(app: SariApp, g: GoalEvent) = withContext(Dispatchers.Main) {
        val m = g.match
        val team = if (g.side == 0) m.home else m.away
        lastGoal.value = g
        if (app.settings.raw.getBoolean("goal_sound", true)) app.clips.play("gol")
        val who = if (g.scorer.isNotBlank()) " Golü atan ${g.scorer}." else ""
        val min = g.minute.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val text = "GOOOL! $team attı! ${m.home} ${m.hs}-${m.aws} ${m.away}$min.$who"
        Notifier.show(app, 7300 + (m.id.hashCode() and 0xff), "⚽ GOL! $team", "${m.home} ${m.hs}-${m.aws} ${m.away}$min.$who")
        app.inbox.notify("tamam", "⚽ GOL! $team", "${m.home} ${m.hs}-${m.aws} ${m.away}$min.$who", key = "goal-${m.key}-${m.score}")
        if (app.settings.raw.getBoolean("goal_voice", true)) {
            if (app.voice.active) app.voice.sayNotice(text)
            else if (app.inForeground) { delay(4200); app.voice.announce(text) }
        }
    }

    /** Uygulama calistigi surece favori maclari izler: canli macta 20 sn, yoksa 3 dk arayla. */
    fun start(app: SariApp) {
        if (job?.isActive == true) return
        job = app.scope.launch {
            while (isActive) {
                val live = runCatching { tick(app) }.getOrDefault(false)
                if (favorites(app).isEmpty()) { job = null; return@launch }
                delay(if (live) 20_000L else 180_000L)
            }
        }
    }

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<MatchWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("eroai_matches", ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

class MatchWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        val app = applicationContext as SariApp
        runCatching { Matches.tick(app) }
        Matches.start(app)
        return androidx.work.ListenableWorker.Result.success()
    }
}
