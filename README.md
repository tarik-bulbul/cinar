# Organik Atölye · 1.5

Türkçe, çevrimdışı Android adlandırma ve fonksiyonel grup çalışmaları. Telefon ve tablet için düzenlenmiştir. Molekül üretimi, adlandırma, çizim, cevap kontrolü, puan, yanlış arşivi ve IUPAC özeti APK'nın içindedir; ilk açılış dahil internet gerekmez. İnternet izni, hesap, sunucu veya indirilecek soru paketi yoktur.

1.5 sürümü adlandırma ve cevap okuma hatalarını düzeltir; üretim motorunun kuralları değişmemiştir (GUNCELLEME_1.5.md).

1.4 sürümü, korunmuş IUPAC dal adları ve geçerli sistematik eşdeğerlerinin kabulünü düzeltir. İzopropil, ter-bütil, sikloheksanil/sikloheksan-1-il gibi alternatifler grafikten hesaplanır; her ad için alfabetik sıra ve gerekirse numaralandırma yeniden belirlenir. İzobütil ve sek-bütil gibi onaylı olmayan ön ekler cevap olarak kabul edilmez. Yaygın ad bilgisi korunur. **Grupları göster**, numaralandırma yardımı, iki oyunun akışı ve kayıtları devam eder. Ayrıntılar **GUNCELLEME_1.4.md** dosyasındadır.

## Kurulum ve kullanım

`Organik_Atolye_1.5.apk` dosyasını Android telefonuna veya tabletine indirip aç. Android 8.0 veya sonrası ve güncel Android System WebView gerekir. Mevcut uygulamayı kaldırmadan APK'yı üzerine kur; aynı paket kimliği ve imza sertifikası kullanılır. İlerlemeni ayrıca Ayarlar'dan yedekleyebilirsin.

**Çalış** sekmesinde molekülün IUPAC adını yaz. Görünüm yarı açık veya çizgi–bağ olarak değiştirilebilir; büyütme ve ana zinciri numaralandırma yardımları vardır. Bileşiğin bilinen farklı yaygın adı varsa her uygun adlandırma sorusunda bilgi satırında gösterilir. Tire, boşluk, parantez, virgül, harf büyüklüğü, Türkçe karakter farkları ve küçük harf hataları tolere edilir; yanlış lokant veya karbon sayısı eşdeğer sayılmaz.

**Grupları göster · −3**, moleküldeki grupların isimlerini ve tekrar sayılarını açar. Sonuç bağ grafiğinden hesaplanır; bileşik adı gösterilmez. Yardım doğru yanıt ödülünden bir kez 3 puan azaltır; mevcut toplam puandan peşin kesinti yapmaz. Cevaptan sonra yardım ücretsizdir. Grup yardımını açmak ana zincir numaralarını açmaz; iki yardım ayrı ayrı kullanılabilir.

| Adlandırma sorusu | Doğru cevap puanı |
| --- | ---: |
| Temel/karma, yardımsız | 10 |
| İleri, yardımsız | 15 |
| Yalnız numaralandırma yardımı | 5 |
| Yalnız grup yardımı, temel/karma | 7 |
| Yalnız grup yardımı, ileri | 12 |
| İki yardım birlikte | 2 |
| Normal tekrar | 4 |
| Grup yardımlı tekrar | 1 |
| Yanlış / bilmiyorum | 0 |

Aynı sorudan ikinci kez puan alınmaz. Tekrar ödülü aynı gün en fazla bir kez verilir. İki farklı günde başarılı tekrar öğrenildi sayılır. Yanlış/bilmiyorum kayıtları 20 dakika sonra hazır olur; istenirse daha erken de açılabilir. **Geç** ödül veya yanlış kaydı oluşturmadan yeni soru açar.

**Gruplar** sekmesinde tam bir fonksiyonel grup taşıyan bileşiğin grubunu yaz. Grup oyununun puanı, yanlışları ve son sorusu adlandırmadan ayrıdır. Bu oyunda bileşiğin IUPAC adı ve varsa bilinen yaygın adı yanıt verildikten sonra açılır. Grup oyununun 10/15 puanlık temel kuralı ve 4 puanlık tekrar ödülü değişmemiştir. Adlandırma ekranındaki yeni yardım bu oyunun puanını etkilemez.

**IUPAC** sekmesi 12 kısa kural, karbon kökleri ve 13 grup/sınıf için yapı–örnek özeti içerir. **Ayarlar** zorluğu ve ana zincirin 4–10 C arasındaki üst sınırını ayarlar; konu kutucukları yalnız adlandırma oyununu filtreler. Daha kısa zincirler de gelir; dallar toplam karbon sayısını artırabilir.

