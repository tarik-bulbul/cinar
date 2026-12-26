# Çınar'ı Code On The Go ile derleme

İlk derlemede internet açık olsun. Kitaplıklar ve iki yapay zekâ modeli bir kez iner (yaklaşık 9 MB model). Sonraki derlemeler internetsiz çalışır.

1. `cinar-android.zip` dosyasını Dosyalarım uygulamasında aç, çıkar.
2. `Cinar` klasörünü dahili depolamadaki `CodeOnTheGoProjects` klasörüne taşı.
3. Code On The Go'da **Open a saved project** ("Mevcut projeyi aç") seç, `Cinar` projesini aç.
4. Üstte eşitleme isterse **Sync project** ("Projeyi eşitle") seç. Bitmesini bekle.
5. **Quick run** ("Hızlı başlat") düğmesine dokun. Kurulum sorusunu onayla.
6. Çınar'ı aç, **Başlat**'a dokun, kamera iznini ver.

## Bir şey takılırsa

| Belirti | Yapılacak |
|---|---|
| `No cached version ... available for offline mode` | Preferences > Build & Run > Additional Gradle flags içinde `--offline` seçiliyse kaldır, yeniden derle. |
| `efficientdet... inmedi` ya da `face_landmarker... inmedi` | İnterneti aç, yeniden derle. Olmazsa iki dosyayı `app/build.gradle.kts` içindeki adreslerden indir, aynı adla `app/src/main/assets` klasörüne koy. |
| `App signature conflict` | Başka bir bilgisayarda derlenmiş Çınar kurulu. Önce Ayarlar > Kayıtlar > Yedek al, sonra eskisini kaldır. |
| Ekran kapanınca ölçüm duruyor | Ayarlar > Pil kısıtlaması içinde Çınar'ı kısıtlama dışına al. |
| "Yüz görünmüyor" | Sağ üstteki kamera simgesiyle görüntüye bak. Yüzün kadrajda ve aydınlık olmalı. |

## Web sürümündeki kayıtları taşıma

Web sürümünde Ayarlar > Yedek indir. Android sürümünde Ayarlar > Yedek yükle.

## Dosyalar

| Yer | İş |
|---|---|
| `cekirdek/Takip.kt` | Masada, dışarıda, mola süreleri |
| `cekirdek/KisiSecici.kt` | En büyük silüeti kullanıcı sayar |
| `cekirdek/Bakis.kt` | Baş ve iristen bakış yönü |
| `cekirdek/Bolge.kt` | Öğrenilen çalışma alanı ve üst sınır |
| `cekirdek/Belirtiler.kt` | Dalgınlık belirtileri |
| `cekirdek/OdakModeli.kt` | Yanıtlarından öğrenen model |
| `cekirdek/DikkatMotoru.kt` | Öğrenme, puan, uyarı kararı |
| `Metin.kt` | Uyarı ve öneri metinleri |
| `assets/arayuz/` | Ekran |

Yazı tipi: National Park (SIL OFL). Modeller: MediaPipe EfficientDet-Lite0 ve Face Landmarker (Apache 2.0).
