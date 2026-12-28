# Dosya rehberi

> Boyutlar 1.6 paketine aittir; 1.7'de dosyalar yeniden biçimlendirildi.

Aşağıdaki yollar `Organik_Atolye` köküne göredir. Özgün 57 dosyanın tamamı korunmuştur. Boyutlar sıkıştırılmamış bayt cinsindedir.

## Özgün kaynaklar ve proje dosyaları

| Dosya | Bayt | Görev |
| --- | ---: | --- |
| `.gitignore` | 62 | Yerel derleme ve test çıktılarına ilişkin dışlama kuralları. |
| `DOGRULAMA.json` | 16,771 | Mevcut 1.6 sürümünün test, karşılaştırma ve APK doğrulama raporu. |
| `GUNCELLEME_1.1.md` | 4,152 | 1.1 sürümünün tarihsel değişiklik ve doğrulama notları. |
| `GUNCELLEME_1.2.md` | 5,093 | 1.2 sürümünün tarihsel değişiklik ve doğrulama notları. |
| `GUNCELLEME_1.3.md` | 2,201 | 1.3 sürümünün tarihsel değişiklik ve doğrulama notları. |
| `GUNCELLEME_1.4.md` | 3,422 | 1.4 sürümünün tarihsel değişiklik ve doğrulama notları. |
| `GUNCELLEME_1.5.md` | 2,458 | 1.5 sürümünün tarihsel değişiklik ve doğrulama notları. |
| `GUNCELLEME_1.6.md` | 2,041 | 1.6 sürümünün tarihsel değişiklik ve doğrulama notları. |
| `README.md` | 7,011 | Kullanım, puan, kapsam, kısa derleme ve doğrulama açıklamaları. |
| `app/build.gradle` | 336 | Android modülü: paket, sürüm, SDK ve Java seviyesi. |
| `app/src/main/AndroidManifest.xml` | 833 | Android uygulama/etkinlik bildirimi, sürüm ve izin durumu. |
| `app/src/main/assets/answers.js` | – | 1.7: cevap okuma, yazım toleransı ve ret nedeni. |
| `app/src/main/assets/app.js` | 20,742 | Adlandırma oyunu, puan, yanlışlar, sekmeler, ayarlar ve kayıt akışı. |
| `app/src/main/assets/chemistry.js` | 57,107 | Ortak atom/bağ modeli, üretim, IUPAC adlandırma, eşdeğer adlar ve cevap kontrolü. |
| `app/src/main/assets/curriculum.js` | 6,365 | IUPAC özet kuralları, karbon kökleri ve konu sınırları. |
| `app/src/main/assets/examples-chemistry.js` | 5,349 | Seçili motiflerle veya bağımsız rastgele öğretici molekül üretimi. |
| `app/src/main/assets/examples.js` | 2,875 | IUPAC sekmesindeki puansız örnek oluşturucunun arayüzü. |
| `app/src/main/assets/functional-chemistry.js` | 12,360 | Grafikten grup motiflerini bulma, özetleme ve tek gruplu üretim. |
| `app/src/main/assets/functional.js` | 8,596 | Ayrı fonksiyonel grup oyununun cevap, puan, yanlış ve kayıt akışı. |
| `app/src/main/assets/index.html` | 17,616 | Tüm ekranların HTML yapısı ve betik yükleme sırası. |
| `app/src/main/assets/render.js` | 7,845 | Grafik yerleşimi, SVG yarı açık/çizgi-bağ çizimi ve numaralandırma. |
| `app/src/main/assets/style.css` | 21,627 | Telefon/tablet yerleşimi, görsel tasarım ve ekran bileşenleri. |
| `app/src/main/java/org/organikatolye/offline/MainActivity.java` | 7,222 | WebView, yerel varlık sunumu, Native köprüsü, dosya seçici ve Android geri tuşu. |
| `app/src/main/res/drawable/ic_launcher.xml` | 658 | Uygulama ikonunun vektör kaynağı. |
| `app/src/main/res/values/styles.xml` | 608 | Android tema ve pencere stilleri. |
| `build-apk.sh` | 2,420 | Java, AAPT2, D8, zipalign ve apksigner ile mevcut APK üretim akışı. |
| `build.gradle` | 69 | Kök Android Gradle Plugin sürümü. |
| `gradle.properties` | 55 | Gradle JVM ve AndroidX yapılandırması. |
| `package.json` | 1,028 | Node test komutları ve yalnız geliştirmede kullanılan bağımlılıklar. |
| `settings.gradle` | 274 | Gradle proje adı, Android modülü ve bağımlılık depoları. |
| `signing/organik-atolye.p12` | 2,666 | Mevcut kurulumu aynı sertifikayla güncellemek için özgün imza anahtarı. |
| `tests/browser.test.cjs` | 4,948 | Ana oyunun çevrimdışı tarayıcı, görünüm, çizim ve kayıt testleri. |
| `tests/chemistry.test.cjs` | 3,017 | Referans adlandırmaları, üretilen yapılar ve uzun soru akışı. |
| `tests/drawing.test.cjs` | 1,443 | Referans SVG ve desteklenen cis/trans çizim denetimleri. |
| `tests/examples-browser.test.cjs` | 3,500 | Öğretici üretimin ekran boyutu, çevrimdışı ve oyun bağımsızlığı testleri. |
| `tests/examples-ui.test.cjs` | 3,785 | Öğretici seçimler, isim gösterimi ve puansız arayüz akışı. |
| `tests/examples.test.cjs` | 3,836 | Seçim birleşimleri, özellik eşleşmesi ve rastgele üretim kontrolleri. |
| `tests/examples_rdkit.py` | 3,188 | Öğretici örneklerin bağımsız formül/değerlik/SMARTS doğrulaması. |
| `tests/fixtures.json` | 100,086 | 81 test referansının grafikleri ve beklenen adları; çalışma zamanı soru bankası değildir. |
| `tests/functional-browser.test.cjs` | 4,614 | Grup oyununun çevrimdışı telefon/tablet ve kalıcılık kontrolleri. |
| `tests/functional-ui.test.cjs` | 6,966 | Grup oyunu cevap, ayrı puan, yanlış, tekrar ve aktarım senaryoları. |
| `tests/functional.test.cjs` | 4,004 | 13 sınıfta tam bir gruplu üretim ve uzun oturum testleri. |
| `tests/functional_rdkit.py` | 2,517 | Tek gruplu yapıların bağımsız SMARTS ve yapısal kontrolleri. |
| `tests/locants-browser.test.cjs` | 3,739 | Gereksiz/gerekli konumların tarayıcı, yardım ve kayıt regresyonları. |
| `tests/locants-ui.test.cjs` | 3,470 | Konum numarası açıklamasının puan, yanlış, tekrar ve yedek akışına uyumu. |
| `tests/locants.test.cjs` | 5,768 | Grafik temelli isteğe bağlı lokantlar ve gerekli konum/izomer koruması. |
| `tests/make_fixtures.py` | 6,888 | RDKit ile test referanslarını yeniden üretme aracı. |
| `tests/naming-hint-browser.test.cjs` | 3,536 | Grup ve numara yardımlarının birlikte çevrimdışı tarayıcı testi. |
| `tests/naming-hint-ui.test.cjs` | 5,550 | Grup yardımı ödülü, tek kesinti, kalıcılık ve eski kayıt uyumu. |
| `tests/naming-hint.test.cjs` | 3,437 | Adlandırma sorularında motif, tekrar sayısı ve atom sırası bağımsızlığı. |
| `tests/naming_hint_rdkit.py` | 2,257 | Adlandırma yardımındaki grup etiket/sayılarının bağımsız SMARTS denetimi. |
| `tests/nomenclature.test.cjs` | 4,687 | Uluslararası alfabetik sıra, çokluk ekleri, lokant ve yazım regresyonları. |
| `tests/rdkit_validate.py` | 1,867 | Üretilmiş grafiklerin formül, değerlik ve yapı kimliği denetimi. |
| `tests/retained-prefix-browser.test.cjs` | 2,977 | Alternatif ön ekli cevabın tarayıcıda kabulü ve kalıcılık. |
| `tests/retained-prefix-fixture.cjs` | 425 | Alternatif ön ek regresyonları için paylaşılan test yapıları. |
| `tests/retained-prefix-ui.test.cjs` | 3,717 | Alternatif adların kabulü, yardım ve önceki kayıtların yeniden açılması. |
| `tests/retained-prefix.test.cjs` | 8,753 | Desteklenen ön ek eşdeğerleri, sıralama/numaralandırma ve izomer reddi. |
| `tests/ui.test.cjs` | 7,830 | Ana oyunun puan, yanlış, tekrar, aktarım ve yerel kayıt testleri. |

