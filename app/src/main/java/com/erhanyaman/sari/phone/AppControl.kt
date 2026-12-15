package com.erhanyaman.sari.phone

import android.app.ActivityManager
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.apps.AppRepository
import com.erhanyaman.sari.vision.SariAccessibilityService
import kotlinx.coroutines.delay

/** Baska uygulamalarda arama, yazma, kapatma ve medya kontrolu. */
class AppControl(private val app: SariApp) {
    private val ctx: Context get() = app

    private val NOTE_APPS = listOf("com.google.android.keep", "com.samsung.android.app.notes", "com.miui.notes", "com.coloros.note", "com.oneplus.note", "com.huawei.notepad")

    private fun installed(pkg: String) = runCatching { ctx.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    private suspend fun pkgOf(name: String): Pair<String, String>? {
        val n = com.erhanyaman.sari.command.TurkishText.normalize(name)
        if (n.contains("not")) NOTE_APPS.firstOrNull { installed(it) }?.let { p ->
            // kullanici kendi not uygulamasini tanittiysa o once gelir
            val r = app.apps.resolve(name)
            if (r is AppRepository.Resolve.Found) return r.pkg to r.label
            return p to "Notlar"
        }
        return when (val r = app.apps.resolve(name)) {
            is AppRepository.Resolve.Found -> r.pkg to r.label
            is AppRepository.Resolve.Choose -> r.options.first()
            AppRepository.Resolve.NotFound -> null
        }
    }

    private fun start(i: Intent): Boolean = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)

