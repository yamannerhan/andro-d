package com.erhanyaman.sari.live

import android.content.Intent
import android.net.Uri
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.apps.AppRepository
import com.erhanyaman.sari.automation.Automations
import com.erhanyaman.sari.command.Matcher
import com.erhanyaman.sari.command.TurkishText
import com.erhanyaman.sari.memory.Automation
import com.erhanyaman.sari.memory.MemoryNote
import com.erhanyaman.sari.messaging.Messaging
import com.erhanyaman.sari.vision.SariAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Onay bekleyen islem (Seviye 2). Ekranda da gosterilir. */
data class PendingAction(val title: String, val details: List<Pair<String, String>>, val run: suspend () -> String, val createdAt: Long = System.currentTimeMillis())

/**
 * Canli asistanin cagirabildigi araclar. Gemini yalnizca ONERIR; her arac lisans/izin kontrolu yapar,
 * mesaj/arama/dokunma gibi islemler kullanicinin acik "evet"i olmadan CALISMAZ.
 */
class ToolBox(private val app: SariApp) {
    private val dao = app.db.dao()
    private val _pending = MutableStateFlow<PendingAction?>(null)
    val pending: StateFlow<PendingAction?> = _pending

    /** Son kullanici sozleri (onay kontrolu icin); VoiceSession doldurur. */
    @Volatile var lastUserUtterance: String = ""
    @Volatile var lastUserUtteranceAt: Long = 0L

    fun declarations(): JSONArray {
        fun fn(name: String, desc: String, props: Map<String, Pair<String, String>> = emptyMap(), required: List<String> = emptyList(), enums: Map<String, List<String>> = emptyMap()): JSONObject {
            val o = JSONObject().put("name", name).put("description", desc)
            if (props.isNotEmpty()) {
                val p = JSONObject()
                props.forEach { (k, v) ->
                    val prop = JSONObject().put("type", v.first).put("description", v.second)
                    enums[k]?.let { e -> prop.put("enum", JSONArray(e)) }
                    p.put(k, prop)
                }
                o.put("parameters", JSONObject().put("type", "OBJECT").put("properties", p).put("required", JSONArray(required)))
            }
            return o
        }
        return JSONArray()
            .put(fn("uygulama_ac", "Telefondaki bir uygulamayı açar (kullanıcının tanıttığı adlar dahil).", mapOf("ad" to ("STRING" to "Uygulama adı")), listOf("ad")))
            .put(fn("uygulama_indir", "Play Store'da uygulamayı arar ve yükleme ekranını açar (yüklemeye kullanıcı basar).", mapOf("ad" to ("STRING" to "Uygulama adı")), listOf("ad")))
            .put(fn("ayar_ac", "Telefonun bir ayar ekranını açar.", mapOf("sayfa" to ("STRING" to "Ayar sayfası")), listOf("sayfa"),
                mapOf("sayfa" to listOf("wifi", "bluetooth", "izinler", "pil", "ekran", "ses", "depolama", "erisilebilirlik", "genel"))))
            .put(fn("cihaz_bilgisi", "Telefonun gerçek donanım/sistem bilgilerini okur. Erişilemeyen değerleri uydurma.", mapOf("konu" to ("STRING" to "Konu")), listOf("konu"),
                mapOf("konu" to listOf("genel", "ram", "depolama", "pil", "isi", "ekran", "ag", "uygulamalar", "performans"))))
            .put(fn("telefon_ara", "Bir kişiyi telefonla aramayı HAZIRLAR. Kullanıcı onaylayınca arama yapılır.", mapOf("kisi" to ("STRING" to "Kişi adı veya takma adı")), listOf("kisi")))
            .put(fn("whatsapp_mesaj", "WhatsApp kişisine veya tanıtılmış gruba mesajı HAZIRLAR. Gönderim için kullanıcı onayı gerekir.",
                mapOf("alici" to ("STRING" to "Kişi/grup adı (örn. Grup 1)"), "mesaj" to ("STRING" to "Gönderilecek metin, düzgün Türkçe")), listOf("alici", "mesaj")))
            .put(fn("onayla", "Bekleyen işlemi (mesaj, arama, dokunma) çalıştırır. YALNIZCA kullanıcı açıkça 'evet/gönder/onaylıyorum' dediyse çağır."))
            .put(fn("iptal_et", "Bekleyen işlemi iptal eder."))
            .put(fn("ekrani_oku", "Kullanıcının erişilebilirlik düğmesiyle yakaladığı son uygulama ekranındaki yazıları getirir."))
            .put(fn("ekrana_dokun", "Önceki uygulamada metni verilen butona dokunmayı HAZIRLAR (onaylı).", mapOf("metin" to ("STRING" to "Buton yazısı")), listOf("metin")))
            .put(fn("hatirlatici", "Belirtilen dakika sonra bildirimle hatırlatır.", mapOf("dakika" to ("INTEGER" to "Kaç dakika sonra"), "metin" to ("STRING" to "Hatırlatma metni")), listOf("dakika", "metin")))
            .put(fn("hafizaya_kaydet", "Kullanıcının hatırlanmasını istediği bilgiyi kalıcı hafızaya kaydeder.", mapOf("bilgi" to ("STRING" to "Kaydedilecek bilgi")), listOf("bilgi")))
            .put(fn("hafizayi_oku", "Kullanıcının daha önce kaydettirdiği bilgileri getirir."))
            .put(fn("eposta", "Mail uygulamasını açar ya da taslak oluşturur (gönder'e kullanıcı basar).",
                mapOf("islem" to ("STRING" to "ac veya taslak"), "alici" to ("STRING" to "E-posta adresi"), "konu" to ("STRING" to "Konu"), "metin" to ("STRING" to "Metin")), listOf("islem"),
                mapOf("islem" to listOf("ac", "taslak"))))
            .put(fn("guncelleme_kontrol", "ERHANAİ için yeni sürüm olup olmadığını GitHub'dan kontrol eder."))
    }

