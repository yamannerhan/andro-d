package com.erhanyaman.sari.vision

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.erhanyaman.sari.command.TurkishText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/**
 * Ekran okuma ve kullanici ONAYLI dokunma/kaydirma. Kullanici bu servisi
 * Ayarlar > Erisilebilirlik'ten kendisi acar. Servis olaylari kaydetmez/disari gondermez;
 * yalnizca SARI'dan bir komut geldiginde o anki ekrani okur.
 */
/** Kullanicinin erisilebilirlik dugmesine bastigi anda alinan ekran (yalnizca bellekte tutulur). */
data class ScreenCapture(val pkg: String, val appLabel: String, val text: String, val png: ByteArray?, val time: Long = System.currentTimeMillis())

class SariAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: SariAccessibilityService? = null
            private set
        @Volatile var lastCapture: ScreenCapture? = null

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(context, SariAccessibilityService::class.java).flattenToString()
            return flat.split(':').any { it.equals(me, ignoreCase = true) }
        }
    }

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
    private var buttonCallback: Any? = null

    override fun onServiceConnected() {
        instance = this
        if (Build.VERSION.SDK_INT >= 26) {
            val cb = object : android.accessibilityservice.AccessibilityButtonController.AccessibilityButtonCallback() {
                override fun onClicked(controller: android.accessibilityservice.AccessibilityButtonController) { captureAndOpenSari() }
            }
            accessibilityButtonController.registerAccessibilityButtonCallback(cb)
            buttonCallback = cb
        }
    }

    /**
     * Erisilebilirlik dugmesi: o an acik olan uygulamanin ekranini (metin + Android 11+ goruntu) bellege alir
     * ve SARI'yi acar. Hicbir yere otomatik gonderilmez; Gemini'ye gondermek ayrica onay ister.
     */
    fun captureAndOpenSari() {
        val pkg = currentPackage() ?: return
        if (pkg == packageName) return
        val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        val text = readScreen()
        scope.launch {
            val png = runCatching { screenshotPng() }.getOrNull()
            lastCapture = ScreenCapture(pkg, label, text, png)
            val i = android.content.Intent(this@SariAccessibilityService, com.erhanyaman.sari.MainActivity::class.java)
                .setAction("com.erhanyaman.sari.CAPTURE")
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        instance = null
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        super.onDestroy()
    }

    fun currentPackage(): String? = rootInActiveWindow?.packageName?.toString()

    /** Ekrandaki gorunur metinler (yukaridan asagiya). */
    fun readScreen(maxChars: Int = 4000): String {
        val root = rootInActiveWindow ?: return ""
        val lines = ArrayList<Pair<Int, String>>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 60) return
            if (n.isVisibleToUser) {
                val t = n.text?.toString()?.trim().orEmpty()
                val d = n.contentDescription?.toString()?.trim().orEmpty()
                val r = Rect().also { n.getBoundsInScreen(it) }
                val s = when {
                    t.isNotEmpty() -> t
                    d.isNotEmpty() && n.isClickable -> "[$d]"
                    else -> ""
                }
                if (s.isNotEmpty() && lines.none { it.second == s }) lines += r.top to s
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        return lines.sortedBy { it.first }.joinToString("\n") { it.second }.take(maxChars)
    }

    private fun allNodes(): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 60) return
            out += n
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        windows?.forEach { w -> walk(w.root, 0) }
        if (out.isEmpty()) walk(rootInActiveWindow, 0)
        return out
    }

    data class Target(val label: String, val node: AccessibilityNodeInfo, val score: Double)

    /** Metne/aciklamaya gore tiklanabilir oge adaylari (puanli). */
    fun findTargets(query: String): List<Target> {
        val res = ArrayList<Target>()
        for (n in allNodes()) {
            if (!n.isVisibleToUser) continue
            val label = (n.text ?: n.contentDescription)?.toString()?.trim().orEmpty()
            if (label.isEmpty()) continue
            val s = TurkishText.similarity(query, label)
            if (s >= 0.75) {
                val clickable = clickableAncestor(n) ?: continue
                res += Target(label, clickable, s)
            }
        }
        return res.sortedByDescending { it.score }.distinctBy { it.node.hashCode() }
    }

    private fun clickableAncestor(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = n
        var hops = 0
        while (cur != null && hops < 6) {
            if (cur.isClickable && cur.isEnabled) return cur
            cur = cur.parent; hops++
        }
        return null
    }

    fun click(node: AccessibilityNodeInfo): Boolean = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    fun scroll(down: Boolean): Boolean {
        val dm = resources.displayMetrics
        val x = dm.widthPixels / 2f
        val (y1, y2) = if (down) dm.heightPixels * 0.72f to dm.heightPixels * 0.30f else dm.heightPixels * 0.30f to dm.heightPixels * 0.72f
        val path = Path().apply { moveTo(x, y1); lineTo(x, y2) }
        return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 350)).build(), null, null)
    }

    /** Android 11+: ekran goruntusu (PNG). Gemini'ye gondermeden once kullanicidan izin alinir. */
    suspend fun screenshotPng(): ByteArray? {
        if (Build.VERSION.SDK_INT < 30) return null
        return suspendCancellableCoroutine { cont ->
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                    val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    result.hardwareBuffer.close()
                    if (bmp == null) { cont.resume(null); return }
                    val scale = 1080f / maxOf(bmp.width, bmp.height)
                    val small = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
                    val bos = ByteArrayOutputStream()
                    small.compress(Bitmap.CompressFormat.PNG, 100, bos)
                    cont.resume(bos.toByteArray())
                }
                override fun onFailure(errorCode: Int) { cont.resume(null) }
            })
        }
    }

    // ----------------------------------------------------------------------------------------
    // Genel uygulama kontrolu: on plandaki uygulamada yazma/arama, ana ekrana donme
    // ----------------------------------------------------------------------------------------

    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun lockScreen(): Boolean = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    /** Uygulamanin on plana gelmesini bekler. */
    suspend fun waitForPackage(pkg: String, timeoutMs: Long = 8000): Boolean =
        waitFor(timeoutMs) { if (currentPackage() == pkg) rootInActiveWindow else null } != null

    private fun editables(): List<AccessibilityNodeInfo> = allNodes().filter { it.isVisibleToUser && it.isEditable }

    private fun searchButton(): AccessibilityNodeInfo? = allNodes().firstOrNull { n ->
        if (!n.isVisibleToUser) return@firstOrNull false
        val d = (n.contentDescription ?: n.text)?.toString()?.lowercase(java.util.Locale("tr")).orEmpty()
        val id = n.viewIdResourceName?.lowercase().orEmpty()
        (d == "ara" || d == "search" || d.startsWith("ara ") || d.startsWith("search ") || id.endsWith("search") || id.contains("search_button") || id.contains("menu_search")) &&
            (n.isClickable || clickableAncestor(n) != null)
    }?.let { if (it.isClickable) it else clickableAncestor(it) }

    private fun newNoteButton(): AccessibilityNodeInfo? = allNodes().firstOrNull { n ->
        if (!n.isVisibleToUser) return@firstOrNull false
        val d = (n.contentDescription ?: n.text)?.toString()?.lowercase(java.util.Locale("tr")).orEmpty()
        val id = n.viewIdResourceName?.lowercase().orEmpty()
        d in setOf("yeni not", "not ekle", "new note", "add note", "oluştur", "create", "yeni", "ekle", "+", "metin notu", "text note") || id.contains("new_note") || id.contains("fab") || id.contains("add_note")
    }?.let { if (it.isClickable) it else clickableAncestor(it) }

    private fun pressEnter(node: AccessibilityNodeInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 30) {
            val ok = node.performAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            if (ok) return true
        }
        return false
    }

    /** On plandaki uygulamada arama kutusunu bulur, yazar ve arar. Hata metni veya null doner. */
    suspend fun searchInForeground(query: String): String? {
        var box = editables().firstOrNull()
        if (box == null) {
            val btn = waitFor(4000) { searchButton() } ?: return "Uygulamada arama kutusu bulunamadı."
            click(btn)
            box = waitFor(4000) { editables().firstOrNull() } ?: return "Arama kutusu açılmadı."
        }
        box.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        if (!setText(box, query)) return "Arama kutusuna yazılamadı."
        delay(400)
        if (!pressEnter(box)) {
            // Klavye "ara" eylemi yoksa ilk oneriye dokun
            delay(800)
            val sug = allNodes().firstOrNull { n -> n.isVisibleToUser && !n.isEditable && TurkishText.similarity(query, n.text?.toString().orEmpty()) >= 0.85 }
                ?.let { clickableAncestor(it) }
            if (sug == null || !click(sug)) return "Yazdım ama arama başlatılamadı; klavyedeki ara tuşuna basman gerekebilir."
        }
        return null
    }

    /**
     * Arama sonuclarindan ilkini (veya sorguya en cok benzeyeni) acar. Arama cubugu, filtre ve sekme gibi ust
     * ogeler atlanir; ekranin ust %18'i ve 120 px'ten kisa ogeler sonuc sayilmaz.
     */
    /** Sorgudaki kelimelerin etikette gecme orani (0..1). Uzun video aciklamalarinda benzerlikten daha guvenilir. */
    fun tokenScore(query: String, label: String): Double {
        val q = TurkishText.normalize(query).split(' ').filter { it.length >= 2 }.distinct()
        if (q.isEmpty()) return 0.0
        val l = TurkishText.normalize(label)
        val words = l.split(' ')
        val hit = q.count { t -> words.any { w -> w == t || (t.length >= 4 && w.startsWith(t.take(t.length - 1))) } || l.contains(t) }
        return hit.toDouble() / q.size
    }

    private fun resultCandidates(): List<Pair<AccessibilityNodeInfo, String>> {
        val dm = resources.displayMetrics
        val skip = setOf("ara", "search", "filtreler", "filters", "tümü", "all", "shorts", "videolar", "videos", "kanallar", "channels", "çalma listeleri", "playlists",
            "geri", "back", "daha fazla", "more options", "diğer seçenekler", "ana sayfa", "home", "abonelikler", "subscriptions", "kitaplık", "library", "siz", "you")
        return allNodes().filter { n ->
            if (!n.isVisibleToUser || n.isEditable) return@filter false
            val r = Rect().also { n.getBoundsInScreen(it) }
            r.top > dm.heightPixels * 0.15 && r.bottom < dm.heightPixels * 0.93 && r.height() > 100 && r.width() > dm.widthPixels * 0.4 && (n.isClickable || clickableAncestor(n) != null)
        }.mapNotNull { n ->
            val label = ((n.contentDescription ?: n.text)?.toString() ?: "").trim()
            val lower = label.lowercase(java.util.Locale("tr"))
            if (label.length < 3 || lower in skip || lower.startsWith("reklam") || lower.startsWith("sponsor") || lower.contains("ad ·") || lower.contains("reklam ·")) null
            else (if (n.isClickable) n else clickableAncestor(n)!!) to label
        }.distinctBy { it.first.hashCode() }
    }

    /**
     * Arama sonuclari arasinda sorguya EN UYGUN olani bulur: ekrani okur, yoksa asagi kaydirip tekrar arar (en fazla 4 ekran).
     * Hicbiri iyi eslesmezse ilk ekrandaki en ustteki sonucu acar.
     */
    suspend fun openFirstResult(query: String): String? {
        var firstTop: AccessibilityNodeInfo? = null
        for (page in 0 until 4) {
            var cands: List<Pair<AccessibilityNodeInfo, String>> = emptyList()
            repeat(10) { if (cands.isEmpty()) { delay(400); cands = resultCandidates() } }
            if (cands.isEmpty()) break
            if (page == 0) firstTop = cands.minByOrNull { val r = Rect(); it.first.getBoundsInScreen(r); r.top }?.first
            val best = cands.map { Triple(it.first, it.second, tokenScore(query, it.second)) }.maxByOrNull { it.third }!!
            if (best.third >= 0.6) return if (click(best.first)) null else "Sonuca dokunulamadı."
            if (page < 3) { scroll(true); delay(900) }
        }
        if (firstTop != null) { scroll(false); delay(500); scroll(false); delay(700) }
        val top = resultCandidates().minByOrNull { val r = Rect(); it.first.getBoundsInScreen(r); r.top }?.first ?: return "Açılacak sonuç bulunamadı."
        return if (click(top)) null else "Sonuca dokunulamadı."
    }

    /** Ekranda yazisi gecen ogeyi arar; yoksa asagi kaydirarak bulur ve dokunur. */
    suspend fun findAndTap(text: String): String {
        for (page in 0 until 6) {
            val best = allNodes().filter { it.isVisibleToUser }.mapNotNull { n ->
                val label = ((n.contentDescription ?: n.text)?.toString() ?: "").trim()
                if (label.isBlank()) null else Triple(n, label, maxOf(tokenScore(text, label), TurkishText.similarity(text, label)))
            }.filter { it.third >= 0.6 }.maxByOrNull { it.third }
            if (best != null) {
                val target = if (best.first.isClickable) best.first else clickableAncestor(best.first) ?: best.first
                return if (click(target)) "\"${best.second.take(80)}\" açıldı." else "\"${best.second.take(80)}\" bulundu ama dokunulamadı."
            }
            if (!scroll(true)) break
            delay(900)
        }
        return "\"$text\" ekranda bulunamadı (6 ekran aşağı bakıldı)."
    }

    /** Ekranda verilen yaziya/aciklamaya en cok benzeyen dokunulabilir ogeye dokunur. */
    fun tapText(text: String): Pair<Boolean, String> {
        val t = findTargets(text).firstOrNull() ?: return false to "\"$text\" ekranda bulunamadı."
        return click(t.node) to t.label
    }

        /** On plandaki uygulamada (or. not uygulamasi) metin yazar; gerekirse "yeni not" dugmesine basar. */
    suspend fun typeInForeground(text: String, newNote: Boolean): String? {
        var box = editables().lastOrNull()
        if (box == null && newNote) {
            newNoteButton()?.let { click(it) }
            box = waitFor(5000) { editables().lastOrNull() }
        }
        if (box == null) box = waitFor(3000) { editables().lastOrNull() } ?: return "Yazılacak bir alan bulunamadı."
        box.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        box.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val old = box.text?.toString().orEmpty().takeIf { !box.isShowingHintText }.orEmpty()
        val merged = if (old.isBlank()) text else old.trimEnd() + "\n" + text
        return if (setText(box, merged)) null else "Metin yazılamadı."
    }

    // ----------------------------------------------------------------------------------------
    // WhatsApp: kullanici ONAY VERDIKTEN SONRA cagrilir. Her adim dogrulanir; emin olunamazsa durur.
    // ----------------------------------------------------------------------------------------

    private fun byId(pkg: String, id: String): AccessibilityNodeInfo? =
        rootInActiveWindow?.findAccessibilityNodeInfosByViewId("$pkg:id/$id")?.firstOrNull { it.isVisibleToUser }

    private suspend fun waitFor(timeoutMs: Long = 6000, check: () -> AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            check()?.let { return it }
            delay(250)
        }
        return null
    }

    private fun setText(node: AccessibilityNodeInfo, text: String): Boolean {
        val b = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)
    }

    private fun findSend(pkg: String): AccessibilityNodeInfo? =
        byId(pkg, "send") ?: allNodes().firstOrNull { n ->
            val d = n.contentDescription?.toString()?.lowercase().orEmpty()
            n.isVisibleToUser && n.isClickable && (d == "gönder" || d == "send")
        }

    /** Sohbet zaten acik (wa.me / api.whatsapp.com ile metin dolu) iken Gonder'e basar. */
    suspend fun whatsappPressSend(pkg: String): String? {
        val send = waitFor(8000) { if (currentPackage() == pkg) findSend(pkg) else null }
            ?: return "WhatsApp'ta Gönder düğmesi bulunamadı. Mesaj yazılı halde bekliyor; Gönder'e kendiniz basabilirsiniz."
        return if (click(send)) null else "Gönder düğmesine basılamadı."
    }

    /**
     * Grubu ADIYLA bulur, BIREBIR ad eslesmesini dogrular, mesaji yazar ve gonderir.
     * WhatsApp'in arayuzu guncellemeyle degisebilir; bir adim bulunamazsa islem durur ve nedeni dondurulur.
     */
    suspend fun whatsappSendToChat(pkg: String, chatName: String, message: String): String? {
        if (waitFor(8000) { if (currentPackage() == pkg) rootInActiveWindow else null } == null) return "WhatsApp açılamadı."
        // Sohbet listesine don (geri tusu ile, en fazla 4 kez)
        for (attempt in 0 until 4) {
            if (byId(pkg, "menuitem_search") != null || byId(pkg, "my_search_bar") != null || byId(pkg, "search_bar_inner") != null) break
            if (byId(pkg, "entry") != null) performGlobalAction(GLOBAL_ACTION_BACK) else break
            delay(500)
        }
        val searchBtn = waitFor { byId(pkg, "menuitem_search") ?: byId(pkg, "my_search_bar") ?: byId(pkg, "search_bar_inner")
            ?: allNodes().firstOrNull { n -> n.isVisibleToUser && n.isClickable && n.contentDescription?.toString()?.lowercase()?.let { it in setOf("ara", "search", "sor meta ai veya ara") } == true } }
            ?: return "WhatsApp arama düğmesi bulunamadı."
        click(searchBtn)
        val input = waitFor { byId(pkg, "search_input") ?: byId(pkg, "search_src_text") ?: allNodes().firstOrNull { it.isVisibleToUser && it.isEditable } }
            ?: return "WhatsApp arama kutusu bulunamadı."
        setText(input, chatName)
        delay(1200)
        val norm = TurkishText.normalize(chatName)
        val exact = allNodes().filter { n ->
            n.isVisibleToUser && TurkishText.normalize(n.text?.toString().orEmpty()) == norm && !n.isEditable
        }
        if (exact.isEmpty()) return "\"$chatName\" adlı sohbet WhatsApp'ta bulunamadı. Grup adının birebir aynı yazıldığını kontrol edin."
        if (exact.size > 1) {
            // ayni ada sahip birden fazla sonuc: otomatik secim yapma
            val distinctRows = exact.mapNotNull { clickableAncestor(it) }.distinctBy { r -> Rect().also { r.getBoundsInScreen(it) }.top }
            if (distinctRows.size > 1) return "WhatsApp'ta \"$chatName\" adında birden fazla sohbet var. Güvenlik için otomatik seçim yapmadım."
        }
        val row = clickableAncestor(exact.first()) ?: return "Sohbet satırı açılamadı."
        click(row)
        val entry = waitFor { byId(pkg, "entry") } ?: return "Sohbet açıldı ama mesaj kutusu bulunamadı."
        // Acilan sohbetin basligini dogrula
        val title = byId(pkg, "conversation_contact_name")?.text?.toString()
        if (title != null && TurkishText.normalize(title) != norm) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            return "Açılan sohbet (\"$title\") istenen grupla eşleşmedi; mesaj gönderilmedi."
        }
        setText(entry, message)
        delay(400)
        val send = waitFor(4000) { findSend(pkg) } ?: return "Mesaj yazıldı ama Gönder düğmesi bulunamadı; kendiniz gönderebilirsiniz."
        return if (click(send)) null else "Gönder düğmesine basılamadı."
    }
}
