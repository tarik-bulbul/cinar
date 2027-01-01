# İş akışı: etiket darboğazı

Bu dosya nerede kalındığını gösterir. İş bitince durumu burada değiştir. Son güncelleme: 29 Aralık 2026.

## 1. Darboğaz

**Ne:** Dört yöntem, Kurul ve Karne günde birkaç yanıttan öğreniyor. Bir yanıt 24 saniyeyi etiketliyor. Karar katmanı çok, onu besleyen bilgi az.

**Neden**

| No | Sebep | Kanıt |
|---|---|---|
| N1 | Etiket az | Günde birkaç yanıt; en küçük ağ 11 bin ağırlık |
| N2 | Etiketsiz süre boşa gidiyor | 3 saatlik serbest eğitimden 25-40 an kullanılıyor (A17) |
| N3 | Temsil dar | Etiketsiz anların gerçek etiketi verilse bile kazanç 1,5-4,6 puan (A17, 1-2 yapay kişi). Etiket tek başına yetmez |
| N4 | Ağ sıfırdan öğreniyor | Hazır eğitilmiş omurga yok; derin ağ hareket modeline yaklaşık 1 puan ekliyor |
| N5 | Az etiket çok yere bölünüyor | Her yöntemin ayrı sınavı, kapısı, payı var; yanlılık Karne'de ve Kurul'da iki kez düzeltilebiliyor |

**Çözüm:** Kullanıcının yanıtı ağı baştan eğitmesin; hazır eğitilmiş küçük modellerin güvenini ayarlasın. Onlar bütün süreyi etiketlesin, öğrenci bu çok sayıdaki yumuşak etiketten öğrensin.

```
kamera -> Algı (hazır modeller: yüz ifadesi, el, iskelet, nesne, görüntü omurgası)
       -> Etiketçiler (ayrı ayrı oy verir ya da çekimser kalır)
       -> Etiket modeli (güvenleri kullanıcının yanıtından öğrenir; bölüm etiketi + olasılık)
       -> Öğrenci (donuk omurga üstünde küçük öğrenen baş)
       -> Kurul (tek kapı, tek yanlılık düzeltmesi)
```

## 2. Değişen kurallar

Kullanıcının kararı: çevrimdışı çalışmak şartıyla her çeşit kod ve kitaplık kullanılabilir. AJAN_GOREVLERI §2 kural 2 buna göre gevşedi.
Kural 4: ağın **kendi** tahmini kendi etiketi olamaz. Etiketçiler öğrenciden bağımsız kaynaklardır, yumuşak etiketleri yalnız öğrenciyi ve düşük payla derin ağı (A24) eğitir; sınamaya, kapıya, Karne'ye ve Kurul'a girmez. Kapıyı yalnız kullanıcının yanıtı açar.

## 3. İş paketleri

Her ajan yalnız kendi dosyalarını değiştirir. Ortak sözleşme: `cekirdek/Duyu.kt`. `Merkez.kt` ve arayüzü yalnız ana oturum değiştirir.