    private fun ok(text: String) = JSONObject().put("sonuc", text)

    private suspend fun licensed(): String? {
        val s = app.license.refresh()
        return if (s.valid) null else "Lisans gerekli: ${s.text} Lisanssız modda yalnızca sohbet, bilgi ve araştırma yapılabilir."
    }

    private fun request(title: String, details: List<Pair<String, String>>, run: suspend () -> String): JSONObject {
        _pending.value = PendingAction(title, details, run)
        app.logger.log("komut", "Onay bekliyor: $title")
        return JSONObject().put("durum", "onay_bekliyor")
            .put("ozet", details.joinToString("; ") { "${it.first}: ${it.second}" })
            .put("talimat", "Özeti kullanıcıya oku ve onay iste. Kullanıcı açıkça evet derse onayla aracını çağır, hayır derse iptal_et.")
    }

    private fun yes(text: String): Boolean {
        val n = TurkishText.normalize(text)
        val w = n.split(' ')
        val keys = setOf("evet", "gonder", "onayla", "onayliyorum", "tamam", "olur", "ara", "yap", "dokun", "bas", "aynen", "tabii", "tabi", "kesinlikle")
        val neg = setOf("hayir", "iptal", "gonderme", "arama", "yapma", "vazgec", "dur")
        return w.any { it in keys } && w.none { it in neg }
    }

    /** Ekrandaki Onayla dugmesi. */
    suspend fun confirmFromUi(): String? {
        val p = _pending.value ?: return null
        _pending.value = null
        app.logger.log("komut", "Ekrandan onaylandı: ${p.title}")
        return try { p.run() } catch (e: Exception) { "İşlem başarısız: ${e.message}" }
    }

    fun cancelFromUi() { _pending.value = null }

