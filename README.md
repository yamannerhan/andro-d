# SARI AI MOBILE PRO (Android)

ERHAN YAMAN tarafından tasarlanan SARI asistanının Android sürümü. Kotlin + Jetpack Compose, Google Gemini API,
masaüstü SARI ile **aynı SERIAL lisans sistemi** (kayıt defteri: [`yamannerhan/erhann/licenses.json`](https://github.com/yamannerhan/erhann/blob/main/licenses.json)).

## Kurulum
1. [Releases](https://github.com/yamannerhan/andro-d/releases/latest) sayfasından `SARI-AI-MOBILE-PRO-1.0.X.apk` dosyasını indirin.
2. Telefonda kurun (bilinmeyen kaynaklara izin verin).
3. Ayarlar > Lisans: seri anahtarı girin. Ayarlar > Gemini API: kendi API anahtarınızı girin (aistudio.google.com/apikey).
4. Ayarlar > İzinler: mikrofon, rehber, bildirim; ekran okuma/WhatsApp için "SARI Ekran Asistanı" erişilebilirlik izni.

Güncellemeler: Uygulama 12 saatte bir ve her açılışta bu deponun son Release'ini kontrol eder; "Güncelle" ile indirip
**üstüne** kurar (veriler korunur). Her `main` push'unda GitHub Actions testleri çalıştırır, APK'yı imzalar ve yeni Release yayınlar.

## Özellik durumu (dürüst liste)
| Özellik | Durum |
|---|---|
| SERIAL lisans (Ed25519 + licenses.json) | ✅ Birim testli, masaüstü ile birebir |
| Gemini sohbet, model listesi, bağlantı testi, şifreli anahtar | ✅ Gerçek REST API |
| Türkçe ses tanıma + sesli yanıt (TTS) | ✅ Android SpeechRecognizer / TextToSpeech |
| Uygulama tanıtma (gerçek paket, takma ad, varsayılan, belirsizlikte sorma) | ✅ |
| Komut ayrıştırma (yerel Türkçe + Gemini eylem önerisi → doğrulama → onay) | ✅ Birim testli |
| Telefon bilgileri (RAM, depolama, pil, ısı, ekran, ağ, kullanım) | ✅ Erişilemeyen değerler "Erişilemiyor" |
| Rehberden arama (onaylı) | ✅ |
| WhatsApp kişiye mesaj (onaylı) | ✅ Erişilebilirlik ile Gönder'e basar |
| WhatsApp grup mesajı (onaylı, birebir grup adı doğrulamalı) | ⚠️ Erişilebilirlik otomasyonu; gerçek cihazda test edilmedi, WhatsApp arayüzü değişirse durur ve nedenini söyler |
| Ekran okuma / onaylı dokunma / kaydırma | ✅ Erişilebilirlik düğmesi ile |
| Ekran görüntüsünü Gemini ile analiz (her seferinde onay) | ✅ Android 11+ |
| İnternet araştırması + ürün karşılaştırma (kaynaklı) | ✅ Gemini Google Search grounding |
| Play Store'da uygulama bulma | ✅ Yükleme kullanıcıda |
| Hafıza (notlar, eşleştirmeler; görüntüle/düzenle/sil) | ✅ Room |
| Otomasyon (hatırlatma, sabah hava durumu, pil uyarısı) | ✅ WorkManager |
| Uygulama içi güncelleme | ✅ GitHub Releases |
| Gmail okuma/silme (Gmail API + OAuth) | ❌ Google Cloud OAuth istemcisi gerektirir; şu an mail uygulamasını açar / taslak oluşturur |
| OpenCV / ML Kit OCR | ❌ Eklenmedi; erişilebilirlik metni + Gemini görsel analizi kullanılıyor |
| Root modülü, finansal işlemler | ❌ Bilinçli olarak yok |
| Arka planda "SARI" uyandırma kelimesi | ❌ Yok (gizli sürekli dinleme yapılmaz); uygulama içi konuşma modu + ana ekran kısayolu var |

## Geliştirme
`./gradlew testDebugUnitTest assembleDebug` — JDK 17, Android SDK 35. Mimari: tek `app` modülü, paketler
`license`, `security`, `ai`, `voice`, `memory`, `apps`, `command`, `phone`, `vision`, `messaging`, `email`, `automation`, `update`, `ui`.
Analiz raporu: [docs/ANALIZ_RAPORU.md](docs/ANALIZ_RAPORU.md).