Puan, ayarlar, son sorular, yazılmakta olan cevaplar, yardım durumu ve yanlışlar cihazda saklanır. Ayarlar'daki dışa aktar/içe aktar düğmeleri iki oyunu tek JSON yedeğinde taşır. Geçerli eski yedekler açılır; eski soru ve puanlara kendiliğinden grup yardımı kesintisi uygulanmaz.

## Üretim ve kapsam

`chemistry.js` atom/bağ grafiği üretir, değerliği ve bağlantıyı kontrol eder, ana iskeleti ve IUPAC adını hesaplar. `render.js` aynı grafiği SVG ile çizer. `functional-chemistry.js` grup motiflerini tarar ve tek gruplu adayları seçer; adlandırma yardımı da aynı tarayıcıyı kullanır. `functional.js` ayrı grup oyununun arayüz/kayıt akışını yönetir. Hazır bileşik veya soru listesi kullanılmaz; doğrulama örnekleri çalışma sırasında okunmaz.

Yapı kimliği atom numaraları ve çizim yönünden bağımsızdır. Son 700 yapı kimliği yakın tekrarları azaltır. Küçük konu havuzları dolduğunda tekrar penceresi küçülür ve oyun devam eder. Müfredat ve atom sınırları altında farklı yapı sayısı sonludur.

Adlandırmada alkan, alken, alkin/en-in, doymuş/doymamış karbon halkaları, aromatikler, alkil halojenür, alkol/diol/triol, eter, aldehit/dialdehit, keton/çoklu keton, karboksilik asit/çoklu asit/hidroksi-amino asit, ester, amino ve nitro çalışmaları vardır. Bu konu kapsamı değişmemiştir. Cis/trans yalnız her çift bağ karbonunda bir H bulunan basit alkenlerle sınırlıdır. R/S ve ileri heterohalka adlandırması üretilmez.

Tek gruplu oyunda alken, alkin, aren, halojen, alkol, eter, aldehit, keton, karboksilik asit, ester, amin, nitro ve açil halojenür kullanılır. Ester/karboksil/açil birimleri ayrı O/N/halojen grupları olarak tekrar sayılmaz. Diol gibi bir grubu iki kez taşıyan yapılar elenir. Fenol veya aromatik keton gibi birden fazla grup/birim taşıyan yapılar adlandırma oyununda kalır. Açil halojenür yalnız grup oyununda üretilir; amid üretilmez. Mevcut fenilhidrazin örnekleri adlandırma yardımında hidrazin grubu ile aromatik halka olarak tanınır.

## Derleme ve doğrulama

Android kabuğu Java, arayüz ve kimya motoru HTML/CSS/JavaScript'tir. Harici çalışma zamanı bağımlılığı, CDN veya uzak font yoktur. Paket kimliği `org.organikatolye.offline`, min SDK 26, hedef SDK 35'tir. Android Studio + SDK 35/JDK 17 ile derlenebilir. Alternatif derleme:

```bash
export ANDROID_SDK_ROOT=/sdk/konumu
bash build-apk.sh
```

SDK konumu farklıysa `ANDROID_BUILD_TOOLS` ve `ANDROID_PLATFORM_JAR` doğrudan belirtilebilir. Çıktı `build/Organik_Atolye_1.5.apk` olur. Kişisel imza anahtarı `signing/organik-atolye.p12`; depoya konmaz; yalnız kişisel kaynak zipindedir. Eski kurulumun üzerine güncellemek için aynı anahtar ve paket kimliği korunmalıdır.

**DOGRULAMA.json** sonuçları içerir. Referans adlandırma kontrolleri, üretilmiş grafikleri bağımsız doğrulama, iki oyunun puan/kayıt/yedek akışları ve telefon/tablet arayüzleri kontrol edilir. RDKit; değerlik, formül, yapı kimliği ve SMARTS grup motiflerini denetler; genel IUPAC adlandırma doğruluğunu tek başına kanıtlamaz.

```bash
npm install
python3 -m pip install rdkit
npm test
python3 tests/rdkit_validate.py
python3 tests/functional_rdkit.py
python3 tests/naming_hint_rdkit.py
ORGANIK_BROWSER=/chromium/konumu npm run test:browser
```

Bağımlılıklar geliştirme içindir, APK'ya dahil edilmez. APK v2/v3 imzası ve gömülü varlıkları kontrol edilir. **1.5 sürümü henüz fiziksel Android cihazında veya emülatörde denenmedi.** DOGRULAMA.json 1.4 sonuçlarıdır; 1.5 kontrolleri tests/v15.test.cjs dosyasındadır.
