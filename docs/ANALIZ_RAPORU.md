# SARI AI MOBILE PRO – Kaynak Analiz Raporu (Aşama 1)

Kaynak: `yamannerhan/erhann` (masaüstü SARI 3.0 PRO, build 2026.12.14-64, Python / Windows).

## SERIAL / lisans sistemi (KORUNDU)
| Masaüstü dosyası | Görevi | Android karşılığı |
|---|---|---|
| `kaynak/sistem/desktop_control/license_tools.py` | Seri anahtar çözme, süre, kayıt defteri kontrolü | `license/LicenseCodec.kt`, `license/LicenseEngine.kt` (birebir kurallar) |
| `kaynak/sistem/desktop_control/ed25519.py` | Ed25519 imza doğrulama | BouncyCastle `Ed25519Signer` (aynı RFC 8032 algoritması) |
| `kaynak/kurulum/sari_yonetici.py` | Anahtar ÜRETİMİ + `licenses.json` yayınlama (yalnız sahibinde) | **Değiştirilmedi.** Android'e eklenmedi (gizli anahtar telefona konmaz). |
| `licenses.json` (erhann deposu) | Anahtar kayıt defteri (`id`, `status`) | Telefon `raw.githubusercontent.com/yamannerhan/erhann/main/licenses.json` adresinden okur |

Korunan kurallar: aynı açık anahtar (`c099ee…e4cb`), aynı `SARI-` + base32(12 bayt yük + 64 bayt imza) biçimi,
plan kodları (1 günlük, 2 haftalık, 3 yıllık, 4 sınırsız), Misafir/Pro/Sınırsız katmanları, ilk etkinleştirmeden itibaren süre,
etkinleştirme son tarihi, kayıt defterinde `active` olmayan anahtarın reddi, kayıt defteri yoksa (404) imzanın yeterli olması,
7 günlük çevrimdışı tolerans, 6 saatte bir yeniden kontrol, saat geri alma koruması. Lisanssızken yalnızca sohbet/bilgi/araştırma çalışır.

Uyumluluk testi: `LicenseCodecTest` — test vektörleri orijinal Python `ed25519.py` ile üretildi, Kotlin tarafı birebir çözüyor.
Yönetici aracıyla üretilen gerçek anahtarlar aynı şekilde çalışır (aynı açık anahtar ve biçim).

## Android'e taşınamayan / kaldırılan kısımlar
Windows kontrolü (`winput.py`, `window_tools.py`, `win_organizer.py`, `admin_autostart.py`, `system_tweaks.py`), PC dosya yönetimi,
winget yazılım mağazası, Ollama, telefon→PC uzak bağlantı (`sari_ui/remote.py`, `jarvis_web`), Instagram tarayıcı işçisi.
Bunlar talimat gereği Android sürümünde YOK.

## Uyarlanan kavramlar
| Masaüstü | Android |
|---|---|
| `safety.py` (OK / CONFIRM / BLOCKED) | 3 seviyeli Trusted Security (Serbest / Onaylı / Yüksek güvenlik) |
| `actions/open_app.py` (Türkçe harf indirgeme) | `TurkishText` + `Matcher` + `AppRepository` (gerçek paket adı) |
| `teach_mode.py` / hafıza | Room veritabanı: uygulama, grup, kişi eşleştirmeleri, notlar |
| `updater.py` (GitHub'dan güncelleme) | `Updater.kt` → `yamannerhan/andro-d` GitHub Releases |
| `gemini_models.py` (model seçimi) | Model listesi API'den çekilir, Ayarlar'dan seçilir |
| `web_research.py` | Gemini + Google Search grounding (kaynak bağlantılarıyla) |
