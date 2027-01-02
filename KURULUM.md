# Çınar'ı kurma

## Hazır APK

`cinar-4.1.apk` dosyasına dokun. Önceki sürümlerin üstüne kurulur, kayıtlar kalır. Hep aynı anahtarla imzalanır, sonraki sürümler üstüne kurulur.

GitHub Actions'taki `cinar-apk` her derlemede başka imza taşır, birbirinin üstüne kurulmaz. Yalnızca derlemenin denetimi içindir.

`app/cinar.keystore` imza anahtarıdır. Sakla, herkese açık yere koyma.

## Code On The Go ile derleme

İlk derlemede internet açık olsun. Kitaplıklar ve üç yapay zekâ modeli bir kez iner (yaklaşık 14 MB model). Sonraki derlemeler internetsiz çalışır.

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
| `efficientdet...`, `face_landmarker...` ya da `pose_landmarker... inmedi` | İnterneti aç, yeniden derle. Olmazsa üç dosyayı `app/build.gradle.kts` içindeki adreslerden indir, aynı adla `app/src/main/assets` klasörüne koy. |
| `App signature conflict` ya da "Uygulama yüklenmedi" | Tabletteki sürüm 1.0'dır, imzası farklıdır. Ayarlar > Yedek al, eskisini kaldır, yenisini kur, Ayarlar > Yedek yükle. Bir kez gerekir. |
| Ekran kapanınca ölçüm duruyor | Ayarlar > **Pil kısıtlamasını kaldır**. |
| "Ölçüm kesildi" | Bildirime ya da karttaki **Devam et**'e dokun. 45 dakika içinde kaldığı yerden sürer. Kartta **Hata kaydını paylaş** varsa kaydı Claude'a yapıştır. |
| "Kamera kapalı ya da örtülü" | Bildirim panelindeki **Kamera erişimi** açık olmalı, merceğin önü boş olmalı. |
| "Engelleme kapalı, izin eksik" | Kullanım erişimi ya da üstte gösterme izni kapanmış. Yeniden aç. |
| "Yüz görünmüyor" | Sağ üstteki kamera simgesiyle görüntüye bak. Yüzün kadrajda ve aydınlık olmalı. |

## Ekran kapalı kullanım

Çınar'da Ayarlar > **Pil kısıtlamasını kaldır**'a dokun, onayla. Ekran kapalıyken uyarı ancak kulaklıktan duyulur: Ayarlar > Kulaklık uyarısı.

Görünürde kimse yoksa kamera açık kalır, kişi araması 2 dakika sonra 3, 10 dakika sonra 5, 1 saat sonra 10 saniyede bire iner.

## Derin çalışma

Ana ekrandaki **Derin çalışma** düğmesiyle başlar. Üç izin gerekir: Kullanım erişimi, Diğer uygulamaların üstünde göster, Rahatsız Etme. APK ile kurulan uygulamada ilk ikisi gri kalabilir: Ayarlar > Uygulamalar > Çınar > sağ üstte ⋮ > **Kısıtlı ayarlara izin ver**.

- Masadan kalkınca süre duraklar, dönünce kaldığı yerden sürer. Sıfırlanmaz. Hedef, masadaki süreyle dolar.
- Seçilen en çok 8 uygulama açılır. Ötekilerin üstüne perde iner. "Yine de aç" önce 20 saniye bekletir, her açışta bekleme iki katına çıkar (en çok 3 dakika). Uygulama 3 dakika açık kalır.
- Telefon, alarm, ana ekran, Ayarlar ve sistem pencereleri hiç engellenmez.
- Başka bir uygulama ses çalarken ve kulaklık çıkınca ortam sesi susar.
- Başka uygulamada küçük Çınar durur. "Yine de aç" ile açılan uygulamada kalan süreyi gösterir. Dokununca döner, sürüklenir, kenara bırakınca küçülür.
- Bitirmek için düğmeye basılı tutulur: hedef dolmadan 5 saniye, dolunca kısa.
- Masaya dönülmezse Ayarlar > Dönülmezse durdur süresi sonunda biter.

## Sürüm 1.0'dan geçiş

1.0'ın imzası farklıdır, üstüne kurulmaz. Bir kez şu sırayla geçilir:

1. Eski Çınar'da Ayarlar > **Yedek al**.
2. Eski Çınar'ı kaldır, yenisini kur.
3. Ayarlar > **Yedek yükle**.

Aynı anahtarla imzalanan sonraki sürümler eskisinin üstüne kurulur. Önceki alan haritaları kalıcı eğitimin ilk örnekleri olur.

## İzinler

Kamera dışındakiler isteğe bağlıdır, ilgili ayar açılınca sorulur.

| Ayar | İzin |
|---|---|
| Yüzen gösterge | Diğer uygulamaların üstünde göster |
| Oyalayan uygulamayı fark et | Kullanım verisi erişimi |
| Ölçerken Rahatsız Etme | Rahatsız Etme erişimi. Tablete gelen aramalar da sessiz kalabilir. |

