package com.erhanyaman.sari.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.R

@Composable
private fun Item(icon: ImageVector, title: String, sub: String, color: Color = Gold, onClick: () -> Unit) =
    NeonRow({ IconGlyph(icon, color) }, title, sub, Gold, onClick)

@Composable
fun SettingsMenu(vm: MainViewModel, nav: Nav) = Screen("Ayarlar", nav) {
    Item(Icons.Outlined.Extension, "Hesap ve Bağlantılar", "Yapay zekâ bağlantıları, lisans") { nav.go("connections") }
    Item(Icons.Outlined.Security, "⚡ Tam Yetki", "Tek dokunuşla tüm izinleri sırayla verir") { nav.go("page:wizard") }
    Item(Icons.Outlined.Badge, "Profilim ve Hitap", "Adın, hitap şekli, karakter bilgilerin") { nav.go("page:profile") }
    Item(Icons.AutoMirrored.Outlined.VolumeUp, "Ses ve Konuşma", "Ses, hız, ton, dil") { nav.go("page:sound") }
    Item(Icons.Outlined.Person, "Asistan ve Kişilik", "Karakter, hafıza, davranış") { nav.go("page:persona") }
    Item(Icons.Outlined.Psychology, "Hafıza", "Seni tanır, tercihlerini hatırlar") { nav.go("page:memory") }
    Item(Icons.Outlined.PhoneAndroid, "Telefon Kontrolü", "Uygulamalar, sistem, otomasyon") { nav.go("page:phone") }
    Item(Icons.Outlined.Security, "İzinler", "Mikrofon, depolama, erişilebilirlik") { nav.go("page:perms") }
    Item(Icons.Outlined.Palette, "Arayüz ve Tema", "Renk, arka plan, animasyon") { nav.go("theme") }
    Item(Icons.Outlined.Tune, "Gelişmiş Ayarlar", "Performans, deneysel özellikler") { nav.go("page:advanced") }
    Item(Icons.Outlined.Info, "Hakkında", "Sürüm, güncellemeler, destek") { nav.go("page:about") }
}

