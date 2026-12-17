package com.erhanyaman.sari.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.sin

/**
 * DAYI: kullanicinin verdigi parcalardan kurulan hareketli tam boy avatar.
 * Agiz, karakterin o an soyledigi kelimelere (harf → agiz sekli) ve ses siddetine gore oynar;
 * gozler kendiliginden kirpar; duygu (kizgin / gulme / saskin / gegirme) konusmanin icerigine gore
 * kaslara, gozlere, ellere ve govde durusuna yansir. Tum yerlesim 620x860 birimlik bir sahneye gore.
 */
object DayiMood {
    const val NORMAL = 0; const val KIZGIN = 1; const val GULME = 2; const val SASKIN = 3; const val GEGIRME = 4

    fun fromText(t: String): Int {
        val n = com.erhanyaman.sari.command.TurkishText.normalize(t.takeLast(80))
        return when {
            Regex("ha ?ha ?ha|he ?he ?he|hah+a|kahkaha|boho|hoho").containsMatchIn(n) -> GULME
            Regex("\\bge[gğ]ir|\\bboo+\\b|\\bhoo+t|\\bbuu+rp").containsMatchIn(n) -> GEGIRME
            Regex("\\boha\\b|\\bvay\\b|yok artik|allah allah|saka misin|ne oluyor|hadi canim").containsMatchIn(n) -> SASKIN
            Regex("\\bulan\\b|\\blan\\b|bana bak|sinir|agzini topla|yuru git|manyak|kafayi mi|cildir|deli etme|sabir").containsMatchIn(n) -> KIZGIN
            else -> NORMAL
        }
    }

    /** Harf → agiz sekli: kapali, a, e, o, u, m, f, l */
    fun viseme(c: Char): String = when (c.lowercaseChar()) {
        'a' -> "m_a"; 'e', 'i', 'ı' -> "m_e"; 'o', 'ö' -> "m_o"; 'u', 'ü' -> "m_u"
        'm', 'b', 'p' -> "m_m"; 'f', 'v' -> "m_f"
        'l', 't', 'd', 'n', 's', 'z', 'r', 'ş', 'ç', 'c', 'j', 'y', 'k', 'g', 'ğ', 'h' -> "m_l"
        else -> "m_kapali"
    }
}

private val PARTS = listOf(
    "head", "torso", "sleevel", "sleever", "forel", "forer", "handopen", "handpoint", "handfist", "thighl", "thighr", "shinl", "shinr", "shoel", "shoer",
    "m_kapali", "m_a", "m_e", "m_o", "m_u", "m_m", "m_f", "m_l",
    "eyel_acik", "eyer_acik", "eyes_yari", "eyel_kapali", "eyer_kapali", "eyes_kizgin", "eyel_saskin", "eyer_saskin",
    "kas_normal", "kas_kizgin", "kasl_saskin", "kasr_saskin", "kas_uzgun", "ifade_gulme", "ifade_gegirme", "ifade_kizgin",
)

@Composable
private fun rememberDayiParts(): Map<String, ImageBitmap> {
    val ctx = LocalContext.current
    return remember {
        PARTS.associateWith { name ->
            val id = ctx.resources.getIdentifier("dayi_$name", "drawable", ctx.packageName)
            android.graphics.BitmapFactory.decodeResource(ctx.resources, id).asImageBitmap()
        }
    }
}

/**
 * @param level konusma ses siddeti 0..1
 * @param speaking karakter konusuyor mu
 * @param spoken karakterin su anki cevabinin yazisi (agiz ve duygu icin)
 */