Hızlı kutu: bildirim panelinde düzenle simgesine dokun, Çınar'ı panele sürükle.

- **Bildirimde "Dalgındım":** Ölçüm bildirimindeki düğme, uygulamayı açmadan o anı dağılma olarak öğretir.
- **Hatırlatma:** Ayarlar > **Çalışma hatırlatması**, gün ve saat seçilir. Başta kapalıdır. Tablet uykudaysa birkaç dakika gecikebilir.
- **Ana ekran aracı:** Ana ekranda boş yere uzun bas, araçlardan Çınar'ı seç.

## Algoritma eğitimi

Dikkat > **Eğitim**.

- **Çalışma modeli:** Modeli seç, **Eğit**'e dokun, olağan biçimde çalış. Süreyi sen belirlersin, **Eğitimi bitir** ile biter. Eğitim sürerken uyarı gelmez.
- **Tanıma yüzdesi:** Sıradaki beş dakikanın tanıdık çıkma olasılığının tahmini. %80'i geçince o açıda ilk dakikalarda öğrenme beklenmez.
- **Kendiliğinden eğitim:** Her oturumun ilk dakikaları kalıcı eğitimle karşılaştırılır. Tanıdık olan hiçbir şeyi değiştirmez, yalnızca yeni olan eklenir.
- **Kendini eğitmeyi sürdür:** Kapatınca eldeki eğitim kullanılır, hiç değişmez. Yeni bir açı yalnız o oturum için öğrenilir.
- **Fotoğraf:** Geri sayım biter, istediğin noktaya bakarken kareler çekilir. Her birine **Odak** ya da **Dağılma** dersin. Yeşil halkalar gözbebeklerinin yerini gösterir, kayıksa kareyi sil. Etiketlerin en ağırı budur. Etiket, eğitimde saklı benzer karelere de geçer. Önceki eğitime ters düşen etikette onay istenir. Görüntü yalnız bellekte durur: etiketlenince, pencere kapanınca ya da uygulama arkaya alınınca silinir. Etiket önceden seçilirse çekim **seri** olur: her kare doğrudan o etiketle kaydedilir, çelişenler sonda sorulur. Fotoğraf sayısının sınırı yoktur.
- **Dağılma örneği:** Konum tanındıktan sonra başlat, bilerek dağıl, **Örneği bitir**. Bir iki dakika yeter. Bu süre odak süresine yazılmaz. İlk ve son 4 saniye sayılmaz.
- **Dalmıştım / Çalışıyordum:** Her yanıt da örnektir. O anki bakış, baş ve göz kapağı öğrenilir.
- **Kare modeli:** Etiketlerle eğitilen modelin kendi sınamasında aldığı sonuç. Görmediği çalışma örneklerinde yanlışı artıran model kullanılmaz, kararı bakış haritası verir.
- **Kamera açısı:** Tablet başka açıya konursa fark edilir. Bilinen bir açıysa ona geçilir, değilse yeni açı öğrenilir.

### Durum, geçmiş ve düzeltme

- **Durum:** Eğitim penceresinin başında beş yöntemin hâli yazar: eğitiliyor, bekliyor ve nedeni, örnek az, hazır ya da susuyor. Altındaki **Sıradaki**, en çok işe yarayacak eğitimi gösterir.
- **Tek eğitimi silme:** İleri eğitim penceresinde her eğitim ayrı satırdır, **Sil** yalnız onu çıkarır. "Bir kısmı kalabilir" yazıyorsa kayıt eskidir, bazı kare örneklerinin hangi eğitimden geldiği bilinmez.
- **Yanıtı düzeltme:** Geçmiş > **Yanıtlar** > **Aç**. Satıra dokun, doğrusunu seç ya da sil. Modeller düzeltilmiş hâliyle yeniden eğitilir. Geçmiş puanlar değişmez.
- **Geçmiş bir aralık:** Ana ekrandaki gün çizelgesine dokun, saatleri seç (en çok 30 dakika), **Dalmıştım** ya da **Çalışıyordum** de. Eğitir, sınav sonucuna sayılmaz. Yanıtlar listesinden geri alınır.

### Derin öğrenme

Eğitim > **Derin öğrenme**. Kendiliğinden çalışır, başlatmak gerekmez. **Yeniden eğit** eski ve yeni bütün kayıtlarla eğitimi yineletir, hiçbir şeyi silmez.

**Günlük akış**

