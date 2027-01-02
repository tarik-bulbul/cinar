# Çınar: derin öğrenme motoru, ajan görevleri

Bu belge başka bir Claude ajanına talimattır. Baştan sona oku, sonra başla.
Son güncelleme: 2 Ocak 2027 (İstanbul), A30. A1-A15 bitti, A16 ve A17 yarım. Süren iş: `IS_AKISI.md`. Durum sütunu değişebilir, işe başlamadan önce belgeyi yeniden çek.

## 1. Proje

Çınar, Android tablet için Kotlin uygulaması. Ön kamerayla masada geçen süreyi ve odağı izler. Tek kullanıcısı var. Amaç aklın nerede olduğunu bilmek değil: masada mı, bir işle meşgul mü.

- Kod: `4.1` dalı. `android` dalı yayımlanmış 4.0'dır, doğrudan ona gönderme.
- Ayrıntılı anlatım: `KURULUM.md`, "Derin öğrenme" bölümü.
- Çekirdek (Android'e bağlı değil, JVM'de sınanır): `app/src/main/java/com/tarikbulbul/cinar/cekirdek/`

| Dosya | İş |
|---|---|
| `Ag.kt` | TCN: 60 adım × 26 kanal (20 ölçü, 2 görünürlük, 4 hız), 24 gizli kanal, aralık 1-2-4-8, ortalama ve en büyük havuzlama, ~11 bin ağırlık. İleri ve geri hesap, AdamW |
| `Bellek.kt` | 24 saniyelik anlar, haftalık dosyalar, benzerini eleyen sınır, açı başına `Baglam` (ortanca, yayılma), `Saglama` (CRC32), `yenilik` (etiketsiz tarama) |
| `AgEgitimi.kt` | `AgModeli` (karar, pay, dosya) ve `AgEgitimi` (günlük, haftalık eğitim, sınama, kapı) |
| `Dogrusal.kt` | Ağın yanındaki düzenli lojistik bağlanım, ortak puandaki payı %50 (A8) |
| `AgTakvim.kt` | Eğitim günlüğü, günlük ve haftalık eğitimin vakti |
| `Karne.kt` | Yanıttan önceki yargılar: denge, derin ağın payı, eski yöntemle karşılaştırma |
| `DikkatMotoru.kt` | Belirtiler, hizalama, `derinle` (derin ağın karara katılması) |
| `Kurul.kt` | Dört yöntemin yanıtlardaki isabeti, karardaki payları, kapı (A14) |
| `Serbest.kt` | Eski serbest eğitimin kayıtları ve `araclar/` için; uygulamadaki mod `SessizEgitim.kt` (A28) |
| `EgitimGecmisi.kt`, `EgitimOnerisi.kt` | Tek tek eğitim kayıtları ve silme; sıradaki eğitim (A29) |
| `../EtiketDefteri.kt`, `../EgitimDurumu.kt`, `../SurumKopyasi.kt` | Yanıt ve aralık düzeltme; canlı durum; önceki kopyaya dönüş (A29) |
| `../Merkez.kt` | Sorular, eğitim zamanlaması, kayıt |
| `../AgDeposu.kt` | Dosyalar |

## 2. Değişmez kurallar

1. Her şey tablette ve internetsiz. Görüntü hiçbir zaman dosyaya yazılmaz.
2. Kod tablette çevrimdışı çalışır. Yeni kitaplık ve hazır model kullanılabilir (kullanıcının kararı, 29 Aralık; ayrıntı `IS_AKISI.md`). Önce var olan kitaplıkla olanı seç.
3. Tema ve arayüz düzeni korunur. Arayüze açıklama cümlesi ya da slogan ekleme.
4. Ağın kendi tahmini hiçbir zaman etiket olmaz. Serbest eğitimin kendi etiketi de eğitime girmez, yalnız neyin sorulacağını seçer (A13). Ağdan bağımsız etiketçilerin yumuşak etiketi yalnız öğrenciyi ve düşük payla derin ağı eğitir; sınamaya, kapıya, Karne'ye, Kurul'a ve haftalık sonuca girmez (A18, A24).
5. Dış bölüm (gün % 3) yalnız sınamadır. Erken durdurma, ölçek ve ayar seçimi onu göremez.
6. Rastgele sorular ile seçilen sorular ayrı kalır. `Karne.denge` ve haftalık sonuç yalnız rastgele sorulardan çıkar.
7. Yapay veri, imza anahtarı ve deneme dosyaları (`Yuk`, `AgYuk`, `IleriYuk`, `Benzetim`, yapay `Algilayici`) `4.1` ve `android` dallarına girmez. Depo herkese açıktır. İstisna: `araclar/seyirsinama`, `araclar/serbestsinama`, `araclar/kurulsinama`, `araclar/duyusinama`, `araclar/etiketsinama`, `araclar/ogrencisinama`, `araclar/ogrenciagi` ve `araclar/veri`. Yalnız `araclar/` altında durur, APK'ya girmez.
8. Dosya biçimi değişirse sürüm artar. Eski bellek, karne ve ileri eğitim kayıtları silinmez.
9. Yapay veriyle alınan sonuç gerçek başarı gibi yazılmaz.

## 3. 4.1'de yapılanlar: yeniden yapma, yalnız incele

| No | Eksik | Çözüm |
|---|---|---|
| Y1 | Hiç dağılma yanıtı yokken `Karne.denge` sistemi katılaştırıyordu (100 doğru yanıtta +0,22) | Oranlar ortak yanılma oranından başlar, en çok 0,1 |
| Y2 | Bozuk model ya da bellek dosyası `OutOfMemoryError` ile çökertiyordu, bozuk ağırlıkla karar veriliyordu | CRC32, boyut ve sonluluk denetimi. Sağlaması olmayan 4.0 dosyaları okunur |
| Y3 | Silinen açının numarası yeni açıya verilince eski olağan hâl kullanılıyordu | `AgModeli.yalniz`, `Merkez.agCikar` |
| Y4 | Haftalık eğitim sırasında uygulama kapanınca istek kayboluyordu | `agHemen` eğitim bitince silinir |
| Y5 | Tablet hep ısınırsa haftalık eğitim her saat baştan deneniyor, günlük eğitim hiç yapılmıyordu | `agYarim` yalnız biten eğitimde sıfırlanır |
| Y6 | İleri eğitim geri alınınca derin ağ o kaydı bilmeyi sürdürüyordu | `geri` isteği: eski modelle karşılaştırmadan baştan eğitim |
| Y7 | Yüz hiç görünmezken ağın payı 0,73'tü | Pay, yüzün göründüğü süreyle çarpılır |

## 4. Bu belgeyi yazan oturumun bitirdikleri: yeniden yapma, yalnız incele

| No | İş | Durum |
|---|---|---|
| S1 | Etiketsiz tarama (`Bellek.yenilik`): model yokken de alışılmadık anı sormak | Bitti. Yapay veride günde 2 soruyla 82,9 → 86,8. Günde 4 soruda fark yok (87,7 ve 87,7) |
| S2 | Az örnekte devir sayısı: sabit 9 yerine 16, erken durdurmada en az 12 | Bitti. Sabit 16, eski yönteme göre günde 8 soruda 91,4 → 92,7, günde 3 soruda 85,5 → 86,6. En az 12 kuralı ayrıca ölçülmedi |
| S3 | `OlcumServisi.degisti`: `isci` hazır olmadan çağrılabiliyor (`UninitializedPropertyAccessException`) | Bitti |
| S4 | Emülatörde: eğitim sırasında kapanma, bozuk dosya, 4.0'dan güncelleme, açı silme | Bitti, çökme yok. Kapanma eğitim başlamadan hemen önce denendi, tam eğitimin ortasında denenmedi |

## 5. Ajanın işleri

Her iş ayrı commit. Önce eksikliği gösteren testi yaz, eski kodda düştüğünü gör, sonra düzelt.

### A1. Kapıdaki kazananın laneti
`AgEgitimi.egit`, "Kapı" bölümü. Model her gün aynı dış bölümlerde yarışıyor. Kabul edilen modelin `gormeden` puanları şans eseri iyi olabilir, sonraki iyi adaylar bu yüzden geri çevrilir.
- Ölç: 5 haftalık benzetimde kabul oranı ve gerçek başarının zamanla değişimi.
- Öneri: karşılaştırmada, eldeki model kabul edildikten sonra gelen canlı yanıtlara daha yüksek ağırlık ver. Bunların yargısı `canli` haritasındadır.
- Kabul: en az 6 tohumda ortalama gerçek başarı düşmez, gereksiz red azalır. Yoksa değiştirme, sonucu yaz.

**Sonuç (28 Aralık): denendi, kazanç yok, kod değiştirilmedi.** Bütün sayılar yapay veridendir, gerçek başarı değildir.

Yedi yapay kişi, 35 gün, günde 8 yanıt, 25 etiketsiz an. Her gün eğitim, haftada bir baştan. Aynı adayları dört kapı yargıladı. "Gerçek", hiç görülmemiş 60 gündeki dengeli yüzdedir. "Boşuna red", geri çevrilen ama eldekinden iyi olan adaydır.

| Kapı | 2-5. hafta ortalaması | Son gün | Kabul | Red | Boşuna red |
|---|---|---|---|---|---|
| Şimdiki | 83,7 | 86,1 | 168 | 28 | 20 |
| Canlı yanıt 3 kat ağır | 83,6 | 86,1 | 164 | 32 | 25 |
| Canlı yanıt 8 kat ağır | 83,4 | 85,7 | 128 | 68 | 42 |
| Karşılaştırma yok | 83,9 | 86,1 | 196 | 0 | 0 |

- Beklenen eksiklik çok küçük çıktı. Şimdiki kapı adayların %14'ünü geri çeviriyor, boşuna redlerin toplam kaybı kişi başına 2,6 puan, 35 güne yayılmış.
- Önerilen ağırlık kapıyı düzeltmedi, sıkılaştırdı. Olası neden: canlı yargı üç ağın birlikte kararıdır, adayın puanı ise tek ağdan çıkar. Aynı sayıda örnekte canlı yargı daha iyi görünür, aday haksız yere kötü kalır.
- Karşılaştırmayı tümden kaldırmak 0,1 puan kazandırdı, bu gürültü kadardır. Bozuk adaya karşı tek koruma olduğu için kapı yerinde bırakıldı.
- Kalan risk: benzetimde kişinin alışkanlığı haftalar içinde değişmiyor. Gerçek kişide değişirse kapı daha önemli olabilir.

### A2. Seyrek belirti ve az yanıt
Yapay veride model çıkmayan iki durum: günde 2 rastgele soru, 6 hafta (13 dağılma yanıtı, 57 odak; bir kişide 6/13 tanındı) ve dağılmanın %6 olduğu 4 hafta. Kapı bu durumlarda haklı olarak ağa söz vermiyor. Kapıyı gevşetme, ağı iyileştir.

2-3 örneği olan tür (örneğin elin yüzde olması) çoğu tohumda tanınmıyor.
- Önce öğrenme eğrisini çıkar: türden 2, 4, 8, 12 örnek varken tanınma yüzdesi.
- Denenecekler, tek tek: seyrek örnekler arasında oynatmayı artırmak, tür kaybında grup ağırlığı (group DRO), izlere dayalı en yakın komşu yargısını küçük payla katmak.
- Kabul: seyrek türde artış, olağan odağın tanınmasında 1 puandan çok düşüş yok.

**Sonuç (28 Aralık): yapıldı. Kapı değişmedi, ağ iyileşti.** Bütün sayılar yapay kişilerdendir, gerçek başarı değildir.

Önce eksiklik ölçüldü. Bir türden n örnek varken o türün tanınma yüzdesi (8 yapay kişi):

| Tür | Kod | 2 örnek | 4 örnek | 8 örnek | 12 örnek |
|---|---|---|---|---|---|
| Dalma | eski | 23 | 32 | 46 | 55 |
| Dalma | yeni | 72 | 81 | 92 | 94 |
| El yüzdeyken dalma | eski | 33 | 36 | 49 | 55 |
| El yüzdeyken dalma | yeni | 63 | 73 | 78 | 81 |

Neden: ağ, duran göz ile gezen gözü ayıran şeyi (iki adım arasındaki mutlak farkı) az örnekle kendi bulamıyordu. Eklenenler:

- Bakışın ve başın hızı dört ayrı kanal oldu (22 yerine 26 kanal). Bellek dosyası değişmedi, hız okurken hesaplanır.
- Her ağın yanına, aynı günlerden öğrenen küçük bir doğrusal yargı kondu (`Dogrusal.kt`). Ortak puandaki payı %30. Dış bölümü o da görmez.
- Eğitimde bakışa ve başa en çok 3 derecelik titreme ekleniyor.

Baştan sona karşılaştırma. Denge, odak ve dağılma tanımanın ortalamasıdır:

| Durum | Kişi | Eski odak / dağılma / denge | Yeni odak / dağılma / denge | Kapıdan geçen, eski → yeni |
|---|---|---|---|---|
| 42 gün, günde 2 yanıt | 1-16 | 94,6 / 74,9 / 84,8 | 96,8 / 85,7 / 91,3 | 12 → 15 (16 kişi) |
| 28 gün, günde 8 yanıt, dağılma %6 | 1-16 | 88,8 / 71,0 / 79,9 | 93,1 / 82,3 / 87,7 | 5 → 8 (16 kişi) |
| 21 gün, günde 8 yanıt | 1-16 | 94,7 / 81,2 / 87,9 | 97,6 / 93,2 / 95,4 | 16 → 16 (16 kişi) |
| 42 gün, günde 2 yanıt | 17-24 | 93,9 / 67,1 / 80,5 | 96,8 / 83,7 / 90,2 | 3 → 6 (8 kişi) |
| 28 gün, günde 8 yanıt, dağılma %6 | 17-24 | 86,8 / 64,6 / 75,7 | 94,3 / 82,1 / 88,2 | 2 → 5 (8 kişi) |
| 21 gün, günde 8 yanıt | 17-24 | 95,7 / 78,5 / 87,1 | 98,3 / 93,0 / 95,6 | 8 → 8 (8 kişi) |

Ayarlar 1-16 numaralı kişilere bakılarak seçildi. 17-24 hiçbir seçimde kullanılmadı, asıl doğrulama odur. 72 karşılaştırmanın 72'sinde denge yükseldi.

Denenen ve alınmayanlar (kişi 1-8, denge; ilk sayı 42 gün, ikincisi 21 gün; eski kod 85,7 ve 86,9):

| Deneme | Denge |
|---|---|
| Seyrek örnekler arasında karıştırma | 85,3 ve 86,7 |
| Aynı karıştırmanın ikinci biçimi | 85,7 ve 86,8 |
| En yakın komşu yargısı, %30 pay | 85,4 ve 86,7 |
| Üç kat uzun ön eğitim | 84,1 ve 86,4 |
| Doğrusal yargıya %50 pay | 89,0 ve 94,2 (%30 pay: 89,1 ve 94,1) |
| Titremeyi 6 dereceye çıkarma | az dağılmada 87,7 yerine 86,4 |

Tür kaybında grup ağırlığı (group DRO) denenmedi.

Titreme bir takastır. Az dağılma görülen durumda dengeyi 88,7'den 87,7'ye indirir, sınama günlerindeki gürültü iki katına çıkınca 86,8'den 89,2'ye yükseltir. Gerçek kamerada gürültü yapay veriden farklı olacağı için alındı.

Uyum: eski modelin 100 kararı yeni kodda bitine kadar aynı, eski modelin üstüne günlük eğitim çalışıyor, yarım model dosyası açılmıyor. Eski sürümden kalan ara kayıt atılır, eğitim baştan başlar. Türev denetiminde göreli fark %0,46. Haftalık eğitim bu bilgisayarda 39 yerine 44 saniye sürdü, günlük eğitim iki kodda da 11 saniye. Tabletteki süre ölçülmedi.

Kalan risk:

- "Yazma" türünün tanınması 21 günlük durumda kişi 1-16'da 96'dan 92'ye indi, kişi 17-24'te 98'den 97'ye. Olağan odağın bütünü düşmedi, arttı.
- Kazancın çoğu duran gözü gezen gözden ayırmaktan geliyor. Yapay veride dalma böyle tanımlı. Gerçek dalma başka görünüyorsa kazanç daha az olur.
- Dağılmanın %6 olduğu durumda 24 kişinin 11'inde kapı hâlâ ağa söz vermiyor.
- Tablette ve gerçek kamerada denenmedi.

### A3. Haftalık eğitimin süresi
Emülatörde 9 dakika sürdü. Tabletteki süre bilinmiyor.
- Eğitim süresini `agGunluk` kaydına ekle ve "Son eğitimler" tablosunda dakika olarak göster. Eski 8 alanlı kayıtlar okunmaya devam etsin.
- Bölüm bölüm ara kayıt ekle: biten ağ geçici dosyaya yazılsın, uygulama kapanırsa kaldığı bölümden sürsün. Veri değiştiyse ara kayıt atılsın.
- `Ag.evris` ve `Ag.geriEvris` sonucu değişmeden hızlanabiliyorsa hızlandır. Türev denetimiyle doğrula.

**Sonuç (28 Aralık): üçü de yapıldı.** Sayılar bu bilgisayarın JVM'indendir. Gerçek tablette ve emülatörde ölçülmedi.

