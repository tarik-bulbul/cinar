# Çınar: derin öğrenme motoru, ajan görevleri

Bu belge başka bir Claude ajanına talimattır. Baştan sona oku, sonra başla.
Son güncelleme: 28 Aralık 2026, 14.40 (İstanbul). Durum sütunu değişebilir, işe başlamadan önce belgeyi yeniden çek.

## 1. Proje

Çınar, Android tablet için Kotlin uygulaması. Ön kamerayla masada geçen süreyi ve odağı izler. Tek kullanıcısı var. Amaç aklın nerede olduğunu bilmek değil: masada mı, bir işle meşgul mü.

- Kod: `4.1` dalı. `android` dalı yayımlanmış 4.0'dır, doğrudan ona gönderme.
- Ayrıntılı anlatım: `KURULUM.md`, "Derin öğrenme" bölümü.
- Çekirdek (Android'e bağlı değil, JVM'de sınanır): `app/src/main/java/com/tarikbulbul/cinar/cekirdek/`

| Dosya | İş |
|---|---|
| `Ag.kt` | TCN: 60 adım × 22 kanal, 24 gizli kanal, aralık 1-2-4-8, ortalama ve en büyük havuzlama, ~11 bin ağırlık. İleri ve geri hesap, AdamW |
| `Bellek.kt` | 24 saniyelik anlar, haftalık dosyalar, benzerini eleyen sınır, açı başına `Baglam` (ortanca, yayılma), `Saglama` (CRC32), `yenilik` (etiketsiz tarama) |
| `AgEgitimi.kt` | `AgModeli` (karar, pay, dosya) ve `AgEgitimi` (günlük, haftalık eğitim, sınama, kapı) |
| `Karne.kt` | Yanıttan önceki yargılar: denge, derin ağın payı, eski yöntemle karşılaştırma |
| `DikkatMotoru.kt` | Belirtiler, hizalama, `derinle` (derin ağın karara katılması) |
| `../Merkez.kt` | Sorular, eğitim zamanlaması, kayıt |
| `../AgDeposu.kt` | Dosyalar |

## 2. Değişmez kurallar

1. Her şey tablette ve internetsiz. Görüntü hiçbir zaman dosyaya yazılmaz.
2. Kod Code On The Go ile derlenebilir kalır: yeni kitaplık, yerel (NDK) kod, eklenti yok.
3. Tema ve arayüz düzeni korunur. Arayüze açıklama cümlesi ya da slogan ekleme.
4. Ağın kendi tahmini hiçbir zaman etiket olmaz.
5. Dış bölüm (gün % 3) yalnız sınamadır. Erken durdurma, ölçek ve ayar seçimi onu göremez.
6. Rastgele sorular ile seçilen sorular ayrı kalır. `Karne.denge` ve haftalık sonuç yalnız rastgele sorulardan çıkar.
7. Yapay veri, imza anahtarı ve deneme dosyaları (`Yuk`, `AgYuk`, `IleriYuk`, `Benzetim`, yapay `Algilayici`) `4.1` ve `android` dallarına girmez. Depo herkese açıktır.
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

## 4. Bu belgeyi yazan oturumun üstünde olanlar: dokunma

| No | İş | Durum |
|---|---|---|
| S1 | Etiketsiz tarama (`Bellek.yenilik`): model yokken de alışılmadık anı sormak | Ölçülüyor |
| S2 | Az örnekte devir sayısı: sabit 9 yerine 16, erken durdurmada en az 12 | Ölçülüyor |
| S3 | `OlcumServisi.degisti`: `isci` hazır olmadan çağrılabiliyor (`UninitializedPropertyAccessException`) | Yapılıyor |
| S4 | Emülatörde: eğitim sırasında kapanma, bozuk dosya, 4.0'dan güncelleme, açı silme | Yapılıyor |

## 5. Ajanın işleri

Her iş ayrı commit. Önce eksikliği gösteren testi yaz, eski kodda düştüğünü gör, sonra düzelt.

### A1. Kapıdaki kazananın laneti
`AgEgitimi.egit`, "Kapı" bölümü. Model her gün aynı dış bölümlerde yarışıyor. Kabul edilen modelin `gormeden` puanları şans eseri iyi olabilir, sonraki iyi adaylar bu yüzden geri çevrilir.
- Ölç: 5 haftalık benzetimde kabul oranı ve gerçek başarının zamanla değişimi.
- Öneri: karşılaştırmada, eldeki model kabul edildikten sonra gelen canlı yanıtlara daha yüksek ağırlık ver. Bunların yargısı `canli` haritasındadır.
- Kabul: en az 6 tohumda ortalama gerçek başarı düşmez, gereksiz red azalır. Yoksa değiştirme, sonucu yaz.

### A2. Seyrek belirti
2-3 örneği olan tür (örneğin elin yüzde olması) çoğu tohumda tanınmıyor.
- Önce öğrenme eğrisini çıkar: türden 2, 4, 8, 12 örnek varken tanınma yüzdesi.
- Denenecekler, tek tek: seyrek örnekler arasında oynatmayı artırmak, tür kaybında grup ağırlığı (group DRO), izlere dayalı en yakın komşu yargısını küçük payla katmak.
- Kabul: seyrek türde artış, olağan odağın tanınmasında 1 puandan çok düşüş yok.

### A3. Haftalık eğitimin süresi
Emülatörde 9 dakika sürdü. Tabletteki süre bilinmiyor.
- Eğitim süresini `agGunluk` kaydına ekle ve "Son eğitimler" tablosunda dakika olarak göster. Eski 8 alanlı kayıtlar okunmaya devam etsin.
- Bölüm bölüm ara kayıt ekle: biten ağ geçici dosyaya yazılsın, uygulama kapanırsa kaldığı bölümden sürsün. Veri değiştiyse ara kayıt atılsın.
- `Ag.evris` ve `Ag.geriEvris` sonucu değişmeden hızlanabiliyorsa hızlandır. Türev denetimiyle doğrula.

### A4. Tableti 20 cm yükseltme
Hiza kendiliğinden düzelmiyor. 10 cm kaymada `dogrulaBasla` yaklaşık 100 saniyede düzeltiyor.
- `DikkatMotoru` ve `Hizalama`: arama aralığı ±16 derece dolayında kalıyor. Yalnız yüzün karedeki yeri kalıcı değiştiyse aralığı büyüt.
- Kabul: 20 cm yükseltmede sapma 5 derecenin altına iner; tablet yerindeyken yanlış hizalama artmaz.

### A5. Uzun örüntü
Ağın alıcı alanı 35 adım, 14 saniye. Aralığı 16 olan beşinci katman yapay veride gerçek başarıyı artırmadı, eklenmedi. Yeniden ekleme. Yalnız gerçek bellek dosyasında ölçülmüş kazanç varsa düşün.

### A6. Bağımsız inceleme
Y1-Y7'yi ve `Merkez.agBak`, `agEgit`, `yanitla` akışını eleştirel oku: eşzamanlılık, saat değişimi, gece yarısı, haftanın değişmesi, yedek yükleme sırasında eğitim. Bulduğunu bu belgenin sonuna, kanıtıyla ekle.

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