1. Ölçüm sürerken 4-5 dakikada bir 24 saniyelik an belleğe yazılır. Yalnız sayı, görüntü yok.
2. Ara ara "Şu an odakta mıydın?" sorulur: **Odaktaydım**, **Kısmen**, **Dalmıştım**. Aralık Ayarlar > Kısa soru'dan seçilir. Görülmeyen soru 15-25 dakika sonra bir kez yinelenir. Derin çalışma bölünmez, bitince son 12 dakikasından bir an sorulur. Ağın tanımadığı ya da yanıtladıklarına hiç benzemeyen an ayrıca sorulur, günde en çok dört kez. Bu tarama etiket istemez, model yokken de çalışır. Derin çalışma bölünmez. Ekran kapalıyken çalıştıysan, ekranı açtığında "şu an" değil, saati yazan o süreden bir an sorulur: tablete uzandığın an yanıltırdı.
3. Günde bir kez, en az üç yeni yanıt varsa, ağ küçük adımlarla güncellenir.
4. Haftada bir, bütün bellekle baştan eğitilir. İleri eğitimden sonra da hemen eğitilir. Uygulama kapanırsa eğitim biten son bölümden sürer.

İlk eğitim için en az 10 odak ve 6 dağılma yanıtı, üç ayrı güne dağılmış olmalı. İleri eğitim yapıldıysa beklenmez.

| Konu | Önlem |
|---|---|
| Ağ | Zamansal evrişim (TCN), 60 adım × 26 kanal, yaklaşık 11 bin ağırlık, üç ağ birlikte karar verir. Bakışın ve başın hızı ayrı kanaldır. Göz, yüz ve vücut noktaları hazır MediaPipe ağlarından gelir |
| Doğrusal yargı | Her ağın yanında, aynı günlerden öğrenen küçük bir doğrusal model durur: her ölçünün ortalaması, oynaklığı, hızı, durgun geçen payı; bakışın durma süresi, satır izleme, düzenli tekrar. Az yanıtta ağdan önce oturur. Ortak puandaki payı %50 |
| Etiketsiz öğrenme | Haftalık eğitimde önce kapatılan adımları tahmin etmeyi öğrenir |
| Aşırı eğitim | Günler üçe bölünür, her ağ bir bölümü hiç görmez, o bölüm yalnız sınamadır. Durma anını kalan günlerden ayrılan başka günler söyler; orada en az 4 dağılma yoksa devir sayısı sabittir (16), varsa en az 12'dir. AdamW sönümü, bırakma, oynatma, ağırlık ortalaması |
| Sınama | Farklı günler, aynı oturum (ileri eğitim) ve dışarıda bırakılan kamera açısı ayrı ayrı ölçülür. Ölçek de sınanan bölümü görmez |
| Kamera açısı | Ölçüler kişinin o açıdaki ortancasına göre alınır. Yayılmaya bölme, yalnız iç doğrulamada kazanç varsa kullanılır. Hiç yanıt verilmemiş açıda ağın payı ayrıca sınırlıdır |
| Kendi kendini onaylama | Ağın tahmini hiçbir zaman etiket olmaz. Yalnız yanıtlar ve ileri eğitim etikettir |
| Unutma | Eğitim her seferinde bütün belleği kullanır. Günlük güncelleme eski ağırlıklara bağlıdır |
| Seyrek belirti | Anlar türlerine kümelenir, seyrek tür daha sık gösterilir. En büyük özet (max pooling) bir iki saniyelik belirtiyi korur. Bellek dolunca benzeri olmayan an çıkmaz |
| Kapı | Aday, görmediği günlerde belirgin biçimde kötüyse, bir türü kaçırıyorsa ya da eski haftaları unuttuysa kullanılmaz |
| İyimserlik ve katılık | Her sorudan önce yargı yazılır, sonra yanıtla karşılaştırılır. Yalnız rastgele sorular dengeyi belirler, kayma sınırlıdır |
| Karardaki pay | En çok %85. Güven aralığının alt sınırı (Wilson, %95), farklı gün verisi (en az 5 gün, 15 odak, 10 dağılma; yoksa pay sınavına göre %15 ile %45 arası), anın tanıdık olması, üç ağın uyuşması ve yanıtlardaki isabetle değişir |

Tablet dönmeden kaydırılırsa hiza ölçüm sürerken denetlenir, yaklaşık 1,5-2,5 dakikada düzelir. 20 cm yükseltmede göz ve baş birlikte görülüyorsa oturuşa uyumla düzelir (yapay veride sınandı), düzelmezse "Burada mı çalışıyorsun?" sorusu gelir.

Dosyaların sonunda sağlama (CRC32) vardır. Bozuk dosya açılmaz, ağ kalan bellekten yeniden eğitilir.

**Aynı sonuç**, modelin o yanıtı daha öğrenmeden verdiği yargıdır, ezberle yükselmez. En az üç hafta ve yirmi yanıttan sonra derin ağ eski yöntemden iyi değilse pencere ve haftalık bildirim bunu yazar. **İyimser**: odakta denip dağılma çıkan. **Katı**: dağılmış denip odak çıkan.

### Öğrenci

Hazır eğitilmiş ağların çıktısından (yüz ifadesi, el, iskelet, eşya, görüntünün 96 sayılık özeti) öğrenen iki model: az yanıtta küçük bir baş, çok yanıtta dikkat ağı. Tablette, internetsiz eğitilir. Üç yeni yanıtta bir ve en çok günde bir çalışır. Serbest eğitim açıkken gün sınırı yoktur, yeni yanıt yeter.

