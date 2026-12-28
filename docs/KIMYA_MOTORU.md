# Kimya motoru ve cevap denetimi

Bu belge mevcut uygulamanın çalışma biçimini açıklar. Yeni bir adlandırma kuralı veya yeni bileşik sınıfı eklemez. İşlevlerin asıl tanımı ilgili JavaScript dosyalarındadır.

## Molekül veri modeli

Bir molekül ad metni olarak değil, atom/bağ grafiği olarak tutulur:

```javascript
{
  atoms: [{element: 'C', charge: 0}],
  bonds: [], // her bağ: {a: atomIndeksi, b: atomIndeksi, order: 1}
  topic: 'alkane',
  rings: []  // halka girdisi: {ids: [atomIndeksleri], aromatic: false}
}
```

Bu örnekte tek karbonun hidrojeni hesaplanır; açık H atomları gerekmez. Desteklenen ağır atomlar C, N, O, F, Cl, Br ve I'dur. Bağ dereceleri 1, 2, 3; aromatik bağlarda 1.5'tir. Bazı üretilen yapılar kapsamı tanımlayan `special`, `stereo`, `mainCyclic`, `sidePhenyl` gibi ek alanlar taşır. Bu alanlar, kapsam içindeki yapı bilgisinin parçasıdır; yalnız ad veya formül kopyalayarak soru oluşturulmaz.

`validate(m)` atomları, bağ uçlarını, mükerrer bağları, değerliği, toplam yükü ve bağlantıyı denetler. `hydrogens(m, id)` örtük hidrojen sayısını; `formula(m)` molekül formülünü hesaplar. `fingerprint(m)` desteklenen grafik aileleri içinde atom sırasından ve çizim yönünden bağımsız yapı anahtarı oluşturur. Kapsam dışı çok halkalı grafikler için genel bir kimlik garantisi verilmez.

## Üretim ve tekrarların azaltılması

`Chem.generate(topic, settings)` seçilen ailede bir aday grafiği kurar; ana iskelet, dallanma, grup ve doymamışlık koşullarını uygulayıp adını hesaplar. `Chem.next(settings, recent, lastKey)` konu ağırlıkları ve yakın yapı geçmişiyle adayları seçer. Çok dar bir havuz dolarsa geçmiş penceresi gevşetilir. Böylece soru akışı devam eder. Atom, konu ve müfredat sınırları altında benzersiz yapı sayısı sonludur.

Bir soru tipik olarak `molecule`, `key`, `name`, `aliases`, `commonNames`, `chain`, `steps`, `formula`, `topic`, `level` alanlarını içerir. `aliases` kabul edilen eşdeğer yazımları; `commonNames` bilgi olarak gösterilecek bilinen yaygın adları taşır. Üretim çalışma anında `tests/fixtures.json` dosyasını okumaz.

## Adlandırma

`Chem.name(m)` grafiğe göre açık zincir, halka, eter, ester veya kapsam içindeki özel yapı akışını seçer. Ana grup önceliği, ana iskelet adayları, numaralandırma yönü, doymamışlık ve bağlı gruplar bu akış içinde değerlendirilir.

Alfabetik sıralama için görünen Türkçe sözcüklerin Türk alfabesindeki sırası kullanılmaz. `internationalName(...)` ve `prefixCompare(...)`, desteklenen ön ekleri uluslararası karşılıklarına dönüştürür; dış çokluk ekleri ile bileşik ön ek içindeki ifadeler farklı ele alınır. Sayısal eşitlikler sayı olarak karşılaştırılır. Cihazın dil ayarı sıralamayı belirlemez.

Geçerli alternatif ön ek kullanıldığında yalnız son metinde sözcük değiştirilmez: ilgili adlandırma akışı alternatif ön eklerle yeniden çalıştırılır. Bu işlem, alternatif ön ek sırasının numaralandırmaya etkisini de hesaba katar. Desteklenen tersiyer bütil ve izopropil biçimleri ile sistematik karşılıklar bu mekanizmadan yararlanır. Kullanıcının kapsam dışı tuttuğu izobütil ve sekonder bütil gibi ön ekler cevap denetiminde filtrelenir. Yaygın ad bilgisi ayrıca korunur.

## Yazım toleransı ve lokant güvenliği

