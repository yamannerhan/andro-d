# Karakter animasyon sistemi (EROAİ)

Her karakterin parçaları ve iskeleti ayrı klasörde: `app/src/main/assets/rigs/<id>/` (`rig.json` + `*.webp`).
Uygulamada `ui/rig/RigAvatar.kt` (çizim) ve `ui/rig/RigBrain.kt` (davranış) bu klasörleri okur; bir karakterin
klasörü varsa ana ekranda otomatik olarak hareketli hâli gösterilir (DAYI kendi `DayiAvatar`'ını kullanır).

## Ne hareket ediyor
- Ağız: karakterin o an söylediği harflere ve ses şiddetine göre (a / e / o / küçük ağız katmanları).
- Gözler: rastgele aralıklarla kırpma (kapalı göz katmanı), boşta kısa bakışlar (yan bakış, düşünme ifadesi).
- Duygu: konuşma metnine göre baş değişir (gülme, şaşırma, kızma, üzülme, düşünme, aşk, çılgın, göz kırpma).
- Baş: nefes, konuşurken sallanma, duyguya göre titreme / geri çekilme; gövde nefes ve ağırlık aktarma.
- AVUKAT: bağımsız kollar ve el hareketleri (işaret, açık el, yumruk) konuşurken değişir.
- Karaktere özel: DELİ (zıplama, kafa sallama, dans, çılgın gözler), DİL HOCASI (sakız balonu şişirip patlatır),
  ERO FM (müziğe uyar gibi baş sallama), DOKTOR / DİYETİSYEN / ERHAN / SPORCU / FALCI (boşta kendi pozları:
  teleskop, salata, domates, köpek, top, çay…). Pozlar yalnızca karakter susarken gelir; konuşunca dudak
  senkronu için hemen iskelete döner.

## Yeniden üretme
`spec_<id>.py` karakterin atlas koordinatlarını, baş/ağız/göz yerlerini ve pozlarını tanımlar.
`python3 build.py spec_<id>` parçaları keser, alfa kenarlarını temizler, Real-ESRGAN ile büyütür, yüz
katmanlarını üretir ve `rigs/<id>/` klasörünü yazar. `preview.py` aynı kurallarla önizleme çizer.
Gereken: Python 3, Pillow, OpenCV, PyTorch, spandrel ve Real-ESRGAN ağırlıkları (`RealESRGAN_x4plus.pth`,
`RealESRGAN_x4plus_anime_6B.pth`). Spec dosyalarındaki atlas yolları kaynak ZIP'lerin açıldığı yere göre düzenlenmeli.