| No | İş | Model, efor | Dosyalar | Durum |
|---|---|---|---|---|
| P0 | Kodu toparla, derle, sına, gönder | ana oturum | hepsi | bitti: `92aa958`, sınamalar 114 + 77 + 34 geçti |
| P1 | Web araştırması | - | - | iptal: bulgular yetersiz bulundu, hiçbir karar ona dayanmaz |
| P2 | **Algı:** 52 ifadeden seçme, el noktaları, VIDEO kipinde vücut, nesneler, gövde ekseninde iskelet, kare hızında kırpma, görüntü omurgası | güçlü, yüksek | `Algilayici.kt`, `OlcumServisi.kt`, `DuyuKurucu.kt`, `app/build.gradle.kts` | bitti, bağlandı; tablette denenmedi |
| P3 | **Etiketçi:** oylar, etiket modeli, bölüm etiketi, uç havuzu, eksik davranışı bulma | güçlü, yüksek | `Etiketci.kt`, `EtiketModeli.kt`, `UcHavuzu.kt`, `araclar/etiketsinama` | bitti, bağlandı; ölçülmedi |
| P4 | **Öğrenci:** donuk omurga üstünde düzenli baş; yanında TensorFlow'da kurulan, eğitim imzaları LiteRT ile cihazda çalışan küçük dikkat ağı; öz denetim, açı artırması, türev sınaması | güçlü, yüksek | `Ogrenci.kt`, `OgrenciAgi.kt`, `araclar/ogrenciagi`, `araclar/ogrencisinama` | bitti, bağlandı; ölçülmedi |
| P5 | Merkez'e bağlama, serbest eğitimin sürekli etiketlemesi, özel yönerge, arayüz | ana oturum | `Merkez.kt`, `Etiketleyici.kt`, `OgrenciKati.kt`, `OyArsivi.kt`, `Yonerge.kt`, `Serbest.kt`, arayüz | bitti, derlendi (A18) |
| P6 | Sadeleştirme: kayma yalnız bir yerde düzeltilir; öğrenci yeni üye olmadı, derin ağın yerini paylaşır. Katkısı olmayan üyeyi Kurul zaten susturuyor | ana oturum | `Kurul.kt`, `DikkatMotoru.kt` | bitti, derlendi (A18) |
| P6b | Var olan kesin sınamalar ve son mantık değerlendirmesi | ana oturum | `OgrenciKati.kt`, `Merkez.kt`, `Etiketleyici.kt`, çekirdek | bitti: 4.6.1, bulgular A18'de |
| P9 | Olağan ölçümü etiketleme, her yanıttan öğrenme, öğrenciye sızıntısız benzerlik etiketi | ana oturum | `Gunluk.kt`, `OyArsivi.kt`, `Etiketleyici.kt`, `OgrenciKati.kt` | bitti: 4.7, A19 |
| P10 | "Ne zamandır böyleydin?", eksik sınıfa yönelen sorular, erken yumuşak etiket, ağların etiketçi olması | ana oturum | `Etiketci.kt`, `EtiketModeli.kt`, `Gunluk.kt`, `OgrenciKati.kt`, `Merkez.kt` | bitti: 4.8, A20 |
| P11 | Öğrenciye Kurul'da ayrı üyelik, uzun bellek, baş ile ağın ortalaması | ana oturum | `Kurul.kt`, `DikkatMotoru.kt`, `Ogrenci.kt` | bitti: 4.8, A21 |
| P12 | Eğitimi koruma ve dışa aktarma, sınırsız fotoğraf, derin ağ ve öğrencinin sınırları, zaman motoru | dört ajan, birleştirme ana oturum | `EgitimAktarim.kt`, `FotoDeposu.kt`, `FotoModeli.kt`, `AgFoto.kt`, `AkisDosyasi.kt`, `OgrenciIleri.kt`, `Gecis*.kt` | bitti: 4.9, A22 |
| P13 | Derin ağa zengin ölçüler | ana oturum | `AgDuyu.kt`, `Ag.kt`, `AgEgitimi.kt` | bitti: 4.9.1, A23 |
| P14 | Derin ağa tahmini etiketler | ana oturum | `AgEgitimi.kt`, `Merkez.kt` | bitti: 4.9.2, A24 |
| P15 | Derin çalışma bitince soru, yanıtsız rastgele soruya bir yineleme | ana oturum | `Merkez.kt`, `Seyirci.kt`, `Etiketleyici.kt`, `OgrenciKati.kt`, `uygulama.js` | bitti: 4.9.3, A25 |
| P16 | Açık kanıtı hiçbir üye örtemez | ana oturum | `DikkatMotoru.kt` | bitti: 4.9.4, A26 |
| P17 | Eğitimler yinelenebilir | ana oturum | `Merkez.kt`, `AnaEkran.kt`, arayüz | bitti: 4.9.5, A27 |
| P18 | A kısmı: ayrı oturum sınavı, boşta eğitim, örnek sınırı, ekran kapalı soru, sessiz serbest mod | dört yazan ajan, bir inceleyen | `GOREV_PLANI.md` | planlandı: 2 Ocak 2027, 04.10 |
| P19 | B kısmı: eğitim geçmişi, düzeltme, durum, öneri, geri dönme, araç | beş yazan ajan, bir inceleyen | `GOREV_PLANI.md` | planlandı: 2 Ocak 2027, 09.10 |
| P7 | Var olan yapay veriyle hızlandırılmış kullanım sınaması, hata raporu | hafif, düşük | kod değiştirmez | ertelendi (kullanıcının isteği), yarıda durduruldu |
| P8 | Raporu değerlendirme, hata çözüm planı ve düzeltmeler | güçlü, yüksek | rapora göre | P7 ile birlikte ertelendi |

Yapay veride görüntü yoktur: P2'nin gerçek başarısı ancak tablette görülür. Uç havuzunun etkisi yapay veriyle ölçülmez (kullanıcının isteği).

### Tablette bakılacaklar (P2)

- `OlcumServisi.agSureleri`, ısınma, pil; yoğun kayıtta saniyede 15 yüz karesine yaklaşılıyor mu
- `Merkez.hiz` düşüyor mu; vücut ağının VIDEO kipi, kişi yer değiştirince izleme
- Kırpma sayısı elle sayımla uyuşuyor mu; yazarken el bulunuyor mu, sağ-sol doğru mu
- Vücut noktaları artık yumuşatılmış gelir ve eski modellerin girdisini de besler. Etkisi ölçülmedi

## 4. Sınama düzeni

Kullanıcının isteği: şimdilik en az sınama, öncelik kodda.

- Kesin sınamalar (altı grup) 4.6.1'de koşuldu, hepsi geçti: etiket 46, öğrenci 32, algı 27, kurul 77, serbest 114, seyir 34 kontrol. Yalnız mantığı denetlerler.
- Ertelendi: yapay veriyle ölçümler, hızlandırılmış kullanım sınaması (P7), uzun eğitim koşuları, ayar taraması.
- Ertelenen ölçülmeden hiçbir yeni parça "daha iyi" diye yazılmaz.

## 5. Bitince

Kesin sınamalar ve mantık değerlendirmesi yapıldı. Kalanlar kullanıcı söyleyince yapılır, kendiliğinden başlatılmaz:

- P7 ve P8: hızlandırılmış kullanım sınaması, hataların değerlendirilmesi
- Ertelenen ölçümler: etiketçi, öğrenci, A16'nın ayrı doğrulama kişileri
- Yapay veri deposunun tamamlanması