`Chem.norm(...)` harf büyüklüğü, Türkçe karakterler, boşluklar, tire çeşitleri ve bazı eşdeğer yazımlar için karşılaştırma biçimi üretir. `Chem.answer(q, input)`, bu biçimi sorunun adı ve kabul edilen alternatifleriyle karşılaştırır. **Rakamlar topluca silinmez.** Yanlış bağ veya grup konumunun doğru kabul edilmemesi için konum numaraları korunur.

1.7'de cevap okuma `answers.js` dosyasındadır. Parantez, virgül ve tire karşılaştırılmaz. Bir harf hatası, yazılan metin başka bir gerçek ada denk gelemiyorsa hoş görülür; rakamlar her zaman tam eşleşmelidir.

`Chem.name(...)` önce önceki (1.6) adlandırıcıyı çalıştırır. Onun reddettiği yapı yine reddedilir; böylece üretim kapsamı değişmez. Sonra düzeltilmiş ad hesaplanır.

1.6'da gereksiz lokant alternatifleri ana iskeletin grafiği ve adlandırma birimi dikkate alınarak hesaplanır. Bir konumun çıkarılması gerçekten belirsizliği artırıyorsa çıkarılmış biçim kabul listesine eklenmez. `answerIssue(...)` eksik gerekli konum bloklarını veya tamamlanmamış sayı listelerini saptadığında kullanıcıya açıklama döndürür; yanlış cevabı doğruya çevirmez.

| Örnek | Mevcut kontrolün amacı |
| --- | --- |
| `1-propoksi benzen` / `propoksibenzen` | Tek bağlı benzen için gereksiz 1 ve yazım boşluklarını tolere etmek |
| `metoksi heptan` / `1-metoksiheptan` | Heptan üzerinde farklı bağlanma yerleri mümkün olduğundan gerekli lokantı korumak |
| Uygun bağlamda `sikloheksan-1-il` / `sikloheksanil` | Eşdeğer tek bağlanma konumu biçimlerini kabul etmek |

Bu örnekler tek tek soru bankasına eklenmiş çözümler değildir; algoritmanın regresyon testlerinde kontrol edilen durumlardır.

## Fonksiyonel grup tespiti

`FunctionalChem.detect(m)` atomların yerel komşuluk ve bağ desenlerini tarar. `groupSummary(m)` isim, kısa yapı ve tekrar sayısı üretir. Bir ester içindeki karbonil ve oksijen, bağımsız keton ve eter olarak ayrıca sayılmaz. Karboksilik asit ve açil halojenür gibi birleşik motifler de kendi sınıfı içinde ele alınır. Fenol/alkol ve benzeri bağlamlar adlandırma yardımı için ayrıştırılır.

Grup oyununda `FunctionalChem.generate(...)`, taramada tam bir hedef grup bulunan adayları seçer. `FunctionalChem.answer(...)` o grup için tanımlı cevap eşdeğerlerini kullanır. Adlandırma oyunundaki grup yardımı aynı tespit işlevini çağırır; ayrı bir adlandırma motoru kullanmaz.

## Öğretici seçimli üretim

`ExampleChem.selection(...)`, isteğe bağlı en fazla bir ana sınıf ile bağımsız `halo`, `alkene`, `alkyne` bayraklarını normalleştirir. `matches(...)`, seçilen motiflerin gerçekten oluştuğunu ve seçilmemiş ek motif gelmediğini denetler. `generate(...)` ortak grafik yardımcılarını kullanarak aday kurar, sonra ortak tespit ve adlandırma işlevleriyle kontrol eder.

`ExampleChem.next({random: true}, ...)`, filtrelerden bağımsız rastgele akışı seçer. `examples.js` yalnız bu öğretici örneğin geçici görünüm durumunu tutar; oyun puanlarına veya soru kayıtlarına yazmaz.

## Küçük geliştirici örneği

Proje kökünde Node.js ile adlandırma motorunu arayüz açmadan kullanmak mümkündür:

```javascript
const C = require('./app/src/main/assets/chemistry.js');
const m = C.graph();
C.chain(m, 3);
C.validate(m);
const result = C.name(m);
console.log(result.name, C.formula(m)); // propan C3H8
```

Fonksiyonel veya öğretici motor kullanılacaksa önce `chemistry.js`, sonra `functional-chemistry.js`, ardından gerekirse `examples-chemistry.js` yüklenmelidir. Bu motorlar müfredatla sınırlıdır; rastgele dış kaynaklı herhangi bir organik grafiğin evrensel adlandırıcısı olarak tasarlanmamıştır.
