package com.erhanyaman.sari.command

import java.util.Locale

/** Turkce metin normallestirme ve benzerlik olcumu (saf Kotlin, birim testli). */
object TurkishText {
    private val TR = Locale("tr", "TR")
    private val map = mapOf('ç' to 'c', 'ğ' to 'g', 'ı' to 'i', 'ö' to 'o', 'ş' to 's', 'ü' to 'u', 'â' to 'a', 'î' to 'i', 'û' to 'u', 'i' to 'i')

    /** "YouTube'u AÇ!" -> "youtube ac" (kesme isaretinden sonraki ek atilir). */
    fun normalize(s: String): String {
        val noSuffix = s.replace(Regex("['’`´][\\p{L}]+"), "")
        val lower = noSuffix.lowercase(TR).replace("i̇", "i")
        val sb = StringBuilder()
        for (ch in lower) {
            val c = map[ch] ?: ch
            sb.append(if (c.isLetterOrDigit()) c else ' ')
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun words(s: String): List<String> = normalize(s).split(' ').filter { it.isNotEmpty() }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    fun ratio(a: String, b: String): Double {
        val m = maxOf(a.length, b.length)
        return if (m == 0) 1.0 else 1.0 - levenshtein(a, b).toDouble() / m
    }

    /**
     * Sorgu ile aday ad arasindaki benzerlik 0..1.
     * Turkce ekleri tolere eder: "gruba", "youtubeu", "ahmete" gibi.
     */
    fun similarity(query: String, candidate: String): Double {
        val q = normalize(query)
        val c = normalize(candidate)
        if (q.isEmpty() || c.isEmpty()) return 0.0
        if (q == c) return 1.0
        val qc = q.replace(" ", "")
        val cc = c.replace(" ", "")
        if (qc == cc) return 0.99
        // Ek toleransi: aday + en fazla 4 harf ek
        if (qc.startsWith(cc) && qc.length - cc.length <= 4 && cc.length >= 2) return 0.95 - 0.01 * (qc.length - cc.length)
        val qw = q.split(' ')
        val cw = c.split(' ')
        // tum aday kelimeleri sorguda (ekli) geciyorsa
        val allIn = cw.all { w -> qw.any { it == w || (it.startsWith(w) && it.length - w.length <= 4 && w.length >= 2) } }
        if (allIn) return 0.9 - 0.02 * (qw.size - cw.size).coerceAtLeast(0).coerceAtMost(10)
        // sorgu, adin bir parcasi ("Ahmet" -> "Ahmet Yilmaz"): guclu ama tam degil; ayni ilk ada sahip kisiler belirsiz kalir
        val qIn = qw.all { w -> w.length >= 3 && cw.any { it == w || (w.startsWith(it) && w.length - it.length <= 4 && it.length >= 3) } }
        if (qIn) return 0.82
        val r = ratio(qc, cc)
        // kelime bazli kismi eslesme
        val common = cw.count { w -> qw.any { ratio(it, w) >= 0.8 } }
        val partial = if (cw.isNotEmpty()) 0.75 * common / cw.size else 0.0
        return maxOf(r * 0.9, partial)
    }
}

/** Adaylar arasindan secim; birden fazla guclu eslesmede otomatik secim YAPILMAZ. */
object Matcher {
    data class Candidate<T>(val item: T, val names: List<String>, val label: String)
    data class Scored<T>(val candidate: Candidate<T>, val score: Double)

    sealed class Result<out T> {
        data class Single<T>(val item: T, val label: String, val score: Double) : Result<T>()
        data class Ambiguous<T>(val options: List<Scored<T>>) : Result<T>()
        object None : Result<Nothing>()
    }

    const val STRONG = 0.78
    const val GAP = 0.08

    fun <T> best(query: String, cands: List<Candidate<T>>): Result<T> {
        val scored = cands.map { c -> Scored(c, c.names.filter { it.isNotBlank() }.maxOfOrNull { TurkishText.similarity(query, it) } ?: 0.0) }
            .filter { it.score >= 0.6 }
            .sortedByDescending { it.score }
        if (scored.isEmpty()) return Result.None
        val top = scored[0]
        val strong = scored.filter { it.score >= STRONG }
        if (top.score >= STRONG && (strong.size == 1 || top.score - strong[1].score >= GAP)) {
            return Result.Single(top.candidate.item, top.candidate.label, top.score)
        }
        if (strong.size > 1) return Result.Ambiguous(strong.take(5))
        return Result.Ambiguous(scored.take(3))
    }
}
