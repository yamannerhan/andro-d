package com.erhanyaman.sari.ui.rig

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject

/**
 * Ortak karakter animasyon motoru. Her karakterin parcalari ve iskeleti
 * assets/rigs/<id>/rig.json + <parca>.webp dosyalarindadir (ayri klasor).
 *
 * Dugum agaci: her dugum bir resim, pivot noktasi (resmin icinde), ebeveyn ve ebeveyne gore konum tasir;
 * motor her karede rollerine gore (govde, bas, kollar, eller, bacaklar) aci/konum verir.
 * Bas resmi duyguya gore degisir; normal basin uzerine agiz ve goz kapagi katmanlari cizilir.
 */
class RigData(
    val id: String, val w: Float, val h: Float,
    val nodes: List<Node>, val draw: List<String>,
    val pivots: Map<String, FloatArray>, val sizes: Map<String, FloatArray>,
    val heads: Map<String, String>, val hands: Map<String, Map<String, String>>,
    val overlays: Map<String, Overlay>, val poses: List<PoseFrame>,
    val bubbles: Map<String, String>, val bubbleAt: FloatArray, val gestures: List<String>, val quirk: String,
    val gum: List<String> = emptyList(), val gumAt: FloatArray = floatArrayOf(0f, 0f),
) {
    class Node(val id: String, val role: String, val img: String, val parent: String?, val at: FloatArray, val rot: Float, val scale: Float)
    class Overlay(val head: String, val x: Float, val y: Float)
    class PoseFrame(val img: String, val at: FloatArray, val tag: String)

    companion object {
        private fun arr(o: org.json.JSONArray) = FloatArray(o.length()) { o.getDouble(it).toFloat() }
        private fun strMap(o: JSONObject?) = buildMap { o?.keys()?.forEach { put(it, o.getString(it)) } }

        fun parse(json: String): RigData {
            val o = JSONObject(json)
            val nodes = o.getJSONArray("nodes").let { a ->
                (0 until a.length()).map { val n = a.getJSONObject(it)
                    Node(n.getString("id"), n.getString("role"), n.getString("img"), n.optString("parent").ifEmpty { null },
                        arr(n.getJSONArray("at")), n.optDouble("rot", 0.0).toFloat(), n.optDouble("scale", 1.0).toFloat()) }
            }
            val piv = o.getJSONObject("pivots").let { p -> buildMap { p.keys().forEach { put(it, arr(p.getJSONArray(it))) } } }
            val sizes = o.getJSONObject("sizes").let { p -> buildMap { p.keys().forEach { put(it, arr(p.getJSONArray(it))) } } }
            val hands = o.optJSONObject("hands").let { h -> buildMap { h?.keys()?.forEach { put(it, strMap(h.getJSONObject(it))) } } }
            val ov = o.optJSONObject("overlays").let { p -> buildMap { p?.keys()?.forEach { val v = p.getJSONObject(it)
                put(it, Overlay(v.getString("head"), v.getDouble("x").toFloat(), v.getDouble("y").toFloat())) } } }
            val poses = o.optJSONArray("poses")?.let { a -> (0 until a.length()).map { val p = a.getJSONObject(it)
                PoseFrame(p.getString("img"), arr(p.getJSONArray("at")), p.optString("tag")) } } ?: emptyList()
            val gest = o.optJSONArray("gestures")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            return RigData(o.getString("id"), o.getDouble("w").toFloat(), o.getDouble("h").toFloat(), nodes,
                o.getJSONArray("draw").let { a -> (0 until a.length()).map { a.getString(it) } },
                piv, sizes, strMap(o.optJSONObject("heads")), hands, ov, poses, strMap(o.optJSONObject("bubbles")),
                o.optJSONArray("bubbleAt")?.let { arr(it) } ?: floatArrayOf(o.getDouble("w").toFloat() * 0.8f, 120f), gest, o.optString("quirk"),
                o.optJSONObject("gum")?.optJSONArray("imgs")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
                o.optJSONObject("gum")?.optJSONArray("at")?.let { arr(it) } ?: floatArrayOf(0f, 0f))
        }
    }
}

object RigStore {
    private val cache = HashMap<String, Pair<RigData, Map<String, Bitmap>>?>()

    /** Bu karakter icin hareketli iskelet var mi (assets/rigs/<id>/rig.json)? */
    fun has(ctx: Context, id: String): Boolean = runCatching { ctx.assets.list("rigs/$id")?.contains("rig.json") == true }.getOrDefault(false)

    /** Sadece o an gosterilen karakteri bellekte tutar. */
    @Synchronized fun load(ctx: Context, id: String): Pair<RigData, Map<String, Bitmap>>? {
        if (cache.containsKey(id)) return cache[id]
        cache.keys.filter { it != id }.forEach { k -> cache.remove(k) } // eski karakterin resimleri GC ile birakilir
        val r = runCatching {
            val rig = RigData.parse(ctx.assets.open("rigs/$id/rig.json").bufferedReader().use { it.readText() })
            val files = ctx.assets.list("rigs/$id")!!.filter { it.endsWith(".webp") }
            val bmp = files.associate { f -> f.removeSuffix(".webp") to ctx.assets.open("rigs/$id/$f").use { BitmapFactory.decodeStream(it) } }
            rig to bmp
        }.getOrNull()
        cache[id] = r
        return r
    }
}