    suspend fun execute(name: String, a: JSONObject): JSONObject = try {
        app.logger.log("arac", "$name ${a.toString().take(200)}")
        when (name) {
            "cihaz_bilgisi" -> {
                val (title, items) = app.phone.topic(a.optString("konu", "genel"))
                ok("$title: " + items.joinToString("; ") { "${it.label}=${it.value}" })
            }
            "hafizaya_kaydet" -> {
                val t = a.optString("bilgi")
                if (app.settings.blockSensitiveMemory && SENSITIVE.containsMatchIn(TurkishText.normalize(t))) ok("Hassas bilgi (şifre/kart/kimlik) kaydı kapalı; kaydedilmedi.")
                else { dao.insertNote(MemoryNote(kind = "bilgi", text = t)); ok("Kaydedildi.") }
            }
            "hafizayi_oku" -> ok(dao.notes().joinToString("\n") { "- ${it.text}" }.ifBlank { "Kayıtlı bilgi yok." })
            "guncelleme_kontrol" -> ok(when (val s = app.updater.check()) {
                is com.erhanyaman.sari.update.Updater.State.Available -> "Yeni sürüm var: ${s.r.tag}. Kullanıcı mektup simgesinden veya Ayarlar > Güncelleme'den yükleyebilir."
                is com.erhanyaman.sari.update.Updater.State.Error -> s.msg
                else -> "ERHANAİ güncel."
            })
            "iptal_et" -> { _pending.value = null; ok("Bekleyen işlem iptal edildi.") }
            "onayla" -> {
                val p = _pending.value
                when {
                    p == null -> ok("Onay bekleyen işlem yok.")
                    lastUserUtteranceAt < p.createdAt || !yes(lastUserUtterance) ->
                        ok("Kullanıcıdan net bir 'evet' duyulmadı; işlem yapılmadı. Kullanıcıya tekrar sor.")
                    else -> { _pending.value = null; app.sfx.confirm(); ok(p.run()) }
                }
            }
            else -> licensed()?.let { ok(it) } ?: action(name, a)
        }
    } catch (e: Exception) {
        app.logger.log("hata", "Araç $name: ${e.message}")
        ok("Hata: ${e.message ?: e::class.java.simpleName}")
    }