Senin yanıtladığın ve görmediği anlarda sınanır. Sınavı eski derin ağınkinden iyiyse kararda onun yerine konuşur, geçemezse susar. Sonuç Eğitim > **Derin öğrenme** tablosundadır. En az 10 odak ve 6 dağılma yanıtı gerekir.

### Seyir: dakikalar süren davranış sırası

Derin ağ 24 saniyeye bakar. Seyir 3 dakikaya bakar. Baş ve boyun işe dönükken de dağılma, hareketlerin sırasında görünür: kıpırdanma, ele dayanan baş, donan bakış, yeniden kıpırdanma.

1. **Hece**: akışın her 4 saniyesi 27 ölçüye özetlenir. Bakış ve baş yönü, bakışın yayılımı ve hızı, boyun, öne ve yana eğilme, elin yüze uzaklığı, bilek hareketi, göz kapağı, kırpma, kapalı göz, çalışma yeri dışı, telefon, yakınlık, gövde açısı, fotoğraf etiketlerine benzerlik ve izinli ekrana bakış.
2. **Olağan**: ölçüler kişinin o ortamdaki ortancasına ve yayılmasına göre alınır. Kamera açısı, ışık ve oturuş farkı böyle silinir.
3. **Ağ**: küçük bir yinelemeli ağ (GRU, 20 birim) ve dizinin elle tanımlı özelliklerinden öğrenen doğrusal yargı. Üç üye birlikte karar verir. Üyelerin ayrılığı belirsizliktir.
4. **Örüntüler**: heceler etiketsiz olarak 6-24 kalıba kümelenir. Kalıplar ve kalıptan kalıba geçişler yanıtlarla eşlenir. Az görülen kalıp hüküm vermez.
5. **Başlangıç modeli** (`assets/seyir_on.txt`): yapay benzetimle eğitildi, gerçek kişide sınanmadı. Payı en çok %12'dir.
6. **Kişisel model**: her yanıt (odaktaydım, kısmen, dalmıştım) bir etikettir. Dizi, sorudan önceki 3 dakikanın hece arşivinden kesilir. İleri eğitimin akışları da dizi olur. En az 10 odak ve 6 dağılma yanıtı ya da bir ileri eğitim kaydı gerekir. İleri eğitimin saati 5 dakikalık çalışma ve 3 dakikalık dağılma bloklarına ayrılır, bloklar hece paylaşmaz.

| Eğitim | Ne zaman | Nasıl |
|---|---|---|
| Kısa | Yanıttan 2 dakika sonra, en çok 20 dakikada bir | Eldeki modelin üstüne, düşük öğrenme hızı, 8 devir |
| Tam | Günde bir, yeni yanıt varsa | Başlangıç modeline bağlı, örüntüler yeniden kurulur |
| Ağır | İleri eğitimden sonra. Isınma ya da kapanma durdurursa 10 dakika sonra yeniden | Bütün çekirdekler (ısındıysa 2), 6 üye, 6 kat çoğaltma, 60 devire kadar |

Aşırı ve eksik öğrenmeye karşı: günler ve ileri eğitimin blokları üçe bölünür, her üye bir bölümü hiç görmez. Hangi günün hangi bölümde olduğu modelle saklanır, sonraki eğitimde değişmez. Durma anını ayrı günler söyler. 40 kesin yanıta ya da serbest eğitim bölümüne kadar yinelemeli bölüm donuktur, yalnız karar başı öğrenir. İleri eğitim bu sayıya girmez. Ağırlıklar başlangıç modeline bağlıdır (L2-SP). Sınıf ağırlığı, bırakma, sönüm, kalibrasyon (Platt) vardır. Her dizi kamera açısı, ışık, görünürlük ve zaman bükmesiyle çoğaltılır. Yeni ve eski model, ikisinin de görmediği aynı yanıtlarda karşılaştırılır; yenisinin kötü olduğuna dair kanıt varsa kullanılmaz. Rastgele sorular, seçilmiş sorular ve ileri eğitim ayrı sayılır. En az 4 günden 12 odak ve 8 dağılma yanıtı (yalnız rastgele sorular) birikene kadar kişisel modelin payı sınavına göre %15 ile %45 arasıdır. Karardaki payı en çok %50'dir ve güven aralığının alt sınırıyla, belirsizlikle, dizinin tanıdıklığıyla küçülür.

**Hece arşivi**: `files/ag/h` içinde gün gün. Saatte yaklaşık 70 KB, 365 gün tutulur, yedeğe girmez. "Kendini eğitme" kapalıyken yazılmaz. Derin öğrenmeyi sıfırlamak arşivi silmez, kayıtları silmek siler.

**Ortam**: kamera açısı ile algılanan duruşun ilişkisi (tablet eğimi, yüzün yeri ve büyüklüğü, gövde açısı, boyun, eğilme, baş ve bakış dikeyi, ele dayanma). İlişkisi benzeyen iki yer aynı ortamdır. Oturumun ilk 3 dakikasından atanır, 5 dakikada bir denetlenir.