@Composable
fun DayiAvatar(level: Float, speaking: Boolean, spoken: String, modifier: Modifier = Modifier) {
    val p = rememberDayiParts()
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { now = it / 1_000_000L } }
    // Duygu: metne gore, 2,5 sn tutulur
    val moodState = remember { longArrayOf(0L, 0L) } // [mood, until]
    val newMood = DayiMood.fromText(spoken)
    if (newMood != DayiMood.NORMAL && speaking) { moodState[0] = newMood.toLong(); moodState[1] = now + 2500 }
    val mood = if (now < moodState[1]) moodState[0].toInt() else DayiMood.NORMAL
    // Agiz: konusurken metindeki harfler saniyede ~13 harf hizinda ilerler; ses kisikken agiz kapanir
    val spokeStart = remember { longArrayOf(0L, 0L) } // [start time, text length at start]
    if (!speaking) { spokeStart[0] = now; spokeStart[1] = spoken.length.toLong() }
    val idx = (spokeStart[1] + (now - spokeStart[0]) * 13 / 1000).toInt().coerceAtMost(spoken.length - 1)
    val mouth = when {
        !speaking || level < 0.04f -> if (mood == DayiMood.SASKIN) "m_o" else "m_kapali"
        idx >= 0 -> DayiMood.viseme(spoken[idx]).let { if (it == "m_kapali" && level > 0.12f) "m_e" else it }
        else -> "m_a"
    }
    // Goz kirpma: 3-5 sn'de bir 140 ms
    val blink = (now % 4300L) < 140L || (now % 9700L) in 300L..420L

    Canvas(modifier) {
        val s = minOf(size.width / 620f, size.height / 860f)
        val ox = (size.width - 620f * s) / 2f; val oy = (size.height - 860f * s) / 2f
        val t = now / 1000f
        translate(ox, oy) {
            scale(s, s, Offset.Zero) {
                drawRig(p, t, level, speaking, mood, mouth, blink)
            }
        }
    }
}

private fun DrawScope.img(b: ImageBitmap?, cx: Float, cy: Float, k: Float = 1f) {
    b ?: return
    val w = b.width * k; val h = b.height * k
    drawImage(b, dstOffset = IntOffset((cx - w / 2).toInt(), (cy - h / 2).toInt()), dstSize = IntSize(w.toInt(), h.toInt()))
}

private fun DrawScope.drawRig(p: Map<String, ImageBitmap>, t: Float, level: Float, speaking: Boolean, mood: Int, mouth: String, blink: Boolean) {
    val cx = 310f
    val breath = sin(t * 1.7f) * 4f
    val talk = if (speaking) level else 0f
    val laughShake = if (mood == DayiMood.GULME) sin(t * 38f) * 5f else 0f
    val lean = if (mood == DayiMood.KIZGIN) 1.035f else 1f
    val bounce = if (speaking) abs(sin(t * 7f)) * 6f * talk.coerceIn(0f, 1f) else 0f

    // --- Bacaklar ve ayaklar (sabit, hafif agirlik degistirme)
    val shift = sin(t * 0.8f) * 3f
    img(p["shoel"], cx - 70 + shift, 800f); img(p["shoer"], cx + 70 + shift, 800f)
    img(p["shinl"], cx - 62 + shift, 735f); img(p["shinr"], cx + 62 + shift, 735f)
    img(p["thighl"], cx - 62 + shift * 0.7f, 650f); img(p["thighr"], cx + 62 + shift * 0.7f, 650f)

    // --- Ust govde (nefes, gulerken titreme, kizginken one egilme)
    val by = breath - bounce
    scale(lean, lean, Offset(cx, 640f)) {
        translate(laughShake, by) {
            // Kol pozlari (omuz ve dirsek acilari, el sekli)
            val g = (t * 0.85f).toInt() // konusurken jest degistirme ritmi
            // Acilar: pozitif = disari/yukari (omuz), dirsekte negatif = on kol iceri kivrilir
            val (lA, lF, lHand) = when {
                mood == DayiMood.KIZGIN -> Triple(10f, -20f, "handfist")              // eli belinde
                mood == DayiMood.SASKIN -> Triple(18f, 10f, "handopen")              // eller iki yana
                mood == DayiMood.GULME -> Triple(-5f, -40f, "handopen")              // karnini tutar
                speaking && g % 3 == 1 -> Triple(20f, -35f, "handopen")
                else -> Triple(3f + sin(t * 1.3f) * 3f, 0f, "handopen")
            }
            val (rA, rF, rHand) = when {
                mood == DayiMood.KIZGIN -> Triple(30f, -45f + sin(t * 14f) * 10f, "handpoint") // parmak sallar
                mood == DayiMood.SASKIN -> Triple(18f, 10f, "handopen")
                mood == DayiMood.GULME -> Triple(-5f, -40f, "handfist")
                speaking && g % 3 != 2 -> Triple(18f + sin(t * 5f) * 5f, -45f + sin(t * 6f) * 12f, "handpoint")
                else -> Triple(3f + sin(t * 1.3f) * 3f, 0f, "handfist")
            }
            img(p["torso"], cx, 470f)
            // On kol + el govdenin onunde, kol ust parcasi (yen) en ustte: dirsek eklemi yenin icinde kalir, ayrik gorunmez
            arm(p, cx - 150f, 372f, lA, lF, lHand, left = true)
            arm(p, cx + 150f, 372f, rA, rF, rHand, left = false)
            sleeve(p, cx - 150f, 372f, lA, left = true)
            sleeve(p, cx + 150f, 372f, rA, left = false)

            // --- Bas (konusurken sallanir, saskinken geri ceker)
            val tilt = sin(t * 1.1f) * 3f + (if (speaking) sin(t * 4.3f) * 4f * talk else 0f) + (if (mood == DayiMood.KIZGIN) sin(t * 9f) * 3f else 0f)
            val back = if (mood == DayiMood.SASKIN) -8f else 0f
            rotate(tilt, Offset(cx, 330f)) {
                translate(0f, back) {
                    when (mood) {
                        DayiMood.GULME -> img(p["ifade_gulme"], cx + 4, 228f, 0.95f)
                        DayiMood.GEGIRME -> img(p["ifade_gegirme"], cx + 4, 228f, 0.95f)
                        DayiMood.KIZGIN -> if (speaking && level > 0.08f) img(p["ifade_kizgin"], cx + 2, 226f, 0.95f) else face(p, cx, mood, mouth, blink)
                        else -> face(p, cx, mood, mouth, blink)
                    }
                }
            }
        }
    }
}

