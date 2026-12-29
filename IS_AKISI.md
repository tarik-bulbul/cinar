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
Kural 4: ağın **kendi** tahmini kendi etiketi olamaz. Etiketçiler öğrenciden bağımsız kaynaklardır, yumuşak etiketleri yalnız öğrenciyi eğitir; sınamaya, kapıya, Karne'ye ve Kurul'a girmez. Kapıyı yalnız kullanıcının yanıtı açar.

## 3. İş paketleri

Her ajan yalnız kendi dosyalarını değiştirir. Ortak sözleşme: `cekirdek/Duyu.kt`. `Merkez.kt` ve arayüzü yalnız ana oturum değiştirir.

| No | İş | Model, efor | Dosyalar | Durum |
|---|---|---|---|---|
| P0 | Kodu toparla, derle, sına, gönder | ana oturum | hepsi | bitti: `92aa958`, sınamalar 114 + 77 + 34 geçti |
| P1 | Web araştırması | hafif, orta | yalnız not | bitti, sonuç §4 |
| P2 | **Algı:** 52 ifadeden seçme, el noktaları, VIDEO kipinde vücut, nesneler, gövde ekseninde iskelet, kare hızında kırpma, görüntü omurgası | güçlü, yüksek | `Algilayici.kt`, `OlcumServisi.kt`, `DuyuKurucu.kt`, `app/build.gradle.kts` | sürüyor |
| P3 | **Etiketçi:** oylar, etiket modeli, bölüm etiketi, uç havuzu, eksik davranışı bulma | güçlü, yüksek | `Etiketci.kt`, `EtiketModeli.kt`, `UcHavuzu.kt`, `araclar/etiketsinama` | sürüyor |
| P4 | **Öğrenci:** donuk omurga üstünde düzenli baş; yanında TensorFlow'da kurulan, eğitim imzaları LiteRT ile cihazda çalışan küçük dikkat ağı; öz denetim, açı artırması, türev sınaması | güçlü, yüksek | `Ogrenci.kt`, `OgrenciAgi.kt`, `araclar/ogrenciagi`, `araclar/ogrencisinama` | sürüyor |
| P5 | Merkez'e bağlama, serbest eğitimin sürekli etiketlemesi, özel yönerge, arayüz | ana oturum | `Merkez.kt`, `Yonerge.kt`, `Serbest.kt`, arayüz | P2-P4'ten sonra |
| P6 | Sadeleştirme: yanlılık yalnız bir yerde düzeltilsin, katkısı olmayan katman sussun | güçlü, yüksek | `Kurul.kt`, `Karne.kt` | P5'ten sonra |
| P7 | Var olan yapay veriyle hızlandırılmış kullanım sınaması, hata raporu | hafif, düşük | kod değiştirmez | sürüyor |
| P8 | Raporu değerlendirme, hata çözüm planı ve düzeltmeler | güçlü, yüksek | rapora göre | P7'den sonra |

Yapay veride görüntü yoktur: P2'nin gerçek başarısı ancak tablette görülür. Uç havuzunun etkisi yapay veriyle ölçülmez (kullanıcının isteği). Kodun son mantık değerlendirmesi kullanıcı söyleyince yapılır.

## 4. Araştırmanın sonucu (P1)

Makale sayılarının çoğu arama özetinden okundu, bu uygulamaya özgü kazanç sayısı bulunamadı.

| Bulgu | Karar |
|---|---|
| Bir yanıtı benzer bölümün tamamına yaymak ek maliyetsizdir; etkin örnek sayısı satır değil bölümdür | P3'te |
| Birkaç etiketçi, güveni az sayıda altın yanıtla ayarlanır | P3'te |
| Yüz ağının 52 ifadesi pakette hazır; el ağı 7,8 MB; MobileNetV3-small omurgası 4,1 MB | P2'de |
| Kırpma için en az 15 kare/sn gerekir | P2'de |
| Sıfır atışlı görüntü-metin modelleri (CLIP türü) bağlılık kestiriminde zayıf (κ ≤ 0,10) | Kullanılmıyor |
| ONNX Runtime'ın cihazda eğitimi kaldırıldı, ExecuTorch'unki deneysel, TFLite flex 68 MB ve eski | Yalnız yerleşik işlemlerle LiteRT eğitim imzası deneniyor (P4) |
