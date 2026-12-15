package com.erhanyaman.sari.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Spor, kilo, su, ilac ve saglik notu takipleri (yalnizca bu telefonda). */
data class WeightEntry(val time: Long, val kg: Double)
data class Workout(val time: Long, val name: String, val detail: String)
data class Medicine(val id: Long, val name: String, val times: String, val note: String)
data class HealthNote(val id: Long, val time: Long, val kind: String, val text: String) // kind: not | hastalik

data class TrackerState(
    val weights: List<WeightEntry> = emptyList(),
    val targetKg: Double = 0.0,
    val startKg: Double = 0.0,
    val water: Map<String, Int> = emptyMap(), // gun -> bardak
    val waterGoal: Int = 8,
    val workouts: List<Workout> = emptyList(),
    val medicines: List<Medicine> = emptyList(),
    val notes: List<HealthNote> = emptyList(),
) {
    val currentKg: Double get() = weights.maxByOrNull { it.time }?.kg ?: startKg
    val progress: Float get() = if (startKg <= 0 || targetKg <= 0 || startKg == targetKg) 0f
        else ((startKg - currentKg) / (startKg - targetKg)).toFloat().coerceIn(0f, 1f)

    /** Bugun dahil art arda spor yapilan gun sayisi. */
    fun streak(now: Long = System.currentTimeMillis()): Int {
        val days = workouts.map { day(it.time) }.toSet()
        var n = 0
        var t = now
        if (day(t) !in days) t -= 86_400_000L // bugun henuz yapilmadiysa dunden say
        while (day(t) in days) { n++; t -= 86_400_000L }
        return n
    }

    fun waterToday(now: Long = System.currentTimeMillis()) = water[day(now)] ?: 0

    companion object {
        fun day(t: Long): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(t))

        fun toJson(s: TrackerState): String = JSONObject()
            .put("w", JSONArray().apply { s.weights.forEach { put(JSONObject().put("t", it.time).put("kg", it.kg)) } })
            .put("target", s.targetKg).put("start", s.startKg)
            .put("water", JSONObject().apply { s.water.forEach { (k, v) -> put(k, v) } }).put("waterGoal", s.waterGoal)
            .put("wo", JSONArray().apply { s.workouts.forEach { put(JSONObject().put("t", it.time).put("n", it.name).put("d", it.detail)) } })
            .put("med", JSONArray().apply { s.medicines.forEach { put(JSONObject().put("id", it.id).put("n", it.name).put("times", it.times).put("note", it.note)) } })
            .put("notes", JSONArray().apply { s.notes.forEach { put(JSONObject().put("id", it.id).put("t", it.time).put("k", it.kind).put("x", it.text)) } })
            .toString()

        fun fromJson(j: String): TrackerState = try {
            val o = JSONObject(j)
            fun arr(k: String) = o.optJSONArray(k) ?: JSONArray()
            TrackerState(
                weights = arr("w").let { a -> (0 until a.length()).map { WeightEntry(a.getJSONObject(it).getLong("t"), a.getJSONObject(it).getDouble("kg")) } },
                targetKg = o.optDouble("target", 0.0), startKg = o.optDouble("start", 0.0),
                water = o.optJSONObject("water")?.let { w -> w.keys().asSequence().associateWith { w.getInt(it) } } ?: emptyMap(),
                waterGoal = o.optInt("waterGoal", 8),
                workouts = arr("wo").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { x -> Workout(x.getLong("t"), x.getString("n"), x.optString("d")) } } },
                medicines = arr("med").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { x -> Medicine(x.getLong("id"), x.getString("n"), x.optString("times"), x.optString("note")) } } },
                notes = arr("notes").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { x -> HealthNote(x.getLong("id"), x.getLong("t"), x.optString("k"), x.optString("x")) } } },
            )
        } catch (e: Exception) { TrackerState() }
    }
}

class Trackers(context: Context) {
    private val p = context.getSharedPreferences("erhanai_takip", Context.MODE_PRIVATE)
    private val _s = MutableStateFlow(TrackerState.fromJson(p.getString("s", "") ?: ""))
    val state: StateFlow<TrackerState> = _s

    fun update(f: (TrackerState) -> TrackerState) {
        val n = f(_s.value)
        _s.value = n
        p.edit().putString("s", TrackerState.toJson(n)).apply()
    }

    fun addWeight(kg: Double) = update { s -> s.copy(weights = s.weights + WeightEntry(System.currentTimeMillis(), kg), startKg = if (s.startKg <= 0) kg else s.startKg) }
    fun setGoal(start: Double, target: Double) = update { it.copy(startKg = start, targetKg = target) }
    fun water(delta: Int) = update { s -> val d = TrackerState.day(System.currentTimeMillis()); s.copy(water = s.water + (d to ((s.water[d] ?: 0) + delta).coerceAtLeast(0))) }
    fun setWaterGoal(n: Int) = update { it.copy(waterGoal = n.coerceIn(1, 30)) }
    fun addWorkout(name: String, detail: String) = update { it.copy(workouts = it.workouts + Workout(System.currentTimeMillis(), name, detail)) }
    fun addMedicine(name: String, times: String, note: String): Medicine {
        val m = Medicine(System.currentTimeMillis(), name, times, note)
        update { it.copy(medicines = it.medicines + m) }
        return m
    }
    fun removeMedicine(id: Long) = update { s -> s.copy(medicines = s.medicines.filter { it.id != id }) }
    fun addNote(kind: String, text: String) = update { it.copy(notes = it.notes + HealthNote(System.currentTimeMillis(), System.currentTimeMillis(), kind, text)) }
    fun removeNote(id: Long) = update { s -> s.copy(notes = s.notes.filter { it.id != id }) }

    /** Yapay zekaya baglam olarak verilecek kisa ozet (kullanici izniyle). */
    fun summary(): String {
        val s = _s.value
        return buildString {
            if (s.currentKg > 0) append("Kilo ${s.currentKg} kg, hedef ${s.targetKg} kg. ")
            append("Bugün su: ${s.waterToday()}/${s.waterGoal} bardak. ")
            if (s.workouts.isNotEmpty()) append("Son antrenmanlar: " + s.workouts.takeLast(5).joinToString("; ") { it.name + " " + it.detail } + ". ")
            append("Spor serisi: ${s.streak()} gün.")
        }
    }
}