**Kişi imzası**: beden oranları. Üç oturumdan sonra çok farklı çıkarsa oturum "başka kişi olabilir" diye işaretlenir, yanıtları eğitime girmez. Eşik sınanmadı, geniş tutuldu.

**İzinli ekran**: ekranda Çınar ya da izinli uygulamalar varken göz ayarındaki ekrana bakmak dağılma sayılmaz. Göz ayarı yapılmadıysa "Tablet" alanı kullanılır. Derin çalışmada izinsiz uygulamalar zaten engellenir.

**Oturum ve rapor**: oturum başlat ile durdur arasıdır, içindeki derin çalışma ayrıca yazılır. Her dakikanın puanı ve 20 ölçüsü saklanır. Geçmiş penceresinde oturumlar, günlerin ve ortamların karşılaştırması (puan, %90 aralığı, ötekilere göre etki büyüklüğü), eğilim (Theil-Sen, Mann-Kendall), örüntüler ve seyir modelinin durumu görünür. **Raporu dışa aktar** tek dosyalık HTML verir. **Oturumlar CSV** ve **Dakikalar CSV** ham sayıları verir.

**GPU**: yüz ve vücut ağları önce GPU ile kurulur. Kurulamaz ya da çalışmazsa kendiliğinden CPU'ya döner.

**Başlangıç modelini yeniden üretmek**: `araclar/onegitim` klasöründe `gradle run` (JDK 17+). APK'ya girmez, yalnız `seyir_on.txt` dosyasını yazar.

### Kurul: hangi yöntem ne kadar dinlenir

Karar beş yöntemden çıkar: belirtiler, hareket modeli, derin ağ, seyir ve öğrenci. Öğrenci sınavını geçene dek yalnız dinler. Her soruda beşinin ne dediği ve senin yanıtın kaydedilir. Bu kayıtlar soru anındadır, yöntemler o yanıtı daha öğrenmemiştir. İsabet bu yüzden ezberle yükselmez.

Başta söz elle kurulmuş sıralamanındır (öneri). Yanıtlar biriktikçe her yöntemin "odaktaydım" ve "dalmıştım" yanıtlarındaki isabeti ayrı ayrı izlenir. Az isabetli yöntemin payı küçülür, çok isabetlininki büyür. Belirli durumlardaki yanılgı da izlenir: göz görünmüyorken, belli bir ortamda, saatte ya da işte, alışılmadık davranışta. Örnek: "Derin ağ, göz görünmüyorken 2/9 doğru (genelde %78)".

Eğitilen yöntem sözünü sınavından alır: eğitimde görmediği, senin doğruladığın bölümlerde kaç doğru bildiği. Sınavı iyi olan eğitimin hemen ardından karara katılır, yazı tura olan katılmaz. Doğal anlardaki yanıtlarda yanılırsa payı hemen küçülür. Tabloda payın yanında kaynağı yazar: "sınav" ya da "yanıt".

Deneyimin payı yanıt sayısıyla büyür: 20 yanıtta yarı yarıya. Öğrenilen birleşim her gün yalnız önceki günlerle, rastgele sorularda sınanır. Öneriden belirgin biçimde iyi çıkmazsa kullanılmaz. Sınama yetene kadar (20 rastgele yanıt, her iki yanıttan en az 5) deneyimin payı en çok %30'dur. Çıkarılınca isabet belirgin biçimde artan yöntem susturulur. Hep birlikte yanılan iki yöntemden katkısı belirsiz olan susar. Elde telefon, kapalı göz ve oyalayan uygulama her durumda kanıttır: kanıt tamsa hiçbir yöntem "odak" diyerek onu örtemez.

Geçmiş penceresinde **Yöntemlerin isabeti** tablosu ve bulunan örüntüler görünür. Aynı bölüm dışa aktarılan rapora da girer. Kayıtlar `files/ag/kurul` dosyasındadır, yedeğe girer, tabletten çıkmaz.

### İleri eğitim

Eğitim > **İleri eğitim**. Sıra: önce Defter (yazma ve defterle çalışma), sonra Genel (tablet), en son Ders (ikisi birlikte). Ders, o kamera açısında ilk ikisi yapılmadan başlamaz ve onların üstüne kurulur.

**Konum optimizasyonu.** Eğitim başlamadan önce istenir. **Başla**'ya dokun, beliren noktalara sırayla bak. Yaklaşık 35 saniye sürer, tablet oynatılmaz, bu sırada ölçüm durur.

- İlk ölçülen konum **birincil** konumdur.
- Tableti başka bir yere kurunca Eğitim > Kamera açıları > **Bu konumu optimize et** ile aynı noktalara bak. İki konumda aynı noktalara bakıldığı için aradaki fark hesaplanır, o konumdaki her kare birincil konumun ölçüsüne çevrilir. Birincil konumda öğrenilen haritalar ve modeller orada da kullanılır. İsteğe bağlıdır. Yeni bir konum öğrenilirken bir kez önerilir.
- O işin birincil konumda eğitimi yoksa yeni konum kendi başına öğrenilir.
- Tablet az oynadıysa gerekmez, günlük hizalama yeter.