@Composable
private fun Banner(res: Int) {
    Image(painterResource(res), null, Modifier.fillMaxWidth().aspectRatio(2.4f).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
}

@Composable
fun SportScreen(vm: MainViewModel, nav: Nav) {
    val st by vm.app.trackers.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    Screen("Spor & Diyet", nav) {
        PillTabs(listOf("Spor Planı", "Diyet Planı"), tab) { tab = it }
        Banner(R.drawable.banner_spor)
        val kilo = if (st.currentKg > 0) "(${fmt(st.currentKg)} kg → Hedef: ${if (st.targetKg > 0) fmt(st.targetKg) + " kg" else "belirle"})" else "(Kilonu gir, hedef belirle)"
        if (tab == 0) {
            Item(Icons.Outlined.FitnessCenter, "Antrenman Programı", "(Günlük / Haftalık / Kas Grupları)") { if (vm.openExpert("sporcu", "Bana seviyeme uygun haftalık bir antrenman programı hazırla. Önce birkaç kısa soru sor.")) nav.go("chat") }
            Item(Icons.Outlined.FitnessCenter, "Spor Takibi", "(Ağırlık, Tekrar, Set, İlerleme)") { nav.go("page:workouts") }
            Item(Icons.Outlined.Restaurant, "Diyet Planı", "(Kalori, Beslenme, Öğün Listesi)") { if (vm.openExpert("diyetisyen", "Bana günlük bir diyet planı hazırla. Önce hedefimi ve alışkanlıklarımı sor.")) nav.go("chat") }
            Item(Icons.Outlined.Badge, "Kilo Takibi", kilo) { nav.go("page:weight") }
            Item(Icons.Outlined.LocalDrink, "Su Takibi", "(Bugün ${st.waterToday()}/${st.waterGoal} bardak)") { nav.go("page:water") }
        } else {
            Item(Icons.Outlined.Restaurant, "Diyet Planı", "(Kalori, Beslenme, Öğün Listesi)") { if (vm.openExpert("diyetisyen", "Bana günlük bir diyet planı hazırla. Önce hedefimi ve alışkanlıklarımı sor.")) nav.go("chat") }
            Item(Icons.Outlined.Calculate, "Kalori Hesapla", "(Yediklerini yaz, tahmini kalori)") { if (vm.openExpert("diyetisyen", "Bugün yediklerimin tahmini kalorisini hesaplamak istiyorum. Neler yediğimi sor.")) nav.go("chat") }
            Item(Icons.Outlined.Badge, "Kilo Takibi", kilo) { nav.go("page:weight") }
            Item(Icons.Outlined.LocalDrink, "Su Takibi", "(Bugün ${st.waterToday()}/${st.waterGoal} bardak)") { nav.go("page:water") }
        }
    }
}

fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else String.format(java.util.Locale("tr"), "%.1f", d)

@Composable
fun HealthScreen(vm: MainViewModel, nav: Nav) = Screen("Sağlık & İlaç", nav) {
    Banner(R.drawable.banner_saglik)
    Item(Icons.Outlined.Medication, "İlaç / Takviye", "(Alım Saatleri ve Bildirim)") { nav.go("page:meds") }
    Item(Icons.Outlined.NoteAlt, "Sağlık Notları", "(Tahlil, Rapor, Doktor Notu)") { nav.go("page:notes:not") }
    Item(Icons.Outlined.MonitorHeart, "Hastalık Takibi", "(Grip, Alerji, Kronik vb.)") { nav.go("page:notes:hastalik") }
    Item(Icons.Outlined.MedicalServices, "Doktor Danış", "(Sağlık sorularını sor)") { if (vm.openExpert("doktor", "Merhaba, bir sağlık sorum var.")) nav.go("chat") }
    Item(Icons.Outlined.HealthAndSafety, "İlk Yardım Bilgileri", "(Acil durum rehberi)") { nav.go("page:firstaid") }
    Hint("EROAİ ve Doktor karakteri gerçek doktor değildir; teşhis ve tedavi için hekime başvurun. Acil durumda 112'yi arayın.")
}

@Composable
fun EducationScreen(vm: MainViewModel, nav: Nav) = Screen("Eğitim & Öğrenme", nav) {
    Banner(R.drawable.banner_egitim)
    NeonRow({ EmojiGlyph("🇬🇧") }, "İngilizce Öğren", "(Sıfırdan - Pratik - Konuşma)") { if (vm.openExpert("lina", "Bana İngilizce öğret. Önce birkaç soruyla seviyemi belirle, sonra plan yap.")) nav.go("chat") }
    NeonRow({ EmojiGlyph("🐍") }, "Python Öğren", "(Temelden İleri Seviye)") { if (vm.openExpert("erhan", "Bana Python öğretir misin? Seviyemi sorup temelden başla.")) nav.go("chat") }
    NeonRow({ EmojiGlyph("📖") }, "Genel Kültür", "(Tarih, Coğrafya, Bilim, Güncel)") { if (vm.openExpert("dede", "Dede, bana ilginç bir tarih bilgisi anlatır mısın?")) nav.go("chat") }
    NeonRow({ EmojiGlyph("📝") }, "Sınav & Pratik", "(Testler, Alıştırmalar)") { if (vm.openExpert("ogretmen", "Sınava hazırlanmak istiyorum. Hangi ders ve sınıf olduğunu sorup bana test sorularıyla pratik yaptır.")) nav.go("chat") }
    NeonRow({ EmojiGlyph("📈") }, "Kişisel Gelişim", "(Hafıza, Odak, Verimlilik)") { if (vm.openExpert("dede", "Dede, odaklanma ve verimlilik için bana tecrübelerinden nasihat verir misin?")) nav.go("chat") }
}

@Composable
fun FunScreen(vm: MainViewModel, nav: Nav) = Screen("Eğlence", nav) {
    NeonRow({ EmojiGlyph("🧒") }, "Yaramaz Çocuk ile oyna", "(Oyun, şaka, sohbet)", Color(0xFFFF8A00)) { if (vm.openExpert("cocuk", "Merhaba! Benimle bir oyun oynar mısın?")) nav.go("chat") }
    NeonRow({ EmojiGlyph("❓") }, "Bilmece Sor", "(Yaramaz Çocuk)", Color(0xFFFF8A00)) { if (vm.openExpert("cocuk", "Bana bir bilmece sorar mısın?")) nav.go("chat") }
    NeonRow({ EmojiGlyph("📜") }, "Dede'den Masal", "(Masal, kıssa, hikâye)", RealGold) { if (vm.openExpert("dede", "Dede, bana güzel bir masal anlatır mısın?")) nav.go("chat") }
    NeonRow({ EmojiGlyph("🔮") }, "Fal Baktır", "(Eğlence amaçlı)", Color(0xFFC026D3)) { if (vm.openExpert("falci", "Bana eğlencesine bir tarot falı bakar mısın?")) nav.go("chat") }
    NeonRow({ EmojiGlyph("🌙") }, "Rüya Yorumla", "(Sembolik yorum)", Color(0xFFC026D3)) { if (vm.openExpert("falci", "Bir rüya gördüm, yorumlar mısın?")) nav.go("chat") }
    Hint("Sesli oynamak için karakteri seçip ana ekrandaki mikrofona dokun. Yaramaz Çocuk sana \"abi\", \"abla\", \"teyze\" diye seslenir; bilmece sorar, oyun öğretir.")
}

@Composable
fun ToolsScreen(vm: MainViewModel, nav: Nav) = Screen("Araçlar", nav) {
    val tools = listOf(
        Triple(Icons.Outlined.Translate, "Çeviri\n(Çok Dil)", "translate"), Triple(Icons.Outlined.ShoppingCart, "Ürün\nKarşılaştırma", "product"),
        Triple(Icons.Outlined.CameraAlt, "Kamera\nAnalizi", "camera"), Triple(Icons.Outlined.GraphicEq, "Ses Değiştirici\n(Canlı)", "voicefx"),
        Triple(Icons.Outlined.Image, "Görüntü\nOluştur", "image"), Triple(Icons.Outlined.EditNote, "Metin\nOluştur", "text"),
        Triple(Icons.Outlined.Description, "Dosya Analizi\n(PDF, Office)", "file"),
        Triple(Icons.Outlined.PhoneAndroid, "Cihaz Bilgisi\n(Telefon)", "device"),
    ).filter { com.erhanyaman.sari.util.FeatureFlags.toolVisible(it.third) }
    tools.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (icon, label, id) ->
                Column(Modifier.weight(1f).aspectRatio(0.9f).neon(Gold, 16.dp).clip(RoundedCornerShape(16.dp)).clickable { if (id == "device") nav.go("page:device") else nav.go("tool:$id") }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(icon, null, tint = Gold, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(label, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 15.sp)
                }
            }
        }
    }
}

