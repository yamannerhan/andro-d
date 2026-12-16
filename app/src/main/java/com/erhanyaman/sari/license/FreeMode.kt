package com.erhanyaman.sari.license

import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

/**
 * Yoneticinin "lisans serbest modu" (Android tarafi): licenses.json "mode.android" = {serbest, until(ms)}.
 * Serbestken herkes Premium'u lisanssiz kullanir; until dolunca (cevrimdisi olsa bile) kendiliginden kapanir
 * ve lisans istenir. Ozel ve kilitli karakterler bu moddan etkilenmez.
 */
object FreeMode {
    data class State(val serbest: Boolean = false, val until: Long = 0L) {
        fun active(now: Long = System.currentTimeMillis()) = serbest && (until <= 0L || now < until)
    }
    val state = MutableStateFlow(State())
    private var prefs: android.content.SharedPreferences? = null

    fun init(ctx: android.content.Context) {
        prefs = ctx.getSharedPreferences("free_mode", 0)
        state.value = State(prefs!!.getBoolean("serbest", false), prefs!!.getLong("until", 0L))
    }

    fun parse(licensesJson: String): State? = runCatching {
        val m = JSONObject(licensesJson).optJSONObject("mode") ?: return State()
        val a = m.optJSONObject("android") ?: return State()
        State(a.optBoolean("serbest"), a.optLong("until"))
    }.getOrNull()

    fun update(licensesJson: String) {
        val s = parse(licensesJson) ?: return
        state.value = s
        prefs?.edit()?.putBoolean("serbest", s.serbest)?.putLong("until", s.until)?.apply()
    }

    val active: Boolean get() = state.value.active()
}