/**
 * @param level konusma ses siddeti 0..1, @param speaking karakter konusuyor mu,
 * @param spoken karakterin o anki cevabinin yazisi (agiz ve duygu icin)
 */
@Composable
fun RigAvatar(id: String, level: Float, speaking: Boolean, spoken: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val loaded = remember(id) { RigStore.load(ctx, id) } ?: return
    val (rig, bmp) = loaded
    val brain = remember(id) {
        RigBrain(rig.heads.keys, rig.hands["R"]?.keys ?: emptySet(), rig.poses.map { it.img }, rig.bubbles.keys, rig.gestures, rig.quirk, id.hashCode().toLong())
    }
    var now by remember { mutableLongStateOf(0L) }
    val start = remember { longArrayOf(-1L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { if (start[0] < 0) start[0] = it; now = (it - start[0]) / 1_000_000L } }
    val norm = remember(spoken.length / 6) { com.erhanyaman.sari.command.TurkishText.normalize(spoken.takeLast(80)) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val m = remember { Matrix() }
    val world = remember { HashMap<String, Matrix>() }

    Canvas(modifier) {
        val p = brain.frame(now, level, speaking, spoken, norm)
        val s = minOf(size.width / rig.w, size.height / rig.h)
        val base = Matrix().apply { setTranslate((size.width - rig.w * s) / 2f, (size.height - rig.h * s) / 2f); preScale(s, s) }
        drawIntoCanvas { c ->
            val nc = c.nativeCanvas
            fun blit(name: String, mx: Matrix, alpha: Float = 1f) {
                val b = bmp[name] ?: return
                paint.alpha = (alpha * 255).toInt().coerceIn(0, 255); nc.drawBitmap(b, mx, paint)
            }
            val rigAlpha = 1f - p.poseAlpha
            if (rigAlpha > 0.01f) {
                // Her dugumun dunya matrisi: ebeveyn * T(konum) * R(aci) * S(olcek) * T(-pivot)
                world.clear()
                val imgOf = HashMap<String, String>()
                for (n in rig.nodes) imgOf[n.id] = when (n.role) {
                    "head" -> rig.heads[p.head] ?: rig.heads["normal"] ?: n.img
                    "handL" -> rig.hands["L"]?.get(p.handL) ?: n.img
                    "handR" -> rig.hands["R"]?.get(p.handR) ?: n.img
                    else -> n.img
                }
                val byId = rig.nodes.associateBy { it.id }
                fun mat(id: String): Matrix = world[id] ?: run {
                    val n = byId.getValue(id); val img = imgOf.getValue(id); val pv = rig.pivots[img] ?: floatArrayOf(0f, 0f)
                    val mx = Matrix(if (n.parent != null) mat(n.parent) else base)
                    var ax = n.at[0]; var ay = n.at[1]
                    if (n.parent == null) { ax += p.bodyX; ay += p.bodyY; if (n.role == "legs") { ax += p.legsX - p.bodyX; ay -= p.bodyY } }
                    val ang = when (n.role) {
                        "torso" -> p.torso; "head" -> p.headRot
                        "armL" -> p.armL; "armR" -> -p.armR
                        "handL" -> p.armL * 0.25f; "handR" -> -p.armR * 0.25f
                        else -> 0f
                    } + n.rot
                    mx.preTranslate(ax, ay); mx.preRotate(ang); mx.preScale(n.scale, n.scale); mx.preTranslate(-pv[0], -pv[1])
                    world[id] = mx; mx
                }
                for (id in rig.draw) {
                    val mx = mat(id); val img = imgOf.getValue(id)
                    blit(img, mx, rigAlpha)
                    if (byId[id]?.role == "head") {
                        if (p.mouth.isNotEmpty()) rig.overlays["${img}__m_${p.mouth}"]?.let { o -> m.set(mx); m.preTranslate(o.x, o.y); blit("${img}__m_${p.mouth}", m, rigAlpha) }
                        if (p.blink) rig.overlays["${img}__blink"]?.let { o -> m.set(mx); m.preTranslate(o.x, o.y); blit("${img}__blink", m, rigAlpha) }
                        if (p.gum > 0 && rig.gum.size >= p.gum) {
                            val g = rig.gum[p.gum - 1]; val gs = rig.sizes[g]
                            if (gs != null) { m.set(mx); m.preTranslate(rig.gumAt[0], rig.gumAt[1]); m.preScale(p.gumK, p.gumK); m.preTranslate(-gs[0] / 2f, -gs[1] / 2f); blit(g, m, rigAlpha) }
                        }
                    }
                }
            }
            p.pose?.let { name ->
                val pf = rig.poses.firstOrNull { it.img == name } ?: return@let
                val sz = rig.sizes[name] ?: return@let
                m.set(base); m.preTranslate(pf.at[0] - sz[0] / 2f, pf.at[1] - sz[1] + p.bodyY * 0.5f)
                blit(name, m, p.poseAlpha)
            }
            p.bubble?.let { b ->
                val name = rig.bubbles[b] ?: return@let
                val sz = rig.sizes[name] ?: return@let
                val k = 0.6f + 0.4f * p.bubbleK
                m.set(base); m.preTranslate(rig.bubbleAt[0], rig.bubbleAt[1] - 10f * p.bubbleK); m.preScale(k, k); m.preTranslate(-sz[0] / 2f, -sz[1] / 2f)
                blit(name, m, p.bubbleK)
            }
        }
    }
}
