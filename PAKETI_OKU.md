# Organik Atölye 1.6 — ayrıntılı kaynak paketi

Bu paket, son kaydedilmiş 1.6 sürümünün **tüm 57 özgün kaynak ve proje dosyasını**, testlerini, imza anahtarını ve sürüm doğrulama raporunu içerir. Özgün dosyalar bayt düzeyinde korunmuştur. Bu paketleme sırasında uygulamanın kodu, davranışı, sürüm numarası veya soru üretimi değiştirilmemiştir.

Android uygulaması Java ile yazılmış bir WebView kabuğunda çalışan yerel HTML/CSS/JavaScript dosyalarından oluşur. Kimya motoru APK içindedir. Uygulamanın çalışması için sunucu, internet bağlantısı veya soru paketi indirilmesi gerekmez.

## Nereden başlamalı?

| Amaç | Belge |
| --- | --- |
| Uygulamanın kullanımı, puanlar ve kapsam | [README.md](README.md) |
| Proje katmanları, modüller ve çalışma akışı | [docs/MIMARI.md](docs/MIMARI.md) |
| Molekül üretimi, adlandırma ve cevap denetimi | [docs/KIMYA_MOTORU.md](docs/KIMYA_MOTORU.md) |
| Android APK derleme ve tarayıcıda önizleme | [docs/DERLEME.md](docs/DERLEME.md) |
| Testlerin amacı ve çalıştırma sırası | [docs/TESTLER.md](docs/TESTLER.md) |
| Yerel kayıtlar, yedekleme ve güncelleme ilişkisi | [docs/VERI_VE_YEDEKLEME.md](docs/VERI_VE_YEDEKLEME.md) |
| Her dosyanın görevi | [docs/DOSYA_REHBERI.md](docs/DOSYA_REHBERI.md) |
| Sürüm bilgileri ve doğrulamanın sınırları | [docs/SURUM_VE_KAPSAM.md](docs/SURUM_VE_KAPSAM.md) |
| Makine tarafından okunabilir paket kontrolü | [docs/PAKET_DOGRULAMA.json](docs/PAKET_DOGRULAMA.json) |

## Hızlı başlangıç

Arşivi açtıktan sonra komutları `Organik_Atolye` klasöründe çalıştır:

```bash
# Android SDK 35 ve JDK 17 kurulu ortamda APK üretimi:
export ANDROID_SDK_ROOT=/sdk/konumu
bash build-apk.sh

# Geliştirme testleri için:
npm install
npm test
```

Tam ortam gereksinimleri ve ek testler ilgili teknik belgelerde açıklanır. `npm install` yalnız geliştirme bağımlılıklarını kurar; Android uygulaması npm, Node.js veya Python gerektirmez.

## Pakette neler var?

- Kimya motoru, SVG çizim motoru ve bütün ekranların kaynakları.
- Android Java kaynakları, manifest, ikon, tema ve Gradle dosyaları.
- Mevcut `build-apk.sh` derleme betiği ve aynı uygulamayı güncelleyebilmek için özgün imza dosyası.
- Referans yapılar, otomatik testler, bağımsız RDKit denetimleri ve 1.1–1.6 sürüm notları.
- Mevcut `DOGRULAMA.json` sürüm raporu, ayrıntılı teknik belgeler ve SHA-256 dosya listesi.

Android SDK, JDK, Node.js, Python, `node_modules`, tarayıcı indirmeleri, geçici derleme klasörleri, cihaz ilerleme verileri ve ekran görüntüleri bu kaynak paketine dahil değildir. Derlenmiş APK bu arşivden yeniden üretilebilir; arşiv kaynak dağıtımıdır.

## Dosya bütünlüğü

`PAKET_SHA256SUMS.txt`, kendisi dışındaki bütün dosyaların SHA-256 özetini içerir. Linux veya WSL ortamında proje kökünde:

```bash
sha256sum --check PAKET_SHA256SUMS.txt
```

Bu kontrol dosyaların paketlendikten sonra değişip değişmediğini gösterir. Kimyasal doğruluğu veya APK imzasını doğrulayan bir test değildir.