    private suspend fun action(name: String, a: JSONObject): JSONObject = when (name) {
        "uygulama_ac" -> {
            val target = a.optString("ad")
            when (val r = app.apps.resolve(target)) {
                is AppRepository.Resolve.Found -> ok(if (app.apps.launch(r.pkg)) "${r.label} açıldı." else "${r.label} başlatılamadı.")
                is AppRepository.Resolve.Choose -> ok("Birden fazla eşleşme var, kullanıcıya hangisi olduğunu sor: " + r.options.joinToString { it.second })
                AppRepository.Resolve.NotFound -> ok("\"$target\" adlı uygulama bulunamadı. Uygulamalar ekranından tanıtılabilir veya Play Store'dan indirilebilir.")
            }
        }
        "uygulama_indir" -> { app.apps.openPlayStore(a.optString("ad")); ok("Play Store'da arama açıldı; yükleme düğmesine kullanıcı basmalı.") }
        "ayar_ac" -> { app.phone.openSettings(a.optString("sayfa", "genel")); ok("Ayar ekranı açıldı.") }
        "telefon_ara" -> {
            if (!app.messaging.hasContactsPermission() && dao.contacts().isEmpty()) ok("Rehber izni yok. Kullanıcı Ayarlar > İzinler'den rehber iznini vermeli.")
            else when (val r = app.messaging.resolveTarget(a.optString("kisi"), includeGroups = false)) {
                is Matcher.Result.Single -> {
                    val c = r.item as Messaging.Target.Contact
                    request("Telefon araması", listOf("Kişi" to c.name, "Numara" to c.phone)) {
                        app.messaging.call(c.phone, direct = true)
                        if (app.messaging.hasCallPermission()) "${c.name} aranıyor." else "Numara çevirme ekranı açıldı; aramayı kullanıcı başlatmalı."
                    }
                }
                is Matcher.Result.Ambiguous -> ok("Birden fazla kişi eşleşti, kullanıcıya hangisi olduğunu sor: " + r.options.joinToString { it.candidate.label })
                Matcher.Result.None -> ok("Bu isimde kişi bulunamadı.")
            }
        }
        "whatsapp_mesaj" -> {
            val msg = a.optString("mesaj").trim()
            if (msg.isBlank()) ok("Mesaj metni boş; kullanıcıya ne yazılacağını sor.")
            else when (val r = app.messaging.resolveTarget(a.optString("alici"))) {
                is Matcher.Result.Single -> when (val t = r.item) {
                    is Messaging.Target.Group -> request("WhatsApp grup mesajı", listOf("Grup" to "${t.g.sariName} (${t.g.realName})", "Mesaj" to msg)) {
                        app.messaging.sendWhatsAppToGroup(t.g, msg)
                    }
                    is Messaging.Target.Contact -> request("WhatsApp mesajı", listOf("Kişi" to "${t.name} (${t.phone})", "Mesaj" to msg)) {
                        app.messaging.sendWhatsAppToContact(t.phone, msg)
                    }
                }
                is Matcher.Result.Ambiguous -> ok("Birden fazla eşleşme var, kullanıcıya sor: " + r.options.joinToString { it.candidate.label })
                Matcher.Result.None -> ok("Bu ada sahip grup/kişi yok. Gruplar Ayarlar > WhatsApp Grupları bölümünden tanıtılır.")
            }
        }
        "ekrani_oku" -> {
            val cap = SariAccessibilityService.lastCapture?.takeIf { System.currentTimeMillis() - it.time < 10 * 60_000 }
            when {
                SariAccessibilityService.instance == null -> ok("Erişilebilirlik izni kapalı. Ayarlar > İzinler > Erişilebilirlik'ten açılmalı.")
                cap == null -> ok("Okunacak ekran yok. Kullanıcı ilgili uygulamadayken erişilebilirlik düğmesine basmalı.")
                else -> ok("${cap.appLabel} ekranı:\n${cap.text.take(3500)}")
            }
        }
        "ekrana_dokun" -> {
            val svc = SariAccessibilityService.instance
            if (svc == null) ok("Erişilebilirlik izni kapalı.")
            else {
                val text = a.optString("metin")
                request("Ekrana dokun", listOf("Hedef" to text)) {
                    moveToBack?.invoke(); delay(1200)
                    val strong = svc.findTargets(text).filter { it.score >= Matcher.STRONG }
                    when {
                        strong.isEmpty() -> "\"$text\" ekranda bulunamadı; dokunulmadı."
                        strong.size > 1 && strong[0].score - strong[1].score < Matcher.GAP -> "Birden fazla eşleşme var; güvenlik için dokunulmadı."
                        svc.click(strong[0].node) -> "\"${strong[0].label}\" öğesine dokunuldu."
                        else -> "Dokunulamadı."
                    }
                }
            }
        }
        "hatirlatici" -> {
            val m = a.optInt("dakika", 10).coerceIn(1, 7 * 24 * 60)
            val at = System.currentTimeMillis() + m * 60_000L
            val au = Automation(type = "reminder", label = a.optString("metin", "Hatırlatma"), at = at)
            val id = dao.insertAutomation(au)
            Automations.schedule(app, au.copy(id = id))
            ok("Hatırlatıcı kuruldu: " + SimpleDateFormat("HH:mm", Locale("tr")).format(Date(at)))
        }
        "eposta" -> if (a.optString("islem") == "taslak") {
            app.email.compose(a.optString("alici"), a.optString("konu"), a.optString("metin")); ok("Taslak mail uygulamasında açıldı; gönder'e kullanıcı basmalı.")
        } else {
            ok(if (app.email.openInbox()) "Gelen kutusu açıldı. ERHANAİ maillerin içeriğini okuyamaz (Gmail API bağlı değil)." else "Mail uygulaması yok.")
        }
        else -> ok("Bilinmeyen araç.")
    }

    var moveToBack: (() -> Unit)? = null

    companion object {
        val SENSITIVE = Regex("\\b(sifre|parola|password|pin|iban|kart|kredi karti|cvv|tc kimlik|kimlik no|hesap no)")
    }
}
