package com.erhanyaman.sari.ui.rig

import kotlin.math.abs
import kotlin.math.sin

/**
 * Karakter animasyon motorunun "beyni": cizimden bagimsiz, saf mantik (birim testli).
 * Konusma metninden duygu, harften agiz sekli, zamana gore goz kirpma / jest / poz / balon karari verir.
 * Cizim tarafi (RigAvatar) her karede [frame] cagirir ve donen [Pose] degerlerini rig.json'daki
 * dugumlere uygular.
 */
object RigMood {
    const val NORMAL = "normal"; const val LAUGH = "laugh"; const val SURPRISE = "surprise"; const val ANGRY = "angry"
    const val SAD = "sad"; const val THINK = "think"; const val LOVE = "love"; const val CRAZY = "crazy"; const val WINK = "wink"

    /** Konusmanin son kismina bakarak duygu bulur (kucuk harf, Turkce harfler sadelesmis metin beklenir). */
    fun fromNormalized(n: String): String = when {
        Regex("ha ?ha ?ha|he ?he ?he|hah+a|kahkaha|hoho|gulmekten|komik").containsMatchIn(n) -> LAUGH
        Regex("\\boha\\b|\\bvay\\b|yok artik|allah allah|saka misin|inanilmaz|hayret|ne diyorsun").containsMatchIn(n) -> SURPRISE
        Regex("sinir|kizdim|bana bak|olmaz oyle|yeter artik|sabir|rezalet").containsMatchIn(n) -> ANGRY
        Regex("uzgun|uzuldum|maalesef|cok yazik|kotu haber|aglarim").containsMatchIn(n) -> SAD
        Regex("dusuneyim|dusunuyorum|hmm+|bakalim|acaba").containsMatchIn(n) -> THINK
        Regex("seni seviyorum|bayildim|cok guzel|harika|asik").containsMatchIn(n) -> LOVE
        Regex("cildir|deli|kafayi|zirzop|manyak").containsMatchIn(n) -> CRAZY
        Regex("\\bsir\\b|aramizda|goz kirp").containsMatchIn(n) -> WINK
        else -> NORMAL
    }

    /** Duygunun rig'de karsiligi yoksa siradaki yakin ifade. */
    val FALLBACK = mapOf(
        LAUGH to listOf("laugh", "biglaugh", "smile"),
        SURPRISE to listOf("surprise", "shock"),
        ANGRY to listOf("angry", "annoyed"),
        SAD to listOf("sad", "cry", "annoyed"),
        THINK to listOf("think", "smug"),
        LOVE to listOf("love", "smile"),
        CRAZY to listOf("crazy", "dizzy", "biglaugh"),
        WINK to listOf("wink", "smile"),
    )

    /** Harf -> agiz katmani: a (genis), e (gulumser), o (yuvarlak), s (kucuk), "" (kapali) */
    fun viseme(c: Char): String = when (c.lowercaseChar()) {
        'a' -> "a"; 'e', 'i', 'ı' -> "e"; 'o', 'ö', 'u', 'ü' -> "o"
        'm', 'b', 'p' -> ""
        'f', 'v', 'l', 't', 'd', 'n', 's', 'z', 'r', 'ş', 'ç', 'c', 'j', 'y', 'k', 'g', 'ğ', 'h' -> "s"
        else -> ""
    }
}

/** Bir karede dugumlere uygulanacak degerler. Acilar derece; kol acilari "disari" yonde pozitif. */
data class Pose(
    val head: String, val mouth: String, val blink: Boolean,
    val torso: Float, val headRot: Float, val armL: Float, val armR: Float, val handL: String, val handR: String,
    val bodyX: Float, val bodyY: Float, val legsX: Float,
    val pose: String?, val poseAlpha: Float, val bubble: String?, val bubbleK: Float,
    val gum: Int = 0, val gumK: Float = 0f,
)

