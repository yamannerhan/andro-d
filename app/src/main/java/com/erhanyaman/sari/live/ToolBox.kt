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
import kotlinx.coroutines.launch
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
    /** Sesle istenen uygulama ici sayfa; AppRoot dinler. */
    val navRequest = MutableStateFlow<String?>(null)

    private fun applySetting(key: String, raw: String): String {
        val s = app.settings
        val n = TurkishText.normalize(raw)
        val on = when {
            listOf("kapat", "kapali", "hayir", "devre disi", "sustur", "false").any { n.contains(it) } -> false
            listOf("ac", "acik", "evet", "etkin", "true", "calistir").any { n.split(' ').contains(it) || n == it } -> true
            else -> null
        }
        val num = Regex("-?\\d+").find(raw)?.value?.toIntOrNull()?.coerceIn(0, 100)
        fun lvl(set: (Float) -> Unit, name: String): String = when {
            num != null -> { set(num / 100f); "$name %$num yapıldı." }
            on == false -> { set(0f); "$name kapatıldı." }
            else -> "Kaç olsun? 0 ile 100 arası söyle."
        }
        fun bool(set: (Boolean) -> Unit, name: String): String = when (on) {
            null -> if (num != null) { set(num > 0); "$name ${if (num > 0) "açıldı" else "kapatıldı"}." } else "Açayım mı kapatayım mı?"
            else -> { set(on); "$name ${if (on) "açıldı" else "kapatıldı"}." }
        }
        return when (key) {
            "ortam_muzigi" -> bool({ s.ambienceOn = it; app.ambience.refresh(); if (it) app.ambience.playForChip(app.chips.active.value.id) }, "Ortam müziği")
            "ortam_ses_seviyesi" -> lvl({ s.ambienceVolume = it * 0.5f; app.ambience.refresh() }, "Ortam müziği sesi")
            "asistan_ses_seviyesi" -> lvl({ s.assistantVolume = it.coerceAtLeast(0.1f) }, "Konuşma sesi")
            "ses_efektleri" -> bool({ s.sfxOn = it }, "Ses efektleri")
            "efekt_ses_seviyesi" -> lvl({ s.sfxVolume = it }, "Efekt sesi")
            "deli_efektleri" -> bool({ s.deliSfx = it }, "DELİ efektleri")
            "deli_ekran_efekti" -> bool({ s.deliScreenFx = it }, "DELİ ekran efektleri")
            "hizli_cevap" -> bool({ s.fastVoice = it }, "Hızlı cevap modu")
            "otomatik_dinleme" -> bool({ s.autoListen = it }, "Otomatik dinleme")
            "arka_planda_dinleme" -> bool({ s.backgroundListen = it }, "Arka planda dinleme")
            "mesajlari_seslendir" -> bool({ s.announceMessages = it }, "Gelen mesajları seslendirme")
            "aramalari_otomatik_cevapla" -> bool({ s.autoAnswer = it }, "Aramaları otomatik cevaplama")
            "acilis_karsilama" -> bool({ s.startupGreeting = it }, "Açılış karşılaması")
            "karakter_degisince_selam" -> bool({ s.greetOnSwitch = it }, "Karakter değişince selam")
            "gurultu_filtresi" -> bool({ s.noiseGate = it }, "Gürültü filtresi")
            "mikrofon_hassasiyeti" -> if (num != null) { s.micGain = 0.5f + num / 100f * 2.5f; "Mikrofon hassasiyeti %$num yapıldı." } else "Kaç olsun? 0 ile 100 arası söyle."
            "konusma_hizi" -> if (num != null) { s.voiceSpeedAdj = 0.7f + num / 100f * 0.6f; "Konuşma hızı %$num yapıldı; bir sonraki cümlede geçerli." } else "Kaç olsun? 0 ile 100 arası söyle."
            "ses_tonu" -> if (num != null) { s.voicePitchAdj = 0.8f + num / 100f * 0.4f; "Ses tonu %$num yapıldı." } else "Kaç olsun? 0 ile 100 arası söyle."
            "titresim" -> bool({ s.haptics = it }, "Titreşim")
            "hava_uyarilari" -> bool({ s.weatherAlerts = it }, "Hava durumu uyarıları")
            "sesli_hava_uyarisi" -> bool({ s.weatherVoice = it }, "Sesli hava uyarısı")
            "hikaye_modu" -> bool({ s.storyMode = it }, "Hikâye modu")
            "anlik_bildirim" -> bool({ s.instantPush = it }, "Anlık bildirimler")
            "hud_halkasi" -> bool({ s.hudRing = it }, "Karakter halkası")
            "hikaye_fon_muzigi" -> bool({ s.storyMusic = it; if (!it) app.music.stopBackground() }, "Hikâye fon müziği")
            "hikaye_fon_seviyesi" -> lvl({ s.storyMusicVolume = it; app.music.backgroundVolume(it) }, "Hikâye fon müziği sesi")
            "gol_sesi" -> bool({ s.raw.edit().putBoolean("goal_sound", it).apply() }, "Gol sesi")
            "gol_sesli_duyuru" -> bool({ s.raw.edit().putBoolean("goal_voice", it).apply() }, "Golü sesli söyleme")
            else -> "Bu ayarı bulamadım."
        }
    }

    /** Uygulama ici sayfayi acar; uygulama arka plandaysa one getirir. */
    fun openPage(route: String) {
        navRequest.value = route
        if (!app.inForeground) runCatching {
            app.startActivity(android.content.Intent(app, com.erhanyaman.sari.MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
    }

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
            .put(fn("uzmana_gec", "Konuşmayı uygun uzman karaktere devreder (alan dışı soru veya kullanıcı isteği).",
                mapOf("karakter" to ("STRING" to "Karakter kimliği (erhan, lina, dede, doktor, diyetisyen, sporcu, ogretmen, avukat, falci, cocuk, teknoloji, uzman veya özel)"),
                    "neden" to ("STRING" to "Kısa gerekçe")), listOf("karakter")))
            .put(fn("uygulamada_ara", "Bir uygulamayı açıp içinde arama yapar (YouTube'da video, Spotify'da şarkı, Instagram'da kişi, Haritalar'da yer vb.).",
                mapOf("uygulama" to ("STRING" to "Uygulama adı"), "sorgu" to ("STRING" to "Aranacak metin")), listOf("uygulama", "sorgu")))
            .put(fn("oynat", "Müzik, şarkı, video vb. açıp OYNATIR (YouTube Music/Spotify/YouTube'da arar ve ilk sonuca dokunur). \"Tarkan'ın Kuzu Kuzu şarkısını aç\" gibi.",
                mapOf("sorgu" to ("STRING" to "Ne çalınacak"), "uygulama" to ("STRING" to "İsteğe bağlı uygulama adı")), listOf("sorgu")))
            .put(fn("ekrana_bak", "Şu an ekranda (ön plandaki uygulamada) ne yazdığını okur. \"Bu ekranda ne var\" sorulursa oku, ekranı kısaca anlat ve kullanıcıyı yönlendir (ne yapabileceğini söyle). Bir yere dokunmadan önce de kullan."))
            .put(fn("dokun", "Ekrandaki yazısı/açıklaması verilen öğeye dokunur (düğme, video, bağlantı, sekme). Ödeme, satın alma, silme, gönderme için KULLANMA.",
                mapOf("metin" to ("STRING" to "Dokunulacak öğenin yazısı")), listOf("metin")))
            .put(fn("bul_ve_ac", "Ekranda yazısı geçen öğeyi (video, şarkı, kişi, menü) okuyup bulur; görünmüyorsa aşağı kaydırarak arar ve dokunur. \"Tam versiyonu aç\", \"aşağıdakini aç\" gibi isteklerde kullan.",
                mapOf("metin" to ("STRING" to "Aranacak yazı")), listOf("metin")))
            .put(fn("kaydir", "Ekranı kaydırır.", mapOf("yon" to ("STRING" to "asagi veya yukari")), listOf("yon"), mapOf("yon" to listOf("asagi", "yukari"))))
            .put(fn("geri", "Telefonda geri tuşuna basar."))
            .put(fn("mesajlari_oku", "Gelen ve henüz söylenmemiş son mesajları (WhatsApp, SMS vb.) getirir; okunanlar bir daha söylenmez."))
            .put(fn("son_aramalar", "Telefonun arama kaydını getirir: beni en son kim aradı, kimleri aradım, gelen/giden/cevapsız. Rehberde adı yoksa numarayı söyle."))
            .put(fn("aramalari_tamam", "Kullanıcı cevapsız arama bildirimine \"tamam\", \"anlaşıldı\", \"tamamdır\" gibi onay verdiyse çağır; o aramalar bir daha söylenmez."))
            .put(fn("cevapsiz_aramalar", "Henüz söylenmemiş cevapsız aramaları getirir; söylenenler bir daha söylenmez."))
            .put(fn("uygulamaya_yaz", "Bir uygulamaya metin yazar; varsayılan Notlar (yeni not açıp yazar). Mesaj GÖNDERMEK için değil, whatsapp_mesaj kullan.",
                mapOf("uygulama" to ("STRING" to "Uygulama adı, örn. notlar"), "metin" to ("STRING" to "Yazılacak metin")), listOf("metin")))
            .put(fn("uygulama_kapat", "Açık bir uygulamayı kapatır (YouTube'u kapat, notları kapat).", mapOf("ad" to ("STRING" to "Uygulama adı")), listOf("ad")))
            .put(fn("medya", "Çalan müzik/videoyu kontrol eder.", mapOf("islem" to ("STRING" to "İşlem")), listOf("islem"),
                mapOf("islem" to listOf("oynat", "duraklat", "durdur", "sonraki", "onceki", "ses_ac", "ses_kis", "sessiz"))))
            .put(fn("ilerleme_kaydet", "Kullanıcının bu alandaki ilerlemesini tarihli kaydeder (kilo/ölçü, bitirilen konu, dava aşaması, öğrenilen kelime vb.).",
                mapOf("not" to ("STRING" to "Kısa ilerleme notu"), "olcumler" to ("STRING" to "İsteğe bağlı sayısal ölçümler, örn. kilo=82.5, bel=90")), listOf("not")))
            .put(fn("ilerleme_oku", "Kullanıcının bu karakterdeki ilerleme geçmişini ve aylık karşılaştırmasını getirir."))
            .put(fn("karakter_degistir", "Kullanıcı açıkça başka bir karaktere/sese geçmek istediğinde (\"Dede'ye geç\", \"LİNA'yı tak\") hemen geçer.",
                mapOf("karakter" to ("STRING" to "Karakter kimliği: erhan, lina, dede, doktor, diyetisyen, sporcu, ogretmen, avukat, falci, cocuk, teknoloji, uzman")), listOf("karakter")))
            .put(fn("efekt", "Ses efekti çalar (DELİ karakteri için). Konuşmanın arasına sıraya girer.", mapOf("tur" to ("STRING" to "Efekt türü")), listOf("tur"),
                mapOf("tur" to DeliSfx.KINDS)))
            .put(fn("radyo", "ERO FM: uygulamanın içinde gerçek internet radyosu çalar. Ruh haline, türe veya kanal adına göre kanal bulur; sesi açar/kısar, durdurur, sonraki kanala geçer, kapatır.",
                mapOf("islem" to ("STRING" to "İşlem"), "ruh_hali" to ("STRING" to "Ruh hali veya tür: hüzünlü, oynak, duygusal, damar, türkü, pop, rock, haber, spor, sakin, enerjik, roman..."),
                    "kanal" to ("STRING" to "İsteğe bağlı kanal adı, örn. Power Türk, Kral Pop, TRT FM"), "seviye" to ("INTEGER" to "Ses seviyesi 0-100 (isteğe bağlı)")), listOf("islem"),
                mapOf("islem" to listOf("ac", "kapat", "durdur", "devam", "sonraki", "ses_ac", "ses_kis", "ses_ayarla", "ne_caliyor"))))
            .put(fn("mac_sonuclari", "Canlı ve günün maç skorlarını getirir (Süper Lig, Şampiyonlar Ligi, Avrupa ligleri). Favori maçlar ana ekranda döner; gol olunca haber verilir.",
                mapOf("lig" to ("STRING" to "Lig"), "takim" to ("STRING" to "İsteğe bağlı takım adı")), listOf("lig"), mapOf("lig" to com.erhanyaman.sari.data.Matches.LEAGUES.map { it.id } + "favoriler")))
            .put(fn("deli_ses", "DELİ'nin uygulamaya gömülü komik sesleri ve kısa müzikleri: kahkaha, DJ anonsu, komik müzikler, roman havası, damar, Kemal Sunal replikleri. Konuşma arasında yerinde ve TEKRARSIZ kullan.",
                mapOf("ses" to ("STRING" to "Ses")), listOf("ses"), mapOf("ses" to Clips.DELI_IDS)))
            .put(fn("ses_degistir", "Konuşurken kendi sesinin rengini değiştirir (hikâyede kral/çocuk/kadın seslendirmek, DELİ'nin ve ERO FM'in ses oyunları için). Değişiklik bir sonraki cümlende başlar; anlatıcıya dönünce normal.",
                mapOf("stil" to ("STRING" to "Ses rengi")), listOf("stil"), mapOf("stil" to Universe.VOICE_STYLES.keys.toList())))
            .apply {
                val own = com.erhanyaman.sari.data.Sounds.forChip(app, app.chips.active.value.id)
                if (own.isNotEmpty()) put(fn("ozel_ses", "Yöneticinin bu karaktere yüklediği özel sesleri çalar; konuşmanın DUYGUSUNA uygun olanı seç: " + own.joinToString(", ") { "${it.id} (${it.label}${if (it.mood.isNotBlank()) " – " + it.mood else ""})" } + ". Yerinde ve tekrarsız kullan.",
                    mapOf("ses" to ("STRING" to "Ses")), listOf("ses"), mapOf("ses" to own.map { it.id })))
            }
            .put(fn("muzik", "ERO FM Müzik (Audius müzik ağı): uygulamanın içinde şarkı/sanatçı arayıp çalar ve kontrol eder. Tüm karakterler kullanabilir. Bulunamayan veya çalınamayan parçayı açıkça söyle.",
                mapOf("islem" to ("STRING" to "İşlem"), "sorgu" to ("STRING" to "Şarkı, sanatçı veya tür")), listOf("islem"),
                mapOf("islem" to listOf("cal", "duraklat", "devam", "sonraki", "onceki", "kapat", "favori", "ne_caliyor"))))
            .put(fn("fon_muzigi", "Konuşmanın altına uygulama içinde kısık sesli (varsayılan %10) fon müziği açar/kapatır (ERO FM Müzik). Kendi karakterine ve konuya uygun enstrümantal seç (ör. DEDE: bağlama/ney, falcı: mistik, radyocu: enerjik, spor: motivasyon).",
                mapOf("islem" to ("STRING" to "ac veya kapat"), "tur" to ("STRING" to "Müzik türü/arama, ör. turkish ney instrumental")), listOf("islem"), mapOf("islem" to listOf("ac", "kapat"))))
            .put(fn("sunucu_devret", "ERO FM: mesaiyi başka bir radyo sunucusuna devreder (gerçekten farklı sesle). Yalnızca ERO FM kullanabilir.",
                mapOf("sunucu" to ("STRING" to "Sunucu")), listOf("sunucu"), mapOf("sunucu" to listOf("siradaki") + Universe.FM_HOSTS.map { it.id })))
            .put(fn("deli_radyo", "DELİ FM: DJ anonsu yapar, sonra DELİ'nin gömülü müziklerinden türe uygun olanı çalar (şarkı adı verilirse müzik uygulamasında açar).", mapOf("tur" to ("STRING" to "Müzik türü"), "sarki" to ("STRING" to "İsteğe bağlı şarkı/sanatçı adı")), listOf("tur"),
                mapOf("tur" to listOf("ankara", "roman", "ciftetelli", "damar", "korku", "neseli", "sarki"))))
            .put(fn("fotograf_iste", "Kahve falı, el falı veya görsel isteyen her yorum için kullanıcıdan fotoğraf ister; ekranda kamera ve galeri seçenekleri açılır. Fotoğraf gelene kadar yorum YAPMA.",
                mapOf("tur" to ("STRING" to "Fotoğraf türü")), listOf("tur"), mapOf("tur" to listOf("kahve", "el", "diger"))))
            .put(fn("hava_durumu", "Kullanıcının BULUNDUĞU KONUMUN gerçek, anlık hava durumunu ve tehlikeli hava uyarılarını getirir.", mapOf("zaman" to ("STRING" to "Hangi zaman")), listOf("zaman"),
                mapOf("zaman" to listOf("simdi", "yarin", "hafta"))))
            .put(fn("ekrani_kilitle", "Telefonun ekranını kilitler (\"telefonu kilitle\", \"ekranı kapat\")."))
            .put(fn("kilidi_ac", "Ekranı uyandırır ve telefonun KENDİ kilit açma ekranını (parmak izi/yüz/şifre) getirir. Şifreyi EROAİ giremez; kullanıcı kendisi açar."))
            .put(fn("uygulama_ayari", "EROAİ'nin kendi ayarlarını açar/kapatır veya seviyesini değiştirir.", mapOf("ayar" to ("STRING" to "Ayar"), "deger" to ("STRING" to "ac, kapat veya 0-100 arası sayı")), listOf("ayar", "deger"),
                mapOf("ayar" to SETTING_KEYS)))
            .put(fn("sayfa_ac", "EROAİ içinde bir sayfayı açar.", mapOf("sayfa" to ("STRING" to "Sayfa")), listOf("sayfa"), mapOf("sayfa" to PAGES.keys.toList())))
            .put(fn("guncelleme_kontrol", "EROAİ için yeni sürüm olup olmadığını GitHub'dan kontrol eder."))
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
                else { dao.insertNote(MemoryNote(kind = app.chips.active.value.id, text = t)); ok("Kaydedildi.") }
            }
            "hafizayi_oku" -> ok(dao.notes().joinToString("\n") { "- ${it.text}" }.ifBlank { "Kayıtlı bilgi yok." })
            "guncelleme_kontrol" -> ok(when (val s = app.updater.check()) {
                is com.erhanyaman.sari.update.Updater.State.Available -> "Yeni sürüm var: ${s.r.tag}. Kullanıcı mektup simgesinden veya Ayarlar > Güncelleme'den yükleyebilir."
                is com.erhanyaman.sari.update.Updater.State.Error -> s.msg
                else -> "EROAİ güncel."
            })
            "ilerleme_kaydet" -> {
                val chip = app.chips.active.value.id
                com.erhanyaman.sari.data.Progress.add(app, chip, a.optString("not"), com.erhanyaman.sari.data.Progress.parseValues(a.optString("olcumler")))
                ok("İlerleme kaydedildi.")
            }
            "ilerleme_oku" -> ok(com.erhanyaman.sari.data.Progress.summary(com.erhanyaman.sari.data.Progress.list(app, app.chips.active.value.id)).ifBlank { "Henüz ilerleme kaydı yok." })
            "efekt" -> if (!app.settings.deliSfx) ok("Efektler kapalı.") else if (app.voice.playEffect(a.optString("tur"))) ok("çalındı") else ok("Bilinmeyen efekt.")
            "hava_durumu" -> when (val r = com.erhanyaman.sari.data.Weather.fetch(app)) {
                is com.erhanyaman.sari.data.Weather.Result.Ok -> ok(com.erhanyaman.sari.data.Weather.toolText(r.r, a.optString("zaman", "simdi")) + " Bunu doğal, kısa bir dille söyle; uyarı varsa önce onu söyle.")
                is com.erhanyaman.sari.data.Weather.Result.Err -> ok(r.msg)
            }
            "ekrani_kilitle" -> {
                val svc = com.erhanyaman.sari.vision.SariAccessibilityService.instance
                if (svc == null) ok("Ekranı kilitlemek için Erişilebilirlik izni gerekli (Ayarlar › Tam Yetki).")
                else { app.scope.launch { delay(1200); svc.lockScreen() }; ok("Kilitleniyor. Tek kelimeyle onayla.") }
            }
            "kilidi_ac" -> {
                runCatching {
                    app.startActivity(android.content.Intent(app, com.erhanyaman.sari.MainActivity::class.java).setAction("com.erhanyaman.sari.UNLOCK")
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                }
                ok("Ekran uyandırıldı ve telefonun kendi kilit açma ekranı istendi. Kullanıcıya parmak izi, yüz ya da şifresiyle açmasını söyle; şifreyi sen giremezsin (Android güvenliği).")
            }
            "uygulama_ayari" -> ok(applySetting(a.optString("ayar"), a.optString("deger")))
            "sayfa_ac" -> {
                val r = PAGES[a.optString("sayfa")]
                if (r == null) ok("Böyle bir sayfa yok.") else { openPage(r); ok("Sayfa açıldı. Tek cümleyle söyle.") }
            }
            "sunucu_devret" -> ok(app.voice.handover(a.optString("sunucu")))
            "fon_muzigi" -> if (a.optString("islem") == "kapat") { app.music.stopBackground(); ok("Fon müziği kapatıldı.") } else {
                val q = a.optString("tur").ifBlank { Universe.fonFor(app.chips.active.value.id) }
                val t = com.erhanyaman.sari.data.Audius.searchTracks(app, q)?.filter { it.streamable && it.duration > 60 }.orEmpty()
                if (t.isEmpty()) ok("Uygun fon müziği bulunamadı.") else { app.music.playBackground(t.random(), force = true); ok("Fon müziği açıldı (kısık). Konuşmana devam et.") }
            }
            "muzik" -> {
                val m = app.music
                when (a.optString("islem")) {
                    "cal" -> {
                        val q = a.optString("sorgu")
                        val list = if (q.isBlank()) com.erhanyaman.sari.data.Audius.trending(app) else com.erhanyaman.sari.data.Audius.searchTracks(app, q)
                        val ok2 = list?.filter { it.streamable }.orEmpty()
                        when {
                            list == null -> ok("Müzik servisine ulaşılamadı (internet bağlantısı?).")
                            ok2.isEmpty() -> ok("\"$q\" için çalınabilir parça bulunamadı. Kullanıcıya dürüstçe söyle.")
                            else -> { m.playList(ok2); ok("Çalıyor: ${ok2[0].title} - ${ok2[0].artist} (sırada ${ok2.size - 1} parça daha). Tek kısa cümle söyle ve sus.") }
                        }
                    }
                    "duraklat" -> { m.player.pause(); ok("Duraklatıldı.") }
                    "devam" -> { m.player.play(); ok("Devam ediyor.") }
                    "sonraki" -> { m.next(); ok("Sonraki parça.") }
                    "onceki" -> { m.prev(); ok("Önceki parça.") }
                    "kapat" -> { m.stop(); ok("Müzik kapatıldı.") }
                    "favori" -> m.state.value.track?.let { com.erhanyaman.sari.data.Audius.toggleFav(app, it); ok("Favorilere eklendi/çıkarıldı: ${it.title}") } ?: ok("Çalan parça yok.")
                    else -> ok(m.state.value.track?.let { "Çalan: ${it.title} - ${it.artist}" } ?: "Şu an müzik çalmıyor.")
                }
            }
            "ozel_ses" -> com.erhanyaman.sari.data.Sounds.forChip(app, app.chips.active.value.id).firstOrNull { it.id == a.optString("ses") }
                ?.let { if (app.clips.playFile(com.erhanyaman.sari.data.Sounds.local(app, it))) ok("çalıyor; bitene kadar sus.") else ok("Ses çalınamadı.") } ?: ok("Bilinmeyen ses.")
            "radyo" -> if (app.chips.active.value.id != "fm") ok("Radyoyu yalnızca ERO FM yönetir. Kullanıcıya radyo için ERO FM'e geçmesini öner (karakter_degistir ile fm).") else {
                val r = app.radio
                val lvl = if (a.has("seviye")) a.optInt("seviye") else null
                when (a.optString("islem")) {
                    "ac" -> {
                        val q = a.optString("kanal").ifBlank { a.optString("ruh_hali") }
                        val res = r.find(q)
                        if (r.state.value.list.isEmpty() && q.isNotBlank()) {
                            // Radyoda yoksa ERO FM Muzik'te (Audius) ara
                            val t = com.erhanyaman.sari.data.Audius.searchTracks(app, q)?.filter { it.streamable }.orEmpty()
                            if (t.isNotEmpty()) { app.music.playList(t); ok("\"$q\" radyo kanallarında bulunamadı; ERO FM Müzik'te bulup çalıyorum: ${t[0].title} - ${t[0].artist}. Bunu kısaca söyle ve sus.") }
                            else ok("\"$q\" ne radyo kanallarında ne de ERO FM Müzik'te bulundu. Kullanıcıya dürüstçe söyle.")
                        } else ok(res + " Kısa, enerjik bir radyocu anonsu yap ve sus; müzik çalarken konuşma.")
                    }
                    "kapat" -> { r.stop(); ok("Radyo kapatıldı.") }
                    "durdur" -> { r.pause(); ok("Radyo duraklatıldı.") }
                    "devam" -> { r.resume(); ok("Radyo devam ediyor.") }
                    "sonraki" -> ok(r.next())
                    "ses_ac", "ses_kis", "ses_ayarla" -> ok(r.volume(a.optString("islem"), lvl))
                    else -> ok(r.state.value.station?.let { "Şu an ERO FM'de ${it.name} çalıyor${if (it.tags.isNotBlank()) " (${it.tags.take(60)})" else ""}." } ?: "Radyo kapalı.")
                }
            }
            "mac_sonuclari" -> {
                val lg = a.optString("lig", "tur.1")
                val takim = TurkishText.normalize(a.optString("takim"))
                val list = if (lg == "favoriler") com.erhanyaman.sari.data.Matches.favMatches.value
                    else com.erhanyaman.sari.data.Matches.fetch(app, lg)
                val f = list.orEmpty().filter { takim.isBlank() || TurkishText.normalize(it.home + " " + it.away).contains(takim) }
                if (list == null) ok("Skor servisine ulaşılamadı.") else ok(if (f.isEmpty()) "Bugün ${com.erhanyaman.sari.data.Matches.leagueName(lg)} için maç bulunamadı." else com.erhanyaman.sari.data.Matches.leagueName(lg) + ": " + f.joinToString("; ") { it.line() })
            }
            "ses_degistir" -> {
                val st = a.optString("stil")
                if (app.voice.setVoiceStyle(st)) ok("tamam") else ok("Bilinmeyen ses rengi.")
            }
            "deli_ses" -> if (!app.settings.deliSfx) ok("Efektler kapalı.") else if (app.clips.play(a.optString("ses"))) ok("çalıyor; ses bitene kadar sus, sonra devam et.") else ok("Bilinmeyen ses.")
            "deli_radyo" -> {
                val tur = a.optString("tur")
                if (a.optString("sarki").isBlank() && tur != "sarki") {
                    val pick = when (tur) { "roman", "ciftetelli", "ankara" -> listOf("roman1", "roman2"); "damar" -> listOf("damar"); "korku" -> listOf("korku"); else -> listOf("muzik1", "muzik2", "muzik3", "roman1", "roman2", "tezgah", "teke") }.random()
                    app.clips.play("deli_dj") { app.scope.launch { delay(200); app.clips.play(pick) } }
                    ok("DELİ FM: DJ anonsu ve ardından gömülü \"${Clips.byId(pick)?.label}\" çalıyor. Ses bitince tek komik radyocu cümlesi söyle. (Gerçek radyo kanallarını yalnızca ERO FM açar.)")
                } else {
                val q = a.optString("sarki").ifBlank {
                    when (a.optString("tur")) {
                        "ankara" -> listOf("ankara oyun havası", "ankara havaları oyun", "ankara misket").random()
                        "roman" -> listOf("roman havası", "roman havası oyun", "9/8 roman havası").random()
                        "ciftetelli" -> "çiftetelli oyun havası"
                        "damar" -> listOf("damar arabesk şarkılar", "arabesk damar").random()
                        "korku" -> "korku müziği gerilim"
                        else -> listOf("türkçe oynak şarkılar", "eğlenceli türkçe pop").random()
                    }
                }
                app.voice.playEffect("radyo")
                app.voice.mediaTouchedAt = System.currentTimeMillis()
                app.scope.launch { kotlinx.coroutines.delay(1800); app.control.play(q) }
                ok("DELİ FM açılıyor: \"$q\" aranıp çalınacak. Kısa, komik bir radyocu anonsu yap ve sus; müzik başlayınca konuşmayı bırak.")
                }
            }
            "fotograf_iste" -> {
                photoRequest.value = a.optString("tur", "diger")
                ok("Ekranda kamera ve galeri seçenekleri açıldı. Kullanıcıya fotoğrafı nasıl çekeceğini tek cümleyle söyle (kahve: fincanın içi yukarıdan, aydınlık; el: avuç içi açık, düz ışıkta). Fotoğraf gelince gördüklerine göre yorumla.")
            }
            "iptal_et" -> { _pending.value = null; ok("Bekleyen işlem iptal edildi.") }
            "uzmana_gec" -> routeTo(a.optString("karakter"), a.optString("neden"))
            "karakter_degistir" -> {
                val t = findChip(a.optString("karakter"))
                when {
                    t == null -> ok("Böyle bir karakter yok.")
                    t.id == app.chips.active.value.id -> ok("Zaten bu karakterdesin.")
                    !app.canUse(t) -> { premiumPrompt.value = t; ok("${t.name} Premium gerektiriyor; kullanıcıya nazikçe söyle.") }
                    else -> { app.scope.launch { delay(300); app.voice.switchTo(t) }; ok("Geçiliyor. Hiçbir şey söyleme.") }
                }
            }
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
        "oynat" -> { app.voice.mediaTouchedAt = System.currentTimeMillis(); ok(app.control.play(a.optString("sorgu"), a.optString("uygulama"))) }
        "ekrana_bak" -> ok(app.control.screenText())
        "dokun" -> {
            val t = a.optString("metin")
            val risky = Regex("(gonder|odeme|ode|satin|sil|kaldir|onayla|bagis|transfer|siparis|abone ol)")
            if (risky.containsMatchIn(com.erhanyaman.sari.command.TurkishText.normalize(t))) action("ekrana_dokun", a)
            else ok(app.control.tap(t))
        }
        "bul_ve_ac" -> ok(app.control.findAndTap(a.optString("metin")))
        "kaydir" -> ok(SariAccessibilityService.instance?.let { if (it.scroll(a.optString("yon") != "yukari")) "Kaydırıldı." else "Kaydırılamadı." } ?: "Erişilebilirlik izni gerekli.")
        "geri" -> ok(SariAccessibilityService.instance?.let { it.goBack(); "Geri gidildi." } ?: "Erişilebilirlik izni gerekli.")
        "mesajlari_oku" -> ok(com.erhanyaman.sari.phone.Incoming.unreadMessages(app))
        "cevapsiz_aramalar" -> ok(com.erhanyaman.sari.phone.Incoming.missedCalls(app))
        "son_aramalar" -> ok(com.erhanyaman.sari.phone.Incoming.recentCalls(app))
        "aramalari_tamam" -> { com.erhanyaman.sari.phone.Incoming.acknowledgeMissed(app); ok("Tamam, not edildi. Kısa bir onayla cevap ver.") }
        "uygulamada_ara" -> ok(app.control.search(a.optString("uygulama"), a.optString("sorgu")))
        "uygulamaya_yaz" -> ok(app.control.write(a.optString("uygulama", "notlar"), a.optString("metin")))
        "uygulama_kapat" -> ok(app.control.close(a.optString("ad")))
        "medya" -> { app.voice.mediaTouchedAt = System.currentTimeMillis(); ok(app.control.media(a.optString("islem"))) }
        "eposta" -> if (a.optString("islem") == "taslak") {
            app.email.compose(a.optString("alici"), a.optString("konu"), a.optString("metin")); ok("Taslak mail uygulamasında açıldı; gönder'e kullanıcı basmalı.")
        } else {
            ok(if (app.email.openInbox()) "Gelen kutusu açıldı. EROAİ maillerin içeriğini okuyamaz (Gmail API bağlı değil)." else "Mail uygulaması yok.")
        }
        else -> ok("Bilinmeyen araç.")
    }

    var moveToBack: (() -> Unit)? = null

    /** Ayri bir zeka motorunun (ChatGPT/Claude) ACTION onerisini ayni guvenlik hattindan calistirir; sesli okunacak metin doner. */
    suspend fun runCommand(c: com.erhanyaman.sari.command.Command): String {
        val (name, args) = when (c) {
            is com.erhanyaman.sari.command.Command.OpenApp -> "uygulama_ac" to JSONObject().put("ad", c.target)
            is com.erhanyaman.sari.command.Command.Call -> "telefon_ara" to JSONObject().put("kisi", c.target)
            is com.erhanyaman.sari.command.Command.SendMessage -> "whatsapp_mesaj" to JSONObject().put("alici", c.target).put("mesaj", c.message)
            is com.erhanyaman.sari.command.Command.PlayStore -> "uygulama_indir" to JSONObject().put("ad", c.query)
            is com.erhanyaman.sari.command.Command.DeviceInfo -> "cihaz_bilgisi" to JSONObject().put("konu", c.topic)
            is com.erhanyaman.sari.command.Command.OpenSettings -> "ayar_ac" to JSONObject().put("sayfa", c.page)
            is com.erhanyaman.sari.command.Command.Reminder -> "hatirlatici" to JSONObject().put("dakika", c.minutes).put("metin", c.text)
            is com.erhanyaman.sari.command.Command.Remember -> "hafizaya_kaydet" to JSONObject().put("bilgi", c.text)
            is com.erhanyaman.sari.command.Command.Email -> "eposta" to JSONObject().put("islem", if (c.action == "yaz") "taslak" else "ac").put("alici", c.target).put("metin", c.body)
            com.erhanyaman.sari.command.Command.ReadScreen -> "ekrani_oku" to JSONObject()
            is com.erhanyaman.sari.command.Command.Research -> return try {
                app.gemini.generate("Güncel bilgiyi Google aramasıyla bul ve 2-4 cümlelik, sesli okunacak düz bir Türkçe özet yaz. Bulamazsan uydurma.",
                    listOf(com.erhanyaman.sari.ai.GeminiClient.Turn("user", c.query)), useSearch = true).text.replace(Regex("[*#`_>|]"), "")
            } catch (e: Exception) { "Araştırma için yapay zekâ anahtarı gerekiyor." }
            else -> return "Bunu şu an yapamıyorum."
        }
        val r = execute(name, args)
        return if (r.optString("durum") == "onay_bekliyor") "${r.optString("ozet")}. Onaylıyor musun?" else r.optString("sonuc")
    }

    /** Premium gerektiren bir karaktere yonlendirme olunca arayuz Premium kartini gosterir. */
    val premiumPrompt = MutableStateFlow<com.erhanyaman.sari.live.Chip?>(null)
    /** Fal icin fotograf istegi (kahve/el/diger); ana ekranda kamera-galeri secimi acilir. */
    val photoRequest = MutableStateFlow<String?>(null)

    private fun findChip(q: String): Chip? {
        val list = app.chips.chips.value
        list.firstOrNull { it.id.equals(q.trim(), true) }?.let { return it }
        val n = TurkishText.normalize(q)
        return list.firstOrNull { TurkishText.normalize(it.name) == n || TurkishText.normalize(it.title).contains(n) && n.length > 3 }
    }

    private fun routeTo(id: String, why: String): JSONObject {
        val target = findChip(id) ?: return ok("Böyle bir karakter yok.")
        val cur = app.chips.active.value
        if (target.id == cur.id) return ok("Zaten bu karakterdesin.")
        if (!app.settings.expertRouting) return ok("Otomatik geçiş kapalı. Kullanıcıya ${target.name} karakterini Ses Profilleri ekranından seçebileceğini söyle.")
        if (!app.canUse(target)) {
            premiumPrompt.value = target
            return ok("${target.name} Premium üyelik gerektiriyor ve kullanıcının Premium üyeliği yok. Bunu nazikçe söyle; ekranda Premium bilgisi gösterildi. Ücretsiz karakterler: ERHAN, LİNA, DEDE.")
        }
        val question = lastUserUtterance
        val doSwitch: suspend () -> String = {
            app.scope.launch { delay(1600); app.voice.switchTo(target, question) }
            "${target.name} karakterine geçiliyor."
        }
        if (app.settings.switchWithoutAsking) {
            app.scope.launch { delay(1800); app.voice.switchTo(target, question) }
            return ok("${target.name} karakterine geçiliyor. Kullanıcıya tek kısa cümleyle veda et (ör. \"Seni ${target.name} ile buluşturuyorum.\").")
        }
        return request("Karakter değiştir", listOf("Yeni karakter" to "${target.name} – ${target.title}", "Neden" to why.ifBlank { "Uzmanlık alanı" }), doSwitch)
    }

    companion object {
        val PAGES = linkedMapOf(
            "ana_sayfa" to "home", "sohbet" to "chat", "ayarlar" to "settings", "tema" to "theme", "araclar" to "tools", "hava_durumu" to "page:weather",
            "premium" to "page:store", "lisans" to "page:license", "promosyon" to "page:promo", "tam_yetki" to "page:wizard", "cihaz_bilgisi" to "page:device",
            "gecmis" to "page:history", "profil" to "page:profile", "guncelleme" to "page:update", "ses_ayarlari" to "page:sound", "mesajlar_aramalar" to "page:phonelog",
            "hakkinda" to "page:about", "karakterler" to "profiles", "radyo" to "page:radio", "mac_sonuclari" to "page:matches", "muzik" to "page:music", "yedek" to "page:backup",
        )
        val SETTING_KEYS = listOf("ortam_muzigi", "ortam_ses_seviyesi", "asistan_ses_seviyesi", "ses_efektleri", "efekt_ses_seviyesi", "deli_efektleri", "deli_ekran_efekti",
            "hikaye_fon_muzigi", "hikaye_fon_seviyesi", "gol_sesi", "gol_sesli_duyuru", "hizli_cevap", "otomatik_dinleme", "arka_planda_dinleme", "mesajlari_seslendir", "aramalari_otomatik_cevapla", "acilis_karsilama", "karakter_degisince_selam",
            "gurultu_filtresi", "mikrofon_hassasiyeti", "konusma_hizi", "ses_tonu", "titresim", "hava_uyarilari", "sesli_hava_uyarisi", "hikaye_modu", "anlik_bildirim", "hud_halkasi")
        val SENSITIVE = Regex("\\b(sifre|parola|password|pin|iban|kart|kredi karti|cvv|tc kimlik|kimlik no|hesap no)")
    }
}
