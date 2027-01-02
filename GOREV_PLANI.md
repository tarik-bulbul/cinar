# Görev planı: 2 Ocak 2027 Cumartesi

Kullanıcının isteği (31 Aralık 2026): A kısmı 04.10'da alt ajanlara paylaştırılarak, B kısmı 09.10'da başlar. Saatler Europe/Istanbul. Promptlar ayrıntılı, iş çakışması yok.
Bu dosya görevlerin tek kaynağıdır. Durum tablosu her adımda güncellenir ve gönderilir.

## 0. Durum

| No | İş | Dalga | Sahibi | Durum |
|---|---|---|---|---|
| A0 | Hazırlık | - | ana oturum | bitti |
| A1 | Her eğitim ayrı oturum: ayrı sınav | A-1 | ajan ÇEKİRDEK | birleşti, derlendi |
| A3 | Hareket modelinin örnek sınırı | A-1 | ajan ÇEKİRDEK (A1'den sonra, aynı ajan) | birleşti, derlendi |
| A2 | Şarjda ve boştayken eğitim | A-1 | ajan BOŞTA | birleşti, derlendi |
| A4 | Ekran kapalıyken an ayırıp sonra sorma | A-2 | ajan EKRANSIZ | birleşti, derlendi |
| A8 | Seyir modelinin sınavı da oturumu bölmesin; geniş eğitimin işareti (ÇEKİRDEK'in A1 ve A3 bulgusu) | A-2 | ajan ÇEKİRDEK | birleşti, derlendi |
| A7 | Serbest mod sessizleşir: görev ve soru yok, sürekli eğitim | A-3 | ajan SERBEST | birleşti, derlendi |
| A9 | Derin ağın etiketsiz alıştırması da sürekli ilerler (A7'nin eksiği) | A-3 | ajan SERBEST | birleşti, derlendi |
| A5 | Bağımsız inceleme, yalnız okuma | A-4 | ajan İNCELEME-A | bitti: 8 bulgu, 7'si düzeltildi, 1'i istisna olarak belgelendi (A28) |
| A6 | Birleştirme, arayüz, belge, 4.10, APK | A-5 | ana oturum | bitti |
| B0 | Hazırlık, `Merkez.dalgindim()` | - | ana oturum | bitti |
| B5 | Eğitim geçmişi, tek eğitimi silme | B-1 | ajan GEÇMİŞ | birleşti, derlendi |
| B10, B11, B12 | Önceki kopyaya dönme, bildirimde "Dalgındım", hatırlatma ve ana ekran aracı | B-1 | ajan PLATFORM | birleşti, derlendi |
| B6, B7 | Geçmişi düzeltme, yanıtları gözden geçirme | B-2 | ajan DÜZELTME | birleşti, derlendi |
| B8, B9 | Eğitim durumu, sıradaki eğitim önerisi | B-3 | ajan DURUM | birleşti, derlendi |
| B13 | Bütün arayüz | B-4 | ajan ARAYÜZ | birleşti, derlendi |
| B14 | Bağımsız inceleme, yalnız okuma | B-5 | ajan İNCELEME-B | bitti: 10 bulgu düzeltildi, 1 sınır olarak belgelendi |
| B15 | Birleştirme, belge, 4.11, APK | B-6 | ana oturum | bitti |

## 1. Çakışmayı önleyen düzen

1. **Dalga:** Bir dalga birleşip derlenmeden sonraki başlamaz. Yalnız aynı dalgadaki ajanlar aynı anda çalışır.
2. **Tek sahip:** Bir dosyanın bir dalgada tek sahibi vardır. Sahibi olmayan ajan o dosyayı yalnız okur. Gereken değişikliği raporuna "bağlantı notu" diye yazar, ana oturum uygular.
3. **Ayrı çalışma ağacı:** Her yazan ajan `isolation: "worktree"` ile, `claude/confident-volta-xxv7j4` dalının o anki ucundan başlar. Kendi ağacında commit atar, **göndermez**. Birleştiren ve gönderen yalnız ana oturumdur.
4. **Yalnız ana oturumun dosyaları:** `app/build.gradle.kts`, `AJAN_GOREVLERI.md`, `IS_AKISI.md`, `KURULUM.md`, `GOREV_PLANI.md`. A kısmında `index.html`, `uygulama.js`, `stil.css` da.
5. **Derleme kilidi:** Aynı anda tek Gradle çalışır: `flock /tmp/claude-0/s/305295126093/scratchpad/derle.kilit`.
6. A ile B aynı anda yürümez. B0, A6'nın bittiğini denetler.

| Dosya | A-1 | A-2 | A-3 | B-1 | B-2 | B-3 | B-4 |
|---|---|---|---|---|---|---|---|
| `Akis.kt`, `AkisDosyasi.kt`, `AkisDeposu.kt` | ÇEKİRDEK | - | - | GEÇMİŞ | DÜZELTME | - | - |
| `Davranis.kt` | ÇEKİRDEK | ÇEKİRDEK | - | - | - | - | - |
| `SeyirEgitimi.kt`, `SeyirModeli.kt` | - | ÇEKİRDEK | - | - | - | - | - |
| `AgEgitimi.kt` | ÇEKİRDEK | - | - | - | - | - | - |
| `Merkez.kt` | BOŞTA | EKRANSIZ | SERBEST | GEÇMİŞ | DÜZELTME | DURUM | - |
| `AnaEkran.kt` | - | - | SERBEST | GEÇMİŞ | DÜZELTME | DURUM | - |
| `Seyirci.kt`, `OgrenciKati.kt` | BOŞTA | ÇEKİRDEK (yalnız `Seyirci.kt`) | SERBEST | GEÇMİŞ | DÜZELTME | DURUM | - |
| `DikkatMotoru.kt` | BOŞTA | EKRANSIZ | SERBEST | GEÇMİŞ | DÜZELTME | - | - |
| `Hafiza.kt`, `Isler.kt` | - | - | - | GEÇMİŞ | - | - | - |
| `AndroidManifest.xml` | BOŞTA | - | - | PLATFORM | - | - | - |
| `OlcumServisi.kt`, `Ayarlar.kt` | - | - | SERBEST | PLATFORM | - | - | - |
| `Bildirim.kt`, `Hatirlatici.kt`, `EgitimDosyasi.kt`, `SurumKopyasi.kt`, `res/` | - | - | - | PLATFORM | - | - | - |
| `Etiketleyici.kt` | - | - | SERBEST | - | DÜZELTME | - | - |
| `Depo.kt`, `Bellek.kt`, `Karne.kt`, `Kurul.kt`, `OyArsivi.kt`, `AgDeposu.kt` | - | - | - | - | DÜZELTME | - | - |
| `index.html`, `uygulama.js`, `stil.css` | - | - | - | - | - | - | ARAYÜZ |
| `Serbest.kt`, `Yonerge.kt`, `YonergePencere.kt`, `AgTakvim.kt`, yeni `SessizEgitim.kt` | - | - | SERBEST | - | - | - | - |

## 2. Her ajanın promptunun başına aynen konacak ortak bölüm

> Sen Çınar'ın (Android, Kotlin, çevrimdışı çalışma ve odak uygulaması) bir parçasını yazan ajansın. Türkçe yaz, kısa yaz. Depo: kendi çalışma ağacın. Önce şunları oku: `AJAN_GOREVLERI.md` §1, §2 ve A18, A22, A24-A27; `GOREV_PLANI.md` §1 ve kendi görevin. Sonra görevinde adı geçen dosyaları oku.
>
> **Değişmez kurallar**
> - Uygulama internetsiz çalışır. Görüntü hiçbir zaman dosyaya yazılmaz.
> - Ağın kendi tahmini etiket olmaz. Yumuşak etiket yalnız öğrenciye ve düşük payla derin ağa gider; sınava, kapıya, Karne'ye, Kurul'a girmez. Kapıyı yalnız kullanıcının yanıtı açar.
> - Saklanmış sınav, en az örnek koşulu ve ısı koruması kaldırılmaz, gevşetilmez.
> - Eski kayıtlar silinmez. Dosya biçimi değişirse sürüm artar, eski biçim okunmayı sürdürür. Üstüne kurulumda bütün eğitim verisi korunur.
> - Rastgele soru ile seçilen soru ayrı kalır.
> - Var olanı baştan yazma. En küçük, okunur değişikliği yap. Kodun Türkçe adlandırma ve sıkı biçim üslubunu sürdür. Yorum yalnız nedeni anlatır.
> - Ölçülmemiş bir şeye "daha iyi" deme. Kod yorumuna, commit iletisine ve belgeye yapay zekâ modeli adı yazma.
>
> **Sınırlar**
> - Yalnız sana verilen dosyaları değiştir. Başka dosyada değişiklik gerekiyorsa yapma: raporunda "bağlantı notu" yaz (dosya, işlev, eklenecek satır).
> - Sınama takımı çalıştırma, yapay veriyle deneme yapma, yeni sınama yazma (kullanıcının isteği). Kodu okuyarak denetle ve yalnız derle:
>   `export ANDROID_HOME=/opt/android-sdk; flock /tmp/claude-0/s/305295126093/scratchpad/derle.kilit ./gradlew compileReleaseKotlin --max-workers=4 --console=plain -q`
> - Kendi ağacında commit at, gönderme (push yok), PR açma, alt ajan başlatma. Başkasının başlattığı süreci durdurma. İmza anahtarına dokunma.
> - Soru sorma. Belirsizlikte veriyi koruyan ve davranışı en az değiştiren yolu seç, raporda yaz.
>
> **Rapor (en çok 60 satır):** commit kimliği; değişen dosya ve işlevler; yeni açık işlevlerin imzaları; veri biçimi değişikliği ve eski kaydın nasıl okunduğu; iş parçacığı ve kilit düzeni; bağlantı notları; emin olmadığın yerler; yapmadıkların.

## 3. A kısmı, 04.10

### A0. Hazırlık (ana oturum)

1. Depo ve dal: `git fetch`, çalışma ağacı temiz mi, uzaktaki dalla aynı mı. Klasör yoksa depoyu yeniden al.
2. `app/cinar.keystore` yerinde mi. Yoksa **yeni anahtar üretme**: işi yap, gönder, APK'nın imzalanamadığını kullanıcıya yaz.
3. `/opt/android-sdk` ve scratchpad yerinde mi. `compileReleaseKotlin` bir kez geçiyor mu.
4. Durum tablosunu güncelle, A-1 dalgasındaki iki ajanı **aynı anda** başlat.

### A1 + A3. Ajan ÇEKİRDEK (tek ajan, önce A1, sonra A3, iki ayrı commit)

**Dosyaların:** `cekirdek/Akis.kt`, `cekirdek/AkisDosyasi.kt`, `AkisDeposu.kt`, `cekirdek/Davranis.kt`, `cekirdek/AgEgitimi.kt`. Gerekirse yeni `cekirdek/EgitimOturumu.kt`.

**A1'in sorunu:** Kullanıcı aynı iş ve açıda ileri eğitimi tekrar tekrar yapacak. Kayıtlar `a` dosyasına art arda bölümler hâlinde eklenir, ama sınavlar oturumu tanımaz.
- `Davranis.bolumler`: çalışma `blok % 4`, dağılma tek-çift dakika ile ayrılır. Öğrenilen ve sınanan pencereler aynı oturumun komşu dakikalarıdır; oturuş, ışık ve gün aynıdır. Sonuç olduğundan iyi görünebilir ve `sinavOdak`/`sinavDagilma` üzerinden Kurul'daki başlangıç sözünü belirler.
- `AgEgitimi.olaylar`: ileri eğitim olayları `b / 3 % BOLUM` ve `n % BOLUM` ile üç bölüme dağılır; aynı oturum her bölümde vardır.
- `AkisDosyasi.at` tavan aşılınca kalan bölümleri tek bölüm yapar, oturum sınırı kaybolur.

**A1'de istenen**
1. Oturum kimliği: her bölümün sırası ve yapıldığı an. Başlık satırının (`akis 1 KANAL n`) sonuna isteğe bağlı bir alan eklemeyi değerlendir: `dizin` bugün fazlasını yok sayıyor. Eski bölümde an bilinmez (0), oturum yine bölüm sınırından tanınır. `egitimEkle` anı yazar. İmza değişirse varsayılan değer ver ki `Merkez.kt` değişmeden derlensin.
2. `AkisDosyasi.at` oturum sınırlarını korusun. `ATLA` ve `BOLUM` hizası bozulmasın.
3. Bellekteki `Akis` her satırın oturumunu bilsin; `kopya`, `ekle`, `geriAl`, `bastanAt` ve `seyrelt` bunu taşısın. Yarım kayıtta (`Akis.yaz`/`oku`) da bozulmasın.
4. `Davranis`: iki sınıftan da yeterli örneği olan en az iki oturum varsa sınav **oturum dışarıda bırakılarak** yapılsın (en çok dört bölüm; oturum çoksa bölümlere oturumlar bütün hâlinde dağıtılır). Koşul yoksa bugünkü sınav aynen kalsın. Hiç gösterilmemiş tür sınavı (tur 1) korunur, mümkünse o da oturumu bölmez. Uyarı: `kayit` başka açıdan ve dayanılan işten gelen kayıtları da ayırır, oturum ile karıştırma.
5. `Davranis.Sonuc`'a sınavın türü eklensin: kaç ayrı oturumla sınandı, 0 = aynı oturum. `SURUM` 2 olur, 1 okunur. Ekran bunu gösterecek.
6. `AgEgitimi.olaylar`: en az üç oturum varsa oturum bütün hâlinde bir bölüme gitsin; bölüm başına iki sınıf da bulunmuyorsa bugünkü dağıtım. Bölümün hangi oturuma düştüğü kayıt eklenince değişmesin. `ARA_SURUM` artar: eski ara kayıt yeni bölümlerle karışmasın. **Sızıntı denetimi:** eldeki ağ eski bölümlerle eğitildi, yeni bölümle sınanan olayı görmüş olabilir. Kapıdaki "eldekinden kötü mü" karşılaştırmasını izle; eski ağın gördüğü olayda karşılaştırma adil değilse o olayı karşılaştırmadan çıkar ya da ağın hangi bölümle kurulduğunu sakla. Kapıyı kaldırma.
7. Serbest eğitim (`s` dosyası) aynı yazma yolunu kullanır; `serbestYaz` süren oturumu her yazışta baştan yazar. Oturum kimliği orada da kararlı kalmalı.

**A3'ün sorunu:** `EN_COK_CALISMA = 700`, `EN_COK_DAGILMA = 420`. Tek 10 dakikalık dağılma bölümü sınırı neredeyse doldurur; `kat` yalnız 54.000 satırdan sonra ve en çok 1,5 olur. Tekrarlanan eğitim eskilerin yerini alır.

**A3'te istenen**
1. Sınır, eldeki pencere sayısıyla büyüsün, tavanı belleğin ve işlemcinin elverdiği olsun. `butun` üzerinde n×n iç çarpım tutulur: bellek hesabı gerçek n'yi (çalışma + dağılma + yapay + uzun) ve aynı anda kurulan `matris` kopyalarını saysın, OOM'a yaklaşmasın.
2. `egit(...)` yeni isteğe bağlı değişkenler alsın: `genis: Boolean = false` (boştayken büyük sınır) ve `dur: () -> Boolean = { false }` (ısınma ya da ölçüm başladı: temiz çık, null dön). `genis = false` iken ölçüm sırasındaki süre bugünkünden belirgin uzamasın.
3. Seçim her oturuma pay versin: en yeni oturum eskileri, eskiler yeniyi silmesin. `temsil` ve `dengele`yi kullan, yeni bir algoritma getirme.
4. Durdurulan ya da başarısız eğitim eldeki modeli silmesin: `null` dönüşünün anlamını raporda açıkça yaz (bugün `Merkez.davranisEgit` null'da model dosyasını siler; BOŞTA ajanı bunu ele alacak).

**Bitti sayılır:** Tek oturumlu eski kayıtla davranış bugünküyle aynı; çok oturumluda hiçbir oturum hem öğrenmede hem sınavda değil; derleniyor.

### A2. Ajan BOŞTA

**Dosyaların:** yeni `BostaEgitim.kt`; `Merkez.kt`, `Seyirci.kt`, `OgrenciKati.kt`, `cekirdek/DikkatMotoru.kt`, `AndroidManifest.xml`. `Davranis.kt`, `AgEgitimi.kt`, `AkisDosyasi.kt` ve `AkisDeposu.kt`'yi **değiştirme**: aynı anda başka ajan yazıyor.

**Sorun:** Bütün eğitimler `Merkez.tik()` içinden başlar; onu yalnız ölçüm servisi çağırır. `agBak` ayrıca `Evre.OLCUYOR` ister. Tablet şarjda ve boştayken hiçbir şey eğitilmez, "Durdur" süren eğitimi yarıda bırakabilir. `Merkez.sicak` da yalnız serviste güncellenir.

**İstenen**
1. Android'in kendi `JobScheduler`/`JobService`'i. Yeni kitaplık yok. Koşullar: şarjda, boşta (`setRequiresDeviceIdle`), pil düşük değil. Yeniden açılıştan sonra kalıcı (izin var). Aynı iş iki kez kurulmaz. minSdk 30, targetSdk 36. Bildirimde kalıcı satır yok, kamera hiç açılmaz.
2. İşin süresi sınırlıdır: `onStopJob` gelince ya da kendi güvenli sürende temiz dur, `jobFinished(..., true)` ile sürdür. Derin ağın (`AgEgitimi.Ara`, `araYaz`) ve öğrencinin (`OgrenciEgitimi.Ara`) ara kayıtları zaten var, onları kullan. Bekleyen iş yoksa hemen bitir.
3. Tek giriş: `Merkez.bostaTik(...)`. Ölçüm `BOSTA` değilse, `aktariliyor` ise, dosyalar yüklenmediyse (`bellek == null`, `ogrenci.hazir`), "Kendini eğitme" kapalıysa çalışmaz. Aynı anda tek ağır eğitim: derin ağ, sonra Seyir, sonra öğrenci. Var olan `agEgit`, `seyirci.bak`, `ogrenci.bak` yollarını kullan, eğitimi kopyalama. `agBak` içindeki ölçüme bağlı işleri (an alma, bağlam) boşta çağırma.
4. Vakit kuralları (`AgTakvim`, gün sınırları, `ERTELE`) aynen geçerli. Boşta olmak fazladan eğitim nedeni değildir, bekleyeni yapmak içindir.
5. Isı: işte `PowerManager.currentThermalStatus` kendin oku, `sicak`ı güncelle. Orta ve üstünde dur. İş bitince eski değer takılı kalmasın.
6. Ölçüm başlarsa boşta eğitim temiz durur ya da var olan kurala göre sürer; iki iş parçacığı aynı modeli yazmaz. Kilit sırasını raporda anlat. Süreç öldürülürse istek (`AG_HEMEN`, `ISTEK`) kaybolmaz.
7. Hareket modeli: `davranisEgit` bakış haritasını (`motor.haritaYargisi()`) ister, o da yalnız ölçümde vardır. Kayıtlı yerleşimden haritayı ölçüm başlatmadan ve canlı motoru bozmadan kurmak güvenliyse yap: `Davranis.egit`'e gelecek `genis` ve `dur` değişkenleri için tek çağrı yeri hazırla ve bağlantı notu yaz. Güvenli değilse yapma, nedenini yaz.
8. `davranisEgit`: durdurulan eğitim (`null`) eldeki modeli silmesin, `davranisEski` geri kurulsun. "Kayıt yok, model olamaz" ile "yarıda durdu" ayrılsın.
9. `durum` için salt okunur bilgi hazırla (B8 kullanacak): son boşta eğitim anı, sonucu, bekleyen işler.

**Bitti sayılır:** Ölçümdeki eğitim akışı aynı; boşta yol yalnız bekleyen işi yapar; çökme yolu yok; derleniyor.

### A-1 birleştirme (ana oturum)

ÇEKİRDEK, sonra BOŞTA birleşir. `Davranis.egit` çağrısına `genis`/`dur` bağlanır. Derle. Hata varsa sahibi olan ajana aynı bağlamla (SendMessage) geri gönder. Gönder. Sonra A-2.

### A4. Ajan EKRANSIZ

**Dosyaların:** `Merkez.kt`, `cekirdek/DikkatMotoru.kt`, yeni `cekirdek/EkransizAnlar.kt`.

**Sorun:** `sor()` ekran açılana kadar bekler. Kullanıcı kâğıt başında, tabletin ekranı kapalı çalışırken hiç etiket olmaz. Ekran açılınca sorulan "Şu an odakta mıydın?" tablete uzanılan anı sorar; yanlı ve yanıltıcıdır.

**İstenen**
1. Derin çalışma için 4.9.3'te kurulan yolu genelle: `DerinAn`, `derinAnAl`, `derinSor`, `derinYanitla` (A25). Kopyalama, ortaklaştır.
2. Derin çalışma dışında, ekran kapalı ve kişi masadayken rastgele aralıklarla an ayrılır: yalnız sayılar, bellekte, en çok 12 dakika geriye. Modelin ne dediğine bakılmaz, seçim rastgeledir; bu yüzden yanıt "rastgele" sayılır.
3. Ekran açılınca bunlardan **bir** tanesi sorulur. Son bir dakika alınmaz. Soru saatini söyler (var olan kart bunu yapıyor). Süresi geçerse kendiliğinden kapanır.
4. Ekran yeni açıldığında olağan `sor()` hemen sormaz: tablete uzanılan an etiketlenmesin. Bekleyen `sorSn` sıfırlanır ya da kısa bir ara verilir.
5. Soru sıklığı ayarı (`ayar.sor`, 0 = kapalı), `ekranUyari`, on dakikalık ara (`sonUyari`) ve günlük sınırlar geçerli kalır. Kullanıcı ekranı sık açıp kapatıyorsa soru yağmaz.
6. Serbest, ileri, fotoğraflı ve uzun eğitimde, molada ve başka kişi görünürken çalışmaz. İş ya da açı değiştiyse yanıt o anın işine ve açısına yazılır; silinmişse atılır.
7. Yanıt bugün `derinYanitla`nın yazdığı her yere bir kez gider. Hiçbir yere iki kez yazılmaz.

**Bitti sayılır:** Derin çalışma sorusu bugünkü gibi; ekran kapalı an sorusu aynı karttan geliyor; `uygulama.js` değişmeden çalışıyor (değişiklik gerekiyorsa bağlantı notu); derleniyor.

### A7. Ajan SERBEST (A4 birleştikten sonra)

**Kullanıcının isteği (1 Ocak 2027):** "Serbest çalışma modu, sürekli görevler verip dikkat dağıtıyor. Etiketlemek istediğimde ayrıca etiketleme seçeneğim var zaten. O görev olayını kaldıracağız. Serbest modun varlığını unutarak çalışacağım ve bu mod, Ağ'ın tüm kapasitesini kullanarak devamlı eğitim sürecinde olacak."

**Dosyaların:** `cekirdek/Serbest.kt`, `cekirdek/Yonerge.kt`, `YonergePencere.kt`, `cekirdek/AgTakvim.kt`, `Etiketleyici.kt`, `Merkez.kt`, `AnaEkran.kt`, `OlcumServisi.kt`, `Ayarlar.kt`, `Seyirci.kt`, `OgrenciKati.kt`, `cekirdek/DikkatMotoru.kt`, yeni `SessizEgitim.kt`. Arayüz dosyaları senin değil: bağlantı notu yaz, A6'da ana oturum yapar. Önce A13, A15, A17, A19'u oku.

**Bugünkü durum:** `SerbestAkisi` tanıma turları, 3-15 dakikada bir yönerge, "Uyarıyı gördün mü?", kararsız ve denetim soruları, biriken sorular üretir; `YonergePencere` bunları başka uygulamanın üstünde gösterir, ses çalar. Başlamadan konum optimizasyonu ister. En çok 3 saattir (`Serbest.EN_COK`). `motor.serbest != null` iken olağan ölçümün etiketleme kaydı (`gunluk`, `gunlukYargi`) ve `ogrenci.bak` **durur**: mod sürerken öğrenci eğitilmez.

**İstenen: sessiz mod**
1. Yönerge, tanıma turu, "gördün mü", "ne yapıyordun", kararsız, denetim ve biriken soru yok. Üstte pencere, ses, titreşim yok. Mod açıkken olağan kısa soru, A4'ün ekran kapalı sorusu, derin çalışma sonu sorusu, dağılma, yorgunluk ve mola uyarısı da çıkmaz. Yalnız kameranın çalışmaması gibi gerçek bir arıza, var olan sessiz durum satırında görünür.
2. Başlangıçta konum optimizasyonu **istenmez**. Kullanıcı açar, çalışmaya döner. Yeni açıda ölçümün kendi öğrenmesi beklenir, kullanıcıdan bir şey istenmez.
3. Süre sınırı yok. Kullanıcı kapatana kadar açık kalır; ölçüm durup yeniden başlayınca da (ayar olarak saklanır, varsayılan kapalı). Masadan kalkma, iş ya da açı değişimi modu bitirmez. Ekranı açık tutmaz, ekran kapalıyken de sürer.
4. Veri, olağan ölçümün var olan sayısal yollarından akar: hece arşivi, `Bellek`in etiketsiz anları, öğrenci kaydı, `gunluk` etiketleme. Mod bunları **durdurmaz**, ikinci bir kayıt yolu kurulmaz. Gerekirse etiketsiz an alma sıklığı artar; bellek tavanı ve 48 MB sınırı geçerli kalır. Görüntü saklanmaz.
5. Etiketlemek kullanıcının kendi isteğine kalır: Dikkat penceresindeki Dalgındım/Odaktaydım, fotoğraflı eğitim, ileri eğitim. Mod bunları engellemez, gelen etiketi hemen kullanır.

**İstenen: sürekli eğitim**
6. Mod açıkken eğitim işleri arka arkaya döner, arada boş bekleme olmaz. Sıra: bekleyen istekler; derin ağın ince ya da tam eğitimi; Seyir'in geçiş alıştırması ve eğitimi; öğrencinin eğitimi; Hareket modeli. Derin ağın etiketsiz ön eğitimi ve Seyir'in etiketsiz alıştırması (`GecisAlistirma`) yeni etiket olmadan da ilerler, asıl sürekli iş budur.
7. Yalnız mod açıkken `AgTakvim` gün sınırları, `ERTELE` ve alıştırma dilimleri arasındaki beş dakika gevşer. Koşul: son eğitimden beri **yeni veri** ya da bitmemiş ara kayıt olmalı. Aynı veriyle boşa dönen eğitim ve aynı sınava tekrar tekrar girerek kapıyı şansla geçme olmaz: aynı veriyle aday bir kez sınanır. Bunu açık bir kimlikle (veri izi) sağla.
8. "Tüm kapasite": kullanılabilir çekirdekler ölçümden artan kadarıyla kullanılır. Öncelik her zaman kameranın ve ölçümün: kare hızı ya da gecikme bozulursa iş parçacığı azalır. Isı koruması aynen durur: orta sıcaklıkta eğitim durur, soğuyunca kaldığı yerden sürer. Şarjda değilken pil düşükse eğitim durur, kayıt sürer. A2'nin boşta eğitimiyle aynı kilidi ve aynı sırayı kullan, ikinci bir motor yazma.
9. Ağın kendi tahmini burada da etiket **değildir**. Etiketçilerin yumuşak etiketi A18 ve A24'teki gibi yalnız öğrenciye ve düşük payla derin ağa gider. Kapı, sınav, Karne ve Kurul yalnız kullanıcının yanıtıyla çalışır. Mod sessizken gelen veri rastgele yanıt sayılmaz.

**Hareket modelinin geniş eğitimi (A3'ün bağlantısı)**
- A3 `Davranis.egit`'e `genis` ekledi, ama `Merkez.davranisSiradaki` yalnız modeli hiç olmayan açıyı eğitiyor; ölçümdeki dar eğitim de geniş modelin üstüne yazıyor. Yani büyük sınır neredeyse hiç kullanılmıyor.
- İstenen: boşta ve sessiz modda, dar sınıra sığmayan kaydı olan açının modeli de (A8'in `Davranis` işaretine bak) geniş sınırla yeniden kurulsun; aynı kayıtla bir kez. Ölçümdeki kullanıcının beklediği eğitim dar ve hızlı kalır, sonra geniş olanı sıraya girer. Elde geniş model varken gelen tek bir yanıt onu dar modelle ezmesin: boşta ya da sessiz modda geniş yeniden kurulana dek geniş model durur. İleri eğitim eklenince ya da silinince beklenmez, dar model hemen kurulur.

**Eski veriler ve kod**
10. Eski `s_` dosyaları, yönergeyle toplanmış etiketler, listeler, silme, yedek ve eğitimdeki yerleri aynen çalışır. Hiçbiri silinmez. Açık kalmış eski oturum ya da birikmiş soru çökme yapmaz.
11. Kullanılmaz olan kodu (yönerge akışı, üst pencere, soru düğmeleri, `ustIzin` istemi) ancak başka kullananı yoksa kaldır. `araclar/serbestsinama` çekirdek sınıflarını kullanıyorsa o sınıfları bırak. Okuma yolunun ihtiyaç duyduğu hiçbir sınıf kalkmaz.
12. `serbestJson` sadeleşir: açık mı, iş, süre, şu an ne yapıyor (eğitiliyor ve hangi model, bekliyor, tablet sıcak, pil düşük). `serbestBasla` ve `serbestBitir` köprüleri aynı adla kalır. Biçimi rapora yaz.

**Arayüz notu (A6'da):** Eğitim penceresinde tek satır: "Serbest eğitim", altında kısa durum, Başlat / Bitir. Yönerge, soru, kararsız ve denetim satırları ile konum bölümü kalkar. Mod açıkken pencere kendiliğinden açılmaz.

**Bitti sayılır:** Mod açıkken kullanıcıya hiçbir şey sorulmuyor ve gösterilmiyor; modun kapalı olduğu her durumda davranış bugünkü gibi; öğrenci ve etiketleme mod sırasında da çalışıyor; eski kayıt okunuyor; derleniyor.

### A5. Ajan İNCELEME-A (yalnız okuma, taze göz, `Explore` ya da `general-purpose`)

> Hiçbir dosyayı değiştirme. A kısmının birleşmiş farkını (`git diff <A0 commit'i>..HEAD`) oku. Amaç hata bulmaktır, övmek değil. Şunları tek tek izle ve her bulguya dosya:satır, somut senaryo ve şiddet yaz (en çok 12 bulgu, emin olmadığını "olası" diye ayır):
> 1. Eski sürümün dosyaları açılınca veri kaybı ya da yanlış okuma var mı (`akis` başlığı, `Davranis` sürümü, ara kayıt).
> 2. Bir oturum hem öğrenmeye hem sınava girebiliyor mu. Eski ağ ile adayın karşılaştırması adil mi.
> 3. Kilitlenme, iki iş parçacığının aynı modeli yazması, iş durunca takılı kalan bayrak (`agEgitiyor`, `egitiyor`, `davraniyor`, `sicak`).
> 4. `null` dönüşünde eldeki modelin silinmesi.
> 5. Bellek taşması: büyüyen n ile n×n dizi.
> 6. Aynı yanıtın iki kez yazılması, rastgele ve seçilmiş yanıtın karışması.
> 7. Boşta iş ölçümle aynı anda çalışırsa ne olur.
> 8. Serbest mod açıkken kullanıcıya ulaşan bir soru, uyarı, ses ya da pencere kaldı mı; her `motor.serbest` koşulunu izle.
> 9. Sürekli eğitim aynı veriyle dönüyor, aynı sınava yeniden giriyor ya da ölçümü yavaşlatıyor mu; ısınınca ve pil azalınca gerçekten duruyor mu.
> 10. Eski serbest eğitim kayıtları hâlâ okunuyor, listeleniyor ve siliniyor mu.

### A6. Bitiriş (ana oturum)

1. Doğrulanan bulguları düzelt.
2. Arayüz, açıklama cümlesi eklemeden: A7'nin "Arayüz notu" ve bağlantı notları; ileri eğitim sonucunda "Sınav: N ayrı eğitim" ya da "Sınav: aynı eğitim".
3. Serbest modun yeni hâli `KURULUM.md` "Serbest eğitim" bölümüne ve A13/A15'in başına ("4.10'da değişti: A28") yazılır. `AJAN_GOREVLERI.md` A28, `IS_AKISI.md`, `KURULUM.md`, bu tablo. `versionCode 28`, `4.10`.
4. `node --check`, `assembleRelease`, imza SHA-256 `e687a181…af41be`, `aapt dump badging`. Anahtar ve APK depoya girmez. Commit, `git push -u origin claude/confident-volta-xxv7j4`.
5. APK'yı `Cinar-4.10.apk` adıyla kullanıcıya gönder. Kısa Türkçe rapor: ne değişti, ne yapılamadı, sınanmadığı, sınav yüzdelerinin düşebileceği ve nedeni, önce yedek, kaldırmadan üstüne kurma.

## 4. B kısmı, 09.10

### B0. Hazırlık (ana oturum)

1. A6 bitti mi. **Bitmediyse önce A'yı bitir**, B'yi başlatma. A'da yarım iş ve B çakışmasın.
2. A0'daki denetimler.
3. `Merkez.dalgindim()` ekle: ölçüm sürerken uyarı ya da soru yokken `yanitla(1)` yolunu çağırır; açık bir odak sorusu ya da dikkat uyarısı varsa ona "dalmıştım" der; açık olan `YER`, `SURE`, `MOLA` ya da `HAZIRLIK` ise ona dokunmaz (orada 1 başka anlama gelir). Derin çalışmada kapalı.
4. Derle, gönder, B-1 dalgasındaki iki ajanı aynı anda başlat.

**A'dan sonra değişenler (B ajanlarının hepsi okusun):** `AJAN_GOREVLERI.md` A28. Serbest eğitim artık sessizdir (`SessizEgitim.kt`), serbest mod yeni kayıt üretmez; eski serbest kayıtlar yalnız listelenir ve silinir. `YonergePencere.kt` yok. `Akis.oturumListesi/oturum(i)/oturumBasla` oturumu verir. Ayrılan anın türü `AyrilanAn`. `Merkez.dalgindim(): Boolean` hazır.

### B5. Ajan GEÇMİŞ

**Dosyaların:** `cekirdek/Akis.kt`, `cekirdek/AkisDosyasi.kt`, `AkisDeposu.kt`, `cekirdek/Hafiza.kt`, `Isler.kt`, `Seyirci.kt`, `OgrenciKati.kt`, `cekirdek/DikkatMotoru.kt`, `Merkez.kt`, `AnaEkran.kt`, yeni `cekirdek/EgitimGecmisi.kt`.

**Sorun:** `ileriOzet` açı başına yalnız son eğitimi tutar. Bir eğitim ancak sonuç ekranında geri alınır; sonradan `ileriSil` o açıdaki hepsini siler.

**İstenen**
1. Her ileri ve serbest eğitim bir satır: iş, açı, an, süre, dağılma süresi, o günkü sınav sonucu ve sınavın türü. A1'in oturum kimliğini kullan. Eski kayıtlar bölüm sırasından listelenir, bilinmeyen alan boş kalır, uydurulmaz.
2. Tek oturumu silme: `a`/`s` dosyasından yalnız o bölüm çıkar (sağlam yazma yolu: yeni dosya, sonra yer değiştirme), `Hafiza`daki o eğitimin blokları, öğrencinin o oturuma ait olayları ve kaydı gider, öteki eğitimler kalır. Eşleşmesi kesin olmayan eski blok silinmez, raporda yazılır.
3. Silmeden sonra: açının Hareket modeli yeniden kurulur, `agIste(true)` ve `seyirci.unut` (silinen veriyi bilen ağ kullanılmaz). `ileriSonuc(false)` yolunu izle ve ortaklaştır.
4. Süren ya da hesaplanan eğitim silinmez, kısa ileti döner. Fotoğraf etiketleri ve gündelik yanıtlar etkilenmez.
5. Dışa/içe aktarma: yeni alanlar `EgitimAktarim`de taşınıyor mu, "Üstüne ekle" oturumları yineliyor mu, oku ve raporla (dosya senin değil, bağlantı notu yaz).
6. Köprü: `egitimGecmisi(): String` (JSON, en yeni üstte) ve `egitimSatiriSil(isi, yer, tur, kimlik): String`. JSON'un kesin biçimini rapora yaz, arayüzü ARAYÜZ ajanı kuracak.

### B10 + B11 + B12. Ajan PLATFORM (üç ayrı commit)

**Dosyaların:** `cekirdek/SurumKopyasi.kt`, `EgitimDosyasi.kt`, `Bildirim.kt`, `OlcumServisi.kt`, `Hatirlatici.kt`, `Ayarlar.kt`, `AndroidManifest.xml`, `res/`, yeni `OdakAraci.kt`. `Merkez.kt` ve `AnaEkran.kt` senin **değil**: köprü işlevlerini bağlantı notunda tam metniyle yaz.

**B10. Önceki kopyaya dönme:** `surum-oncesi-<kod>` klasörleri alınıyor, geri yükleyen düğme yok.
1. Kopyaları listele: sürüm kodu, tarih, boy.
2. Geri yükleme: ölçüm kapalıyken; önce **şimdiki hâlin** kopyası alınır (yer yoksa vazgeçilir); işlem yarıda kesilirse sonraki açılışta ya eski ya yeni tam hâl durur. Açık veritabanının üstüne yazma: işaret koy, süreç yeniden başlasın, değişim `Merkez.kur` içindeki depolar kurulmadan önce yapılsın (`yarimKoy` örneği). `-wal`/`-shm` dosyalarını unutma. Yeniden kurulumda `surumKopyasi` geri yüklenen hâli yanlışlıkla ezmesin, en çok iki kopya kuralı şimdiki hâlin kopyasını silmesin.
3. Kopyanın veritabanı sürümü bugünkünden eskiyse `onUpgrade` yürür; yeniyse geri yükleme reddedilir.

**B11. Bildirimde "Dalgındım":** ölçüm bildirimine (`Bildirim.olcum`) masadayken bir eylem ekle, `OlcumServisi`'nde `Merkez.dalgindim()`'e bağla (B0'da eklendi). Derin çalışmada gösterme. Android en çok üç eylem gösterir: Ara ver, Durdur, Dalgındım. Geri bildirim kısa olsun, ses yok.

**B12. Hatırlatma ve ana ekran aracı:**
1. Çalışma hatırlatması: gün ve saat seçilir, **varsayılan kapalı**. Var olan `AlarmManager.setWindow` yolu; tam zamanlı alarm izni istenmez. Ölçüm zaten sürüyorsa bildirim çıkmaz. Yeniden açılışta kurulur, saat dilimi değişince düzelir.
2. Ana ekran aracı (AppWidget): bugünkü odak süresi ve günlük hedefe kalan. Dokununca uygulama açılır. En çok yarım saatte bir ve ölçüm durunca yenilenir, kendi başına uyandırma kurmaz. Renkler temadan.
3. Metinler kısa ve suçlamayan bir dille: "Çalışma saati". Kaçırılan gün vurgulanmaz.

### B-1 birleştirme (ana oturum)

GEÇMİŞ, sonra PLATFORM. Bağlantı notlarını uygula, derle, gönder. Sonra B-2.

### B6 + B7. Ajan DÜZELTME (tek ajan: ikisi aynı yazma yolunu kullanır)

**Dosyaların:** `Depo.kt`, `cekirdek/Bellek.kt`, `cekirdek/Karne.kt`, `cekirdek/Kurul.kt`, `cekirdek/OyArsivi.kt`, `Etiketleyici.kt`, `AgDeposu.kt`, `Seyirci.kt`, `OgrenciKati.kt`, `AkisDeposu.kt`, `cekirdek/AkisDosyasi.kt`, `cekirdek/DikkatMotoru.kt`, `Merkez.kt`, `AnaEkran.kt`, yeni `EtiketDefteri.kt`.

**Sorun:** Bir yanıt şu yerlere dağılır: `yanit` tablosu, `Bellek` anıları, `Karne`, `Kurul` notları, `OyArsivi`, etiket modeli, Seyir etiketleri, öğrencinin olayları, açının `y` akışı ve bakış hafızası. Hiçbiri tek tek düzeltilemez. Kaçırılan dağılma sonradan söylenemez.

**Önce harita çıkar:** `yanitla`, `derinYanitla`, `agBak` ve serbest yolundan bir yanıtın yazıldığı her yeri, hangi anahtarla (z) bulunacağını ve değiştirilip değiştirilemeyeceğini tabloya yaz. Bu tablo raporun ilk bölümüdür.

**B7. Yanıtları gözden geçirme**
1. Son yanıtların listesi: an, iş, soru mu uyarı mı, verilen yanıt. En yeni üstte, sayfalı.
2. Değiştir ve sil. Değişiklik haritadaki her yere tek işlemle gider: ya hepsi ya hiçbiri. z eşleşmesi birkaç saniye kayabilir, açık bir pay kullan ve yanlış ana dokunma.
3. Rastgele sorunun yanıtı düzeltilince rastgele kalır: anı seçen rastgeleliktir. Silinen yanıt Karne ve Kurul'dan da çıkar.
4. Toplamsal, geri çıkarılamayan yer varsa (etiket modeli sayaçları gibi) kalan notlardan yeniden kur; kurulamıyorsa dokunma ve raporla.
5. Yeniden eğitim var olan istek yollarıyla istenir; art arda düzeltmede her biri ayrı eğitim başlatmaz.

**B6. Geçmişi düzeltme**
1. Kullanıcı bugünün ya da son yedi günün bir aralığına "Dalmıştım" ya da "Çalışıyordum" der. En az 1, en çok 30 dakika.
2. O aralıktaki, zaten kayıtlı **sayılar** etiketlenir: `Bellek`teki etiketsiz (`YOK`) anlar, hece arşivindeki diziler (Seyir), saklanmış öğrenci kaydı. Ham akış ve görüntü saklanmaz: olmayan veri uydurulmaz, o model o düzeltmeyi almaz. Sonuç, kaç anın etiketlendiğini söyler; 0 olabilir.
3. Bu etiketler **seçilmiş** sayılır: Karne'nin rastgele sonucuna ve kapının rastgele ölçüsüne girmez. Uzun aralık tek olaydır, yanıt sayısını şişirip kapıyı açmaz.
4. Var olan bir yanıtla çelişirse o anın yanıtı üstündür.
5. Aynı listeden geri alınır.

**Köprü:** `yanitListesi(sayfa)`, `yanitDuzelt(kimlik, etiket)`, `yanitSil(kimlik)`, `araligaEtiket(bas, son, etiket)`. JSON biçimini rapora yaz.

### B8 + B9. Ajan DURUM

**Dosyaların:** yeni `cekirdek/EgitimOnerisi.kt`, yeni `EgitimDurumu.kt`; `Merkez.kt`, `AnaEkran.kt`, `Seyirci.kt`, `OgrenciKati.kt` (bu ikisinde yalnız okuyan özellik ekle).

**B8. Eğitim durumu:** beş üye (Belirtiler, Hareket modeli, Derin Ağ, Seyir, Öğrenci) için tek JSON: durum (eğitiliyor ve oranı, bekliyor, hazır, örnek az, kapalı), bekliyorsa **neden** (ölçüm ya da şarj bekliyor, tablet sıcak, başka eğitim sürüyor, vakti gelmedi), son eğitim anı, son sonucu, Kurul'da sözü var mı. Yalnız gerçek bayraklardan okunur, tahmin yazılmaz. Süre tahmini yok. Her saniye çağrılabilir: dosyaya bakmaz, kilidi kısa tutar.

**B9. Sıradaki eğitim önerisi:** en çok üç satır, en eksik önce. Kaynak: iş ve açı başına oturum sayısı, dağılma türlerinin sayısı, düşünme örneği, iki sınıfın yanıt sayısı ile en az örnek koşulları (`EN_AZ_ODAK`, `EN_AZ_DAGILMA`), ikinci oturumu olmadığı için aynı oturumla sınanan açılar. Metin kısa ad biçiminde: "Kitap, masa: 2. eğitim", "Dağılma yanıtı: 4/6". Eksik yoksa boş liste. "Başarı artar" gibi söz verme. Öneri kendiliğinden eğitim başlatmaz, bildirim çıkarmaz. Serbest mod açıkken öneri gösterilmez.

**Köprü:** `egitimDurumu()`, `egitimOnerileri()`.

### B13. Ajan ARAYÜZ

**Dosyaların:** yalnız `assets/arayuz/index.html`, `uygulama.js`, `stil.css`.

1. Girdi: önceki dalgaların raporlarındaki kesin JSON biçimleri. Ana oturum bunları prompta aynen koyar. Köprüde olmayan bir işlev gerekiyorsa uydurma, bağlantı notu yaz.
2. Tema, yazı, renk ve pencere düzeni korunur. Var olan `kutuOlustur`, `dugme`, `silDugmesi`, `onayli`, `satir`, `bilgi` kullanılır. Açıklama cümlesi, slogan, simge yağmuru yok. Dokunma alanı en az 44 px, erişilebilir adlar (`aria-label`), klavye sırası.
3. Yerleşim:
   - Serbest eğitim penceresi A6'daki sade hâliyle kalır: yönerge ve soru geri gelmez.
   - Eğitim penceresi: üstte "Durum" (B8) ve varsa "Sıradaki" (B9). İleri ve serbest listesindeki alt satırlar artık tek tek eğitimdir (B5), her birinin "Sil" düğmesi iki dokunuşlu.
   - Geçmiş: "Yanıtlar" bölümü (B7). Ana ekrandaki gün çizelgesine dokununca saat aralığı seçen küçük pencere (B6): başlangıç, bitiş, Dalmıştım, Çalışıyordum.
   - Ayarlar: "Önceki kopya" (B10) iki dokunuşlu; "Çalışma hatırlatması" (B12) gün ve saat.
4. Yazılan her metin `textContent` ile konur, `innerHTML` yok. Eski köprü yoksa (`Cinar.x` tanımsız) sayfa çökmez.
5. Denetim: `node --check uygulama.js`. İstersen sayfayı sahte `Cinar` nesnesiyle bir kez aç ve taşma var mı bak; depoya sınama dosyası koyma.

### B14. Ajan İNCELEME-B (yalnız okuma)

> A5'in biçimiyle, B0..HEAD farkı için. Ek olarak izle: (1) tek eğitimi silmek başka eğitimin verisini bozuyor mu; (2) geri yükleme her adımında süreç ölse ne kalır; (3) düzeltilen yanıtın gitmediği bir depo kaldı mı; (4) aralık etiketi kapıyı ya da rastgele ölçüyü şişiriyor mu; (5) `YER` sorusu açıkken bildirimdeki "Dalgındım"; (6) arayüzün beklediği JSON ile köprünün verdiği aynı mı, alan alan; (7) dışa/içe aktarma yeni alanları taşıyor mu.

### B15. Bitiriş (ana oturum)

A6 ile aynı sıra. `AJAN_GOREVLERI.md` A29. `versionCode 29`, `4.11`, `Cinar-4.11.apk`.

## 5. Yarıda kalırsa

- Bir ajan başarısız olursa aynı ajanı bağlamıyla sürdür; olmazsa o işi ana oturum kendi yapar. İkinci bir ajan aynı dosyada paralel başlatılmaz.
- Bitmiş parça bekletilmez: birleşir, derlenir, gönderilir. Kırık derleme gönderilmez.
- Kullanım sınırı ya da kapanma olursa durum tablosu son hâliyle gönderilmiş olmalı; `send_later` ile oturum kendini uyandırıp tablodan sürdürür.
- Bir iş güvenle yapılamıyorsa bırakılır, kullanıcıya nedeni yazılır. Veri kaybı riski olan hiçbir şey "sonra bakarız" diye gönderilmez.
