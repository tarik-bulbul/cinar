# Mimari ve çalışma akışı

## Üç ana katman

| Katman | Dosyalar | Görev |
| --- | --- | --- |
| Android kabuğu | `MainActivity.java`, manifest, kaynaklar | Yerel WebView, ekran alanı/klavye uyumu, kayıt ve dosya seçimi |
| Kimya ve çizim | `chemistry.js`, `answers.js`, `functional-chemistry.js`, `examples-chemistry.js`, `render.js` | Molekül grafiği, üretim, adlandırma, grup tespiti ve SVG çizimi |
| Arayüz ve oturum | `index.html`, `style.css`, `app.js`, `functional.js`, `examples.js`, `curriculum.js` | Ekranlar, kullanıcı cevabı, puan, tekrarlar ve öğretici içerik |

Web varlıklarının tümü `app/src/main/assets/` içindedir. Paketleme sırasında eklenen `docs/` belgeleri bu dizinin dışındadır; uygulama ekranlarına veya APK içeriğine dahil edilmez.

## Başlatma ve yükleme sırası

Android `MainActivity`, `https://appassets.androidplatform.net/assets/index.html` adresini açar. Bu adres ağdan indirilmez: `WebViewClient`, izin verilen dosya adlarını Android varlıklarından okuyup yanıtlar. Dış istekler boş yanıtla karşılanır. Manifestte internet izni yoktur.

`index.html` betikleri şu sırayla yükler:

1. `chemistry.js`, ardından `answers.js` → `Chem`
2. `curriculum.js` → `CURRICULUM`
3. `render.js` → `Draw`
4. `functional-chemistry.js` → `FunctionalChem`
5. `functional.js` → `FunctionalGame`
6. `app.js` → ana oturum ve ekranlar
7. `examples-chemistry.js` → `ExampleChem`
8. `examples.js` → `MoleculeExamples`

Bu sıra, paylaşılan motorların arayüzlerden önce hazırlanmasını sağlar. Bir paketleyici veya modül derleme adımı yoktur. Kimya modülleri ayrıca Node testleri için CommonJS dışa aktarımı sağlar.

## Üç çalışma akışı

**Adlandırma:** `app.js`, ayarlar ve yakın geçmiş ile `Chem.next(...)` çağırır. Dönen soru hem `Draw.svg(...)` ile çizilir hem `Chem.answer(...)` ile değerlendirilir. Doğru/yanlış sonucu, puan ve tekrar kaydı aynı oturum nesnesinde tutulur. `Chem.answerIssue(...)`, gerekli konum numarası eksikliği için mevcut yanlış cevap alanına açıklama verir.

**Fonksiyonel grup oyunu:** `functional.js`, `FunctionalChem.next(...)` kullanır. Aday yapı ortak kimya motorundan gelir. Motif taraması tam bir hedef grup bulunduğunu denetler. Kullanıcının cevabı grup isimleriyle karşılaştırılır. Bileşiğin adı ve varsa yaygın adı yanıttan sonra gösterilir. Oyun, ana kayıt nesnesinin `functional` alanında ayrı istatistik ve yanlış geçmişi tutar.

**Öğretici bileşik oluşturma:** `examples.js`, kullanıcının seçimlerini `ExampleChem.next(...)` ile işler. Motor ortak atom/bağ, adlandırma ve grup tespiti işlevlerini kullanır. Yapı ve adı birlikte gösterilir. Bu akış puan veya yanlış kaydı oluşturmaz; oyun durumunu değiştirmez.

## Arayüz sınırları

`app.js` beş sekmeyi yönetir: Çalış, Gruplar, Yanlışlar, IUPAC ve Ayarlar. IUPAC içindeki örnek oluşturucu kendi görünüm/numaralandırma/büyütme durumunu yönetir. Android geri tuşu önce açık büyütme pencerelerini, sonra etkin sekmeyi ele alır.

Arayüzün testlerde kullanılan erişim noktaları:

| Nesne | Kullanım |
| --- | --- |
| `OrganikApp` | Durumun kopyasını alma, yeni soru, sekme geçişi, tekrar, değerlendirme ve grup yardımı |
| `FunctionalGame` | Grup oyununun kurulması, açılması ve yeniden çizilmesi |
| `MoleculeExamples` | Son öğretici örneğin/seçimlerin kopyası ve üretim işlemi |
| `Native` | Yalnız Android WebView içinde kayıt ve yedek dosyası işlemleri |

## Değişiklik yapılacak yer

| Değişiklik türü | Öncelikli dosya | İlgili denetim |
| --- | --- | --- |
| Ana zincir, lokant, ön ek veya kabul edilen eşdeğer ad | `chemistry.js` | Adlandırma, retained-prefix ve locants testleri |
| Yazım toleransı, ret nedeni açıklaması | `answers.js` | v17 ve locants testleri |
| Grup tespiti ve tek gruplu aday koşulu | `functional-chemistry.js` | Functional ve naming-hint testleri; SMARTS denetimleri |
| Seçime göre öğretici örnek üretimi | `examples-chemistry.js` | Examples ve bağımsız örnek denetimi |
| Çizim yerleşimi | `render.js` | Drawing ve tarayıcı testleri |
| Puan, yanlışlar ve yedek şeması | `app.js`, `functional.js` | UI, aktarım ve tekrar senaryoları |
| Android dosya işlemleri | `MainActivity.java` | APK derleme/imza, ayrıca gerçek Android çalıştırma kontrolü |

Mevcut müfredat veya davranış genişletilmeksizin hazırlanmış bu arşivde bu dosyaların hiçbiri değiştirilmemiştir.
