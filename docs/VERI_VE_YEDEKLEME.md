# Yerel veri, yedekleme ve puan akışı

## Kayıt konumu

Android'de `Native.getState()` ve `Native.saveState(json)` köprüsü kullanılır. `MainActivity`, uygulamanın özel dosya alanındaki `progress.json` dosyasına Android `AtomicFile` ile yazar. Yazma başarısızsa tamamlanmamış kayıt geri alınır. Native köprü olmadığında tarayıcıda `localStorage` ve `organik-atolye.v1` anahtarı kullanılır.

Sunucu, hesap veya uzaktan eşitleme yoktur. Tarayıcı önizlemesindeki kayıtlar Android uygulamasının kayıt alanından ayrıdır. Kaynak arşivinde kullanıcıya ait ilerleme/yedek verisi yoktur.

## Ana durum alanları

| Alan | İçerik |
| --- | --- |
| `version` | Kayıt şeması; mevcut değer `1` |
| `nomenclatureVersion` | Adlandırma uyumluluk işareti; varsayılan durumdaki değer `2` |
| `settings` | Zorluk, ana zincir üst sınırı, konular ve çizim görünümü |
| `stats` | Puan, toplam/doğru cevap, seri, en iyi seri, üretilen soru ve tekrar sayıları |
| `mistakes` | Yapı anahtarına göre yanlış/bilmiyorum kayıtları ve tekrar tarihleri |
| `recent`, `lastTopics` | Yakın yapı ve konu geçmişi |
| `current` | Son soru, yazılan cevap, yardım bayrakları, sonuç ve kazanılan puan |
| `functional` | Ayrı grup oyununun durumu, puanları ve yanlışları |

Öğretici örnek oluşturucunun geçici seçimi ve son yapısı ana oyun yedeğine yazılmaz. İki oyun tek yedekte taşınır; puanları ve yanlış listeleri birbirinden ayrıdır.

## Yedek içe/dışa aktarma

Android tarafında sistem dosya seçicisi kullanılır: dışa aktarmada `ACTION_CREATE_DOCUMENT`, içe aktarmada `ACTION_OPEN_DOCUMENT`. Geniş depolama izni istenmez. JSON dosyasına `exportedAt` zaman bilgisi eklenir. Tarayıcıda dışa aktarma Blob indirmesiyle, içe aktarma dosya girdisiyle yapılır.

İçe aktarım mevcut durumu değiştirmeden önce doğrulanır ve kullanıcıya onay sorar. Boyut sınırı 8 MiB'dir. `safeState(...)`, şema, konu, istatistik, yapı ve kayıt alanlarını denetler; grup oyunu için `FunctionalGame.sanitize(...)` çağrılır. Saklanan moleküllerin adları ve yapı anahtarları motorla yeniden hesaplanır. Sınırlı metin alanları ve geçmiş pencereleri uygulanır.

Bu kaynak paketleme işleminde şema veya yedek biçimi değiştirilmemiştir.

## Adlandırma puanlarının hesabı

Puan hesabının aslı `app.js` içindeki `namingPoints(...)` işlevidir:

| Durum | Doğru cevap ödülü |
| --- | ---: |
| Temel/karma, yardım kullanılmadı | 10 |
| İleri, yardım kullanılmadı | 15 |
| Numara yardımı kullanıldı | 5 |
| Yalnız grup yardımı, temel/karma | 7 |
| Yalnız grup yardımı, ileri | 12 |
| İki yardım birlikte | 2 |
| Normal tekrar | 4 |
| Grup yardımlı tekrar | 1 |
| Aynı gün ödülü alınmış tekrar | 0 |
| Yanlış veya bilmiyorum | 0 |

Grup yardımı toplam puandan peşin kesilmez; o sorunun doğru cevap ödülünü bir kez 3 azaltır. Cevap verildikten sonra açılan yardım ücretsizdir. Yanıtlanmış sorunun tekrar gönderilmesi ek puan kazandırmaz. Grup oyununun puanı ayrı yönetilir; adlandırmadaki grup yardımı onu etkilemez.

## Yanlışlar ve tekrar

Yanlış/bilmiyorum kaydı yaklaşık 20 dakika sonra hazır olur. Aynı yapı farklı günlerde iki kez doğru hatırlandığında öğrenilmiş sayılır. Tekrar ödülü aynı yapı için günde en fazla bir kez verilir. Tarih anahtarları cihazın yerel gününe dayanır. Yeni bir yanlış, o yapıdaki başarılı tekrar ilerlemesini sıfırlar.

## Uygulama güncellemesi

Aynı paket kimliği ve özgün imza ile mevcut kurulumun üzerine yapılan güncelleme uygulamanın özel veri alanını korur. Uygulamayı kaldırmak bu alandaki ilerlemeyi silebilir. Ayarlar ekranındaki JSON yedeği farklı bir kurulum veya cihaza taşıma yoludur. APK imzası ve paket kimliği için `DERLEME.md` belgesine bakılabilir.
