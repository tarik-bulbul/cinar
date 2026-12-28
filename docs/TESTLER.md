# Test ve doğrulama rehberi

1.7 kontrolleri `tests/v17.test.cjs`, `tests/opsin_export.cjs` ve `tests/opsin_check.py` dosyalarındadır. `DOGRULAMA.json`, 1.6 sürümünün daha önce tamamlanmış kontrollerinin raporudur. Kaynak arşivi hazırlanırken aynı uzun testler yeniden çalıştırılmamış; özgün kaynakların ve APK varlıklarının eşleşmesi ile arşiv bütünlüğü doğrulanmıştır. Paket denetimi `docs/PAKET_DOGRULAMA.json` içindedir.

## Geliştirme ortamı

`package.json`, yalnız testlerde kullanılan `jsdom` 30.1.2 ve `playwright` 1.62.1 sürümlerini tanımlar. Kullanılan jsdom paketi Node `^22.22.2 || ^24.15.0 || >=26.0.0` gerektirir. Paketleme ortamındaki Node sürümü 24.19.0'dır. Bağımlılıklar APK içinde bulunmaz.

```bash
npm install
npm test
```

Mevcut kaynak dağıtımında `package-lock.json` bulunmaz. Üst düzey sürümler sabittir; tüm geçişli bağımlılıkların aynı çözülmesi için bir geliştirme ortamında üretilen kilit dosyası ayrıca yönetilebilir. Bu arşivleme sırasında yeni kilit dosyası veya yeni bağımlılık eklenmemiştir.

## Ana test paketi

`npm test`, aşağıdaki 14 betiği sırayla çalıştırır:

| Betik | Denetlenen davranış |
| --- | --- |
| `chemistry.test.cjs` | Referans adlandırmaları, üretilen grafikler, yapı kimliği ve tekrar akışı |
| `nomenclature.test.cjs` | Uluslararası alfabetik sıra, çokluk ekleri, lokantlar ve yazım toleransı |
| `drawing.test.cjs` | SVG yapısı, atom gösterimi ve desteklenen geometri |
| `ui.test.cjs` | Ana oyun, puan, kayıt, tekrar ve yedek akışları |
| `functional.test.cjs` | 13 sınıfta tam bir gruplu üretim ve grup tespiti |
| `functional-ui.test.cjs` | Ayrı grup oyunu, puan ve adın cevap sonrası açılması |
| `naming-hint.test.cjs` | Adlandırma yardımındaki motifler ve tekrar sayıları |
| `naming-hint-ui.test.cjs` | Grup yardımı kesintisi, numara yardımı ve kalıcılık |
| `retained-prefix.test.cjs` | Desteklenen alternatif ön ekler, yeniden sıralama ve yanlış izomerlerin reddi |
| `retained-prefix-ui.test.cjs` | Alternatif adların arayüzde kabulü ve eski kayıtların açılması |
| `examples.test.cjs` | Seçime göre öğretici üretim, tam motif eşleşmesi ve rastgele akış |
| `examples-ui.test.cjs` | Tek ana sınıf seçimi, bağımsız ek özellikler ve puansız kullanım |
| `locants.test.cjs` | Gereksiz/gerekli konumlar, sayı listeleri, eşdeğerlik ve izomer koruması |
| `locants-ui.test.cjs` | Eksik konum açıklaması, yardım/puan/kayıt akışının korunması |

`fixtures.json` 81 referans yapı içerir. Bu dosya uygulamanın soru kaynağı değildir. `make_fixtures.py`, bu test referanslarını RDKit üzerinden yeniden üretmek içindir; normal test çalıştırmak için mevcut dosyayı yeniden üretmek gerekmez.

## Gerçek tarayıcı testleri

```bash
npx playwright install chromium
npm run test:browser
```

Hazır bir uyumlu Chromium/Chrome çalıştırılabilir dosyası da seçilebilir:

```bash
ORGANIK_BROWSER=/tarayici/tam/yolu npm run test:browser
```

`test:browser`, ana oyun, grup oyunu, adlandırma yardımı, alternatif ön ekler, öğretici örnekler ve konum numaraları için altı tarayıcı betiğini çalıştırır. Telefon/tablet ekran boyutları, yatay taşma, çevrimdışı açılış, sıfır dış ağ isteği, JavaScript hataları, kayıt ve çizimler kontrol edilir. Bu testler Android emülatöründe değil masaüstü tarayıcı motorunda çalışır.

## Bağımsız yapısal doğrulama

Önce `npm test` çalıştırılmalıdır; Python betikleri onun ürettiği JSONL örneklerini okur. Ayrı bir Python ortamı kullanmak uygundur:

```bash
python3 -m venv .venv
source .venv/bin/activate
python3 -m pip install rdkit
python3 tests/rdkit_validate.py
python3 tests/functional_rdkit.py
python3 tests/naming_hint_rdkit.py
python3 tests/examples_rdkit.py
```

| Betik | Girdi |
| --- | --- |
| `rdkit_validate.py` | `generated-samples.jsonl` |
| `functional_rdkit.py` | `functional-samples.jsonl` |
| `naming_hint_rdkit.py` | `hint-samples.jsonl` |
| `examples_rdkit.py` | `example-samples.jsonl` |

Bu kontroller değerliği, formülü, yapı eşleşmesini ve bağımsız SMARTS motiflerini sınar. RDKit kontrolleri tek başına genel IUPAC adlandırmasının doğruluğunu kanıtlamaz.

## Çıktılar ve yeniden çalıştırma

Testlerin varsayılan çıktı klasörü `tests/results/` dizinidir. `ORGANIK_QA_DIR` ile farklı bir konum seçilebilir. Node ve Python aşamalarında aynı konum kullanılmalıdır; mutlak yol tercih edilir. Çıktılar JSON/JSONL raporları ve tarayıcı testlerinde PNG görüntüler içerebilir. Bunlar üretim kaynakları değildir ve bu arşive eklenmemiştir.

## Kayıtlı 1.6 sonuçlarından örnekler

- 81 referans ve 7.800 üretilmiş adlandırma yapısı.
- 4.680 tek gruplu yapı ve uzun süreli üretim oturumları.
- Öğretici üretimde 88 seçim birleşimi, 8.800 seçili ve 500 rastgele yapı.
- Konum numarası denetiminde 360 kontrol; önceki sürümle karşılaştırmada 726 yeni alternatif biçimin çakışma denetimi.
- Çeşitli ekran boyutlarında altı tarayıcı test ailesi; dış ağ isteği ve JavaScript hata kaydı yok.

Ayrıntılı sayılar ve önceki sürümden devralınan sonuçların ayrımı `DOGRULAMA.json` dosyasındadır. Fiziksel Android cihazı ve Android emülatörü testi raporda yapılmamış olarak işaretlidir. Üretim rastlantısal olduğundan sonraki çalıştırmalardaki benzersiz yapı sayısı ve süreler değişebilir.