class RigBrain(private val heads: Set<String>, private val hands: Set<String>, private val poses: List<String>,
               private val bubbles: Set<String>, private val gestures: List<String>, private val quirk: String, seed: Long = 7L) {
    private val rnd = java.util.Random(seed)
    private var mood = RigMood.NORMAL; private var moodUntil = 0L
    private var nextBlink = 1500L; private var blinkUntil = 0L
    private var gIdx = 0; private var gNext = 0L
    private var tgt = floatArrayOf(4f, 4f); private var cur = floatArrayOf(4f, 4f)
    private var hand = arrayOf("rest", "rest")
    private var lastSpeak = 0L
    private var pose: String? = null; private var poseStart = 0L; private var poseEnd = 0L; private var nextPose = 14000L
    private var bubble: String? = null; private var bubbleStart = 0L
    private var glance: String? = null; private var glanceUntil = 0L; private var nextGlance = 6000L
    private var quirkUntil = 0L; private var nextQuirk = 9000L; private var quirkKind = 0
    private var lastT = 0L
    private var textStart = 0L; private var textLen = 0
    private var gumStart = -1L; private var nextGum = 6000L

    fun headFor(m: String): String {
        if (m == RigMood.NORMAL) return "normal"
        return (RigMood.FALLBACK[m] ?: listOf(m)).firstOrNull { it in heads } ?: "normal"
    }

    private fun restHand() = if ("rest" in hands) "rest" else if ("fist" in hands) "fist" else "open"

    /**
     * @param t ms cinsinden zaman, @param level ses siddeti 0..1, @param speaking konusuyor mu,
     * @param spoken o anki cevap metni, @param norm metnin sadelestirilmis son kismi (duygu icin)
     */
    fun frame(t: Long, level: Float, speaking: Boolean, spoken: String, norm: String): Pose {
        val dt = (t - lastT).coerceIn(0L, 100L); lastT = t
        val sec = t / 1000f
        if (speaking) lastSpeak = t
        // Duygu
        val m = RigMood.fromNormalized(norm)
        if (speaking && m != RigMood.NORMAL && m != mood) { mood = m; moodUntil = t + 2600 }
        if (speaking && m != RigMood.NORMAL) moodUntil = maxOf(moodUntil, t + 600)
        if (t > moodUntil) mood = RigMood.NORMAL
        var head = headFor(mood)
        // Kisa bakislar (goz hareketi icin hazir ifadeler): bosta arada bir
        if (!speaking && mood == RigMood.NORMAL && t > nextGlance) {
            val opts = listOf("think", "smug", "wink", "look").filter { it in heads }
            if (opts.isNotEmpty()) { glance = opts[rnd.nextInt(opts.size)]; glanceUntil = t + 900 + rnd.nextInt(700) }
            nextGlance = t + 5000 + rnd.nextInt(6000)
        }
        if (glance != null && (t > glanceUntil || speaking)) glance = null
        if (glance != null && head == "normal") head = glance!!
        // Goz kirpma: 2,5-5,5 sn'de bir 130 ms; bazen cift
        if (t > nextBlink) { blinkUntil = t + 130; nextBlink = t + 2500 + rnd.nextInt(3000) + (if (rnd.nextInt(5) == 0) -2350 else 0) }
        val blink = t < blinkUntil && head == "normal"
        // Agiz: metin harf harf ilerler (~13 harf/sn); ses kisikken kapali
        if (!speaking) { textStart = t; textLen = spoken.length }
        val idx = (textLen + (t - textStart) * 13 / 1000).toInt().coerceAtMost(spoken.length - 1)
        val mouth = when {
            !speaking || level < 0.04f || head != "normal" -> ""
            idx >= 0 -> RigMood.viseme(spoken[idx]).let { if (it.isEmpty() && level > 0.14f) "s" else it }.let { if (it == "s" && level > 0.45f) "a" else it }
            else -> "a"
        }
        // Jestler: konusurken 0,9-1,6 sn'de bir yeni kol/el pozu
        if (speaking && t > gNext && gestures.isNotEmpty()) {
            val g = gestures[gIdx % gestures.size]; gIdx++
            val side = if (rnd.nextInt(3) == 0) 0 else 1 // cogunlukla sag el
            tgt[side] = when (g) { "point" -> 62f + rnd.nextInt(18); "open" -> 32f + rnd.nextInt(20); "fist" -> 48f; "victory", "ok", "thumb" -> 70f; else -> 25f + rnd.nextInt(30) }
            hand[side] = if (g in hands) g else "open"
            tgt[1 - side] = 6f + rnd.nextInt(10); hand[1 - side] = restHand()
            gNext = t + 900 + rnd.nextInt(700)
        }
        if (!speaking && t - lastSpeak > 700) { tgt[0] = 4f; tgt[1] = 4f; hand[0] = restHand(); hand[1] = restHand() }
        // Duyguya gore kollar
        when (mood) {
            RigMood.SURPRISE -> { tgt[0] = 38f; tgt[1] = 38f; hand[0] = pick("open"); hand[1] = pick("open") }
            RigMood.ANGRY -> { tgt[1] = 70f + sin(sec * 14f) * 12f; hand[1] = pick("point") }
            RigMood.LAUGH -> { tgt[0] = 14f; tgt[1] = 14f }
            else -> {}
        }
        val k = 1f - kotlin.math.exp(-dt / 110f)
        for (i in 0..1) cur[i] += (tgt[i] - cur[i]) * k
        // Bosta pozlar (karaktere ozel hareketler): konusma bittikten 12 sn sonra ve sonra arada bir
        if (pose == null && !speaking && poses.isNotEmpty() && t - lastSpeak > 9000 && t > nextPose) {
            pose = poses[rnd.nextInt(poses.size)]; poseStart = t; poseEnd = t + 4200
        }
        if (pose != null && (speaking || t > poseEnd + 350)) { if (speaking) poseEnd = minOf(poseEnd, t); if (t > poseEnd + 350) { pose = null; nextPose = t + 16000 + rnd.nextInt(14000) } }
        val pa = pose?.let { ((t - poseStart) / 350f).coerceIn(0f, 1f) * ((poseEnd + 350 - t) / 350f).coerceIn(0f, 1f) } ?: 0f
        // Balonlar
        if (bubble == null) {
            val b = when {
                speaking && mood == RigMood.SURPRISE -> "excl"
                speaking && spoken.trimEnd().endsWith("?") && idx >= spoken.length - 2 -> "q"
                speaking && mood == RigMood.THINK -> "idea"
                !speaking && t - lastSpeak > 4000 && rnd.nextInt(2400) == 0 -> "dots"
                else -> null
            }
            if (b != null && b in bubbles) { bubble = b; bubbleStart = t }
        }
        if (bubble != null && t - bubbleStart > 2200) bubble = null
        val bk = bubble?.let { val e = (t - bubbleStart) / 2200f; (if (e < 0.15f) e / 0.15f else if (e > 0.85f) (1f - e) / 0.15f else 1f) } ?: 0f
        // Govde: nefes, konusma, duygu sarsintisi
        val talk = if (speaking) level.coerceIn(0f, 1f) else 0f
        var torso = sin(sec * 0.9f) * 1.2f + talk * sin(sec * 3.1f) * 1.8f
        var headRot = sin(sec * 1.1f) * 2.5f + talk * sin(sec * 4.3f) * 4f
        var bx = 0f; var by = sin(sec * 1.7f) * 3f - abs(sin(sec * 7f)) * 7f * talk
        if (mood == RigMood.LAUGH) { bx += sin(sec * 38f) * 4f; headRot += sin(sec * 19f) * 4f }
        if (mood == RigMood.ANGRY) { headRot += sin(sec * 9f) * 3f; torso += 2f }
        if (mood == RigMood.SURPRISE) by -= 6f
        // Karakter ozellikleri
        if (t > nextQuirk && !speaking) { quirkKind = rnd.nextInt(3); quirkUntil = t + 1400; nextQuirk = t + 7000 + rnd.nextInt(9000) }
        val q = if (t < quirkUntil) 1f - abs((quirkUntil - t) / 700f - 1f) else 0f
        when (quirk) {
            "deli" -> {
                headRot += sin(sec * 2.3f) * 3f + (if (quirkKind == 0) q * sin(sec * 25f) * 14f else 0f)
                if (quirkKind == 1) by -= q * 40f                       // birden ziplar
                if (quirkKind == 2) { torso += q * sin(sec * 18f) * 6f; bx += q * sin(sec * 9f) * 10f } // kendi kendine dans
                if (t < quirkUntil && quirkKind == 0 && "crazy" in heads) head = "crazy"
            }
            "ogretmen" -> if (!speaking && quirkKind == 0 && q > 0f) { tgt[1] = 75f; hand[1] = pick("point") }
            "doktor" -> if (!speaking && quirkKind == 1 && q > 0f) headRot += sin(sec * 6f) * 5f * q
            "avukat" -> if (!speaking && quirkKind == 2 && q > 0f) { tgt[1] = 20f; hand[1] = pick("open") }
            "fm" -> if (!speaking) { headRot += sin(sec * 7.5f) * 2.5f; by += abs(sin(sec * 3.75f)) * -4f } // muzige uyar gibi bas sallar
        }
        // Sakiz balonu (DIL HOCASI): bosta arada bir sisirip patlatir
        var gum = 0; var gumK = 0f
        if (quirk == "ogretmen") {
            if (gumStart < 0 && !speaking && head == "normal" && t > nextGum && t - lastSpeak > 2500) gumStart = t
            if (gumStart >= 0) {
                val e = t - gumStart
                when {
                    speaking -> { gumStart = -1; nextGum = t + 9000 }
                    e < 1900 -> { gum = if (e < 500) 1 else if (e < 1000) 2 else 3; gumK = 0.6f + 0.4f * (e % 500) / 500f + (if (gum == 3) e.minus(1000) / 900f * 0.35f else 0f) }
                    e < 2150 -> { gum = 4; gumK = 1f }
                    else -> { gumStart = -1; nextGum = t + 9000 + rnd.nextInt(9000) }
                }
            }
        }
        return Pose(head, mouth, blink, torso, headRot, cur[0], cur[1], hand[0], hand[1], bx, by, sin(sec * 0.8f) * 3f,
            pose, pa, bubble, bk, gum, gumK)
    }

    private fun pick(h: String) = if (h in hands) h else restHand()

}
