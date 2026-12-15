package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Karakter bazli tarihli ilerleme kayitlari (sifreli). Or. Sporcu: kilo/olculer; Ogretmen: bitirilen konular. */
object Progress {
    data class Entry(val time: Long, val note: String, val values: Map<String, Double>)

    /** Karakterlere gore onerilen olcum alanlari (formda gosterilir). */
    val METRICS: Map<String, List<String>> = mapOf(
        "sporcu" to listOf("kilo", "bel", "kol", "bacak", "göğüs"),
        "diyetisyen" to listOf("kilo", "bel", "su (bardak)"),
        "ogretmen" to listOf("puan", "çalışma (saat)"),
        "lina" to listOf("yeni kelime", "çalışma (dk)"),
        "doktor" to listOf("tansiyon büyük", "tansiyon küçük", "şeker", "nabız"),
    )

    private fun key(chip: String) = "progress_$chip"

    fun parseValues(s: String): Map<String, Double> = s.split(',', ';', '\n').mapNotNull { part ->
        val kv = part.split('=', ':').map { it.trim() }
        if (kv.size != 2 || kv[0].isBlank()) null else kv[1].replace(',', '.').filter { it.isDigit() || it == '.' || it == '-' }.toDoubleOrNull()?.let { kv[0].lowercase(Locale("tr")) to it }
    }.toMap()

    fun encode(list: List<Entry>): String = JSONArray().apply {
        list.forEach { e -> put(JSONObject().put("t", e.time).put("n", e.note).put("v", JSONObject().apply { e.values.forEach { (k, v) -> put(k, v) } })) }
    }.toString()

    fun decode(s: String?): List<Entry> {
        if (s.isNullOrBlank()) return emptyList()
        return runCatching {
            val a = JSONArray(s)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val v = o.optJSONObject("v") ?: JSONObject()
                Entry(o.getLong("t"), o.optString("n"), v.keys().asSequence().associateWith { v.getDouble(it) })
            }
        }.getOrDefault(emptyList())
    }

    private fun month(t: Long) = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(t))
    private fun monthName(m: String) = runCatching { SimpleDateFormat("MMMM yyyy", Locale("tr")).format(SimpleDateFormat("yyyy-MM", Locale.US).parse(m)!!) }.getOrDefault(m)
    private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale("tr"), "%.1f", d)

    /** Her ay icin her olcumun o aydaki son degeri; son ay ile bir onceki ay arasindaki fark. */
    fun summary(list: List<Entry>): String {
        if (list.isEmpty()) return ""
        val sorted = list.sortedBy { it.time }
        val byMonth = sorted.groupBy { month(it.time) }.toSortedMap()
        val last = byMonth.mapValues { (_, es) -> es.fold(mutableMapOf<String, Double>()) { m, e -> m.putAll(e.values); m } }
        val months = last.keys.toList()
        val sb = StringBuilder()
        months.takeLast(6).forEach { m ->
            val vals = last.getValue(m)
            if (vals.isNotEmpty()) sb.append(monthName(m)).append(": ").append(vals.entries.joinToString(", ") { "${it.key} ${fmt(it.value)}" }).append('\n')
        }
        if (months.size >= 2) {
            val a = last.getValue(months[months.size - 2]); val b = last.getValue(months.last())
            val diff = b.keys.filter { it in a }.joinToString(", ") { k -> val d = b.getValue(k) - a.getValue(k); "${k} ${if (d >= 0) "+" else ""}${fmt(d)}" }
            if (diff.isNotBlank()) sb.append("Geçen aya göre değişim: ").append(diff).append('\n')
        }
        val notes = sorted.filter { it.note.isNotBlank() }.takeLast(8)
        if (notes.isNotEmpty()) sb.append("Son notlar:\n").append(notes.joinToString("\n") { "- " + SimpleDateFormat("d MMM", Locale("tr")).format(Date(it.time)) + ": " + it.note })
        return sb.toString().trim()
    }

    fun list(app: SariApp, chip: String): List<Entry> = decode(app.secure.get(key(chip)))

    fun add(app: SariApp, chip: String, note: String, values: Map<String, Double>, time: Long = System.currentTimeMillis()) {
        val l = (list(app, chip) + Entry(time, note.trim().take(400), values)).takeLast(500)
        app.secure.put(key(chip), encode(l))
    }

    fun remove(app: SariApp, chip: String, time: Long) = app.secure.put(key(chip), encode(list(app, chip).filterNot { it.time == time }))
    fun clear(app: SariApp, chip: String) = app.secure.delete(key(chip))
}