    /** Uygulamada arar. Bilinen uygulamalarda resmi arama baglantisi, digerlerinde erisilebilirlik kullanilir. */
    suspend fun search(appName: String, query: String): String {
        val q = query.trim()
        if (q.isBlank()) return "Ne aranacağı belirtilmedi."
        val (pkg, label) = pkgOf(appName) ?: return "\"$appName\" adlı uygulama bulunamadı."
        val direct = when (pkg) {
            "com.google.android.youtube" -> Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra("query", q)
            "com.spotify.music" -> Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + Uri.encode(q)))
            "com.google.android.apps.maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(q))).setPackage(pkg)
            "com.android.vending" -> Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q)))
            "com.android.chrome", "com.google.android.googlequicksearchbox" -> Intent(Intent.ACTION_WEB_SEARCH).setPackage(pkg).putExtra(SearchManager.QUERY, q)
            else -> null
        }
        if (direct != null && start(direct)) return "$label'da \"$q\" arandı."
        val svc = SariAccessibilityService.instance ?: return "$label açılabilir ama içinde arama yapmak için Erişilebilirlik izni gerekli (Ayarlar > İzinler)."
        if (!app.apps.launch(pkg)) return "$label açılamadı."
        if (!svc.waitForPackage(pkg)) return "$label açılmadı."
        delay(900)
        return svc.searchInForeground(q)?.let { "$label açıldı. $it" } ?: "$label'da \"$q\" arandı."
    }

    /** Aranan videoyu/sarkiyi bulur ve OYNATIR (ilk uygun sonuca dokunur). */
    suspend fun play(query: String, appName: String = ""): String {
        val q = query.trim()
        if (q.isBlank()) return "Ne açılacağı belirtilmedi."
        val pref = listOf("com.google.android.apps.youtube.music", "com.spotify.music", "com.google.android.youtube")
        val pkg = if (appName.isNotBlank()) pkgOf(appName)?.first else pref.firstOrNull { installed(it) }
        pkg ?: return "Müzik/video uygulaması bulunamadı."
        val svc = SariAccessibilityService.instance
        val i = when (pkg) {
            "com.google.android.youtube", "com.google.android.apps.youtube.music" -> Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra("query", q)
            "com.spotify.music" -> Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + Uri.encode(q)))
            else -> null
        }
        val label = runCatching { ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
        if (i == null || !start(i)) {
            val r = search(appName.ifBlank { label }, q)
            if (svc == null) return r
        }
        svc ?: return "$label'da \"$q\" arandı. Otomatik oynatmak için Erişilebilirlik iznini aç."
        if (!svc.waitForPackage(pkg)) return "$label açılamadı."
        delay(1500)
        return svc.openFirstResult(q)?.let { "$label'da \"$q\" arandı ama: $it" } ?: "$label'da \"$q\" açılıyor."
    }

    suspend fun findAndTap(text: String): String = SariAccessibilityService.instance?.findAndTap(text) ?: "Ekranda arama için Erişilebilirlik izni gerekli."

    /** Ekrandaki ogeye dokunur. */
    fun tap(text: String): String {
        val svc = SariAccessibilityService.instance ?: return "Ekrana dokunmak için Erişilebilirlik izni gerekli."
        val (ok, label) = svc.tapText(text)
        return if (ok) "\"$label\" öğesine dokunuldu." else label
    }

    fun screenText(): String {
        val svc = SariAccessibilityService.instance ?: return "Ekranı okumak için Erişilebilirlik izni gerekli."
        val pkg = svc.currentPackage().orEmpty()
        val txt = svc.readScreen(3500)
        return if (txt.isBlank()) "Ekranda okunacak yazı yok." else "Ön plandaki uygulama ($pkg) ekranı:\n$txt"
    }

        /** Uygulamaya metin yazar (or. Notlar). */
    suspend fun write(appName: String, text: String): String {
        val t = text.trim()
        if (t.isBlank()) return "Yazılacak metin boş."
        val (pkg, label) = pkgOf(appName.ifBlank { "notlar" }) ?: return "\"$appName\" adlı uygulama bulunamadı."
        val svc = SariAccessibilityService.instance
        if (svc == null) {
            // Erisilebilirlik yoksa paylasim yoluyla gonder (uygulama kaydetmeyi isteyebilir)
            val ok = start(Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(pkg).putExtra(Intent.EXTRA_TEXT, t))
            return if (ok) "$label'a metin gönderildi; kaydetmek için uygulamadaki Kaydet'e basman gerekebilir." else "$label'a yazmak için Erişilebilirlik izni gerekli."
        }
        if (!app.apps.launch(pkg)) return "$label açılamadı."
        if (!svc.waitForPackage(pkg)) return "$label açılmadı."
        delay(900)
        val noteApp = pkg in NOTE_APPS || label.lowercase().contains("not")
        return svc.typeInForeground(t, newNote = noteApp)?.let { "$label açıldı. $it" } ?: "$label'a yazıldı."
    }

    /** Uygulamayi kapatir: on plandaysa ana ekrana doner, arka plan islemlerini sonlandirir. */
    suspend fun close(appName: String): String {
        val (pkg, label) = pkgOf(appName) ?: return "\"$appName\" adlı uygulama bulunamadı."
        val svc = SariAccessibilityService.instance
        val wasFront = svc?.currentPackage() == pkg
        if (wasFront) { svc?.goHome(); delay(600) }
        runCatching { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg) }
        return when {
            wasFront -> "$label kapatıldı."
            svc == null -> "$label arka planda kapatıldı. Ön plandaysa kapatabilmem için Erişilebilirlik izni gerekli."
            else -> "$label arka planda kapatıldı."
        }
    }

    /** Calan muzik/video kontrolu. */
    fun media(action: String): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun key(code: Int) { am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)); am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code)) }
        return when (action) {
            "oynat" -> { key(KeyEvent.KEYCODE_MEDIA_PLAY); "Oynatılıyor." }
            "duraklat" -> { key(KeyEvent.KEYCODE_MEDIA_PAUSE); "Duraklatıldı." }
            "durdur" -> { key(KeyEvent.KEYCODE_MEDIA_STOP); "Durduruldu." }
            "sonraki" -> { key(KeyEvent.KEYCODE_MEDIA_NEXT); "Sonrakine geçildi." }
            "onceki" -> { key(KeyEvent.KEYCODE_MEDIA_PREVIOUS); "Öncekine geçildi." }
            "ses_ac" -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); "Ses açıldı." }
            "ses_kis" -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); "Ses kısıldı." }
            "sessiz" -> { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0); "Medya sesi kapatıldı." }
            else -> "Bilinmeyen medya işlemi."
        }
    }
}