1. **Çalışma, 50 dakika.** Görülen her şey odak sayılır. Olağan biçimde çalış, duruşunu değiştir, notlarına bak, düşün. Masadan kalkınca süre durur, en az 20 dakika gerekir. Çınar ekrandayken 2 dakikada bir (Ders'te bir buçuk) soru gelir, 45 saniyede yanıtlanmazsa geçilir. Sorunun 3 saniye öncesi ve 5 saniye sonrası eğitime girmez. Soru gelince kulaklıktan ses çalar, yanıtlanmazsa bir kez daha çalar. Ekranda **Odaklan** yazar.
2. **Uyarı.** Ses çalar, pencere açılır. **Hazırım** deyince 5 saniye sonra dağılma başlar. Aradaki süre eğitime girmez.
3. **Dağılma, 10 dakika.** Dilediğin gibi dağıl. Başlarken ve biterken ses iki kez çalar. Ekranda **Dağıl** yazar. 3 dakikadan sonra **Bitir** ile kısaltılabilir.
4. **Etiketleme.** Sınırdaki anlara (odağa benzeyen dağılma, dağılmaya benzeyen odak) ve farklı duruşlara **Odak** ya da **Dağılma** de. Emin olmadığını boş bırak.
5. **Hesap.** Ölçüm durmaz. Sonucu **Kullan** ya da **Sil**.

- Sürenin tamamı sayı olarak saklanır: saniyede 5 satır, satırda 20 ölçü (göz, baş, boyun, gövde, bilekler, yakınlık), saatte yaklaşık 700 KB. Görüntü saklanmaz, soru görüntüleri yalnız bellekte durur.
- Model son 24 saniyenin davranışına bakar. Kararda en çok %85 pay alır; pay, sınamadaki başarısı ve şimdiki davranışı tanımasıyla değişir. Tanımadığı duruşta bakış haritası ve kare modeli karar verir.
- Her eğitim ayrı bir oturumdur. İki ve daha çok eğitim varsa model, hiç görmediği eğitimle sınanır ve sonuçta "Sınav: 3 ayrı eğitim" yazar. Tek eğitim varsa onun saklanan bölümleriyle sınanır, yüzde gerçekte olandan yüksek çıkabilir. Sınav zorlaştığı için yüzdenin 4.9'dakinden düşmesi beklenir; bu, modelin kötüleştiği anlamına gelmez.
- Düşünme en az 10 dakika dağılma sayılmaz. Eğitimde daha uzun düşünüldüyse pay da uzar, en çok 20 dakika.
- Uyarıya verilen "Çalışıyordum" ve "Dalmıştım" yanıtları ile modelin emin olamadığında sorduğu soruların yanıtları eğitime katılır.
- Aynı açıda yeniden yapılırsa öncekinin üstüne eklenir. Yeni açıda önceki eğitimle eşleşme yüzdesi görünür; %85 olunca 10 dakika yeter.
- Eğitim sürerken tablet başka açıya konursa bölüm durur. Yarıda kalan çalışma **Sürdür** ile devam eder.

### Serbest eğitim

Eğitim > **Serbest eğitim** > **Başlat**. Açar, unutur, çalışırsın. **Bitir** deyene dek açık kalır: masadan kalksan, işi ya da açıyı değiştirsen, ölçümü durdurup yeniden başlatsan da. Ekran kapalıyken de sürer, ekranı açık tutmaz.

- **Hiçbir şey istemez.** Yönerge, soru, konum optimizasyonu yoktur. Açıkken dağılma uyarısı, kısa soru, yorgunluk ve mola önerisi de gelmez. Odak puanı ve süreler tutulur. Kapatınca uyarılar geri döner.
- **Sürekli eğitir.** Sırası gelen etiketli eğitimler gün sınırı beklemeden yapılır. Kalan zamanda derin ağ ve Seyir, yeni ölçümlerden etiketsiz öğrenir: kapatılan saniyeleri ve sonraki hareketi tahmin eder. Yeni veri kalmayınca bekler, aynı veriyle dönmez.
- **Gücü.** İki çekirdek kameraya kalır, gerisini kullanır. Ölçüm yavaşlarsa kendini azaltır. Tablet ısınınca ve şarjda değilken pil %30'un altına inince durur, sonra sürer.
- **Etiketlemek** senin elinde: Dikkat penceresi, fotoğraflı eğitim, ileri eğitim. İleri ve fotoğraflı eğitim sürerken bekler.
- Hangi anın dağılma olduğunu kendi başına bilemez. Ağın tahmini etiket sayılmaz, sınavı ve kararı yalnız senin yanıtların belirler.

4.9 ve öncesinde yönergeyle toplanmış etiketler durur, eğitimde kullanılır. Eğitim penceresinde iş ve açı başına görünür, oradan silinir.

**Etiketçiler.** On yedi küçük kural göze, başa, ele, eşyalara, ekrana, benzerliğe ve fotoğraf etiketlerine ayrı ayrı bakar, emin değilse susar. Hangisine ne kadar güvenileceği yanıtlarından öğrenilir. Fotoğrafların çekildiği gün sayılmaz, sonraki günlerin ölçümünde kullanılır; hem odak hem dağılma fotoğrafı gerekir. Bu etiketler öğrenciyi eğitir, düşük payla derin ağa girer; sınava, karara ve sonuçlara girmez. Odak ve dağılma için en az beşer denetim yanıtı gelmeden kullanılmaz.

### Şarjda ve boştayken eğitim

Tablet şarjdayken, kullanılmıyorken ve serinken bekleyen eğitimler ölçüm olmadan da yapılır. Kamera açılmaz, bildirim çıkmaz. Ne zaman çalışacağına Android karar verir, genellikle gece. Hareket modeli burada daha çok örnekle kurulur: sınırı tabletin belleği ve hızı belirler.

Nasıl işler:

| Adım | Yöntem |
|---|---|
| Saklanan | Ortalama değil, birbirinden farklı en çok 16 gerçek beş dakikalık örnek |
| Aynı mı, yeni mi | İki bakış dağılımının örtüşmesi (Bhattacharyya katsayısı) ve göz davranışının farkı |
| Yeterli mi | Bir kez görülen örneklerin payı (Good-Turing kapsam tahmini) |
| Çalışma alanı | Bakışların %93'ünü taşıyan en yoğun bölge (Hyndman) |
| Anlık davranış | Tek seferlik dalma elenir, dönülen yer kalır |
| Tek kare | 20 sayı: bakış, baş, yüzün yeri, yakınlık, gövde, göz kapağı, boyun, omuz, bilekler. Görüntü saklanmaz |
| Kare modeli | Destek vektör makinesi (LIBSVM). Yalnız benzeyen örnekler söz sahibidir, ayarlar bölümlü sınamayla seçilir |
| Duruma göre | Yalnızca şimdiki kamera açısının ve oturuşun örnekleri kullanılır |
| Duruş olasılığı | 20 saat sonra devreye girer. Çok nadir bir duruşta uzun kalınırsa sorar |
| Göz kapağı | Kapalı sayılma sınırı bakışın yüksekliğine göre değişir, kitaba bakmak göz kapama sayılmaz |
| Karar | Belirtilerin ağırlıklı toplamı (lojistik regresyon), gizli Markov süzgeci, beş dakikalık birikim |

## Günlük hedef ve haftalık ölçüler

- **Günlük hedef:** Ayarlar > Süreler. Masada geçecek süredir. Ana ekranda kalan süre, Geçmiş'te hedef çizgisi görünür.
- **Dağılma, saatte:** Masadayken odağın bozulma sıklığı. Masadan kalkmak sayılmaz.
- **Toparlanma:** Dağıldıktan sonra odağa dönene kadar geçen ortalama süre.

## Kare hızı

Göz net görünürken saniyede 5, zor görünürken, öğrenirken ve oturuş değişirken 8 kare incelenir. Benzetimde ikisi aynı başarıyı verir, ilki dörtte bir daha az iş yapar. Tablet ısınırsa hız 3 kareye iner, ölçüm bundan etkilenmez.

## Yedekler

- **Haftalık yedek:** İndirilenler/Cinar klasörüne yazılır, son ikisi durur. Uygulama kaldırılsa da kalır. Ayarlar'dan kapatılır.
- **İç kopya:** Kayıt dosyasının günlük kopyası uygulamanın içindedir. Dosya bozulursa kendiliğinden devreye girer.
- **Eğitimi dışa aktar:** Ayarlar'daki düğme bütün eğitimi tek `.cinar` dosyasına yazar: ağlar, ağların belleği, akışlar, fotoğraf ölçüleri. Görüntü içermez. Yüklerken **Üstüne ekle** eldekini korur, **Değiştir** dosyadakini koyar.
- **Sürüm öncesi kopya:** Yeni sürüm ilk açılışta bütün eğitimi uygulamanın içinde kopyalar, son ikisi durur. Uygulama kaldırılırsa silinir. Ayarlar > **Önceki kopya** > **Dön** o hâle döner; önce bugünkü hâlin kopyası alınır, uygulama yeniden açılır.
- "Tüm kayıtları sil" uygulamanın içindekileri ve haftalık yedeği siler. Elle alınan yedekler kalır.

## Web sürümündeki kayıtları taşıma

Web sürümünde Ayarlar > Yedek indir. Android sürümünde Ayarlar > Yedek yükle.

## Dosyalar

| Yer | İş |
|---|---|
| `cekirdek/Takip.kt` | Masada, dışarıda, mola süreleri |
| `cekirdek/KisiSecici.kt` | En büyük silüeti kullanıcı sayar |
| `cekirdek/Bakis.kt` | Baş ve iristen bakış yönü |
| `cekirdek/Bolge.kt` | Öğrenilen bakış alanının haritası |
| `cekirdek/Alan.kt` | Bakış alanları, kamera açıları, oturuşa hizalama |
| `cekirdek/Belirtiler.kt` | Dalgınlık belirtileri |
| `cekirdek/Hafiza.kt` | Kalıcı eğitim: örnekler, yineleme denetimi, tanıma yüzdesi |
| `cekirdek/Kare.kt` | Bir anın bütün ölçüleri, benzerlik, örnek seçimi |
| `cekirdek/KareModeli.kt` | Etiketli karelerden öğrenen model ve sınaması |
| `cekirdek/Ileri.kt` | İleri eğitim: bölümler, kare grupları, soru ve seçim |
| `cekirdek/Serbest.kt` | 4.9'a dek serbest eğitimin akışı, `araclar/` kullanır |
| `cekirdek/Yonerge.kt` | Eski yönergeler, `araclar/` kullanır |
| `SessizEgitim.kt` | Serbest eğitimin anahtarı, pili, işlemci payı |
| `BostaEgitim.kt` | Şarjda ve boştayken eğitim |
| `cekirdek/EkransizAnlar.kt` | Sonradan sorulan anlar |
| `cekirdek/Akis.kt` | Hareket akışı: saniyede beş satır, yirmi ölçü |
| `cekirdek/Hareket.kt` | 24 saniyelik pencerenin özellikleri, MiniRocket |
| `cekirdek/Kume.kt` | Davranış kümeleme: k-medoids, siluet, sorulacak an |
| `cekirdek/Davranis.kt` | Hareket modeli: LIBSVM, çapraz sınama, ayıklama |
| `cekirdek/Ag.kt` | Derin ağ: ileri ve geri hesap, AdamW |
| `cekirdek/Dogrusal.kt` | Ağın yanındaki doğrusal yargı |
| `cekirdek/AgTakvim.kt` | Eğitim günlüğü ve eğitim vakti |
| `cekirdek/AgEgitimi.kt` | Günlük ve haftalık eğitim, sınama, kapı |
| `cekirdek/Bellek.kt` | Haftalık bellek, seyrek anların korunması |
| `cekirdek/Duyu.kt`, `DuyuKurucu.kt` | Algının saniyelik geniş kaydı |
| `cekirdek/Etiketci.kt`, `EtiketModeli.kt` | Etiketçiler, güvenleri, yumuşak etiket |
| `cekirdek/UcHavuzu.kt`, `OyArsivi.kt` | Gruba oturmayan anlar, eski oturumların oyları |
| `Etiketleyici.kt` | Etiketçilerin ölçüme bağlanması |
| `cekirdek/Ogrenci.kt`, `OgrenciAgi.kt`, `OgrenciKati.kt` | Öğrenci: eğitim ve sınav, LiteRT ağı, uygulamaya bağlanması |
| `cekirdek/Kurul.kt` | Dört yöntemin yanıtlardaki isabeti ve karardaki payları |
| `cekirdek/Karne.kt` | Yanıttan önceki yargılar, denge, haftalık sonuç |
| `AgDeposu.kt` | Derin öğrenmenin dosyaları |
| `AkisDeposu.kt` | Akış ve model dosyaları |
| `cekirdek/Olasilik.kt` | Vücut duruşu ve duruş olasılığı |
| `libsvm/` | LIBSVM 3.37, değiştirilmeden |
| `cekirdek/Kimilti.kt` | Tabletin yerinden oynatıldığını anlar |
| `cekirdek/OdakModeli.kt` | Yanıtlardan ve bilinçli eğitimden öğrenen model |
| `cekirdek/DikkatMotoru.kt` | Öğrenme, puan, uyarı kararı |
| `cekirdek/Tempo.kt` | Kimse yokken arama sıklığı, tabletin yönü |
| `cekirdek/Analiz.kt` | Gün, hafta, saat özetleri |
| `cekirdek/Derin.kt` | Derin çalışmanın kuralları |
| `cekirdek/OrtamUretici.kt` | Uğultu, yağmur ve dere sesi |
| `DerinPencere.kt` | Küçük Çınar ve kapalı uygulama perdesi |
| `DerinUygulamalar.kt` | Açık kalacak uygulamalar |
| `Kesinti.kt` | Kesilen ölçümün nedeni ve hata kaydı |
| `OtoYedek.kt` | Haftalık yedek |
| `Isler.kt` | İş türleri ve kalıcı haritalar |
| `Metin.kt` | Uyarı ve öneri metinleri |
| `assets/arayuz/` | Ekran |

Yazı tipi: National Park (SIL OFL). Modeller: MediaPipe EfficientDet-Lite0, Face Landmarker ve Pose Landmarker Lite (Apache 2.0). LIBSVM (BSD, `libsvm/COPYRIGHT.txt`).
