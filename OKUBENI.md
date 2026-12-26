# Çınar

Masada kaldığın süreyi sayar. Sen oturdukça ağacın büyür.

Yapay zekâ tablette çalışır. Görüntü kaydedilmez. Hiçbir yere gönderilmez.

## 1. yol: GitHub Pages (önerilen)

1. `cinar.zip` dosyasını tablette aç. İçinden `cinar` klasörü çıkar.
2. Chrome'da github.com adresine gir. Hesabınla oturum aç.
3. **New repository** seç. Adına `cinar` yaz. **Public** seçili olsun. **Create repository** de.
4. **uploading an existing file** bağlantısına dokun.
5. `cinar` klasörünün içindeki dosyaların hepsini seç. Zip'i değil, dosyaları seç. **Commit changes** de.
6. **Settings**, sonra **Pages** bölümüne gir.
7. **Source** için **Deploy from a branch** seç. Dal olarak **main**, klasör olarak **/(root)** seç. **Save** de.
8. Birkaç dakika bekle. En fazla 10 dakika sürebilir.
9. `https://KULLANICIADIN.github.io/cinar/` adresini aç.
10. **Başlat**'a dokun. Kamera izni ver.
11. Chrome menüsünden **Ana ekrana ekle** seç.

Ücretsiz hesapta depo herkese açık olmak zorundadır. Başkası sadece program kodunu görebilir. Sürelerin ve görüntün tablette kalır.

## 2. yol: Termux

1. Termux'u kur ve aç.
2. `termux-setup-storage` yaz. Depolama izni ver.
3. `cinar` klasörü İndirilenler'deyse şunu yaz:

```
cp -r ~/storage/downloads/cinar ~/
bash ~/cinar/baslat.sh
```

4. Chrome'da `http://localhost:8080` açılır. **Başlat**'a dokun.

Sayım boyunca Termux'u kapatma.

İki yolun kayıtları ayrı durur. Birinden ötekine geçerken Ayarlar'dan **Yedek indir**, yeni adreste **Yedek yükle** seç.

## Günlük kullanım

- Tableti yatay koy. Ön kamera seni görsün. Omuzların ve başın karede olsun.
- Bölünmüş ekranda Çınar'ın penceresi açık kalmalı. Başka uygulama tam ekran olursa kamera kapanır. O süre sayılmaz.
- Kamera sürekli çalışır. Uzun kullanımda tableti şarja tak.
- Küçük kamera görüntüsünü üstteki kamera simgesiyle gizleyebilirsin. Sayım sürer. Pil de daha az harcanır.

## Süre nasıl hesaplanır?

- Karede insan varsa süre masaya yazılır.
- 1 dakikadan kısa ayrılık oturuşu bölmez.
- 1 dakikadan uzun ayrılık, kalktığın andan başlayarak dışarıya yazılır.
- Kamera göremediyse o süre hiçbir yere yazılmaz.
- 2 saat dönmezsen program kendini durdurur.

Bu sürelerin hepsi Ayarlar'dan değişir.

## Seni yanlış görürse

| Durum | Çözüm |
|---|---|
| Masadasın ama görmüyor | Ayarlar: hassasiyeti **Yüksek** yap. Işığı aç. |
| Boş sandalyeyi insan sanıyor | Ayarlar: hassasiyeti **Düşük** yap. |
| Arkadan geçeni sayıyor | Ayarlar: uzaklığı **Yakın** yap. |
| Uzaktasın, görmüyor | Ayarlar: uzaklığı **Uzak** yap. |

Yüz tanıma yoktur. Masana başka biri oturursa onu da sayar.

## Deneme modu

Adresin sonuna `?deneme` ekle. Kamera açılmaz. Zaman hızlı akar. Ağacın büyümesini birkaç saniyede izlersin. Gerçek kayıtların etkilenmez.

## Dosyalar

| Dosya | İşi |
|---|---|
| `index.html`, `stil.css` | Ekran |
| `uygulama.js` | Her şeyi birleştirir |
| `takip.js` | Süre hesabı |
| `kamera.js` | Kamera ve yapay zekâ |
| `agac.js` | Ağaç çizimi |
| `mesajlar.js` | Bütün mesajlar. Buradan değiştirebilirsin. |
| `depo.js` | Kayıt, CSV, yedek |
| `sw.js` | İnternetsiz çalışma. Dosya değiştirirsen `SURUM` sayısını artır. |
| `baslat.sh` | Termux başlatıcısı |

Kullanılan parçalar: MediaPipe Tasks Vision 1.5.0, EfficientDet-Lite0 modeli, National Park yazı tipi (SIL OFL).
