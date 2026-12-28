# Organik Atölye 1.7 · 28 Aralık 2026

1.6 üzerine kurulur. Üretim kuralları (konular, zorluk, en çok 10 C, dal ve grup sayıları), puanlar, kayıtlar ve Bileşik oluştur bölümü korunur. Aynı rastgele tohumla 1.6 ve 1.7 aynı molekülleri üretir.

**Adlandırma**
- Tek karbonlu dalda ve metan iskeletinde gereksiz 1 yazılmaz: 2-(bromometil), diklorometan, klorometanol.
- Sayı taşımayan bileşik dallar da paranteze alınır; tekrarında bis/tris kullanılır: 3,3-bis(klorometil)pentan.
- Ek grup varken gerekli 1 yazılır: 2-kloroetan-1-ol, 3-kloroprop-1-en, 2-metilsiklohekzan-1-karboksilik asit.
- Tek çift + iki üçlü bağda gereksiz "a" kalktı: hekz-1-en-3,5-diin.
- Eşit uzunluktaki zincirlerde bütün adaylar karşılaştırılır: 2-(1-hidroksietil)-3-metilbütanal.
- Eterde ana zincir bütün molekülden seçilir: 1-(bütan-2-iloksi)bütan. Önceki ad da kabul edilir.

**Cevap okuma (`answers.js`)**
- Tire, boşluk, parantez ve virgül önemsizdir; "2 2 dimetil" yazılabilir.
- Küçük harf hataları hoş görülür. Yazılan şey başka bir gerçek ada denk gelebiliyorsa (etil/metil, an/en/in) kabul edilmez. Sayılar tam olmalıdır.
- Yalnız ön ek sırası farklıysa bu ayrıca açıklanır. Eksik konum numarası açıklaması sürer.
- 2-hidroksipropandioik asit için "laktik asit" artık kabul edilmez.
- 1.6'nın gösterdiği, aynı yapıyı anlatan eski adlar kabul edilmeyi sürdürür.

**Arayüz:** Tasarım aynıdır; slogan metinleri kaldırıldı, ekran başlıkları sadeleşti.

**Kod:** Cevap okuma ayrı modüle alındı, JavaScript ve CSS dosyaları okunur biçimde düzenlendi (`.prettierrc`).

**Bilinen sınır:** Yalnız Bileşik oluştur bölümünde, son ekli grubu olmayan zincire bağlı benzende zincir ana iskelet alınır (2-metil-7-fenilnonan). Güncel IUPAC tercihli adında ana iskelet halkadır.
