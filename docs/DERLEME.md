# Derleme ve yerel önizleme

Komutlar, arşiv açıldıktan sonraki `Organik_Atolye` kök klasöründe çalıştırılır. Kaynaklarda uygulama için bir npm derleme aşaması yoktur; HTML/CSS/JS dosyaları APK'ya doğrudan eklenir.

## Android için mevcut betik

Gereksinimler:

- JDK 17 ve `java` / `keytool` komutlarına erişim.
- Android SDK Platform 35: `platforms/android-35/android.jar`.
- Android Build Tools 35.0.0: `aapt2`, `zipalign`, `core-lambda-stubs.jar`, `lib/d8.jar`, `lib/apksigner.jar`.
- Bash ve Python 3. Windows'ta Bash akışı için uygun WSL/Linux ortamı veya Android Studio kullanılabilir.

```bash
export ANDROID_SDK_ROOT=/sdk/konumu
bash build-apk.sh
```

SDK düzeni farklıysa, betikte mevcut olan iki değişken doğrudan ayarlanabilir:

```bash
export ANDROID_BUILD_TOOLS=/sdk/konumu/build-tools/35.0.0
export ANDROID_PLATFORM_JAR=/sdk/konumu/platforms/android-35/android.jar
bash build-apk.sh
```

Sonuç `build/Organik_Atolye_1.7.apk` olur. Ara çıktılar `build/manual/` altına yazılır. Bunlar kaynak paketinde bulunmaz.

Betik sırasıyla Java sınıflarını derler, Android kaynaklarını paketler, D8 ile DEX üretir, DEX'i APK'ya ekler, hizalar, imzalar ve imzayı doğrular. HTML/CSS/JS için küçültme veya dönüştürme uygulanmaz. SDK ve JDK kuruluysa bu betik Gradle bağımlılıklarını indirmez.

## Kimlik ve imza

| Alan | Değer |
| --- | --- |
| Paket kimliği | `org.organikatolye.offline` |
| Sürüm adı / kodu | `1.7` / `8` |
| En düşük Android | API 26 — Android 8.0 |
| Hedef / derleme SDK | 35 / 35 |
| Java kaynak/hedef seviyesi | 8 |
| İmza dosyası | `signing/organik-atolye.p12` |
| Anahtar takma adı | `organik` |
| Mevcut betikteki anahtar parolası | `(depoya konmaz)` |

İmza dosyası özgün kaynaklardan değiştirilmeden alınmıştır. Mevcut kurulumu güncelleyebilmek için paket kimliği ve bu anahtar korunmalıdır. Betik, imza dosyası yoksa yeni anahtar üretir; o yeni anahtar önceki kurulumun imzasıyla aynı olmaz.

1.6 ve 1.7 için kayıtlı sertifika SHA-256 özeti:

```text
58552689ac12330a75916fd8ba86b9ecc65df11b37841fa8f854e8e9f0d1b051
```

Derleme sonrasında ek imza incelemesi:

```bash
java -jar "$ANDROID_BUILD_TOOLS/lib/apksigner.jar" verify --verbose --print-certs build/Organik_Atolye_1.7.apk
```

Bu son komut için `ANDROID_BUILD_TOOLS` değişkenini ayrıca tanımla. Yeniden üretilen APK'nın dosya özeti, araç sürümleri ve zaman damgaları nedeniyle kayıtlı APK ile farklı olabilir; kaynak varlıkları, paket kimliği ve imza sertifikası karşılaştırılmalıdır. Bayt düzeyinde aynı APK üretimi garanti edilmez.

## Android Studio / Gradle yolu

Kök klasör Android Studio'da proje olarak açılabilir. Kök `build.gradle`, Android Gradle Plugin `8.7.3` kullanır; `app/build.gradle` Java ve SDK yapılandırmasını içerir. JDK 17 ve bu eklentiyle uyumlu Gradle kurulumu gerekir. Arşivde `gradlew` veya Gradle wrapper dosyaları yoktur; Android Studio'nun uyumlu ortamı hazırlanmalıdır. İlk eşitleme araç/bağımlılık indirmesi gerektirebilir.

Gradle dosyalarında özel release imzalama yapılandırması yoktur. Android Studio'nun debug APK'sı özgün güncelleme imzasıyla aynı değildir. Mevcut kurulumla aynı imzayı kullanan hazır akış `build-apk.sh` dosyasıdır.

## Tarayıcı önizlemesi

Android kabuğu olmadan arayüz ve motor yerel bir tarayıcıda incelenebilir:

```bash
cd app/src/main/assets
python3 -m http.server 8000 --bind 127.0.0.1
```

Tarayıcıda `http://127.0.0.1:8000/` açılır. Kayıtlar bu durumda tarayıcının `localStorage` alanındadır. Bu önizleme, Android'in dosya seçicisini, WebView sürümünü veya yerel kayıt köprüsünü doğrulamaz.

## Sonraki sürümde birlikte güncellenecek yerler

Yeni bir sürüm gerçekten hazırlanırsa manifest, `app/build.gradle`, `build-apk.sh` çıktı adı, `package.json`, arayüzdeki sürüm metni, README ve doğrulama raporu tutarlı tutulmalıdır. Bu kaynak paketleme işleminde bunların hiçbiri değiştirilmemiştir.
