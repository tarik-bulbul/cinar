# Yapay veri deposu

Çınar'ın yöntemlerini sınamak için küçük, tohumdan kurulan yapay veri. APK'ya girmez. **Gerçek kayıt yoktur: buradan çıkan hiçbir sayı gerçek başarı değildir.**

## Durum: taslak, dondurulmadı

| Bölüm | Kişi | Durum |
|---|---|---|
| Eleme | 6 | üretildi, SHA-256 bildirimde (11,7 MB, 5,4 sn) |
| Doğrulama | 12 | **üretilmedi** (tohumları `tohumlar.tsv` içinde) |
| Kilitli | 12 | **üretilmedi**, hiç açılmadı (tohumları `tohumlar.tsv` içinde) |

Kalite sınavı yalnız Eleme'de bir kez koştu ve **bütünüyle geçmedi** (aşağıda). İş kullanıcının isteğiyle burada bırakıldı. Eleme sonuçları karşılaştırma içindir; kesin karar için ayrılmış kişiler daha yoktur.

## Kullanım

```
export CINAR_DEPO=/klasör
gradle run --args="kur eleme"    # üretir, bildirimle karşılaştırır
gradle run --args="denetle"      # diskteki dosyaları bildirimle karşılaştırır
gradle run --args="sinav eleme"  # kalite sınavı
gradle run --args="ornek"
```
`kur yaz` bildirimi yeniler: yalnız yeni sürümde ve gerekçeyle. SHA-256 sıkıştırılmamış içeriktendir.

Başka araçtan: `setSrcDirs`'e `"../veri/src"`, `include`'a `"Veri*.kt"`, çalıştırırken `-Ddepo=<klasör>`.

```kotlin
for (k in Depo.kisiler(Bolum.ELEME)) {
    k.serbest                       // 3 açı, birer saat, sabit örnek istek sırası: kayit, bolumler, sorular, veri(), yanitVerisi()
    k.ileriAkis(); k.hareketKayitlari(); k.agKayitlari()
    k.gunler.forEach { g -> g.yanitlar.forEach { it.anilar(); it.dizi(g.baz); it.yanit } }  // 14 gün, günde 3 rastgele, 2 seçilmiş yanıt, 2 etiketsiz
    k.ekEtiketsiz(k.gunler[0], 10)  // aynı günden daha çok etiketsiz pencere (derlendi, ayrıca sınanmadı)
    k.sinama                        // görülmemiş 3 gün ve görülmemiş açı (4), 30'ar dakika
    k.denetim(Denetim.YANLIS_UYUM)  // RASTGELE, AZ_DAGILMA
    val c = k.canli(aci = 1); c.iste(20); c.satir(); c.iste(null); c.gorduMu(); c.neYapiyordun(b, s)
}
```
- **Serbest eğitimin asıl biçimi `canli`dır:** akış istendikçe üretilir, isteklerin sırası ne olursa olsun kişinin huyu, günü ve açısı aynıdır. Dosyadaki saatler tek bir örnek sıradır, `SerbestAkisi`'nin düzeni değildir. Canlı akış bildirimle denetlenmez.
- `gercek`, `tur`, `isaret`, `uyum` ve `insan` yalnız ölçüm içindir, yönteme verilmez.
- Kilitli bölüm yalnız `Depo.kilitli(kim, aday)` ile, son sınamada açılır; her açılış depodaki `KILITLI_GUNLUK.tsv`'ye yazılır. Engel yalnız yükleyicidedir.
- "Seçilmiş" anlar bir modelin kararsızlığından değil, geçişlerden ve ara hâllerden seçilir.

## Kalite sınavı (Eleme, 6 kişi; eski: seyirsinama/YapayKisi, 12 kişi)

Uygulamanın üç modeli kullanılmadı.