## Bu kaynak dağıtımına eklenen belgeler

| Dosya | Görev |
| --- | --- |
| `PAKETI_OKU.md` | Giriş, hızlı başlangıç ve belge bağlantıları. |
| `docs/MIMARI.md` | Katmanlar, bağımlılıklar, modüller ve veri akışı. |
| `docs/KIMYA_MOTORU.md` | Grafik modeli, üretim, adlandırma, motifler ve cevap toleransı. |
| `docs/DERLEME.md` | Android ortamı, mevcut betik, imza ve tarayıcı önizlemesi. |
| `docs/TESTLER.md` | Test aileleri, komutlar, girdiler ve doğrulama sınırları. |
| `docs/VERI_VE_YEDEKLEME.md` | Kayıt şeması, iki oyun, yedek ve puan/tekrar akışı. |
| `docs/SURUM_VE_KAPSAM.md` | Sürüm kökeni, kapsam ve paket denetiminin ayrımı. |
| `docs/DOSYA_REHBERI.md` | Bu dosya; özgün dosyaların tam envanteri ve görevleri. |
| `docs/PAKET_DOGRULAMA.json` | Kaynak bütünlüğü, özgün dosya özetleri ve paket kontrol sonucu. |
| `PAKET_SHA256SUMS.txt` | Kendisi dışındaki bütün paket dosyalarının SHA-256 listesi. |

Belge ekleri uygulamanın `app/src/main/assets` dizinini değiştirmez. Derleme çıktıları, SDK, npm bağımlılıkları ve test ekran görüntüleri bu kaynak dağıtımında bulunmaz.