private val themeColors = listOf(0xFFFF2D55 to "Kırmızı (Varsayılan)", 0xFFA855F7 to "Mor", 0xFFF5B942 to "Altın", 0xFF22C55E to "Yeşil", 0xFF2F80FF to "Mavi", 0xFFB8BCC6 to "Siyah")

@Composable
fun ThemeProfileScreen(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val tick by app.settings.changes.collectAsState()
    val st by app.trackers.state.collectAsState()
    val lic by app.license.status.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    Screen("Tema & Profil", nav) {
        PillTabs(listOf("Tema", "Arka Plan", "Animasyon"), tab) { tab = it }
        when (tab) {
            0 -> themeColors.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (c, name) ->
                        val sel = remember(tick) { app.settings.accent } == c
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1.15f).neon(Color(c), 14.dp, glow = sel).clip(RoundedCornerShape(14.dp)).clickable { app.settings.accent = c }) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val col = Color(c)
                                    for (k in 0 until 3) drawLine(Brush.linearGradient(listOf(Color.Transparent, col, Color.White, col, Color.Transparent), Offset(0f, size.height), Offset(size.width, 0f)),
                                        Offset(size.width * 0.1f, size.height * (0.75f - k * 0.08f)), Offset(size.width * 0.9f, size.height * (0.35f - k * 0.08f)), strokeWidth = 6f - k * 1.5f, cap = StrokeCap.Round)
                                }
                                if (sel) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp).border(2.dp, Color.White, CircleShape).background(Color(c), CircleShape))
                            }
                            Text(name, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            1 -> Panel {
                Body("Arka plan")
                Hint("Siyah zemin üzerinde seçtiğin tema renginde neon sis ve mor ışık kullanılır. Tema rengini değiştirmek arka plan ışıltısını da değiştirir.")
                QualityOption("Yüksek kalite", "Işıltılar, parçacıklar ve halkalar tam hâliyle.", remember(tick) { app.settings.highQuality }) { app.settings.highQuality = true }
                QualityOption("Performans", "Düşük donanımlı cihazlar için sade çizim, saniyede 30 kare.", !remember(tick) { app.settings.highQuality }) { app.settings.highQuality = false }
            }
            else -> Panel {
                Body("Karakter takma animasyonu")
                Hint("Karakter değişince: enerji halkası → ışığa dönüşme → ses dalgası → parçacıklarla yeni portre → renk halkası. Performans modunda kısa ve sade oynar.")
                androidx.compose.material3.Button(onClick = {
                    val all = app.chips.chips.value
                    val cur = app.chips.active.value
                    app.voice.transition.value = cur to (all.firstOrNull { it.id != cur.id && vm.canUse(it) } ?: cur)
                }) { Text("Önizle") }
            }
        }
        // Profil karti
        Column(Modifier.fillMaxWidth().neon(Gold, 20.dp).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                val all by app.chips.chips.collectAsState()
                Portrait(all.firstOrNull { it.id == "erhan" } ?: all.first(), Modifier.size(84.dp).border(2.dp, Gold, CircleShape))
                if (vm.isPremium) Box(Modifier.align(Alignment.TopEnd).background(RealGold, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                    Text("VIP", color = Color(0xFF3A2400), fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
            Text("EROAİ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(if (vm.isPremium) "Pro Üye" else if (lic.valid) "Misafir Üye" else "Ücretsiz Üye", color = Color(0xFFCFC6CB), fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("${fmt(st.currentKg)} kg", "Mevcut Kilo", Modifier.weight(1f))
                Stat("${fmt(st.targetKg)} kg", "Hedef Kilo", Modifier.weight(1f))
                Stat("${st.streak()} Gün", "Spor Serisi", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("Hedef İlerleme", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("%${(st.progress * 100).toInt()}", color = Color.White)
            }
            LinearProgressIndicator({ st.progress }, Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)), color = Gold, trackColor = Color(0xFF2A1218))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f).neon(Gold, 12.dp, glow = false).clip(RoundedCornerShape(12.dp)).clickable { nav.go("page:chart") }.padding(10.dp), horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.AutoMirrored.Outlined.ShowChart, null, tint = Gold); Text(" Gelişim Grafiği", color = Color.White, fontSize = 13.sp)
                }
                Row(Modifier.weight(1f).neon(Gold, 12.dp, glow = false).clip(RoundedCornerShape(12.dp)).clickable { nav.go("page:weight") }.padding(10.dp), horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Flag, null, tint = Gold); Text(" Hedeflerim", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Stat(v: String, l: String, m: Modifier) {
    Column(m.neon(Gold, 12.dp, glow = false).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(l, color = Color(0xFFCFC6CB), fontSize = 10.sp)
    }
}

/** Ayarlar ve diger alt sayfalar. */
@Composable
fun GenericPage(id: String, vm: MainViewModel, nav: Nav, activity: MainActivity) {
    val titles = mapOf(
        "license" to "Lisans ve Premium", "gemini" to "Yapay Zekâ Anahtarı", "groups" to "WhatsApp Grupları", "memory" to "Hafıza", "auto" to "Hatırlatıcı ve Otomasyon",
        "perms" to "İzinler", "device" to "Cihaz Bilgisi", "update" to "Güncelleme", "logs" to "Kayıtlar", "apps" to "Uygulamalar", "sound" to "Ses ve Konuşma",
        "background" to "Arka Planda Çalışma", "lang" to "Dil", "story" to "Hikâye Modu", "history" to "Sohbet Geçmişi", "inbox" to "Bildirimler", "about" to "Hakkında",
        "create" to "Yeni Karakter", "persona" to "Asistan ve Kişilik", "phone" to "Telefon Kontrolü", "advanced" to "Gelişmiş Ayarlar", "expertsettings" to "Uzman Ayarları", "profile" to "Profilim ve Hitap", "progress" to "İlerleme Takibi", "phonelog" to "Mesajlar ve Aramalar", "wizard" to "Tam Yetki", "weather" to "Hava Durumu", "radio" to "ERO FM", "music" to "ERO FM Müzik", "backup" to "Beyin Yedeği", "matches" to "Maç Sonuçları", "store" to "Premium Satın Al", "shop" to "Mağaza", "promo" to "Promosyon Kodu",
        "weight" to "Kilo Takibi", "water" to "Su Takibi", "workouts" to "Spor Takibi", "meds" to "İlaç / Takviye", "notes:not" to "Sağlık Notları",
        "notes:hastalik" to "Hastalık Takibi", "firstaid" to "İlk Yardım Bilgileri", "chart" to "Gelişim Grafiği",
    )
    SubPageScaffold(titles[id] ?: "", { nav.back() }) {
        when (id) {
            "license" -> LicensePage(vm)
            "gemini" -> GeminiPage(vm)
            "groups" -> GroupsPage(vm)
            "memory" -> MemoryPage(vm)
            "auto" -> AutomationPage(vm)
            "perms" -> PermissionsPage(vm, activity)
            "device" -> DevicePage(vm)
            "update" -> UpdatePage(vm)
            "logs" -> LogsPage(vm)
            "apps" -> Box(Modifier.height(620.dp)) { AppsScreen(vm) }
            "sound" -> { VoiceTuning(vm); SoundPage(vm) }
            "background" -> BackgroundPage(vm)
            "lang" -> LanguagePage(vm)
            "story" -> StoryPage(vm)
            "history" -> CharacterHistoryPage(vm)
            "profile" -> ProfilePage(vm)
            "progress" -> ProgressPage(vm)
            "phonelog" -> PhoneLogPage(vm)
            "wizard" -> SetupWizard(vm, activity) { nav.back() }
            "promo" -> PromoPage(vm)
            "weather" -> WeatherPage(vm)
            "radio" -> RadioPage(vm, nav)
            "music" -> MusicPage(vm)
            "backup" -> BackupPage(vm)
            "matches" -> MatchesPage(vm)
            "store" -> StorePage(vm, nav)
            "shop" -> ShopPage(vm, nav)
            "inbox" -> InboxPage(vm)
            "about" -> { AboutPage(); UpdatePage(vm) }
            "create" -> Hint("Yeni karakterleri yalnızca yönetici ekleyebilir.")
            "persona" -> PersonaPage(vm, nav)
            "expertsettings" -> ExpertSettingsPage(vm)
            "phone" -> {
                NeonRow({ IconGlyph(Icons.Outlined.Apps) }, "Uygulamalar", "Uygulamaları tanıt, takma ad ver") { nav.go("page:apps") }
                NeonRow({ IconGlyph(Icons.Outlined.Groups) }, "WhatsApp Grupları ve Kişiler", "Grup 1 → GOSB GÜVENLİK gibi") { nav.go("page:groups") }
                NeonRow({ IconGlyph(Icons.Outlined.AutoMode) }, "Hatırlatıcı ve Otomasyon", "Zamanlı görevler, pil uyarısı") { nav.go("page:auto") }
                NeonRow({ IconGlyph(Icons.Outlined.PhoneAndroid) }, "Cihaz Bilgisi", "RAM, depolama, pil, ekran") { nav.go("page:device") }
                NeonRow({ IconGlyph(Icons.Outlined.BatteryChargingFull) }, "Arka Planda Çalışma", "Pil optimizasyonu, Xiaomi ayarları") { nav.go("page:background") }
            }
            "advanced" -> {
                NeonRow({ IconGlyph(Icons.Outlined.Key) }, "Lisans ve Premium", "Seri anahtar, Pro/Sınırsız") { nav.go("page:license") }
                NeonRow({ IconGlyph(Icons.Outlined.SmartToy) }, "Yapay Zekâ Anahtarı ve Ses Modeli", vm.app.settings.liveModel) { nav.go("page:gemini") }
                NeonRow({ IconGlyph(Icons.Outlined.Language) }, "Dil", "Asistanın konuşma dili") { nav.go("page:lang") }
                NeonRow({ IconGlyph(Icons.Outlined.Book) }, "Hikâye Modu", "Uzun, canlı hikâyeler") { nav.go("page:story") }
                NeonRow({ IconGlyph(Icons.Outlined.SystemUpdate) }, "Güncelleme", "Yeni sürümleri kontrol et") { nav.go("page:update") }
                NeonRow({ IconGlyph(Icons.AutoMirrored.Outlined.ListAlt) }, "Kayıtlar", "API ve hata kayıtları") { nav.go("page:logs") }
                NameOnlyPanel(vm)
            }
            "weight" -> WeightPage(vm)
            "water" -> WaterPage(vm)
            "workouts" -> WorkoutPage(vm)
            "meds" -> MedsPage(vm)
            "notes:not" -> NotesPage(vm, "not")
            "notes:hastalik" -> NotesPage(vm, "hastalik")
            "firstaid" -> FirstAidPage()
            "chart" -> ChartPage(vm)
            else -> Hint("Sayfa bulunamadı.")
        }
    }
}

@Composable
private fun NameOnlyPanel(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    Panel {
        SwitchLine("Yalnız adını söyleyince cevap ver", remember(tick) { s.nameOnly }) { s.nameOnly = it }
        Hint("Açıkken karakter yalnız adını duyunca cevap verir (ör. \"Lina, saat kaç?\"). Cevabından sonraki birkaç saniye adsız da dinler.")
        SwitchLine("Arka planda dinlemeye devam et", remember(tick) { s.backgroundListen }) { s.backgroundListen = it }
    }
}

@Composable
private fun PersonaPage(vm: MainViewModel, nav: Nav) {
    val chips by vm.app.chips.chips.collectAsState()
    val active by vm.app.chips.active.collectAsState()
    chips.forEach { c ->
        Row(Modifier.fillMaxWidth().neon(Color(c.color), 16.dp, glow = c.id == active.id).clip(RoundedCornerShape(16.dp)).clickable { vm.selectCharacter(c) }.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Portrait(c, Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.name, color = Color.White, fontWeight = FontWeight.Bold)
                    if (c.premium) Icon(Icons.Outlined.Lock, null, tint = RealGold, modifier = Modifier.padding(start = 6.dp).size(14.dp))
                }
                Text("${c.title} · Ses: ${c.voice}", color = Color(0xFFCFC6CB), fontSize = 12.sp)
            }
            Text(if (c.id == active.id) "Takılı" else "Tak", color = Gold, fontSize = 13.sp)
        }
    }
    NeonRow({ IconGlyph(Icons.Outlined.AccountCircle) }, "Uzman Ayarları", "Otomatik yönlendirme, onay, veri paylaşımı") { nav.go("page:expertsettings") }
}