| Sınama | Eski | Yeni | Sonuç |
|---|---|---|---|
| a) kırpma/dk: okuma, öteki odak, dağılma | yok | 9,8 / 12,2 / 14,6 | okuma ortalaması kaynaktaki 4,5'in üstünde, kişiler arası aralık 7-15 |
| a) sabitleme ms: okuma, dağılma, donuk bakış | yok | 224 / 520 / 1082 | uygun |
| a) en hızlı baş dönüşü, derece/sn | yok | 34 (24-62) | **düşük**, baş gerçekte daha hızlı dönebilir |
| b) bakış eksik, ortalama boşluk (satır) | 1,05 (rastgele) | 9,2 | kümeli |
| b) baş-gövde, yakınlık-öne eğilme bağıntısı | 0,00 / 0,00 | 0,50 / 0,49 | uygun |
| b) baş yatay-yüzün yeri bağıntısı | 0,00 | 0,11 | zayıf |
| b) yüzün yeri, gövde, bilek özilintisi (0,2 sn) | 0,00 / 0,00 / 0,00 | 0,98 / 0,81 / 0,49 | uygun |
| c) tek ölçü, dengeli doğruluk | 79,1 (64-93) | 73,4 (61-81) | hedefte |
| c) sade doğrusal, dengeli doğruluk | 94,3 (86-100) | 82,5 (70-91) | **kolay kişiler hedefin (60-85) üstünde**: kolay 90,5, orta 83,7, zor 73,2 |
| c) gösteriyle eğitilen doğrusalın doğal günde ayırması (az / orta / çok fark) | yok | 84,7 / 72,3 / 67,4 | gösteri farkı iş görüyor |
| d) eksik veri kalıbı tek başına, dengeli doğruluk | 50,0 | 56,8 (en çok 63,2) | zayıf iz: eğilen başın gözü kaybolur |
| d) hâl sınırındaki sıçrama, ayırma | 86,9 | 49,4 | üretim izi yok |
| d) oturumun dakikası / gün numarası, ayırma | 52,2 / – | 50,8 / 49,3 | iz yok |
| e) önceki 72 sn: yok / sıralı / karışık, ayırma | 98,2 / 97,8 / 97,2 | 87,4 / 87,3 / 86,7 | **geçmedi**: geçmiş, son 24 saniyeye bir şey katmıyor |
| f) bölümler dağılımca benzer mi | | | **koşulmadı** (tek bölüm var) |
| g) aynı komut, aynı SHA | | | **ikinci üretimle koşulmadı**; diskteki 6 dosya bildirimi tutuyor |
| h) çizip gözle bakma | | | **koşulmadı** |

Bu yüzden: uzun geçmişe bakan yöntemin (GRU) sıradan ne kazandığı bu veriyle ölçülemez; kolay kişilerdeki yüksek sayılar yöntemin değil verinin kolaylığıdır.

## Seçimler

Kaynaklar yalnız arama özetlerinden kontrol edildi, makalelerin bütünü okunmadı.

| Seçim | Dayanak |
|---|---|
| Kırpma: dinlenmede 17, okurken 4,5/dk (üretici okumada 7'den başlar) | kaynaklı: [Bentivoglio 1997](https://pubmed.ncbi.nlm.nih.gov/9399231/) |
| Kırpma süresi 0,1-0,45 sn | kaynaklı (genel başvuru): 100-400 ms |
| Okumada sabitleme 200-250 ms, adım yaklaşık 2 derece, geri dönüş %10-15 | kaynaklı: [okumada göz hareketi özetleri](https://pmc.ncbi.nlm.nih.gov/articles/PMC4585246) |
| Dalgın okumada sabitleme uzar | kaynaklı: [Reichle 2010](https://eprints.soton.ac.uk/348426); bulgular tekdüze değildir ([derleme](https://link.springer.com/article/10.3758/s13421-025-01797-8)) |
| 20 derecenin altındaki bakışı çoğunlukla göz yapar | kaynaklı: [özet](https://arxiv.org/pdf/2602.06164) |
| Kişi dalgınlığını her zaman fark etmez | kaynaklı (yön); %12-32 oranı varsayım |
| İstenerek yapılan hareket daha geniştir | kaynaklı, yalnız yüz ifadesinde; bütün bedene ve %15/35/70'e taşınması varsayım |
| Bakış ölçüm hatası yaklaşık 1-2 derece, gözlük parlaması veri kaybettirir | kaynaklı: [web kamerası](https://doaj.org/article/21ad3ac72299486a9497a31f1eb60713), [tablet](https://arxiv.org/pdf/1508.01244); kaybın süresi varsayım |
| Zamanın %20-38'i dağılmayla geçer | kısmen kaynaklı: günlük yaşamda %46,9 ([Killingsworth 2010](https://www.imm.uzh.ch/news/schatzkammer/Science_2010.330.932.pdf)); aralık varsayım |
| Dağılmanın ortancası 50 sn | **varsayım**; laboratuvar kestirimi daha kısadır (ikinci elden 10-20 sn) |
| Hâllerin ayarları, sıraları, sıklığı, günlük kayma, yeni hâlin çıkışı, uç olaylar, ayırt edilemeyen pay (%8-28), %12 görmeme ve %12 geç görme, yanıt yanlışı, açı ve beden ölçüleri | varsayım |

## Sınırlar

- Gerçek kayıtla karşılaştırılmadı; gerçek kişinin gösterisi ile doğal dalması arasındaki fark bilinmiyor.
- Zorluk düzeyleri elle seçildi. Eleme'de 6 kişi vardır, küçük farklar anlamlı sayılmaz.
- Uç davranışlar bir gruba katılabilir mi sorusu bu veriyle yanıtlanamaz.