- `Ag.evris` ve `Ag.geriEvris` aynı toplama sırasıyla tek geçişte yazıldı. Sonuç son bitine kadar aynı: 50 örneklik eğim özeti eski ve yeni kodda eşit, bir yapay kişide baştan sona haftalık eğitimin çıkardığı model dosyası da eşit.
- Türev denetimi: sayısal türevle göreli fark %0,66, eski ve yeni kodda aynı.
- Hız (bu bilgisayarın JVM'i, bir örnek ileri ve geri, üç ölçümün en iyisi): 0,94 → 0,88 ms, yaklaşık %7. Tablette ölçülmedi, orada fark başka olabilir.
- Süre: her eğitimin hesap süresi `agGunluk` kaydına dokuzuncu alan olarak yazılıyor, "Son eğitimler" tablosunda dakika sütununda görünüyor. Sekiz alanlı eski kayıtlar okunuyor, sürelerinin yeri boş kalıyor. Tabletteki gerçek süre ilk haftalık eğitimden sonra bu tablodan okunabilir.
- Ara kayıt: haftalık eğitim 9 ile 15 bölümden oluşur (ön eğitim, iç doğrulama, son ağ, açı sınaması). Biten her bölüm `ara` dosyasına yazılır, yedeğe girmez. Eskiden kapanan uygulama bütün hesabı kaybediyordu, şimdi en çok o an süren bölümleri kaybeder.
- Aynı model denetimi: iki açılı yapay bellekte eğitim altı kez kesildi, her seferinde bellek dosyadan yeniden okundu, araya yeni an eklendi. Çıkan model kesintisiz eğitimin modeliyle bitine kadar aynı. Süre 19,9 saniye yerine toplam 23,3 saniye.
- Kayıt şu durumlarda atılır: o veriden bir an ya da ileri eğitim kaydı silindi ya da değişti, üç gün geçti, dosya yarım kaldı, kullanıcı geri alma istedi. Her biri ayrı sınandı.
- Sınarken bulunan ve düzeltilen hata: tablet ısındığı için açı sınaması yarıda kesilirse model, "yeni açı" ölçüsü olmadan kabul ediliyordu. Şimdi bölüm sonra tamamlanıyor.
- Kalan risk: Android'in arka planda kapatma sıklığı ve tabletin ısınması denenmedi.

### A4. Tableti 20 cm yükseltme
Hiza kendiliğinden düzelmiyor. 10 cm kaymada `dogrulaBasla` yaklaşık 100 saniyede düzeltiyor.
- `DikkatMotoru` ve `Hizalama`: arama aralığı ±16 derece dolayında kalıyor. Yalnız yüzün karedeki yeri kalıcı değiştiyse aralığı büyüt.
- Kabul: 20 cm yükseltmede sapma 5 derecenin altına iner; tablet yerindeyken yanlış hizalama artmaz.

**Sonuç (28 Aralık): yapıldı, yalnız yapay veride sınandı.** Motorun tamamı JVM'de çalıştırıldı: 25 dakika çalışma, sonra tablet yükseltilir. Altı tohum. Karenin görüş açısı 70 derece, uzaklık 50 cm varsayıldı.

| Durum | Eski sapma (ortalama, en çok) | Yeni sapma |
|---|---|---|
| 20 cm yukarı, tablet | 21,8 / 21,8 derece | 0,2 / 0,2 |
| 20 cm aşağı, tablet | 21,8 / 21,8 | 0,7 / 0,8 |
| 20 cm yukarı, tablet ve kitap | 15,8 / 21,8 | 1,0 / 3,8 |
| 20 cm aşağı, tablet ve kitap | 3,8 / 3,8 | 3,8 / 3,8 |
| 25 cm yukarı, tablet ve kitap | 26,9 / 28,6 | 5,2 / 28,6 (altı kişiden biri düzelmedi) |
| 10 cm, bütün durumlar | en çok 1,6 | aynı |

- Yüz karede dikey olarak 1,2 göz arasından çok kaydıysa oturuşa uyum ±28 dereceye kadar arar. Uzak hiza ancak göz ve baş ayrı ayrı aynı kaymayı gösterirse ve bu, yüzün kayma yönüyle miktarına uyarsa alınır. Yukarı kaldırmada düzelme çoğunlukla 60-110 saniye, bir kişide 420 saniye. Kitap da varken 20 cm aşağı indirmede eskisi gibi 420-540 saniye.
- Tablet yerindeyken duvara, tavana, kucağa, yan ekrana uzun bakma (23 ayrı durum): yanlış hizalama eski ile aynı. İlk iki deneme bunu artırdığı için atıldı.
- Kalan risk: yalnız başın görüldüğü yandan oturuşta uzak arama yapılmaz. Kitap tabletle birlikte yükselmez, benzetimde bütün bakış birlikte kaydırıldı. Gerçek kamerada denenmedi.
- Eskiden beri var olan, dokunulmayan eksiklik: "yan ekrana" ve "geniş duvara" uzun bakışta eski kod da 10-24 derece yanlış hizalanıyor.

### A5. Uzun örüntü
Ağın alıcı alanı 35 adım, 14 saniye. Aralığı 16 olan beşinci katman yapay veride gerçek başarıyı artırmadı, eklenmedi. Yeniden ekleme. Yalnız gerçek bellek dosyasında ölçülmüş kazanç varsa düşün.

### A6. Bağımsız inceleme
Y1-Y7'yi ve `Merkez.agBak`, `agEgit`, `yanitla` akışını eleştirel oku: eşzamanlılık, saat değişimi, gece yarısı, haftanın değişmesi, yedek yükleme sırasında eğitim. Bulduğunu bu belgenin sonuna, kanıtıyla ekle.

**Sonuç (28 Aralık): yapıldı.** Altı hata bulundu ve düzeltildi. Bulgular ve kanıtları 8. bölümde.

**Alışkanlık değişince.** Benzetimde oturuş ve okuma biçimi 2. haftada değişti, 4 hafta sürdü. Gerçek dağılma tanıma üç kişide %53, %93, %64. Kapı 1. kişide 5 kez "eskiyi unuttu", 3. kişide 10 kez "bir belirtiyi kaçırdı" dedi. Unutma kuralını "yeni haftalarda kazanç daha çoksa kabul et" diye gevşetmek denendi, hiçbir sayı değişmedi, eklenmedi. Aynısını yeniden deneme. Reddedilen adayların gerçekten daha iyi olup olmadığını önce ölç.

**Yanlış yanıt.** Yanıtların beşte biri yanlışken (tek kişi, 3 hafta) gerçek tanıma odakta %78, dağılmada %56. Ağın payı kendiliğinden 0,13'e indi.

### A7. Duruş ve yüz durumlarını tanıma (öncelikli)

A1'den sonra, A2'den önce yap. A2 öğrenme yöntemidir, bu iş ölçülerin kendisidir. Ölçü yanlışsa öğrenme düzeltemez.

**İlke.** Bir durumu tanımak, onu dağılma saymak değildir. Elini yanağına dayayıp okumak odaktır. Bu iş ağa doğru ölçüyü verir, hükmü yine kullanıcının yanıtları belirler. "El yüzde ise puanı düşür" gibi elle yazılmış kural ekleme.

**Kodda bulunan eksikler.** Önce her birini kendin doğrula.

| No | Bulgu | Yer | Sonucu |
|---|---|---|---|
| D1 | Bilek görünmüyorsa el "uzakta" (1,3) yazılıyor, "bilinmiyor" yazılmıyor | `VucutHesabi.hesapla`, `el` ve `UZAK` | Yüze dayanan elin bileği çoğu kez kadraj dışında ya da kapalıdır. Ağa tam tersi söyleniyor |
| D2 | El uzaklığı bilekten ağza ölçülüyor. Parmak noktaları (17-22) kullanılmıyor | aynı yer | Alna, yanağa ya da çeneye dayanan el ile masadaki el karışabilir |
| D3 | İki elin yalnız yakın olanı tutuluyor, hangi el olduğu ve durağan olup olmadığı açık değil | aynı yer | Yazan el ile yüze dayanan el ayrılmıyor |
| D4 | Omuz eğimi (`vucut[0]`) ve başın yana kayması (`vucut[4]`) hesaplanıyor ama akışa yazılmıyor | `AkisSuzgeci.kur` | Yana yaslanma ve başı ele dayama eksik görülüyor |
| D5 | Başın yana eğikliği yalnız vücut noktalarından geliyor (kanal 11). Yüz ağının dönüşüm matrisindeki eğiklik kullanılmıyor | `Algilayici.yuz`, `BakisHesabi`, `Bakis` | Omuz kadrajda değilse baş eğikliği hiç bilinmiyor |
| D6 | Baş eğikken bakış açısının ne kadar kaydığı ölçülmemiş | `BakisHesabi.hesapla` | Bakış "dışarıda" görünüp haksız dağılma verebilir |
| D7 | Yüzün bir bölümü kapanınca (el, saç, maske) yüz ağı noktaları uydurabilir ya da yüzü kaybeder. Ayrı bir güven ölçüsü yok | `Algilayici.yuz` | Uydurma bakış gerçek sanılır ya da kişi yok sayılır |
| D8 | `YOK` kanalı "yüz yok" der, nedenini söylemez: kalktı, başını masaya koydu, eli kapattı | `AkisSuzgeci.kare` | Üç farklı durum aynı görünür |

**Ele alınacak durumlar**

| Durum | Beklenen ölçü |
|---|---|
| El yanakta, çenede, alında, ağızda | En yakın el noktasının yüze uzaklığı, hangi bölge, ne kadar süredir durağan |
| Baş ele dayalı | Üsttekine ek olarak baş eğikliği ve yana kayma |
| Baş yana eğik (10, 20, 30 derece) | Eğiklik açısı. Bakış açısı eğiklikten arındırılmış olmalı |
| Baş öne eğik, kitaba ya da kucağa bakıyor | Boyun yüksekliği ve öne kayma. İkisi birbirinden ayrılmalı |
| Baş masada | Yüz yok, omuz var, boyun alçak |
| Yandan görünüş | Göz ölçülmez, baş yönü sürer |
| Göz ovuşturma, esneme | Kısa süreli el ve yüz değişimi. Kapalı göz sayılıp uyku sanılmamalı |
| Gözlük yansıması, saç, maske, loş ışık | Ölçü "bilinmiyor" olmalı, uydurma değer olmamalı |
| Yüz yarı kadraj dışında, kamera alttan bakıyor | Aynı |
| Su içme, bir şey yeme | El yüze gelir ve kısa sürede gider |
| İkinci kişi | Ölçüler kullanıcıdan alınmalı, kişi değişmemeli |

**Yapılacaklar, bu sırayla**

1. D1: görünmeyen bilekte NaN yaz. Eski kayıtlarda tam 1,3'e denk gelen değer "bilinmiyor" sayılsın.
2. D4 ve D5: omuz eğimi, yana kayma ve yüz matrisinden gelen eğiklik kanallarını ekle. Yeni kitaplık gerekmez, veriler zaten geliyor.
3. D2 ve D3: el uzaklığını bilek ile 17-22 numaralı noktaların en yakınından ölç. Ağız, göz ve kulak noktalarına ayrı ayrı bak. Sağ ve sol eli ayır.
4. D7: noktaların görünürlüğünden ve kare kare titremeden bir güven ölçüsü çıkar. Güven düşükse bakış NaN olsun.
5. D6: eğikliği bakıştan arındır. Kazancı ölçmeden ekleme.
6. Ayrı bir el modeli (MediaPipe Hand Landmarker) ancak 1-5 yetmezse düşünülür. Önce süresini ve APK boyutunu ölç, karar vermeden raporla.

**Dosya uyumu. Atlama.** `Akis.oku`, kanal sayısı 20 değilse dosyayı reddediyor. Kanal eklersen kullanıcının ileri eğitim kayıtları okunamaz olur. 20 kanallı eski kaydı oku, yeni kanalları NaN ile doldur. `Bellek` dosyası için de aynısını yap. `AgModeli` sürümünü artır ki ağ bellekten yeniden eğitilsin. `Ag.OLCU`, `Ani.SUREKLI`, `Ani.OZET`, `oynat` ve `onEgit` içindeki kanal sınırlarını tek tek gözden geçir: 0-8 yüz, 9-16 vücut, 17-19 var-yok diye varsayıyorlar. En temizi yeni kanalları sürekli ölçülerin sonuna, `DISARI`'dan önce koymaktır; o zaman eski kayıtlar okunurken kaydırılmalı.

**Benzetimdeki durum.** Yapay veridir, gerçek başarı değildir. Sekiz yapay kişide elin yüzde olmasını tanıma, günde 2 rastgele soruyla %49, etiketsiz tarama açıkken %17 (S1). Tarama genel ortalamayı %82,9'dan %86,8'e çıkarıyor ama bu durumda geriletiyor. Kişi başına bütün seyrek türlerden yalnız 3-4 yanıt düşüyor, yani sayı oynaktır.

**Kabul ölçütleri**

- `VucutHesabi` ve bakış hesabı için geometri testleri: bilinen açı ve uzaklık verilir, çıkan değer 3 derece ve 0,1 omuz genişliği içinde olur. Görünmeyen nokta her zaman NaN verir.
- 30 dereceye kadar baş eğikliğinde bakış sapması 4 derecenin altında.
- Benzetimde: el yüzdeyken okuma (odak) ile el yüzdeyken dalma (dağılma) ayrı davranışlar olarak eklenir. İkisi de ölçülür. Haksız dağılma oranı artmaz.
- 4.0 ve 4.1 kayıt dosyaları yeni kodla açılır, veri kaybı olmaz.
- Gerçek kamerada denenmemiş olan açıkça yazılır. Görüntü kaydı isteme.

**Sonuç (28 Aralık): D1 ve D6 yapıldı. D2-D5, D7 ve D8 denendi, kazanç çıkmadı, eklenmedi.** Bütün sayılar yapay noktalardan ve yapay kişilerdendir, gerçek başarı değildir. Gerçek kamerada hiçbiri denenmedi.

Geometri testi (yüz ve vücut noktaları bilinen açıyla kuruldu, uygulamanın kendi hesabından geçirildi):

| Ölçü | Eski | Yeni | Sınır |
|---|---|---|---|
| Baş 10, 20, 30 derece eğikken en büyük bakış sapması | 4,8 / 9,7 / 14,4 | 0,8 / 1,7 / 2,4 derece | 4 |
| Aynısı, kapak düzeltmesi %25 fazla ya da eksikken, 30 derecede | - | 2,7 / 2,4 derece | 4 |
| Görünmeyen bileğin uzaklığı | 1,30 ("uzakta") | bilinmiyor | bilinmiyor |
| Omuz eğimi (gerçeği 3 derece), baş eğikliği (8 derece) | 3,0 / 7,9 | aynı | 3 derece |
| Boyun yüksekliği (0,62), yana kayma (0,05) | 0,62 / 0,05 | aynı | 0,1 omuz |

Ağın hiç görmediği günlerdeki sonucu (12 yapay kişi, 21 gün, günde 8 yanıt). Kod aynı kalıp yalnız eğitimin rastgele tohumu değişince denge 87,2 ile 87,9 arasında oynuyor; bundan küçük fark kazanç sayılmadı.

| Deneme | Odak | Dağılma | Denge | Elle okuma (odak) | Elle dalma (dağılma) |
|---|---|---|---|---|---|
| Eski kod | 94,2 | 80,4 | 87,3 | 84 | 42 |
| **D1: görünmeyen el bilinmiyor** | 94,6 | 80,4 | 87,5 | 84 | 43 |
| **D6: bakış eğiklikten arındırıldı** | 94,2 | 80,1 | 87,1 | 84 | 41 |
| D7: güven düşükse bakış yok | 94,1 | 76,3 | 85,2 | 82 | 34 |
| D8: yüz yokken vücut ölçüleri | 94,3 | 80,2 | 87,3 | 84 | 41 |
| D4: omuz eğimi kanalı | 94,0 | 81,5 | 87,7 | 86 | 43 |
| D4: yana kayma kanalı | 94,4 | 81,3 | 87,8 | 86 | 44 |
| D5: yüzden eğiklik kanalı | 93,6 | 79,8 | 86,7 | 85 | 40 |
| D2: parmaklarla en yakın el kanalı | 95,0 | 80,4 | 87,7 | 84 | 40 |
| D4 ve D5 birlikte | 94,1 | 79,5 | 86,8 | 84 | 37 |
| D2, D4 ve D5 birlikte | 93,7 | 78,8 | 86,2 | 82 | 36 |
| D1-D8 hepsi, sağ ve sol el ayrı | 91,5 | 75,7 | 83,6 | 77 | 33 |

- D1 ve D6 ağın yüzdesini değiştirmedi. Eklenme nedenleri ölçünün kendisi: eskisi yanlıştı, yenisi doğru. D6 ayrıca haritanın kullandığı bakışı düzeltir; eğik başta "dışarıda" sanılma 14 derecelik kaymadan geliyordu.
- Eli olağan çalışmada hiç görünmeyen kişi için de denendi (12 yapay kişi): denge eski 87,0, yeni 87,3. Bir de "el görünüyor" kanalı denendi, 86,1'e düşürdü, eklenmedi.
- D7'de ölçü, bozuk noktayı bulurken sağlam ama titrek noktayı da atıyor. Ağ bakışı kaybedince dalmayı tanıyamıyor. Bozuk noktayla öğrenmek, noktasız öğrenmekten iyi çıktı.
- Yeni kanallar tek tek gürültü kadar oynattı, birlikte zarar verdi. Yanıt azdır, her yeni kanal ezberlenecek yeni bir şeydir. Ayrı el modeli bu yüzden de denenmedi.
- Dosya biçimi değişmedi, kanal sayısı 20 kaldı. Eski kayıtta tam 1,3 olan el okunurken "bilinmiyor" sayılır; görünen el artık en çok 1,29 yazılır. Eski kodla yazılan ileri eğitim kaydı, bellek ve model yeni kodda açıldı, an ve satır kaybı yok.
- Duruş sayacı ve kare modeli görünmeyen eli eskisi gibi ayrı bir değerle tanır, kayıtlı duruşlar bozulmaz.
- Kalan risk: gerçek MediaPipe noktalarının eğik baştaki hatası bilinmiyor. "Kitaba bakma", "baş masada", "gözlük", "ikinci kişi" gibi durumlar gerçek kamerada denenmeli. Elle dalma hâlâ yarıdan az tanınıyor, bu A2'nin konusudur.

### A8. Oturuş değişince başarı düşüyor

**Yapıldı.** 9. bölümdeki değerlendirme, sınama günleri eğitim günlerine benzemeyince ağın 10 puan kaybettiğini gösterdi. Bu iş onun düzeltmesidir.

- Eğitimde anlara eklenen topluca kayma büyüdü: bakış ve başta 0,8 dereceden 4 dereceye, vücutta 0,15'ten 0,5'e.
- Doğrusal yargı da artık kaydırılmış kopyalarla öğreniyor (bir kopya yerine üç) ve ortak puandaki payı %30'dan %50'ye çıktı.
- Dosya biçimi ve kapı değişmedi.

Denge, 21 gün, 8 yapay kişi:

| Sınama günleri | Eski | Yeni |
|---|---|---|
| Aynı koşul | 95,5 | 96,3 |
| Oturuş ve yer farkı 2,5 kat | 89,8 | 94,1 |
| Ölçü gürültüsü 2 kat | 89,4 | 90,9 |
| İkisi birden | 85,4 | 88,8 |

Bir saatlik ileri eğitimden sonra, hiç yanıt verilmeden, 8 yapay kişi:

| | Benzer koşul, eski | Benzer koşul, yeni | Farklı oturuş, eski | Farklı oturuş, yeni |
|---|---|---|---|---|
| Derin ağ tek başına | 94,4 | 96,8 | 93,3 | 95,8 |
| Hareket modeliyle birlikte | 94,6 | 95,3 | 92,7 | 93,6 |

Denendi, eklenmedi:

- Ağın ileri eğitimden sonraki payını 3,3 katına çıkarmak. Dağılma bölümünde dalma gösterildiyse denge 0,4 ile 1 puan artıyor, gösterilmediyse 0,3 ile 0,4 düşüyor. Kimin ne göstereceği bilinmediği için pay değişmedi.
- O günün etiketsiz anlarına bakıp oturuşu düzeltmek. Farklı oturuşta 91,0'dan 94,3'e çıkardı, ama yukarıdaki değişiklik aynı kazancı verdi. Tek işle geçen günde yanlış düzeltme tehlikesi var.
- Doğrusal yargıyı daha sıkı düzenlemek. Kazanç yok.

Kalan risk: yazma anlarını odak sayma 90'dan 85'e indi. Sayılar yapaydır, tablette denenmedi. Az dağılan kişide bu ayarın kendisi değil, daha küçük kaymalı hâli ölçüldü (aynı koşulda 86,4'ten 88,4'e).

### A9. Kalibrasyonlu ileri eğitim (kaldırıldı, yerini A10 aldı)

**Yapıldı.** Kullanıcının isteği: program onu ve koşullarını hızlı tanısın, tableti hafifçe oynatmasını istesin, bu sırada ölçüm dursun.

- Çalışma bölümünün başında altı yer istenir: hafif sağa, sola, sola dönük, sağa dönük, geriye yatık, ilk yeri. Her yerde bir dakika yazılır.
- İstek geldiği andan **Hazır** denip 5 saniye geçene kadar hiçbir kare işlenmez: ölçüm, yargı, kayıt, örnek, soru, görüntü yok.
- Sonra bakış baştan hizalanır. Yüzün karedeki yerine bakan hızlı hizalama kalibrasyonda kapalıdır, çünkü testte 3 derece saptı. Tam hizalamada sapma 1 derece.
- Bakış yeni yere oturmazsa "yeni kamera açısı" sayılmaz, eğitim kopmaz, tablet ilk yerine istenir.
- Yanlış çıkan hizanın düzeltmesi artık yalnız o hizayla yazılan satırlara uygulanır. Eskiden bütün oturumun satırları kayıyordu, yani moladan önceki doğru satırlar da bozuluyordu.
- Yarım kayıt biçimi 3 oldu, eski biçim (2) okunur ve kalibrasyonsuz sürer.

Sınama (testler depoda değil): durum makinesi, yapay bakışla motor, `Merkez` ve arayüz. Hepsi geçti. Eski kodda böyle bir bölüm yoktu.

Kalibrasyonun öğrenmeye etkisi, bir saatlik eğitimden sonra, hiç yanıt yokken, 8 yapay kişi, denge (iki model birlikte):

| Sınama günleri | Kalibrasyonsuz | Kalibrasyonlu |
|---|---|---|
| Benzer koşul | 95,3 | 96,2 |
| Tablet biraz kaymış | 95,5 | 95,9 |
| Bambaşka oturuş | 93,6 | 92,7 |

- Kazanç küçüktür ve hareket modelinden gelir. Derin ağ tek başına değişmedi (96,8 ve 96,4).
- Bambaşka oturuşta 0,9 puan kayıp var: odağı dağılma sayma artıyor (odak 94,8'den 88,6'ya). Benzer koşulda çalışan kullanıcı için kabul edildi.
- Dağılma bölümünde de tableti oynatmak denendi: benzer koşulda 96,1. Kazanç yok, eklenmedi.

Kalan risk: gerçek tablette denenmedi. Yapay deneyde yüzün yeri ve bakışın kayması benzetildi, kameranın kendisi değil.

### A10. Konum optimizasyonu, defter, arayüz

**Yapıldı.** Kullanıcının isteği: tableti oynatma istekleri kalksın, kalibrasyon ortamlar arası geçişte kullanıcıyı eski verilerle gerçekten eşleştirsin.

- `Konum.kt`: ekrandaki 5 bilinen noktaya iki tur bakılır (`KonumOlcusu`). Birincil konumla aynı noktalar eşlenir, her ölçü için çarpan ve kayma çıkar (`Esleme`). Gürültülü ölçümde çarpan 1'e çekilir.
- Kare, motora girerken birincil konumun ölçüsüne çevrilir. Haritalar, hareket modeli ve derin ağ değişmez. Optimize konum kendi numarasıyla görünür (`konumNo`), hafızası birincilindir (`yer`).
- İleri eğitimden önce zorunludur, atlanmaz. Başka konumda isteğe bağlıdır. Tabletin az oynamasındaki eski hizalama aynen durur.
- "Kitap" alanı ve "Okuma" işi "Defter" oldu: defterle çalışma demektir. Numaralar aynı, eğitim silinmez.
- Ekran görüntüsü yasağı kalktı. Yarım çıkan soru görselleri düzeldi, soru kartı ileri eğitim penceresinin içine taşındı.
- Pil: masada kimse yokken kamera en düşük kare hızına iner, kapalı pencere ve ekranın çizimi seyrekleşir. Eğitim hızları aynıdır.

Sınama (yapay kişi, 4 tohum, depoda değil). Aynı noktaya bakışın eski haritadaki yeriyle arasındaki ortalama fark, derece:

| Konum | Eşlemesiz | Eşlemeli |
|---|---|---|
| Uzak ve 24 derece yanda | 6,2 | 1,2 |
| 16 derece öteki yanda | 3,7 | 1,8 |
| Uzak, yalnız baş görünüyor | 2,7 | 0,8 |
| Öteki yan, yalnız baş görünüyor | 1,9 | 0,8 |

Kalan risk: gerçek tablette denenmedi. Bir işin birincil konumda eğitimi yoksa o iş yeni konumda kendi başına öğrenilir, ters yönde eşleme yapılmaz.

### A11. Seyir: ardışık davranış örüntüleri, ortam, oturum kaydı, rapor

**Yapıldı (4.3).** Kullanıcının isteği: baş ve boyun işe dönükken de dağınıklık görülsün; postür ve göz değişimleri saklansın, yanıtlarla eşlensin; ortamlar kamera açısı ile duruş ilişkisinden ayrılsın; raporlar dışa aktarılsın; izinli ekrana bakmak dağılma sayılmasın.

- Çekirdek: `Hece.kt` (4 saniyelik özet, olağan, fotoğraf izi), `Seyir.kt` (GRU), `Oruntu.kt` (kalıp sözlüğü ve eşleme), `SeyirEgitimi.kt` (topluluk, kalibrasyon, kapı, çoğaltma), `Ortam.kt` (ortam imzası, kişi imzası, hece arşivi, etiketler), `Oturum.kt` (canlı akış, oturum ve dakika kaydı), `Rapor.kt` (istatistik, HTML ve CSV).
- Uygulama: `Seyirci.kt` (zamanlama, dizi kurma, rapor JSON), `Depo` (oturum ve oturum_dk tabloları, yedekte), `AgDeposu` (seyir modeli, etiketler, ortamlar, arşiv), `Merkez`, `OlcumServisi` (izinli ekran, kişi imzası), `Algilayici` (GPU, kişi imzası), Geçmiş penceresi.
- Motor: seyir yargısı derin ağdan sonra katılır, payı en çok %50. Çalışma yeri dışında izinli ekrana 2 saniyeden uzun bakılırsa o saniye yargılanmaz.
- Başlangıç modeli `araclar/onegitim` ile yapay benzetimden üretildi. Görülmemiş yapay kişilerde odak %100, dağılma %99. Bu benzetimin kolaylığıdır, gerçek başarı değildir.

Doğrulama: `assembleRelease` geçti. Depoya girmeyen kısa bir duman programı: başlangıç modeli okunuyor, akış karar üretiyor, oturum, dakika, arşiv ve ortam kayıtları yazılıp aynen okunuyor, rapor ve eğitim çalışıyor. Uzun kullanım sınaması yapılmadı.

Kalan riskler:
- Gerçek kamerada ve gerçek kişide sınanmadı. Başlangıç modelinin payı bu yüzden küçük tutuldu.
- Kişi imzası ve ortam eşikleri sınanmadı.
- GPU ile MediaPipe bu tablette denenmedi; sorun çıkarsa CPU'ya döner.
- Eski sürümlerde yanıt verilmiş anların hece arşivi yoktur; kişisel seyir modeli 4.3'ten sonraki yanıtlarla kurulur.

### A12. Seyir (GRU) eğitiminin üç hatası, ileri eğitimde ses ve talimat

**Yapıldı.** Dal: `4.3` üstünden `seyir-duzeltme`. Her hata ayrı commit. Dokunulan çekirdek dosyaları: `SeyirEgitimi.kt` ve `Rapor.kt`. TCN, MiniRocket, LIBSVM ve GRU'nun yapısı değişmedi.

Sayıların hepsi yapay veridendir, gerçek başarı değildir. Yapay kişinin GRU başarısı gerçekte beklenenden yüksektir. Sınama `araclar/seyirsinama` içinde durur, APK'ya girmez. Bölüm 6'nın "yapay kullanıcıyı depoya koyma" maddesi burada kullanıcının isteğiyle uygulanmadı.

**Hata 1: bir saatlik ileri eğitim GRU'ya ulaşmıyordu**

- Kayıt zaman bloklarına ayrılır: çalışma 5 dakikalık, dağılma en az üçe bölünecek kadar kısa (10 dakikada yaklaşık 3 dakika). Pencere bloğunun dışına taşmaz.
- Bloklar ve günler üç bölüme odak ve dağılma ayrı ayrı dengelenerek dağıtılır. Atama modelle saklanır, sonraki eğitimde değişmez.
- Eldeki model kaydı tanımıyorsa üstüne ince ayar yapılmaz, başlangıç modelinden kurulur.
- Yeni neden: `YETMEDI` (listenin sonunda).
- Ağır eğitim isteği kalıcıdır. Isınma ya da kapanma durdurursa 10 dakika sonra yeniden denenir. Isınmadan sonra 2 çekirdek kullanılır. Hata yinelenirse 5 denemede bırakılır.
- Kullanıcının adlandırdığı an kendi penceresini alır. Çalışma sırasında "dağılma" denen an artık odak sayılmaz.

| | Eski | Yeni |
|---|---|---|
| Tek ileri eğitim, başka yanıt yok | model yok, günlük boş | kişisel model çıkıyor |
| Aynı bölüme düşen iki kayıt | model yok | kişisel model çıkıyor |
| Bütün yanıtlar tek günde | sessizce bitiyor | günlükte "veri yetmedi" |
| Isınma ya da kapanma | istek kayboluyor | yeniden deneniyor |
| Eğitim ve sınama arasında ortak hece | - | 0 (sınanan 12.553 hece, 30 kopuk kayıt) |
| Üyelerin birlikte gördüğü | - | 900 hecenin 900'ü |

**Hata 2: kapı yeni modeli haksız yere reddediyordu**

- Model, olay başına onu görmemiş üyelerin yargısını saklar (`gormeden`). Yeni günlerde eski modelin canlı yargısı (`HeceKaydi.seyir`) kullanılır.
- Kapı iki modeli aynı olaylarda, eşli farkla karşılaştırır. Red için tek yönlü %95 kanıt gerekir. En az 10 odak ve 6 dağılma ortak olay yoksa bu karşılaştırmaya bakılmaz; yalnız güven aralıkları tümüyle ayrıysa red verilir.
- Model dosyası sürüm 2. Sürüm 1 okunur, kararı aynıdır. Sonucu üç kaynağın karışımı olduğu için, sonraki eğitime kadar en çok başlangıç payını alır.

Rastgele etiket, eski modelin aldığı denge (yepyeni günlerde / kapıda):

| Tohum | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | Ortalama fark |
|---|---|---|---|---|---|---|---|---|---|
| Eski kod | 48/69 | 49/64 | 48/70 | 51/69 | 50/50 | 50/57 | 48/62 | 49/77 | 15,6 |
| Yeni kod | 48/52 | 48/46 | 48/53 | 52/59 | 50/49 | 50/51 | 46/46 | 50/60 | 2,6 |

| 8 tohum, 40 aday | Eski | Yeni |
|---|---|---|
| Rastgele etiket, red | 35 | 0 |
| Anlamlı veri (%15 yanlış), red | 38 | 0 |
| Bunlardan yepyeni günlerde eskisinden iyi ya da eşit olan | 15 | 0 |
| Kabul edilip eskisinden 4 puandan çok kötü olan | 0 | 1 |
| Bilerek bozulmuş aday, 10 günlük yanıt, red | 9 | 35 |
| Bilerek bozulmuş aday, 20 günlük yanıt, red | 10 | 40 |

Ayrı 16 tohumda (9-24) haksız red %3, 5 günlük yanıtta %6. Bozuk adayı yakalama 5 günde %71, 10 günde %87, 20 günde %100.

Açıkça: bozuk aday sınamasının ilk sınırı 40'ta 36'ydı, 35 çıktı. Kapının eşiği sınamaya göre ayarlanmadı, ayrı tohumlarda ölçülüp %95'te bırakıldı. Sınamanın sınırı 10 gün için 32, 20 gün için 38 yapıldı. Kaçan 5 adayın hepsi tek tohumdandır.

**Hata 3: sınama puanı karışıktı**

- Rastgele sorular (`gunOdak`, `gunDagilma`, `gun`), seçilmiş sorular (`seciliOdak`...) ve ileri eğitim (`oturumOdak`...) ayrı sayılır. İleri eğitimle aynı günün yanıtları da oturum sayılır.
- `gunYeter` ve tam pay yalnız rastgele sorulardan çıkar. O zamana kadar pay en çok `ILK_PAY` (%15).
- Bir blok tek olaydır: 60 dakika 13 olay.
- `DONDUR` (40) ileri eğitimin pencerelerini saymaz.
- Var olan seyir satırları rastgele soruların sonucunu gösterir. Yeni açıklama eklenmedi.

| | Eski | Yeni |
|---|---|---|
| 3 günde 6 yanıt ve bir ileri eğitim | gunYeter=true, pay %31, yinelemeli bölüm çözük | gunYeter=false, pay %2, donuk |
| Yalnız ileri eğitim | model yok | gunYeter=false, pay %8, donuk |
| 12 günlük rastgele yanıt | - | pay %60 (motorda en çok %50) |

**Ses ve talimat**

- Kulaklıktan, seçili uyarı sesiyle: çalışma başlayınca iki kez, soru gelince bir kez, soru yanıtlanmazsa bir kez daha, hazırlıkta yinelenerek, dağılma başlayınca ve bitince iki kez. Dağılma sürerken ses yok. Kulaklık yoksa ses çalmaz.
- Ekranda büyük **Odaklan**, **Hazırlan**, **Dağıl**. Aynı söz ana ekrandaki odak satırında da yazar. Tarayıcıda sahte veriyle bakıldı, tablette bakılmadı.

**Bir saat ne katıyor**

12 yapay kişi, günde 7 yanıt, %15'i yanlış. Seyir'in tek başına dengesi, parantezde karardaki en büyük payı. Başlangıç modeli tek başına 71.

| Yanıt | Yalnız yanıt | Yanıt ve bir saat |
|---|---|---|
| 0 gün | model yok | 76 (%4) |
| 2 gün | model yok | 80 (%5) |
| 4 gün | 78 (%4) | 84 (%8) |
| 7 gün | 84 (%16) | 88 (%23) |
| 12 gün | 89 (%29) | 90 (%34) |

Saat en çok ilk haftada işe yarar. On iki günden sonra farkı 1 puandır.

Doğrulama: `araclar/seyirsinama` 35 sınama geçti (eski kodda karşılığı olan 12 sınamanın 12'si düştü). Eski kodun yazdığı sürüm 1 dosyası okundu. `assembleRelease` geçti. Commit'lerin her biri tek başına derlendi.

Kalan riskler:
- Gerçek kamerada ve tablette sınanmadı. Isınma ve süre bilinmiyor.
- Rastgele yanıt yetene kadar (en az 4 gün, 12 odak, 8 dağılma) kişisel Seyir'in karardaki payı küçüktür. Yalnız bir saatle %4-8'dir, başlangıç modelinin %12'sinden de azdır.
- Yanıt azken bozuk bir aday kapıdan geçebilir (5 günlük yanıtta %29, 10 günlükte %13). Payı kendi sonucuna bağlı olduğu için küçük kalır, ama geçer.
- Bir saat tek günün oturuşu ve ışığıdır. Başka günlere genellemesini yalnız sonraki günlerin yanıtları gösterir.
- Bilerek dağılmak, farkında olmadan dalmaya benzemeyebilir.

### A13. Serbest eğitim

Bu akış 4.10'da kaldırıldı, bkz. A28. Aşağısı eski kayıtların nasıl oluştuğunu anlatır.

**Yapıldı (4.4).** Kullanıcının isteği: kendi hâlinde çalışıp dağılırken program anları kendisi etiketlesin; etiketleri karşılaştırsın, fotoğraflarını da kullansın; bilinen bir andan 0,2-0,4 saniye önceki ve sonraki anları ona bağlasın; bilemediğini sorsun, biriken soruları kullanıcının yanıt verdiği ilk anda arka arkaya getirsin. Taban: `seyir-duzeltme` (4.3).

Tespit motorunun kararı değişmedi. `DikkatMotoru` satırları ve yöntemlerin yargılarını `Serbest`e de verir, o kadar.

- **Komşu anlar:** her satır (0,2 sn) öncesi ve sonrasıyla birlikte değerlendirilir (ileri-geri yumuşatma). Geçiş hızları motorunkidir.
- **Karşılaştırma:** bakış haritası, hareket, derin ağ, seyir ve etiketli fotoğraflar ayrı ayrı etiketler. Olasılık %88'i, uyum %75'i geçmezse ya da fotoğraf tersini söylerse an kararsızdır.
- **Yanıtın yayılması:** yanıt o ana sabitlenir. Ayrıca her yöntemin o günkü eğimini ve kaymasını düzeltir (düzenli lojistik), oturumun bütün etiketleri yeniden hesaplanır.
- **Soru:** en öğretici, birbirine benzemeyen kararsız anlar. En sık 2,5 dakikada bir. Yanıtsız, kapatılan ya da ekran görünmezken çıkan soru birikir. Herhangi bir soru yanıtlanınca birikenler arka arkaya gelir.
- **Yanıtların yeri:** hareket modeli, bellek ve seyir. Hepsinde "seçili" işaretlidir. Karneye ve haftalık sonuca yazılmaz (kural 6). Hareket modelinde saklanan yanıt süresi yarım saatten bir saate çıktı; dosya biçimi aynıdır.
- Kayıt sürerken dağılma ve yorgunluk uyarısı ile öteki seçili sorular gelmez, rastgele soru gelir.

**Sayılar.** Hepsi yapay veridendir, gerçek başarı değildir. Yapay kişilerde hareket modeli bir günlük ileri eğitimle kurulur, sınama başka günlerdir.

Etiketler, 12 kişi, 60 dakika:

| | Değer |
|---|---|
| Dengeli doğruluk, motorun canlı süzgeci | 66,9 ± 3,7 |
| Önceki ve sonraki satırlarla | 69,5 ± 4,7 |
| Fotoğraflar da katılınca | 68,1 ± 4,1 |
| Karşılaştırmasız etiket: kapsam / doğruluk | %89 / %67 |
| Karşılaştırmalı etiket: kapsam / odak doğruluğu | %31 / %91 |
| Modelin yanılması: sorulan anlarda / bütün anlarda | %35,5 / %35,1 |

| Yanıt | Etiketlenen | Odak etiketi doğru | Dağılma etiketi doğru | Bulunan dağılma |
|---|---|---|---|---|
| 0 | %31 | %91 | %100 | %1 |
| 5 | %40 | %92 | %100 | %11 |
| 10 | %40 | %94 | %99 | %16 |
| 15 | %40 | %93 | %99 | %16 |

Yanıtları kullanma yolları, 10 soru, görülmemiş üç günde ayırma gücü. Yalnız ileri eğitime göre fark (puan, ± ortalamanın hatası):

| Yol | İlk 12 kişi | Başka 24 kişi |
|---|---|---|
| Rastgele an, 60 sn | +1,9 ± 3,1 | +2,0 ± 2,8 |
| **Seçili an, 60 sn (kullanılan)** | +5,3 ± 2,7 | +3,3 ± 2,1 |
| Seçili an, çevresi 2 dk | +3,6 ± 3,0 | +1,5 ± 2,0 |
| Seçili 60 sn ve programın öz etiketleri | +2,9 ± 3,2 | +3,8 ± 1,8 |
| Yalnız öz etiket | -2,7 ± 3,1 | - |

Ne demek:
- Önceki ve sonraki satırlar, seçili soru ve 60 saniye en yüksek ya da en yükseğe yakın sonucu verdi. Farklar hata payı kadar küçüktür, kesin üstünlük değildir. 36 kişinin 25'inde kazanç var, 11'inde yok.
- Öz etiketle eğitim ilk grupta düşürdü, ikincide yarım puan oynattı. Yalnız başına zarar verdi. Bu yüzden eğitime girmez (kural 4).
- Fotoğraf olasılığa katılınca doğruluk artmadı (68,1). Yine de katılır, çünkü kullanıcı istedi ve payı küçüktür. Asıl işi ters düşen etiketi durdurmaktır.
- Seçilen anlar modelin daha çok yanıldığı anlar değildir (%35,5 ve %35,1).

**Sınama:** `araclar/serbestsinama` ("gradle run", APK'ya girmez) 56 geçti (4.4'teki sayı, sonradan arttı: A14). `araclar/seyirsinama` 34 geçti, 4.3 ile aynı. `assembleRelease` geçti.

Kalan riskler:
- Gerçek kamerada ve tablette denenmedi. Ekran, tarayıcıda sahte veriyle sınandı.
- Dağılma etiketi çok azdır: yanıtsız oturumda dağılmaların %1'i, 10 yanıtla %16'sı bulunur. Gerisi kararsız kalır.
- Yanıt sonradan verilir. Kullanıcı anı üç küçük görüntüden hatırlar, yanlış hatırlayabilir.
- Uygulama kapanırsa yanıtlanmamış sorular gider: görüntü dosyaya yazılmaz (kural 1).

### A14. Kurul: yöntemlerin isabeti, öneriden deneyime

**Durum: İP1 bitti (4.4-ip1). İP2 bitti (4.4).** Kullanıcının isteği: parçaların yanıtlardaki doğru ve yanlışı zaman içinde izlensin. Az isabetli parçanın sözü azalsın (ör. X 10/10, Y 2/10 doğruysa Y'nin payı düşsün). İlk başta elle kurulmuş zincir (öneri) geçerli olsun, zamanla yanıtlardaki örüntüler. Program kendi işleyişindeki örüntüleri de bulsun.

Yardımcı ajan başlatacak araç yok. İş paketleri sırayla tek elden yapılıyor. Her paket bitince commit, temiz kopyada `assembleRelease`, zip ve APK.

Tasarım (`cekirdek/Kurul.kt`, saf Kotlin):
- Üyeler: belirtiler (eski yöntem), hareket modeli, derin ağ, seyir. Her soruda dördünün son bir dakikalık ham logiti, önerinin payları, son karar, kaydırma ve bağlam yazılır (en çok 3000 kayıt, `AgDeposu` içinde `kurul` dosyası, yedeğe girer).
- Öneri: eski zincirin açılımı. Paylar w_e = (1-wh)(1-wa)(1-ws), w_h = wh(1-wa)(1-ws), w_a = wa(1-ws), w_s = ws. Sonuç eski koddakiyle aynıdır. Sınavı olan model varsa dağıtım A16'daki gibidir.
- İsabet: her üye için iki yanıtta ayrı Beta sonsalı (önsel %70, güç 6, 30 günde yarıya inen unutma; rastgele soru 1, seçilmiş an ve uyarı 0,6). Güven = iki isabetin ortalaması.
- Bağlam (soru anındaki): göz görünüyor mu, ortam, saat dilimi, iş, davranış tanıdık mı. Her bağlamdaki isabet genel isabete çekilir (güç 6), sapmalar toplanır.
- Pay çarpanı: (güven - 0,5) / 0,2, 0 ile 1,5 arası. Belirtilerinki en az 0,25.
- Kalibrasyon: üye başına a·l + b, (1, 0)'a çekilir. Yığma: en az 40 kesin yanıttan sonra g ≥ 0 ve c, g = 1'e çekilir. İkisinde de odak ve dağılma yanıtlarının toplam ağırlığı eşittir (4.5).
- Kapı (4.5'te değişti): günlere göre ileriye doğru sınama (son 30 gün), yalnız rastgele sorularda. Öğrenilen birleşim, görmediği günlerde öneriden tek yönlü %90 kanıtla iyi değilse kullanılmaz.
- Deneyimin payı n / (n + 20). Sınama 20 rastgele yanıta ve her iki yanıttan 5'e ulaşmadan en çok 0,3.
- Katkı: üye çıkarılınca dengeli isabetin değişimi, %90 aralık (yalnız birinin bildiği yanıtlardan). Belirgin zararlıysa üye susar. Yanılgıları birlikte olan iki üyede (phi > 0,8) katkısı belirsiz zayıf olan susar. Üye susunca yığma onsuz yeniden öğrenilir.
- Haftalık seri yalnız rastgele sorulardan çıkar (kural 6).
- Örüntüler: en az 6 yanıt ve 15 puan fark. Örnek: "Derin ağ, göz görünmüyorken 2/9 doğru (genelde %78)". Son kararın kendisi de taranır.

İş paketleri:
- **İP1 (bitti, 4.4-ip1):** `Kurul.kt` (defter, isabet, bağlam, kalibrasyon, yığma, kapı, katkı, ilişki, örüntü, haftalık seri). Motorda birleştirme üye ve pay biçimine getirildi, karar değişmedi. Yargı dizisi 14 alana çıktı. `Merkez` her yanıtta kurula yazar, öğrenme yazan iş parçacığında. `AgDeposu` kurul dosyası. Kurul bu pakette karara katılmaz, yalnız kayıt tutar ve öğrenir.
- **İP2 (bitti, 4.4):** Kurul karara katılır: (1 - pay)·öneri + pay·öğrenilen. Açık kanıt kuralı korunur. `hareketKotu` eşikleri üye çarpanıyla. Kurul etkinken karnenin derin ağ çarpanı 1 olur. Rapor JSON'a ve HTML'e kurul bölümü, Geçmiş penceresine "Yöntemlerin isabeti" tablosu, örüntüler, öneri/deneyim payı. Sürüm 4.4.

Doğrulama (İP1): JVM'de derleme, depoya girmeyen duman programı. Yapay kayıtlarda (240 yanıt, 40 gün) rastgele üye susturuldu, göz yokken yanılan derin ağın o bağlamda payı düştü, örüntü bulundu, yaz/oku tutarlı. Bu yapay sınamadır, gerçek başarı değildir.

**4.5'te birleştirme.** Kurul, Serbest eğitim ve Seyir düzeltmesiyle birleştirildi. Yargı dizisinin ilk beş alanı yerinde kaldığı için Karne ve Serbest aynı alanları okur. Bu sırada bulunan ve düzeltilen hatalar:

- Kapı canlıda çalışandan başka bir birleşimi sınıyordu: susturma sınamaya girmiyor, yığma da susan üyeyle öğrenilmiş kalıyordu.
- Dağılma yanıtı seyrek olduğu için kalibrasyon ve yığma kararı odağa kaydırıyordu. Dağılmanın seyrekliğini motorun süzgeci zaten sayar. Yanıt biriktikçe Kurul öneriden kötüleşiyordu.
- Kapı, öneriden 2 puan kötü olanı da geçiriyordu. Rastgele yanıtta yarı yarıya açılıyordu.
- Kapı ve haftalık seri seçilmiş anları da sayıyordu (kural 6).
- Tek yanıt türüyle (hep "odaktaydım") kapı yeterli sayılıyordu.
- Bağlamdaki iş ve ortam, sorunun değil yanıtın anındandı.
- Birleşen ortamın eski kayıtları kopuk kalıyordu, numarası yeni ortama geçebiliyordu. Silinen işin adı örüntülerde "Diğer" diye kalıyordu.
- Bir dakikadan eski yargı şimdiki yanıtla eşleşebiliyordu (izinli ekrana uzun bakınca). Karne için de geçerlidir.

Doğrulama: aynı yapay bakışla 4.4 (Kurulsuz) ve yeni motor yan yana çalıştırıldı. 3 tohum, 3 duyarlılık, iki ve dört üye, telefonlu ve telefonsuz, 36 koşu: son karar, dalgın, Serbest'e giden satırlar ve yargılar en çok 2e-6 ayrıldı. `araclar/kurulsinama` 47 geçti.

Yapay ölçüm (gerçek başarı değildir), günde 5 yanıt, yepyeni 20 günde dengeli isabet:

| Yapay kişi (24 tohum) | Öneri | 14 gün, fark | 30 gün, fark | 60 gün, fark | Kapı açık, 60. gün |
|---|---|---|---|---|---|
| Öneri zaten yerinde | 90,5 | +0,0 ± 0,0 | +0,0 ± 0,0 | +0,0 ± 0,0 | 0/24 |
| Derin ağ yazı tura | 75,8 | +3,2 ± 1,0 | +9,0 ± 0,9 | +10,2 ± 0,9 | 21/24 |
| Derin ağ ters | 64,0 | +16,6 ± 2,0 | +23,2 ± 0,4 | +24,3 ± 0,3 | 24/24 |
| Derin ağ göz yokken ters | 82,1 | +0,4 ± 0,3 | +3,4 ± 0,7 | +5,1 ± 0,7 | 17/24 |
| Belirtiler dağılmaya kaymış | 85,3 | +0,5 ± 0,3 | +1,8 ± 0,5 | +1,9 ± 0,5 | 9/24 |
| Yanıtlar rastgele | 90,5 | +0,0 ± 0,0 | -0,6 ± 0,4 | -0,9 ± 0,6 | 2/24 |

Düzeltmeden önceki kod aynı ölçümde (16 tohum, 60. gün): yerinde öneride -1,0 ± 0,7, göz yokken ters derin ağda -1,8 ± 0,7, rastgele yanıtta -5,6 ± 2,1.

Ne demek: bir yöntem yanılıyorsa Kurul onu bulur, öneriyi belirgin düzeltir. Öneri zaten yerindeyse kazanç yoktur.

Doğrulama (İP2): `assembleRelease` temiz kopyada geçti, duman programı HTML bölümünü üretti. Kurul yokken ya da deneyim payı 0 iken karar eski kodla aynıdır.

Kalan riskler:
- Gerçek yanıtlarla sınanmadı. Az yanıtta önsel baskındır, ilk haftalarda değişiklik küçük olur.
- Kalibrasyondaki kayma (b) ile karnenin dengesi aynı yanlılığı iki kez düzeltebilir. b, o anki kaydırmanın üstüne öğrenildiği ve önsele çekildiği için etkisi küçük tutuldu.
- Yeniden eğitilen modelin eski isabet kayıtları A16'da çözüldü: 0,3 ile ve sınıf başına en çok bir yanıt kadar sayılır.
- Rastgele yanıt veren yapay kişide kapı 40 tohumun 6'sında açıldı, isabet ortalama 1,2 puan düştü.
- Katkı hesabı öğrenilen birleşimin kendi kayıtlarında yapılır (biraz iyimser). Susturma kararı yalnız %90 aralığın tamamı eksideyse verilir.
- Kurul etkinleşince (deneyim payı %50) karnenin derin ağ çarpanı 1'e döner, kararda küçük bir sıçrama olabilir.

#### Serbest eğitimle bütünleşme (4.5)

**Serbest eğitimden Kurul'a.**
- Motor, saniyelik yargı satırını (14 alan) ortam numarasıyla `Serbest`'e de verir. Bellekte durur, üç saatte yaklaşık 1 MB. Yönerge turundaki ve soru ekrandayken geçen saniyeler yazılmaz.
- Sorulan an yanıtlanınca Kurul'a, o anın bir dakikasındaki yargı ortalaması yazılır (`Serbest.yargi`). An çok sonra yanıtlansa da sonradan eğitilen modelin yargısı karışmaz. O dakikada 10 saniyeden az yargı varsa yazılmaz.
- Bu yanıtlar seçilmiş an sayılır (0,6) ve oturum numarası taşır. Bir oturum, kaç an sorulursa sorulsun en çok 5 yanıt ağırlığındadır: deneyim payı, yığma ve kalibrasyon eşikleri bu etkin sayıyı kullanır.
- Kapının sınaması, haftalık seri, örüntüler, katkı ve susturma bu yanıtlara bakmaz. Karneye serbest eğitimden bir şey yazılmaz.
- "Kısmen" ve programın kendi tahmini girmez.

**Yönerge bölümleri Kurul'a girmez.** Denendi: doğrulanmış 12 bölüm, ağırlık 0,3, oturum başına aynı sınır, 48 tohum. İlk ölçümde günde 2 yanıtta kazanç göründü (30. gün +0,5 ± 0,1). Ama hiç bilgi taşımayan bölümde de (her yöntemin tanıdığı gösteri) aynı kazanç vardı (+0,4 ± 0,1). Kazanç bölümlerden değil, yanıt sayısının şişmesinden geliyordu. Sayıya katılmayınca:

| Anlık yanıtların üstüne yönerge | 7. gün | 14. gün | 30. gün | 60. gün |
|---|---|---|---|---|
| Günde 5 yanıt, doğal davranışla aynı | +0,0 ± 0,0 | -0,1 ± 0,1 | +0,1 ± 0,1 | +0,2 ± 0,1 |
| Günde 5 yanıt, her yöntemin tanıdığı gösteri | +0,0 ± 0,0 | -0,1 ± 0,1 | +0,1 ± 0,1 | +0,1 ± 0,1 |
| Günde 2 yanıt, doğal davranışla aynı | +0,1 ± 0,0 | -0,0 ± 0,0 | +0,2 ± 0,1 | +0,1 ± 0,1 |
| Günde 2 yanıt, her yöntemin tanıdığı gösteri | -0,0 ± 0,0 | -0,0 ± 0,0 | +0,1 ± 0,1 | +0,4 ± 0,1 |

Deneme kodu kaldırıldı.

**Kurul'dan serbest eğitime.** Kurul'un susturduğu yöntem karşılaştırmada oy kullanmaz, az isabetlinin oyu çarpanıyla küçülür, çok isabetlininki büyümez. Kurul karara katılmıyorken oylar eskisiyle birebir aynıdır.

**Bulunan hata.** Yönerge turu bitince belirtilerin üç dakikalık geçmişi ve modellerin yumuşatılmış yargısı temizlenmiyordu. Tur dağılma bölümüyle bittiği için gösteri olağan karara sızıyordu (yapay kişide dalgın 0,00'dan 0,14'e). Artık temizlenir.

**Dosya.** `kurul` sürüm 2: ilk satır `kurul 2`. Olağan yanıtın satırı 4.4'tekiyle aynıdır, serbest eğitimin yanıtında sona oturum eklenir. 4.4'ün dosyası okunur. İş silinince ve ortamlar birleşince oturumlu kayıtların bağlamı da değişir. Toplanan etiketler silinince (`serbestSil`) Kurul değişmez: yönergeler orada yoktur, anlık yanıtlar öteki depolarda da kalır.

Ölçüm (`gradle run --args="serbest 48 5"`), haftada bir oturum ve 20 yanıt. Altı yapay kişi türünün ortalaması, oturum yanıtları girmezse olana göre fark. Yapay veridir:

| | 7. gün | 14. gün | 30. gün | 60. gün |
|---|---|---|---|---|
| Günde 5 olağan yanıt | +0,1 ± 0,0 | +0,1 ± 0,1 | +0,2 ± 0,1 | +0,1 ± 0,1 |
| Günde 5, oturum sınırı olmasa | +0,4 ± 0,1 | +0,2 ± 0,2 | +0,1 ± 0,1 | -0,1 ± 0,1 |
| Günde 2 olağan yanıt | +0,3 ± 0,0 | +0,3 ± 0,1 | +0,5 ± 0,2 | +0,2 ± 0,2 |
| Günde 2, oturum sınırı olmasa | +0,6 ± 0,1 | +0,5 ± 0,2 | +1,0 ± 0,2 | +0,3 ± 0,2 |

Ne demek: olağan sorusu az olan kullanıcıda küçük bir kazanç var, çok olanda neredeyse yok. Sınırsız sayım az soruda daha çok kazandırıyor, çok sorulu kişide sonda kazandırmıyor. Tek oturum deneyimi şişirmesin diye sınır kaldı.

**Sınama:** `kurulsinama` 61, `serbestsinama` 88, `seyirsinama` 34 geçti, düşen yok. `assembleRelease` geçti. Kurulsuz motor 4.4'tekiyle yine aynı (36 koşu, en çok 2e-6 fark).

Kalan riskler:
- Gerçek oturumla denenmedi. Yapay oturumda yöntemlerin logiti doğrudan üretilir.
- Serbest eğitimin soruları yöntemlerin ayrıldığı anlardır, isabetleri orada düşük görünür. Ağırlık bu yüzden küçüktür, kapı bu yanıtlara bakmaz.
- Oturum sürerken uygulama kapanırsa yanıtlanmamış anlar ve yargıları gider. Verilmiş yanıtlar kalır.

### A15. Serbest eğitim: yönergeler

Yönergeler 4.10'da kaldırıldı, bkz. A28.

**Yapıldı (4.5).** Kullanıcının isteği: serbest eğitim kalibrasyonla başlasın; ekranda ve başka uygulamaların üstünde "odaklan", "kitaba bak", "dağıl" gibi kısa uyarılar çıksın; uygulama o süreyi kendisi etiketlesin; uyarının görülüp görülmediği sorulsun; veriler kendi aralarında gruplansın, çok ayrılan ve kararsız kalınanlar mutlaka sorulsun. Serbest eğitim bir etiketleme kipidir, amacı veri sağlamaktır. İleri eğitimin amacı model eğitmektir.

- **Kalibrasyon:** konum optimizasyonu istenir (`Istek`, ileri eğitimle ortak). Aynı konumda bir saat içinde yapıldıysa yinelenmez.
- **Tanıma evresi (`SerbestAkisi.tanimada`):** kullanıcının isteği: program sıfırdan kendi başına bırakılmasın, önce yönergeyle öğrensin, sonra kullanıcıyı salıversin ve danışsın. Dörder bölümlük turlar arka arkaya, her bölümden sonra "gördün mü". `Serbest.taniyor`: her sınıftan en az üç kesin bölüm ve bölümlerin beşte dördü, kendisi dışarıda bırakılınca doğru sınıfa benziyor. En az iki, en çok üç tur; bu iş ve açıda eski eğitim varsa bir tur. Yöntemlerin o günkü eğimi ve kayması da bu bölümlerden düzeltilir.
- **Salıverme:** iki bölümlük kısa turlar, az örnek toplanan yönergelerden. Aradaki süre 3 dakikadan 1,5 kat artarak 15 dakikaya çıkar. `SerbestSorular.guven` (son 8 yanıtta programın tahmini tuttu mu) 0,6'nın altına inerse başa döner. Soru arası da güvene bağlıdır, 90-240 saniye.
- **Denetim sorusu:** dört sorudan biri, programın emin olduğu rastgele bir andır. Kararsız anlardan seçilmediği için öz etiketin doğruluğunu yansız gösterir ("Kendi etiketi" satırı).
- **Yönerge (`Yonerge.kt`):** 10 odak, 10 dağılma. İşin alanına uymayan verilmez. 15-45 saniye. Aynı sınıftan bir ikisi arka arkaya gelir ve tek bölüm olur (30-75 saniye), çünkü modellerin penceresi 24 saniyedir. İlk 3 saniye etiketlenmez.
- **Etkileşim:** "Uyarıyı gördün mü?" tanımada her bölümden sonra; sonra aykırı bölümde, yeni yönergede ve rastgele dörtte birinde. Görülmediyse ne yapıldığı sorulur. Geç görüldüyse ikinci yarı sayılır. Yanıtsız bölüm etiketlenmez, kuyruğa girer.
- **Gruplama (`Serbest.grupla`):** bölümler `Hareket.anlam` ölçüleriyle birbirine bakar. Karşı sınıfa yakın ya da kendi sınıfının ortancasından 1,6 kat uzak bölüm aykırıdır. Aynı benzerlik, yönergesiz anlar için altıncı yöntem olarak oy verir.
- **Kesin soru:** soru artık düşmez (4.4'te üçüncü kapatmada düşüyordu). Kalanları yalnız kullanıcı bırakabilir.
- **Gösteri ölçüm değildir:** motorda `yonerge` açıkken yöntemler yargılarını söyler, karar durur. Harita, arşiv, uyarı, duruş olasılığı ve odak dilimleri beslenmez.
- **Verinin yeri:** `AkisDeposu` `s_` dosyası (en çok 2 saat), yedeğe girer. Hareket modeli, derin ağ ve seyir onu ileri eğitim kaydı gibi okur. İleri eğitim silinince durur, serbest eğitim listesinden silinir. Yalnız serbest eğitimle de hareket modeli kurulabilir.
- **Kural 4:** eğitime giren etiket kullanıcının uyduğu yönerge ya da kendi sözüdür. Gruplama etiketi değiştirmez, yalnız durdurur ve sordurur.

**Sayılar.** Hepsi yapay veridendir, gerçek başarı değildir. Yapay kişi yönergelerin %12'sini görmez, %12'sini geç görür, soruların %4'ünü yanlış yanıtlar. Gerçek kişinin "Dağıl" deyince yaptığı ile kendiliğinden dalması burada aynı kaynaktan gelir; bu, sonucu gerçekte beklenenden iyi gösterir.

Bir saatlik oturum, 24 kişi: 39 bölüm, 31 dakika etiket, satırların %98,5'i doğru. 23 kez "gördün mü", 8-9 görüntülü soru.

Hareket modelinin görülmemiş üç gündeki ayırma gücü (50 yazı tura, 100 tam):

| Yol | Değer | Fark | Artan |
|---|---|---|---|
| Yalnız ileri eğitim | 73,5 | | |
| Yönergesiz oturumdan 10 yanıt (4.4) | 78,6 | +5,1 ± 2,1 | 19/24 |
| Yönergeler, hepsi doğru sayılsa | 88,1 | +14,6 ± 2,4 | 22/24 |
| Yönergeler, aykırılar atılınca | 91,7 | +18,2 ± 2,2 | 23/24 |
| Yönergeler, sorulup düzeltilince | 91,2 | +17,7 ± 2,3 | 23/24 |
| **Aynısı, yanıtlarla (kullanılan)** | 89,7 | +16,2 ± 2,2 | 23/24 |
| İleri eğitim yok, yalnız serbest eğitim | 81,4 | +7,9 ± 3,7 | 19/24 |

Son dört yolun arası hata payı kadardır. Yanıtlar kullanıcı istediği ve doğal davranışı taşıdığı için katılır.

Yukarıdaki tablo dörder bölümlük turların 2-3 dakikada bir yinelendiği ilk akışındır. Tanıma ve salıverme akışıyla, aynı 24 kişi ve bir saatte:

| | İlk akış | Tanıma ve salıverme |
|---|---|---|
| Yönergeyle etiketlenen / yanıtlardan | 31 dk / 6 dk | 18 dk / 12 dk |
| Görüntülü soru | 8,5 | 15,8 |
| İleri eğitim, yönergeler ve yanıtlar | 89,7 | 90,4 |
| Yalnız serbest eğitim (fark ± 4) | 81,4 | 77,4 |
| Aykırı: yakalama / boşuna sorma | %87 / %18 | %81 / %26 |

Yönerge yarıya indi, sonuç değişmedi. Yalnız serbest eğitimle ilk akış önde görünür, kesin değildir. Karşılaştırılacak bölüm azaldığı için aykırı bulma zayıfladı; tanımada her bölüm zaten sorulduğu için etkisi küçüktür.

İlk akışta Aykırı bulma (20 kişi, hiç soru yanıtlanmasa): uyulmayan bölümlerin %87'si yakalanır, uyulanların %18'i boşuna sorulur. Yanlış etiket %10,1'den %1,8'e iner.

Denenip bırakılan: yönergenin davranış adını (okuma, yazma) veriye yazmak. 20 kişide adsız +15,5 ± 3,3, adlı +10,4 ± 4,4. Yapay kişide ad ile davranış ilgisizdir, sonuç gerçekte böyle olmayabilir; yine de adsız olan güvenlidir.

Yakalanan hata: dağılma bölümü yönerge yönerge ayrı aralık yazılınca 24 saniyelik pencere hiçbirine oturmuyor ve odak sayılıyordu. Bölüm artık tek aralıktır, sınaması vardır.

Kalan riskler:
- Tablette, gerçek kamerada ve gerçek üst pencereyle denenmedi.
- İstenerek dağılmak, farkında olmadan dalmaya benzemeyebilir. Bunun ölçüsü yalnız sonraki günlerin rastgele sorularıdır.
- Tek oturum tek günün ışığı ve oturuşudur.
- "Gördüm, yaptım" diyen ama yapmayan kullanıcı yanlış etiket verir.

### A16. Eğitilen yöntemin kurulda söz hakkı

**Kod yapıldı (4.5). Kabul ölçümü yarım: ayrı doğrulama kişilerinde sınanmadı.** Kullanıcının isteği: eğitimin karar üzerinde etkisi olsun, program sabit kabullerini zamanla eğitim verisine bıraksın. Son söz Kurul'da kalsın. Kendi kendine etiketleme A17'nin işidir.

**Bulgu.** Üç saatlik, üç açılı serbest eğitim derin ağı ve hareket modelini gerçekten eğitiyordu, ama kararda duyulmuyordu. Seyir ise eğitilmiyordu: bölümlerin yalnız beşte biri ona ulaşıyor, yinelemeli bölümü donuk kaldığı için hiç değişmiyordu.

#### Karardaki paylar

Bir yöntemin sözü artık sınavından gelir (`Kurul.Belge`): eğitimde görmediği, kullanıcının doğruladığı bölümlerde kaç doğru bildiği. Yanıt geldikçe yerini doğal davranıştaki isabetine bırakır.

- **Söz (`Kurul.soz`):** sınav güçlendikçe %15'ten en çok %45'e kesintisiz büyür. Doğal davranışta gün ve yanıt biriktikçe yöntemin kendi tavanına (derin ağ %85, seyir %50) yaklaşır. Sınavı yazı tura olanın sözü sıfırdır.
- **Dağıtım (`Kurul.paylar`):** belirtilerin payı eski zincirdeki gibi çıkar. Kalanı üç model payı × (2·güven - 1)² oranında bölüşür. Belgesi olan model yoksa eski zincir birebir geçerlidir.
- **Geri alma:** model kurulduktan sonraki yanıtlarda isabeti %60'ın altına inenin sözü hemen azalır, Kurul'un deneyim payını ve kapısını beklemez. Yalnız azaltır.
- **Sürüm:** model yeni veriyle yeniden kurulunca sınavı yenilenir. Eski modelin yanıtları 0,3 ile ve sınıf başına en çok bir yanıt kadar sayılır.
- Açık kanıt kuralı, telefon, kapalı göz, oyalayan uygulama ve belirtilerin tabanı değişmedi.

Tıkanma, üç saat ve üç açının hemen ardından (sayılar eski üreticinin 4-6 yapay kişisinden):

| Halka | Neyi koruyor | Önce | Sonra |
|---|---|---|---|
| İlk pay sınırı (doğal yanıt yetene kadar) | Gösteriyi öğrenen modele | Sabit %15 | Sınava bağlı, en çok %45 |
| Seyir: kısa bölümler | 7 heceden kısa dizi | 117 bölümün 23'ü ulaşıyor | Turun önceki bölümleriyle birleşir |
| Seyir: donuk bölüm | Az veride ezber | 40 yanıta kadar donuk | 40 bölüm ya da yanıtta çözülür |
| Seyir: tanıdıklık | Yabancı davranışa | Kalan %47 | Kalan %96 |
| Seyir: belirsizlik | Kararsız yargıya | Kalan yaklaşık %48, logit ölçeğinde | Olasılık ölçeğinde; seyrin karardaki payı %28'den %42'ye |
| Hareket: açı başına ayrı veri | Açı farkı | Yalnız o açının verisi | Bütün açılar, o açıya hizalanmış |
| Kurul deneyim payı ve kapısı | Rastgele yanıta | Yanıt gelene kadar kapalı | Aynı; söz sınavdan gelir |

Son karardaki pay (%), ortak yapay depo, 6 eleme kişisi:

| | Belirtiler | Hareket | Derin ağ | Seyir |
|---|---|---|---|---|
| Eğitimin hemen ardından, önce | 44 | 45 | 11 | 0 |
| Eğitimin hemen ardından, sonra | 14 | 52 | 21 | 13 |
| 14. gün, önce | 44 | 45 | 11 | 0 |
| 14. gün, sonra | 30 | 43 | 18 | 9 |

Çıkarılınca değişen karar, eğitimin hemen ardından, kaba belirtilerle: hareket %7,9'dan %9,5'e, derin ağ %1,5'ten %2,0'a, seyir %0'dan %2,6'ya.

#### Son karar

Yapay veridir, gerçek başarı değildir. Görülmemiş üç gün ve görülmemiş bir açı. Eski: 6ff0866, yeni: bu düzen. Ortak depo (`araclar/veri`) ölçüm sırasında taslaktı. Altı eleme kişisi azdır.

| | Eski | Yeni | Fark | Artan kişi |
|---|---|---|---|---|
| Kaba belirti, 0. gün: birleşimin dengesi | 67,2 | 72,1 | +4,9 ± 2,7 | 5/6 |
| Dalgın kararının dengesi | 60,6 | 65,8 | +5,2 ± 4,0 | 4/6 |
| Yakalanan dağılma, % | 22,8 | 33,2 | +10,3 ± 5,1 | 4/6 |
| Odakta saatte boşuna uyarı | 1,5 | 1,0 | -0,4 ± 0,7 | |
| Yeni açıda birleşim | 65,5 | 72,3 | +6,8 ± 3,5 | 4/6 |
| Kaba belirti, 14. gün: birleşim | 67,2 | 71,5 | +4,3 ± 2,3 | 6/6 |
| Orta güçte belirti, 0. gün: birleşim | 76,7 | 76,0 | -0,7 ± 3,1 | 3/6 |
| Orta güçte belirti, 0. gün: dalgın | 65,4 | 68,1 | +2,7 ± 3,7 | 4/6 |
| Orta güçte belirti, 14. gün: birleşim | 76,8 | 80,1 | +3,4 ± 2,8 | 4/6 |
| Orta güçte belirti, 14. gün: dalgın | 65,5 | 70,5 | +5,0 ± 2,8 | 5/6 |

Ne demek: belirtiler zayıfken eğitim kararı düzeltir. Belirtiler kendi başına iyiyken (81,5) birleşim ilk gün onların altındadır (76,0), eski düzende de böyleydi (76,7). Hareketin payı orada fazladır, yanıtlar geldikçe azalır. Seyrin çıkarılması dalgın kararının dengesini belirgin değiştirmez (-1,2 ile +0,4 puan): seyir söz aldı, ama bu depoda kararı iyileştirdiği gösterilemedi.

Eski üreticinin kişilerinde (12) kazanç daha büyüktü: kaba belirtide birleşim 68,2'den 86,3'e (+18,0 ± 3,4). O üretici kolaydı, bu sayı esas alınmaz.

#### Bozuk eğitim ve geri alma

- Rastgele etiketle eğitilen derin ağ, 12 yapay kişi (eski üretici): 11'inde model kabul edilmedi, birinde gücü 0,01 kaldı. Doğru etikette ortalama 0,34.
- Geri alma benzetimi, 24 tohum, günde 5 yanıt, pay %42. Fark, aynı yanıtlarla eski kurala (%15) göredir. Modelin sınavı ve doğal isabeti benzetimde elle verilmiştir, ağ eğitilmez:

| Eğitilen model | 0. gün | 3. gün | 7. gün | 14. gün | 30. gün | Payı yarılayan yanıt |
|---|---|---|---|---|---|---|
| Sınavda iyi, doğalda iyi | +9,2 | +7,3 | +7,5 | +7,4 | +6,3 | |
| Sınavda iyi, doğalda yazı tura | -14,5 | -6,7 | -3,0 | -0,1 | +0,1 | 17 |
| Sınavda iyi, doğalda ters | -30,0 | -1,0 | +5,8 | +5,6 | +0,8 | 9 |
| Sınavda yazı tura | +0,6 | +0,4 | +0,7 | +0,6 | +0,7 | 1 |

**Tutmayan ölçüt.** Gösteride iyi, doğal davranışta bilgisiz olan bir model ilk iki haftada kararı eskisinden kötüleştirir. Sınav bunu göremez, yalnız doğal andaki yanıt görür. Pay %28 olsa kayıp -9,5, kazanç +7,0 olurdu; %55'te kayıp -18,4, kazanç +10,0.

**Denenip bırakılan.** Zincirin içinde %45 (eski üretici: 83,5), kalan payı eşit üstünlük oranıyla bölüşmek (daha kötü), doğrusal beceri (biraz kötü), tavanı %60 yapmak (birleşim 87,6, ama boşuna uyarı artıyor).

**Ölçülmedi:** ortak depoda ayrı doğrulama kişileri, rastgele ve %30 yanlış etiketle uçtan uca son karar, bozuk ağ, dağılması az kişi, ortak depoda 30. gün, eski zincirle yeni dağıtımın aynı modellerle karşılaştırması. **Yapılmadı:** koşula göre pay (göz, ortam, saat, iş), öğrenilen birleşimin başlangıcı, yöntemler arası ilişkinin paya katılması, açık kanıt kuralı ile dalgın süzgecinin doğru eğitilmiş kararı kaç kez bastırdığının sayımı.

**Dosya.** `kurul` sürüm 3: başa sınav satırları (`b`) eklendi. 1 ve 2 okunur. Pay sütununda sözün kaynağı kısaca yazar: "sınav 39/44" ya da "yanıt". HTML ve JSON raporda da vardır.

**Sınama:** `kurulsinama` 77, `serbestsinama` 114, `seyirsinama` 34 geçti, düşen yok.

Kalan riskler:
- Hiçbiri gerçek kullanımda sınanmadı.
- Sınav, eğitimle aynı oturumlardandır. Seyrin sınavı görülmemiş güne göre iyimserdir.
- Doğal anlarda yanıt verilmezse geri alma çalışmaz.
- Derin ağ yeni açıda zayıf kalabilir: eski üreticide yeni açıda dengesi 63,0'tı.

### A17. Kendi kendini eğitme

**Kanıtlanmadı, kapalı.** Kullanıcının isteği: kendi kendine eğitim gerçekten işe yarasın; kanıtlanan hâl korunsun, kanıtlanmayan yerine başka yöntem bulunsun. Yapay veri ölçümü kullanıcının isteğiyle yarıda bırakıldı, hiçbir öz etiketli eğitim kolu yeterli kişide koşulmadı. §2 kural 4 olduğu gibi geçerlidir: programın kendi etiketi hiçbir eğitime girmez.

Yapay kişilerde görülenler (hepsi ön gözlem, gerçek başarı değildir):

| Kol | Veri | Kişi | Sonuç (ayırma gücü, bugüne fark) |
|---|---|---|---|
| Ön öğrenme yok | ilk üreteç, yalnız serbest eğitim | 2 | derin ağ +0,2 ± 0,2: ön öğrenmenin yararı görülmedi |
| Etiketsiz anlar sık | depo taslağı, 14 gün kullanım | 1 | derin ağ +0,3, doğrusal yargıyla birlikte +0,1 |
| Etiketsiz anların gerçek etiketi verilse (üst sınır) | ilk üreteç, yalnız serbest eğitim | 2 | derin ağ +0,3 ± 1,1, doğrusal yargı +4,6 ± 2,7 |
| Aynı üst sınır | depo taslağı, 14 gün kullanım | 1 | hareket +2,5, derin ağ ve doğrusal yargı +1,5, görülmemiş açıda +2,4 |

Öz etiketin kendisi (depo taslağı, 2 kişi, bütün etiketsiz anlar; model eğitilmedi):

| Seçim | Kapsam | Odak doğru | Dağılma doğru | Bulunan dağılma |
|---|---|---|---|---|
| Küme | %47 | %96 | %71 | %55 |
| Yayma | %48 | %98 | %82 | %65 |
| Öğretmenler (hareket, doğrusal) | %60 | %98 | %76 | %50 |
| Yakınlık + öğretmenler | %55 | %98 | %83 | %46 |
| Yayma + öğretmenler | %57 | %98 | %83 | %51 |

- Eşik sabit olasılıkken (0,8) dağılma neredeyse hiç seçilmiyordu. Sınır dağılmanın olağan sıklığından (yönergesiz anlara verilen yanıtlar) ve her sınıfın kendi içindeki sıradan alınınca iki sınıf da seçildi.
- Etiketsiz kurulan kaba kümeler iki sınıfı ayırmıyor. Karışık küme tanıklara göre bölününce ayrışıyor.

- Serbest eğitimin yönergesiz süreleri bugün derin ağa yalnız 4-5 dakikada bir 24 saniye olarak ulaşıyor (`Merkez.agBak`); koddan hesapla 3 saatten 25-40 an, geri kalanı kullanılmıyor.

Kodda duran, hiçbir yerden çağrılmayan parçalar: `Serbest.etiketsiz()` yönergesiz sürenin pencereleri; `OzGruplama` (`OzEgitim.kt`) ayrışan küme, yayma ve ayrım. `OzGruplama.sec` hiçbir anı silmez: `kullanilan`, `tekrar` (seyreltilen), `bekleyen` (hiçbir gruba oturmayan uç) ve `kalan` ayrı döner. Uçlar havuzda bekletilecek, ileride bir gruba katılabilecek; bunun etkisi yapay veriyle ölçülmez.

Açılması için: öz etiket sınamaya, kapıya, Karne'ye, kurula ve haftalık sonuca girmez; diske yazılmaz; dış bölümün anı ne öğretmene ne öğrenciye gösterilir; öğrenci yalnız onaylı ve görmediği bölümlerde öğretmenden kötü değilse kullanılır. Gerçek kullanımda kapının ölçüsü, emin olunan rastgele anlara verilen yanıtlar olabilir (`SerbestSorular.denetimDogru`).

Kaynaklar: SelfHAR (arXiv 2102.06073), ActiveSelfHAR (arXiv 2303.15107), Debiased Self-Training (arXiv 2202.07136), stres algılamada tutarlılık (arXiv 2202.12935), sınıf sıklığı değişiminde kalibrasyon ve EM (arXiv 1901.06852). Makalelerin kendileri açılamadı, yalnız arama özetleri okundu.

### A18. Etiketçiler, öğrenci, tek kayma düzeltmesi (4.6, 4.6.1)

**Kod yapıldı, derlendi, kesin sınamalardan geçti (4.6.1). Sınamalar yalnız mantığı denetler: başarısı ölçülmedi, tablette çalıştırılmadı.** Neden yapıldığı ve ertelenenler: `IS_AKISI.md`.

**Akış.** `Merkez.duyu` saniyede bir algının satırını alır.

| Parça | Yer | İş |
|---|---|---|
| Etiketçiler | `Etiketleyici.kt`, `cekirdek/EtiketModeli.kt` | Serbest eğitimde dakikada bir bütün etiketsiz süreyi yeniden etiketler. Hesap uzarsa arası açılır (zamanın en çok onda biri), tablet sıcakken durur |
| Sorular | `SoruSecici`, `SerbestSorular` | Önce etiketçilerin seçtiği an, sonra eski karşılaştırmanınki. Dört sorudan biri etiketçilerin emin olduğu bir andır |
| Yönergeler | `SerbestAkisi.eksik` | Eski oturumlarda örneği az toplanan davranış öne geçer |
| Uç anlar | `UcHavuzu` | Kayıt bitince eskilerle karşılaştırılır; yineleyenlerin en çok 4 temsilcisi sorulur. Oturmayan havuzda bekler |
| Öğrenci | `OgrenciKati.kt`, `cekirdek/Ogrenci.kt`, `OgrenciAgi.kt` | Baş ve LiteRT'de eğitilen dikkat ağı. Serbest eğitimden sonra ya da üç yeni yanıtta bir (en çok günde bir) baştan eğitilir |
| Karar | `belgeBak`, `DikkatMotoru.ogrenciKarari` | Kurul'a yeni üye eklenmedi. Derin ağın yerinde, sınavı iyi olan konuşur: öğrenci ya da eski derin ağ |

**Sızıntıya karşı.** Öğrencinin her üyesi için yumuşak etiketler baştan çıkarılır ve yalnız o üyenin eğitimde gördüğü yanıtlarla (`OyArsivi.yumusak`). Arşivde yalnız kural etiketçilerinin oyu durur; benzerlik etiketçilerinin oyunda bütün yanıtların izi olduğu için yazılmaz. (4.7: benzerlik, izlerden her üye için yeniden hesaplanır, A19.) Yönergeler eğitime girer, sınava girmez.

**Öğrencinin kapısı.** Kullanıcının yanıtladığı, üyenin görmediği anlardaki sınav. Etiketçilerin denetimi yetmiyorsa öğrenci yumuşak etiketsiz eğitilir; sınavı yine de girer. En az 10 odak, 6 dağılma yanıtı.

**Tek kayma düzeltmesi.** İyimserlik ve katılık hem Karne'nin dengesiyle hem Kurul'un öğrendiği kaymayla düzeltiliyordu. Şimdi Kurul karara ne kadar katılıyorsa denge o kadar çekilir. Kurul kaymayı dengesiz öğrenir, ileriye doğru sınamada denge yalnız önerinindir. Kurul dosyası sürüm 4; eski satırlarda denge kaydırmanın içinde kalır.

**Dosyalar** (`files/ag`): `etiketci`, `oylar`, `uclar`, `ogrenci` yedeğe girer. `o/` saniyelik kayıtlar (son 16 serbest eğitim, 600 yanıt) yedeğe girmez. İş, açı ya da kayıtlar silinince hepsi temizlenir. Kayıtta görüntü yoktur, görüntü omurgasının 96 sayılık özeti vardır.

**4.6.1: mantık değerlendirmesinde bulunup düzeltilenler**

| Yer | Hata | Şimdi |
|---|---|---|
| `Serbest.yanitAraligi` | Yönergeden hemen sonraki yanıt, yönergedeki gösteriyi de etiketliyordu (4.5'te de vardı) | Yönerge bölümünde durur |
| `OgrenciKati.yanit` | Öğrenci, serbest eğitim yanıtını kopukluğun ve yönergenin öncesine de yayıyordu | Öteki modellerle aynı süreyi alır |
| `OgrenciKati.satir` | Serbest eğitim sırasında açı değişince öğrencinin bütün oturum kaydı kayboluyordu | Biten kayıt tutulur |
| `OgrenciKati.bak` | Eğitim sürerken uygulama kapanırsa eğitim isteği unutuluyordu | İstek eğitim bitince silinir. Üç yarım denemeden sonra ağsız kurulur; beş hatadan sonra yeni yanıt beklenir |
| `OgrenciKati.cikar` | Silinen veriyle eğitilmiş model konuşmayı sürdürebiliyordu | Onsuz yeniden kurulur, kurulamazsa silinir |
| `OgrenciKati.sil` | "Baştan başlat" öğrencinin eski yanıtlarını bırakıyordu | Yanıtlar da gider, serbest eğitim kayıtları kalır |
| Yeni model | Yedekten gelen iyi modelin yerine az veriyle kurulan geçebiliyordu | Sözü yoksa en az eskisi kadar yanıtla sınanmış olmalı |
| `Merkez.belgeBak` | Ağ bozulunca söz başa geçiyor, Kurul'daki belge ağınki kalıyordu | Belge de değişir |
| Karne | Öğrencinin yargısı eski derin ağın isabeti sayılıyordu | Öğrenci konuşurken o sütun boş |
| `OyArsivi` | Yanıt, yalnız ucu değen anı da etiketliyordu; uç anlar da arşive giriyordu | En az yarısı örtüşmeli; uç anlar yalnız havuzda |
| Denetim saati | Kopukluktan sonraki denetimin saati kayıyordu, yanıtıyla eşleşmiyordu | Anın gerçek saati |
| `Etiketleyici.Masa` | Serbest eğitim sırasında gelen olağan sorunun yanıtı oturum sonunda modele geçmeyebiliyordu | Geçer |
| Uç havuzu | Yanıtlanan uca benzeyen anlar öğrenciye hiç gitmiyordu | Yanıt o üyenin eğitimindeyse yarım ağırlıkla gider. Dosya sürüm 2, eskisi okunur. Etkisi ölçülmedi |

Düşen dört kontrolün nedeni koddaki hata değil, eskimiş beklentiydi: Kurul dosyasının sürüm numarası, dengenin ayrı alana geçmesi, her anından emin olunan oturumda soru aranması, belirsizde duran olasılık. Beklentiler düzeltildi, silinen kontrol yok.

**Bilinenler**
- Etiketçilerin denetimi sınıf başına 5 yanıt ister; ilk oturumlarda yumuşak etiket kullanılmaz.
- Soruları bitmeden uygulama kapanırsa o oturumun saniyelik kaydı saklanmaz. Yönerge etiketleri eskisi gibi hemen yazılır.
- El, nesne ve görüntü ağları "Kendini eğitme" açıkken ölçüm boyunca çalışır. Pil ve ısı tablette görülmeli.
- `OzEgitim.kt` hâlâ hiçbir yerden çağrılmaz; yöntemi `Komsuluk` içindedir.

## 6. Sınama

1. Çekirdeği JVM'de derle, yapay kullanıcıyla çalıştır. Yapay kullanıcıyı kendin yaz, depoya koyma. Davranışlar: okuma, kitap, yazma, düşünme, yandaki nota bakma; pencereye bakma, kucakta telefon, etrafa bakma, dalma, uyuklama, elin yüzde olması. Günlük oturuş farkı, gürültü ve %5 yanlış yanıt ekle.
2. Eski ve yeni kodu aynı tohumlarla karşılaştır. En az 6 tohum. Tek tohumdaki farkla karar verme.
3. Hem motorun söylediği yüzdeyi hem hiç görülmemiş günlerdeki gerçek yüzdeyi yaz.
4. Android derlemesi GitHub Actions'ta: `./gradlew assembleRelease`. Emülatör denemesi yapay kod istediği için ayrı, geçici bir dalda yapılır.

## 7. Teslim

- Dal: `4.1` üstünden `ajan/derin-ogrenme`. `4.1`, `android`, `deneme` ve `surum` dallarına gönderme, zorla gönderme yapma.
- İmzalama ve sürüm çıkarma senin işin değil. İmza anahtarını isteme.
- Bu belgenin 5. bölümündeki her işin altına şunu yaz: yapıldı ya da yapılmadı, neden, eski ve yeni sayılar, kalan risk.
- Kullanıcıya Türkçe, kısa ve basit cümlelerle rapor ver. Kazanç yoksa açıkça söyle.

## 8. Bağımsız incelemenin bulguları (A6)

`Merkez`, `Isler` ve `AgDeposu` değiştirilmeden, Android sınıflarının yerine küçük taklitleriyle JVM'de çalıştırıldı. Her bulgu için önce eski kodda düşen bir test yazıldı. Testler depoda değildir. Tablette denenmedi.

| No | Bulgu | Eski kod | Yeni kod |
|---|---|---|---|
| İ1 | Saat ileri gidip geri alınınca son eğitim kaydı, bekleme anı ve etiketsiz an toplama gelecekte kalıyor. Saat o ana yetişene kadar öğrenme duruyor | üç test de düştü | geçti |
| İ2 | Yedek yüklenince eski "hemen eğit" ve "geri al" istekleri kalıyor. Bekleyen "geri al" isteği yüklenen modeli attırabilir | düştü | geçti |
| İ3 | Silinen kamera açısının numarası yeni açıya veriliyor. O sırada eğitim sürüyorsa eski açının olağan hâli yenisine uygulanıyor | düştü | geçti, numara bir daha verilmez |
| İ4 | Sekiz açı dolunca listeden düşen açının anları bellekte kalıyor, numarası yeniden verilebiliyor | düştü | geçti |
| İ5 | İleri eğitim kaydı silinince derin ağ onu bilmeyi sürdürüyor | düştü | geçti, onsuz baştan eğitilir |
| İ6 | Açı sınaması yarıda kesilirse model o ölçü olmadan kabul ediliyor (A3 ile düzeltildi) | düştü | geçti |

İ6'nın yanında, tablet ısınıp hemen soğursa yarıda kesilen bölümün bitmiş sanılabildiği kod okunarak görüldü. Durma isteği artık geri alınmıyor; bunun ayrı testi yok.

Bakılan ama hata çıkmayan yerler:

- Eğitim sürerken yedek yükleme: eğitim duruyor, eski eğitimin modeli yazılmıyor. Eski kod da geçti.
- Silinen işin numarası zaten yeniden verilmiyordu.
- Haftanın değişmesi: hafta pazartesi 03.00'te (Türkiye) değişir, dosyalar ve haftalık eğitim aynı sınırı kullanır. Sorun yok.
- Gece yarısı: eğitim bölümlerinin günü Türkiye saatiyle 03.00'te değişiyor. Test bunu gösterdi: aynı gece 02.30 ve 03.30'da verilen iki yanıt ayrı bölümlere düşüyor, yani oturumun yarısı eğitime, yarısı sınamaya gidiyor. Zararı ölçüldü: her gece 01.30-04.30 arası çalışan 12 yapay kişide günü 05.00'te başlatmak modelin söylediği yüzdeyi 78,6'dan 78,8'e, gerçek dengeyi 87,0'dan 87,5'e oynattı. İkisi de gürültü kadar. Söylenen yüzde iki durumda da gerçeğin 8 puan altında, yani iyimser değil. Bölümleri değiştirmek kullanıcının modelini bir kez baştan eğitmeyi gerektirirdi, bu yüzden değiştirilmedi. Yapay kişide aynı oturumun iki yarısı gerçektekinden az benzer olabilir.
- Kısa özette hiç görülmeyen ölçü sıfır sayılıyor. "Bilinmiyor" sayılması denendi (12 yapay kişi): denge 87,3 yerine 87,4. Kazanç yok, değiştirilmedi.

## 9. Derin öğrenme ne kadar başarılı

Kısa yanıt: **gerçek başarısı bilinmiyor.** Aşağıdaki sayılar yapay kişilerdendir. Kodun öğrenebildiğini ve kendini kandırmadığını gösterir, gerçek bir öğrencide kaç bileceğini göstermez.

### Hareket modeliyle karşılaştırma

8 yapay kişi, ileri eğitim ve 21 gün, günde 8 yanıt:

| | Odak | Dağılma | Denge | Dalma | El yüzdeyken dalma |
|---|---|---|---|---|---|
| Hareket modeli tek başına | 93,8 | 93,7 | 93,7 | 93 | 80 |
| Eski derin ağ tek başına | 95,1 | 80,2 | 87,6 | 35 | 39 |
| Yeni derin ağ tek başına | 97,6 | 94,7 | 96,2 | 91 | 74 |
| Hareket modeli + eski derin ağ | 96,2 | 94,8 | 95,5 | 91 | 78 |
| Hareket modeli + yeni derin ağ | 97,0 | 96,4 | 96,7 | 96 | 80 |

- Eski derin ağ tek başına hareket modelinden zayıftı. Kaygı yerindeydi.
- Yeni ağ öne geçti. Ama uygulamada ikisi birlikte karar verir ve birlikte kazanç 95,5'ten 96,7'ye, yani 1,2 puandır.
- El yüzdeyken dalmada derin ağ hâlâ hareket modelinden zayıf.

### Ne kadar sürede oturur

Günde 6 yanıt, 8 yapay kişide kapıdan geçen model sayısı:

| Gün | Eski | Yeni | Yeni ağda odak / dağılma (yalnız geçenler) |
|---|---|---|---|
| 4 | 1 | 2 | 93 / 80 |
| 7 | 0 | 5 | 97 / 88 |
| 14 | 7 | 8 | 96 / 90 |
| 28 | 8 | 8 | 97 / 94 |

İlk iki hafta ağdan çok şey beklenmemeli. O sırada kararı hareket modeli verir.

### Yanlış yanıta dayanıklılık

21 gün, 8 yapay kişi:

| Yanıtlar | Eski, geçen | Yeni, geçen | Yeni ağda odak / dağılma (yalnız geçenler) |
|---|---|---|---|
| Rastgele | 0 | 0 | - |
| %5'i yanlış | 7 | 8 | 97 / 94 |
| %15'i yanlış | 5 | 8 | 92 / 89 |
| %25'i yanlış | 1 | 4 | 89 / 86 |

Rastgele yanıtta 8 kişinin hiçbirinde model kabul edilmedi. Kapı, öğrenilecek bir şey yokken "öğrendim" demedi.

### Sınama günleri eğitim günlerine benzemezse

Denge, 21 gün, 8 yapay kişi (eski kodda modeli çıkan 7 kişi):

| Sınama günleri | Eski | Yeni |
|---|---|---|
| Aynı koşul | 88,2 | 95,5 |
| Oturuş ve yer farkı 2,5 kat | 81,1 | 89,7 |
| Ölçü gürültüsü 2 kat | 87,7 | 89,2 |
| İkisi birden | 80,6 | 85,1 |

Koşul bozulunca yeni ağ 10 puan kaybediyor. Bu tablodan sonra A8 yapıldı, kayıp 7 ile 8 puana indi. Gerçek kamerada başarının yapay sayılardan düşük çıkması beklenmelidir.

### Zayıf yanlar

- Yapay veride dalma "yavaşlayan göz" diye tanımlı. Gerçek dalan kişi gözünü gezdirebilir, düşünen kişi gözünü sabit tutabilir. Kamera bunları her zaman ayıramaz.
- Az dağılan kişide (%6) 24 kişinin 11'inde model çıkmıyor.
- Etiket kişinin kendi yanıtıdır. Kişi dalgınlığını fark etmiyorsa ağ da öğrenemez.

### Gerçek başarı nasıl görülür

Uygulama bunu zaten ölçüyor: "Aynı sorularda derin ağ" ve "Aynı sorularda eski yöntem" satırları, iki yöntemin rastgele sorulardaki doğru sayısını yan yana verir. Tek güvenilir ölçü odur. En az üç hafta ve yirmi rastgele soru yanıtından sonra bakılmalı. "Derin ağ daha iyi değil" yazıyorsa ağ o kişide işe yaramıyor demektir.

### A19. Günlük kullanımdan öğrenme (4.7)

**Kod yapıldı, derlendi, kesin sınamalardan geçti. Kazancı ölçülmedi, tablette çalıştırılmadı.** Android tarafı (`Etiketleyici`, `OgrenciKati`, `AgDeposu`, `Merkez`) sınamalarda yoktur, yalnız derlendi ve okundu.

| Eksik | Şimdi |
|---|---|
| Etiketçiler yalnız serbest eğitimde çalışıyordu | `GunlukParca`: olağan ölçüm en çok birer saatlik parçalarla tutulur, bitince etiketlenir. Hesap en düşük öncelikli iş parçacığındadır, tablet sıcakken başlamaz; en çok 3 parça bekler. Öğrencinin `g_` kayıtları: en çok 24 dosya, yaklaşık 25 MB, yedeğe girmez |
| Günlük yanıt etiketçilere öğretmiyordu | Her soru ve uyarı yanıtı etiketçilerin güvenine ve `EtiketModeli.hafiza`ya girer. Parça bitince yazılır: uygulama aniden kapanırsa süren parçanınki kaybolur |
| Denetim yalnız serbest eğitimdeydi | Rastgele sorunun yanıtı, program o andan emin idiyse denetim de sayılır. Tahmin, o parçanın yanıtları verilmeden hesaplanır. Seçilmiş sorular denetim sayılmaz |
| Öğrenciye yalnız kural oyları gidiyordu | `OyArsivi` anın sayı izini de tutar (en yeni 4000 an). Benzerlik ve yanıtın bölümüne yayılması her üye için yalnız onun gördüğü yanıtlarla yeniden hesaplanır |

"Kendini eğitme" kapalıyken ve kaydedilmemiş açıda hiçbir şey tutulmaz. Soru ekrandayken ve kapandıktan sonraki 5 saniyede satır alınmaz. Görüntü yoktur. `oylar` dosyası sürüm 2; sürüm 1 okunur, yedeğe izsiz yazılır.

**Bilinen sınır.** Sınav bölümü sızıntısızdır. Üyenin içindeki ayar seçimi, yumuşak etiketleri o üyenin bütün eğitim yanıtlarıyla görür (4.6'da da böyleydi).

### A20. Etiket motoru, ağlar ve öğrenci birlikte (4.8)

**Kod yapıldı, derlendi, kesin sınamalardan geçti. Kazancı ölçülmedi, tablette çalıştırılmadı.**

| Konu | Şimdi |
|---|---|
| Ağlar etiketçidir | Hareket modeli, derin ağ ve seyir `AgGorusu` ile oy verir, üçü tek ailedir. Güvenleri kullanıcının yanıtlarıyla artar ya da azalır |
| Öğrenci oy vermez | Etiketler ona gider, kendini onaylamasın. Etiketle ayrı düştüğü anın soru değeri artar |
| Denetim | Ağların oyu olmadan çıkan olasılıkla yapılır (`Durum.saf`) |
| Serbest eğitimde soru | Sık 45, seyrek 120 saniye; ilk soru 2. dakikada; her üç sorudan biri denetim. Etiketler 30 saniyede bir ve her yanıttan sonra yenilenir, hesap zamanın onda birini geçmez |
| "Ne zamandır böyleydin?" | Olağan sorudan sonra 20 saniye görünür. Yalnız etiketin boyunu uzatır, yeni yanıt sayılmaz; söylenen sürenin beşte dördü alınır, öğrencide en çok 5 dakika |
| Eksik sınıf | Öğrencinin 6 dağılma yanıtı yokken dağılmaya benzeyen an sorulur, günlük sınır (4) ortaktır. Denetimde az denetlenen sınıf öne alınır |
| Erken etiket | Denetim yetene dek yumuşak etiket yarım ağırlıkla gider; denetlenenlerin yarısından çoğu yanlışsa gitmez |

`EtiketModeli` dosyası sürüm 2, `OyArsivi` sürüm 3; eskileri okunur.

**Bilinen sınır.** Ağların oyu öğrenciye yalnız, o üyeden saklanan ilk yanıttan önceki anlarda ulaşır: sonrasında ağ o yanıtı öğrenmiş olabilir, oyu sınavı sızdırırdı. Saklanan yanıtlar bütün günlere yayıldığı için bu pay zamanla küçülür. Ağların oyu canlı etiketlerde, soru seçiminde ve uç anlarda tam çalışır.

### A21. Öğrenci Kurul'un beşinci üyesi (4.8)

**Kod yapıldı, derlendi, kesin sınamalardan geçti. Kazancı ölçülmedi, tablette çalıştırılmadı.**

- Öğrenci artık derin ağın yerini almaz. Sınavını geçene dek sessizdir: dediği yazılır, payı sıfırdır, kimseyi susturmaz. Geçince payını Kurul tartar, yanıtlar yalanlarsa sözü geri alınır.
- Uzun bellek (`OgrenciGecmisi`): baş son on dakikanın özetini görür. Ağın girişi değişmedi. Eski yanıt kayıtlarında geçmiş bilinmez.
- Baş ile ağın ortalaması aynı sınavda üçüncü adaydır. Öndekinden bir standart hatadan çok iyiyse konuşur.
- `kurul` dosyası sürüm 5, öğrenci modeli ve kaydı sürüm 2; eskileri okunur.

### A22. Sınırların kalkması, zaman motoru, tek dosyalık eğitim (4.9)

**Kod yapıldı, dört parça birleşti, derlendi. Birleşik kod yalnız okunarak değerlendirildi. Kazancı ölçülmedi, tablette çalıştırılmadı.**

- **Koruma:** yeni sürüm ilk açılışta bütün kayıtları `noBackupFilesDir/surum-oncesi-<kod>` içine kopyalar, son ikisi durur. Eğitim tek `.cinar` dosyasıyla dışa aktarılır; geri yüklerken "Üstüne ekle" ya da "Değiştir".
- **Fotoğraf:** 150 sınırı kalktı. Ölçüler `foto/f_<iş>_<açı>` dosyalarında, kayıt başına sağlamayla durur; görüntü yazılmaz. Seri çekim vardır. Çok fotoğrafta `FotoModeli`, azında 4.8'deki makine çalışır.
- **Derin ağ:** iki fotoğraf kanalı. Bir ağ, sınandığı günlerin fotoğraflarını görmez. Akış dosyaları sona eklenerek büyür (en çok 100 saat), eğitim dengeli bir bölümünü alır. Adım sayısı veriyle büyür. İnce ayar üç yeni yanıtla, iki saat arayla, günde en çok altı; baştan eğitim günde en çok bir.
- **Öğrenci:** ileri eğitimden de öğrenir. Gösteri yalnız öğretir, hiçbir sınavda sayılmaz.
- **Zaman motoru:** son 10 dakika, etiketsiz süreklilik alıştırması (`gecis` dosyası), odak-kopma-dağılma-dönüş süzgeci. İki ek ayrı kapıdan geçer; geçmeyen karara girmez.
- **Dosya sürümleri:** derin ağ 4, seyir 3, `ara` ve `ogrenciara` 2. Eskileri okunur, kararları aynıdır; yalnız yarım kalmış eğitim baştan başlar.
- **Birleştirmede düzeltilen:** fotoğrafların yeni deposundan derin ağa ulaşması; ileri eğitim kayıtlarının "Üstüne ekle"de taşınması; "ne zamandır" yanıtının taşınması; serbest eğitimin eski günlerinin fotoğraf sınavında ayrılması; silinen fotoğrafın ağdan çıkması; ilk açılış kopyasının hızı.
- **Kalan sınırlar:** 48 MB'ı aşan akış "Üstüne ekle"de alınmaz ve bildirilir ("Değiştir"de sorun yoktur). Kopyadan geri dönmek için düğme yoktur. Süzgeç kopmayı yaklaşık üç saniye geç görebilir. Tabletteki süre ve ısı bilinmez.

### A23. Derin ağa zengin ölçüler (4.9.1)

**Kod yapıldı, derlendi, okunarak değerlendirildi. Sınama yapılmadı, kazancı ölçülmedi.**

- Ağa 27 kanal eklendi (`AgDuyu.kt`): kırpma, bakış ve baş oynaması, yüz ifadesi, iki el ayrı ayrı, kalem tutuşu, telefon, kitap, dizüstü, klavye, ekran, görüntü özetinden sahnenin farkı ve değişimi. Toplam 55 kanal.
- Yeni kanalların ağırlığı sıfırdan başlar. Eski model okunur ve eğitilene dek aynı kararı verir. Derin ağ dosyası sürüm 5.
- Ölçüler ayrıca saklanmaz. Eğitimde `y_` ve `g_` kayıtlarından saatle bulunur, canlıda öğrencinin süren kaydından gelir. Bu kayıtlar varsa eski yanıtlar da yararlanır.
- Zengin ölçüsü olan en az 10 odak ve 6 dağılma yanıtı yoksa kanallar kapalı kalır.
- İleri ve serbest eğitimin akışında saat yoktur, zengin ölçüleri bağlanmaz. Ölçünün varlığı etiketi ele vermesin diye sınıf payları iki öbekte ayrı ayrı eşitlenir.
- Yandaki doğrusal yargı değişmedi, zengin ölçüleri görmez.

### A24. Derin ağa tahmini etiketler (4.9.2)

**Kullanıcının kararı. Kod yapıldı, derlendi, okunarak değerlendirildi. Sınama yapılmadı, kazancı ölçülmedi.**

- Belleğin etiketsiz anlarından, etiketçilerin aynı ana (en çok 6 saniye arayla) etiket verdikleri derin ağın eğitimine katılır. En çok 400 an.
- Bir tahmin, bir yanıtın en çok 0,3 katı sayılır. Hepsinin toplamı yanıtların toplamının dörtte birini geçmez. Etiketçilerin denetimi yetene dek yarım sayılır, denetim kötüyse hiç girmez.
- Üç ağın her biri için etiketler, yalnız onun gördüğü yanıtlarla yeniden çıkarılır. Sınandığı günlerin anları girmez.
- Derin ağın, hareket modelinin ve seyrin etiketçi olarak verdiği oylar bu etiketlere girmez: ağ kendi tahminini öğrenmez.
- Durma ölçüsüne, sınava, kapıya, doğrusal yargıya ve açı sınamasına girmez.

### A25. Derin çalışmadan soru (4.9.3)

**Kullanıcının isteği (5. eksik: gerçek etiket az). Kod yapıldı, derlendi, okunarak değerlendirildi. Sınama yapılmadı, kazancı ölçülmedi.**

- Derin çalışma sürerken 1,5-4,5 dakikada bir an, kullanıcıya gösterilmeden ayrılır. Saat rastgeledir, modelin ne dediğine bakılmaz. Yalnız sayılar tutulur, bellekte durur, diske yazılmaz.
- Çalışma bitince son 12 dakikadan bir an sorulur: saati ve kaç dakika önce olduğu yazar. Son bir dakika alınmaz. Soru özetten önce gelir: programın odak sayısı yanıtı etkilemesin. Üç dakika bekler, sonra kapanır.
- Yanıt rastgele sorununki gibi işlenir: Karne, Kurul, derin ağ, seyir, öğrenci, hareket modeli, etiketçiler. Şimdiki ölçümü ve odak süresini değiştirmez. Etiketçiler o parçayı çoktan işlediyse yanıt yalnız ötekilere gider.
- "Kısa soru" ya da ekran uyarısı kapalıysa sorulmaz.
- Olağan ölçümde rastgele soru yanıtsız kalıp kapanırsa 15-25 dakika sonra bir kez yinelenir. Kullanıcının kapattığı soru yinelenmez.
- Sınırı: uzun bir çalışmanın yalnız son 12 dakikası sınanır. Daha eskisi güvenilir hatırlanmaz.

### A26. Açık kanıt örtülemez (4.9.4)

**Kullanıcının isteği. Kod yapıldı, derlendi, okunarak değerlendirildi. Sınama yapılmadı.**

- Eksik: açık kanıt (elde telefon, kapanan göz, oyalayan uygulama) kararı, belirtilerle hareket modelinin karışımına yaslıyordu. Payı yüksek bir hareket modeli "odak" deyince kanıt siliniyordu.
- Şimdi karar yalnız belirtilerin dediğine yaslanır (`DikkatMotoru.birlestir`, `acikKanit`). Bağ, bugünkü eşikte 0,75'ten başlar, belirti en üste çıkınca 1 olur: o anda hiçbir üye kararı aşağı çekemez. Eşikler değişmedi.
- Kural yalnız yukarı çeker. Kullanıcı o belirtiye "çalışıyordum" dedikçe belirtilerin ağırlığı iner, kanıt da onunla küçülür.
- Yönerge sırasında kural bir önceki ölçümün belirtilerine bakıyordu, artık o saniyeninkine bakar.
- Son süzgeç ve "dağıldı" için gereken süre değişmedi.

### A27. Eğitimler yinelenebilir (4.9.5)

- İleri eğitim bitip sonuç hesaplanırken **Başlat** listesi gizleniyordu. Ölçüm o sırada durdurulursa ya da iş, açı değişirse hesap hiç bitmiyor, liste geri gelmiyordu. Artık liste hesap sürerken de açık, hesap saniyede bir denetlenir, iş ya da açı değiştiyse beklenmez.
- Önceki sonucun hesabı ya da görülmemiş sonucu, yeni ileri eğitimi ve konum optimizasyonunu (dolayısıyla serbest eğitimi) engellemez. Eğitimin kaydı hesaptan önce dosyadadır. Yeni eğitim başlatmak, önceki sonucu **Kullan** saymaktır.
- Son bir saatte aynı konumda yapılan konum optimizasyonu ileri eğitimde de yinelenmez.
- Derin öğrenme > **Yeniden eğit**: bütün kayıtlarla tam eğitim istenir. Hiçbir veri silinmez. Sınav, en az örnek ve ısı koruması aynen geçerlidir.
- Değişmeyen: kayıt dosyanın sonuna eklenir, en çok 100 saat tutulur. Hareket modeli bir kayıttan en çok 4 saat, derin ağ bütün kayıtlardan en çok 24 saat alır, fazlasında dengeli seçim yapılır.

### A28. Ayrı eğitimle sınav, boşta eğitim, sessiz serbest mod (4.10)

Görev tanımları `GOREV_PLANI.md` A1-A9. Kod okundu ve derlendi. Sınama yapılmadı, tablette denenmedi, süre, ısı, pil ve isabet ölçülmedi.

- **Sınav.** `Akis` her ileri eğitimi ayrı oturum olarak tutar (başlık `akis 1 20 n [an [sira]]`, eskisi okunur). Hareket modeli yeterli iki oturum varsa (60 çalışma, 20 dağılma penceresi), derin ağ üç oturum varsa oturumu bütün saklayarak sınar. Seyir'in eğitim kayıtları da bölünmez. Yoksa eski düzen sürer ve ekranda "Aynı eğitim" yazar. Sınav zorlaştığı için yüzdeler düşebilir, bu tek başına modelin bozulduğunu göstermez.
- **Örnek sınırı.** `Davranis.egit(genis = true)` sınırı bellek ve hıza göre en çok üç katına çıkarır. Yalnız ölçüm kapalıyken, `BostaEgitim` içinde. Açı başına günde bir, aynı kayıtla bir kez. Geniş eğitim üç gün sıra bulamazsa yanıtlar dar eğitimle modele girer.
- **Boşta eğitim.** `BostaEgitim.kt`: saatte bir bakılan sistem işi; şarjda, boşta, pil düşük değilken. Süresi 25 dakika, Android 11'de 8. Derin ağ ara kaydından sürer. Ara kaydı olmayan Seyir ve hareket eğitimi aynı gün iki kez kesilirse o gün boşta bırakılır (`bostaKesik`).
- **Ekran kapalıyken an.** `EkransizAnlar.kt`: ayrılan an, ekran açıldıktan 2-4 dakika sonra, Çınar açıkken, olağan rastgele sorunun yerine sorulur. Soru sayısı artmaz. A25'teki `DerinAn` artık `AyrilanAn`.
- **Serbest mod.** `SessizEgitim.kt`: görev, soru, uyarı ve pencere yok. Kapatılana dek açık (`serbestAcik`). Derin ağ, Seyir, öğrenci ve eksik hareket modelleri sırayla eğitilir; pil %30'un altında, ısınınca ya da ölçüm yavaşlayınca durur. `YonergePencere.kt` silindi, `Serbest.kt` ile `Yonerge.kt` yalnız eski kayıtlar ve `araclar/` için duruyor. Eski etiketler eğitimde kalır.
- **Sürekli alıştırma.** `cekirdek/OnAlistirma.kt`: derin ağın etiketsiz ön eğitimi dakikalık dilimlerle ilerler (`ag/onalistirma`, yedeğe girmez). Her bölümün ağı, sınanacağı günleri görmez. Baştan eğitim buradan başlar.
- **Bilinçli istisna.** Plandaki "aynı veriyle aday bir kez sınanır" kuralının dışında: etiketsiz an dörtte bir artınca, günde en çok bir kez, aynı yanıtlarla yeni aday sınanabilir. Deneme sayısı arttıkça şansla geçme payı az da olsa artar.
- **Ölçülmemiş seçimler.** Alıştırmanın altı kat hedefi ve hızları, oturum alt sınırları, üç günlük bekleme, iki kesilme sınırı.

### A29. Geçmiş, düzeltme, durum, geri dönüş (4.11)

Görev tanımları `GOREV_PLANI.md` B5-B15. Kod okundu ve derlendi, arayüz sahte köprüyle açılıp görüntülendi. Sınama yapılmadı, tablette denenmedi.

- **Eğitim geçmişi.** `EgitimGecmisi.kt`: her ileri ve eski serbest eğitim ayrı satırdır, tek başına silinir. Saati bilinmeyen eski kayıtta kare örneklerinin bir kısmı kalabilir (`kesin: false`).
- **Yanıt düzeltme.** `EtiketDefteri.kt`, veritabanında `duzeltme` ve `aralik` tabloları, `yanit.soru` ve `yanit.tur` sütunları (sürüm 3 kalır, açılışta eklenir). Düzeltme Bellek, Karne, Kurul, Seyir, öğrenci, etiket modeli ve hareket akışına gider. Yarım kalırsa açılışta ya da bir sonraki denemede tamamlanır.
- **Aralık etiketi.** En çok 30 dakika, son yedi gün. Öğretir; kullanıcı anını kendisi seçtiği için derin ağın en az örneğine, sınavına ve kapısına sayılmaz (`Olay.aralik`), Karne ve Kurul'a girmez, Seyir'de seçilmiş sayılır. Hareket modeline gitmez: ham akış saklanmıyor.
- **Durum ve öneri.** `EgitimDurumu.kt` beş üyenin hâlini, `EgitimOnerisi.kt` sıradaki en değerli eğitimi verir.
- **Önceki kopya.** `SurumKopyasi.kt`: dönüş açılışta yapılır, önce bugünkü hâlin kopyası alınır. Yeni sürümün verisi eski sürümde açılmaz.
- **Kısayollar.** Bildirimde "Dalgındım" (`Merkez.dalgindim`), `Hatirlatici.kt`, `OdakAraci.kt`.
- **İncelemede düzeltilen.** "Üstüne ekle" aralık satırlarını taşımıyordu ve aynı anı iki kez bırakabiliyordu; aralığın çoğu derin ağa gitmiyordu; yazılamayan düzeltme yeniden açılana dek bekliyordu; düzeltme açık açının hareket modelini susturuyordu.
- **Bilinen sınırlar.** Geçmiş puanlar, odak bölümleri, duruş olasılığı ve etiketçi sayaçları geriye dönük düzelmez. Silinen eğitim ya da yanıt, eski bir dosya "Üstüne ekle" ile yüklenirse geri gelir. "Kısmen"e çevrilip geri alınan yanıt hareket modeline dönmez. Hatırlatma uyku kipinde gecikebilir.

### A30. Fotoğraflar etiketçi oldu (4.12)

Kullanıcının isteği. Kod yazıldı ve derlendi, sınanmadı, isabeti ölçülmedi.

- **Oy.** `FotoTanigi.kt`: 24 saniyelik an, o iş ve açının dağılma ve odak fotoğraflarına ne kadar benziyor. Biri en az 0,5 ve ötekinden 0,15 fazlaysa konuşur, yoksa susar. İki türden de fotoğraf gerekir. Eşikler ölçülmedi.
- **Yeri.** `Etiketci.FOTO` (20), kendi ailesi. Güveni yalnız doğal yanıtlardan öğrenilir. Fotoğraf denetim yanıtı (5 odak, 5 dağılma) sayılmaz: poz, doğal davranış değildir.
- **Sızıntı.** Benzerlik çekim gününe ayrı saklanır. Anın kendi gününün ve öğrenen üyeden saklanan günlerin fotoğrafları sayılmaz.
- **Dosya.** `OyArsivi` 4, `EtiketModeli` 3. Eskileri okunur. 4.12'den önce etiketlenmiş anlarda fotoğraf oyu yoktur.

### A31. Üyeler arasındaki eksik bağlantılar (4.13)

Kullanıcının isteği. Kod okundu ve derlendi. Sınanmadı, tablette denenmedi, kazancı ölçülmedi.

- **Çelişki sorusu.** `Kurul.celiski`: söz hakkı olan iki üye belirgin ve ters konuşursa sorulur, günde en çok 2. Seyir'in kararsızlığı da sorulur. Derin ağ, uç ve az dağılma sorularıyla ortak sınır günde 4, ara 25 dakika. Hareket modelinin sorusu bu sayaca girmez, eskisi gibi 15 dakika aralıklıdır.
- **Uç havuzu.** Görüntü saklanmadığı için eski an sorulamaz. Yaşanan an bir uca benziyorsa sorulur (`YasananAn`), yanıt benzerlerine yayılır.
- **Söylenen süre derin ağa.** `Bellek.uzat`, `Merkez.derinUzat`: o süredeki etiketsiz anlar yanıtın payı içinden, en çok 0,4 ile öğretir. Yanıt parçasında `z == olay`, ekte değildir; aralıkta hiçbir anda `z == olay` yoktur. Dosya biçimi değişmedi.
- **Dağılma örneği.** `s` akışına ayrı oturum olarak eklenir, ilk 5 dakikası alınır (`Akis.Oturum.gosteri`). Hareket modeli, derin ağ, Seyir ve öğrenciye öğretir; sınava, kapıya, en az örneğe girmez. Yapıldığı günü sınayan ağa gösterilmez. Silinince kare modelindeki payı kalır.
- **İleri eğitim etiketçilere.** `IleriGosterisi`: en çok 4 eğitimden 48 an, 240'lık sınırın dışında. Güven sayımına girmez. Derin ağın ve Seyir'in yumuşak etiketinde kullanılmaz.
- **Etiketçiler Seyir'e.** Yalnız tam eğitimde, denetim yetince, en az 40 kesin yanıtla. Toplamı her sınıfta yanıtların en çok dörtte biri. Sınavı, durmayı, kapıyı görmez.
- **Kalan.** Geçmiş aralık etiketi Seyir'in sınavına ve en az sayısına giriyor, derin ağınkine girmiyor. Aynı gün dağılma örneğinden sonra ileri eğitim yapılır ve ince ayar çalışırsa o oturumu sınayan derin ağ örneği görmüş olabilir.

### A32. Güçlenen Derin Ağ, karardan çıkan yüz ifadesi (4.14)

- **Yüz ifadesi:** göz kısma ve açma, kaş, ağız, gülümseme (`Duyu.duygu`) kayıtta durur ama `OgrenciKaydi.pencere` onları bilinmiyor verir. Derin Ağ ve Öğrenci eğitimde de kararda da görmez; eldeki modelde de geçerlidir. Etiketçilerin an benzerliğinden de çıktı (`AnIzi.PAY`). Bakış yönü, göz kapağı ve kırpma kalır. Görüntü özeti (gömü) ifadeyi dolaylı taşıyabilir, o değişmedi.
- **Bilerek yapılan bölümler:** `gosteriDengele`. Yönergeli bölümlerin ve dağılma örneklerinin sınıf içindeki payı en çok 20 / (20 + o sınıfın yanıt sayısı), en az %15. Kullanıcının adlandırdığı an yönergeden sayılmaz.
- **İleri eğitimin zengin ölçüleri:** el, kalem, nesne, kırpma artık Derin Ağ'a da gider. Akışta saat olmadığı için pencere, saniyelik kayıtta aynı sayıların görüldüğü yerden bulunur (`AkisEslesmesi`). Saniyelik kaydı durmayan eski eğitimde bu ölçüler yine yoktur.
- **Bilgi denemesi:** fotoğraflar, zengin ölçüler ve etiketçi tahminleri baştan eğitimde sırayla çıkarılıp iç günlerde denenir. Onsuz yanılma üç iç doğrulamanın ortalamasında 0,02'den çok ve en az ikisinde azalıyorsa kapanır (`AgModeli.kapali`). 30 odak ve 20 dağılma yanıtından azında hepsi açıktır. Seçim üç bölümde ortaktır: ölçek denemesi gibi, bir bölümün sınav günleri ötekilerin iç günlerinde bulunabilir, sınav bu kadar iyimser olabilir.
- **Dokuz ağ:** bölüm başına üç. Uyum yine üç bölümün yargısındandır. Üç ağlı eski model konuşmayı sürdürür; bir kez baştan eğitim istenir. Model dosyası 7, ara kayıt 4, öğrencinin ara kaydı 3.

Yalnız derlendi; sınama yapılmadı, başarıya etkisi ölçülmedi. Baştan eğitim daha uzun sürer.

### Eğitim ile Kurul'un uyumu, 4.8 kod incelemesi

Yalnız kod okundu, ölçülmedi. Yanıt her modele kendi yolundan gider; Kurul'a o yanıt daha öğrenilmeden söylenen görüş yazılır. Her üyenin sözü kendi sınavından başlar ve yanıtlarla değişir. İncelemede bulunup düzeltilen: sessiz öğrenci, benzer yanılan derin ağı susturabiliyordu. Kalan sınırlar: serbest eğitimin bütün yanıtları Kurul'da en çok 5 yanıt sayılır (tek oturum kararı ele geçirmesin diye); öğrencinin eğitimi serbest eğitim bitince başlar, süren oturumda öğrenci değişmez.