private fun DrawScope.face(p: Map<String, ImageBitmap>, cx: Float, mood: Int, mouth: String, blink: Boolean) {
    val hx = cx - 145.5f; val hy = 230f - 162f // bas sprite'inin sol ust kosesi (291x324)
    img(p["head"], cx, 230f)
    // Kaslar
    when (mood) {
        DayiMood.KIZGIN -> img(p["kas_kizgin"], hx + 150, hy + 140)
        DayiMood.SASKIN -> { img(p["kasl_saskin"], hx + 95, hy + 118); img(p["kasr_saskin"], hx + 205, hy + 118) }
        else -> img(p["kas_normal"], hx + 150, hy + 136)
    }
    // Gozler
    when {
        blink -> { img(p["eyel_kapali"], hx + 105, hy + 164); img(p["eyer_kapali"], hx + 200, hy + 164) }
        mood == DayiMood.KIZGIN -> img(p["eyes_kizgin"], hx + 152, hy + 164)
        mood == DayiMood.SASKIN -> { img(p["eyel_saskin"], hx + 104, hy + 162); img(p["eyer_saskin"], hx + 200, hy + 162) }
        else -> { img(p["eyel_acik"], hx + 105, hy + 162); img(p["eyer_acik"], hx + 200, hy + 162) }
    }
    img(p[mouth], hx + 165, hy + 242, 0.92f)
}

/** Kol ust parcasi (yen) omuzla birlikte doner. */
private fun DrawScope.sleeve(p: Map<String, ImageBitmap>, sx: Float, sy: Float, shoulder: Float, left: Boolean) {
    val sgn = if (left) -1f else 1f
    rotate(shoulder * sgn * -1f, Offset(sx, sy)) { img(p[if (left) "sleevel" else "sleever"], sx, sy + 48f) }
}

/** Omuzdan donen kol: on kolun ust ucu (manset) yenin agzina girer, el bilekten on kolun altina takilir; hepsi tek parca doner. */
private fun DrawScope.arm(p: Map<String, ImageBitmap>, sx: Float, sy: Float, shoulder: Float, elbow: Float, hand: String, left: Boolean) {
    val sgn = if (left) -1f else 1f
    rotate(shoulder * sgn * -1f, Offset(sx, sy)) {
        val ex = sx + sgn * 12f; val ey = sy + 92f // dirsek: yenin agzinda
        rotate(elbow * sgn * -1f, Offset(ex, ey)) {
            val (ox, oy) = when (hand) { "handopen" -> -8f to 116f; "handfist" -> 0f to 112f; else -> 14f to 112f }
            val hx = ex + sgn * ox; val hy = ey + oy
            val turn = if (hand != "handpoint") 180f else 0f // bilek yukarida, parmaklar asagi
            val flip = (!left && hand != "handpoint") || (left && hand == "handpoint")
            rotate(turn, Offset(hx, hy)) { scale(if (flip) -1f else 1f, 1f, Offset(hx, hy)) { img(p[hand], hx, hy, if (hand == "handopen") 0.9f else 1f) } }
            img(p[if (left) "forel" else "forer"], ex, ey + 36f) // bilegi orter
        }
    }
}
