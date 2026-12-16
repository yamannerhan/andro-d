package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.util.Calendar

/**
 * Mevsim / ozel gun modu: yonetici config.json'da "season" ile secer.
 * mode: auto (tarihe gore), kapali, kis, ilkbahar, yaz, sonbahar, yilbasi, bayram.
 * hats: yilbasinda karakterlerin basina Noel Baba sapkasi. text: ust seritte kutlama yazisi.
 */
object Season {
    data class State(val kind: String, val hats: Boolean, val text: String, val color: Long = 0xFFFFFFFF, val size: Int = 15)
    val MODES = listOf("auto", "kapali", "kis", "ilkbahar", "yaz", "sonbahar", "yilbasi", "bayram")
    val state = MutableStateFlow(State("kapali", false, ""))

    fun parse(json: String?, cal: Calendar = Calendar.getInstance()): State = runCatching {
        val o = JSONObject(json?.ifBlank { "{}" } ?: "{}").optJSONObject("season")
        val mode = o?.optString("mode", "auto")?.takeIf { it in MODES } ?: "auto"
        val kind = if (mode == "auto") byDate(cal) else mode
        // Sapkalar yonetici kapatana kadar kalir (mevsim modundan bagimsiz); ayar yoksa yilbasinda acik
        val hats = if (o?.has("hats") == true) o.optBoolean("hats") else kind == "yilbasi"
        val color = runCatching { java.lang.Long.parseLong(o?.optString("color").orEmpty().removePrefix("#").let { if (it.length == 6) "FF$it" else it }, 16) }.getOrNull() ?: 0xFFFFFFFF
        State(kind, hats && kind != "kapali", o?.optString("text").orEmpty().take(80), color, (o?.optInt("size", 15) ?: 15).coerceIn(10, 30))
    }.getOrDefault(State(byDate(cal), byDate(cal) == "yilbasi", ""))

    /** Tarihe gore: 15 Aralik - 7 Ocak yilbasi; sonra mevsimler. */
    fun byDate(cal: Calendar): String {
        val m = cal.get(Calendar.MONTH) + 1; val d = cal.get(Calendar.DAY_OF_MONTH)
        return when {
            (m == 12 && d >= 15) || (m == 1 && d <= 7) -> "yilbasi"
            m == 12 || m <= 2 -> "kis"
            m <= 5 -> "ilkbahar"
            m <= 8 -> "yaz"
            else -> "sonbahar"
        }
    }

    fun load(app: SariApp) { state.value = parse(app.settings.storeConfig) }
}