@Composable
fun VoiceTuning(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    SectionLabel("Ses perdesi ve hızı")
    Panel {
        val p = remember(tick) { s.voicePitchAdj }
        val sp = remember(tick) { s.voiceSpeedAdj }
        Body("Ton: ${"%.2f".format(p)}×")
        GoldSlider(p, { s.voicePitchAdj = it }, Modifier.fillMaxWidth(), 0.7f..1.4f)
        Body("Hız: ${"%.2f".format(sp)}×")
        GoldSlider(sp, { s.voiceSpeedAdj = it }, Modifier.fillMaxWidth(), 0.75f..1.3f)
        Hint("Her karakterin kendi sesi ve tonu vardır (DEDE daha kalın ve yavaş, YARAMAZ daha ince). Buradaki ayar hepsine çarpan olarak uygulanır; yeni konuşmada etkin olur.")
    }
    SectionLabel("Karaktere özel ses tonu")
    Panel {
        val chips by vm.app.chips.chips.collectAsState()
        var sel by remember { androidx.compose.runtime.mutableStateOf(vm.app.chips.active.value.id) }
        Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            chips.forEach { c ->
                Text(c.name, color = if (c.id == sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (c.id == sel) Color(c.color) else Color(0x22FFFFFF)).clickable { sel = c.id }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        val cp = remember(tick, sel) { s.chipPitch(sel) }
        val cs = remember(tick, sel) { s.chipSpeed(sel) }
        Body("Ton (kalın ◀ ▶ ince): ${"%.2f".format(cp)}×")
        GoldSlider(cp, { s.setChipPitch(sel, it) }, Modifier.fillMaxWidth(), 0.7f..1.4f)
        Body("Hız: ${"%.2f".format(cs)}×")
        GoldSlider(cs, { s.setChipSpeed(sel, it) }, Modifier.fillMaxWidth(), 0.75f..1.3f)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.Button(onClick = { chips.firstOrNull { it.id == sel }?.let { vm.app.voice.previewVoice(it) } }) { Text("▶ Önizle") }
            androidx.compose.material3.TextButton(onClick = { s.setChipPitch(sel, 1f); s.setChipSpeed(sel, 1f) }) { Text("Sıfırla") }
        }
        Hint("Yalnızca seçtiğin karaktere uygulanır. Önizle'ye basınca karakter kendi sesiyle kısa bir cümle söyler.")
        val sounds = remember(sel, tick) { com.erhanyaman.sari.data.Sounds.forChip(vm.app, sel) }
        if (sounds.isNotEmpty()) {
            Body("Karakterin efekt sesleri")
            sounds.forEach { snd ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(snd.label.take(40) + if (snd.mood.isNotBlank()) " · ${snd.mood}" else "", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    androidx.compose.material3.TextButton(onClick = { vm.app.clips.playFile(com.erhanyaman.sari.data.Sounds.local(vm.app, snd)) }) { Text("▶") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("kahkaha", "gegirme", "osurma", "sasirma").forEach { k ->
                androidx.compose.material3.TextButton(onClick = { vm.app.voice.playEffect(k) }) { Text("▶ " + k.replaceFirstChar { it.uppercase() }.replace("Gegirme", "Geğirme").replace("Sasirma", "Şaşırma"), fontSize = 12.sp) }
            }
        }
    }
}
