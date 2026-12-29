# Öğrenci ağı

Tablette eğitilen küçük dikkat (transformer) ağı. Burada kurulur, `app/src/main/assets/ogrenci.tflite` olarak uygulamaya girer. Bu klasör APK'ya girmez.

| Dosya | İş |
|---|---|
| `ag.py` | Ağ, kayıplar, AdamW ve imzalar. Türevi TensorFlow alır |
| `kur.py` | `.tflite` dosyasını yazar |
| `sinama.py` | Türev, TensorFlow ile `.tflite` eşitliği, kaybın düşmesi, al-koy, yinelenebilirlik, süre |

```
uv venv --python 3.12 /başka/klasör && uv pip install "tensorflow-cpu==2.22.1" "numpy==2.1.*" "ai-edge-litert==2.4.1"
python kur.py && python sinama.py
```

- 61.916 ağırlık, dosya 449 KB. Ağırlıklar dosyada durmaz: başlangıç gürültüsünü uygulama verir (`kur`), eğitilmişi `agirlik_koy` ile koyar.
- Yalnız yerleşik LiteRT işlemleri kullanılır, flex gerekmez. En düşük çalıştırıcı 2.11 (dosyanın kendi bilgisi).
- Dilimleme (`q[:, :4]`) kullanma: türevinin yerleşik karşılığı yok, çevirme durur. `tf.split` kullan.
- `ag.py` içindeki sabitler `cekirdek/Ogrenci.kt` ile aynı olmalıdır. Girişin boyu ya da `YERLESIM` değişirse `OgrenciModeli.SURUM` artar: eski ağırlık yeni ağa konamaz.
- Çalıştırıcı, tabletteki 2.4.2'nin Python karşılığı yayımlanmadığı için 2.4.1 ve 2.5.0'da denendi. Tabletin kendisinde denenmedi.
- Sınamalar yapay sayılarladır, gerçek başarı değildir.
