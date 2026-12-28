# Organik Atölye 1.1 · 6 Ekim 2026

APK, 1.0 sürümünün üzerine kurulabilen bir güncellemedir. Paket kimliği ve imza anahtarı aynıdır; Android sürüm kodu 2'dir. Uygulamayı kaldırmadan yeni APK'yı açıp güncelleyin. Kayıt şeması korunur; eski soruların adları atom ve bağ grafiğinden yeniden hesaplanır. Puan, konu seçimi, yanlış geçmişi ve tekrar bilgisi korunur.

## Adlandırma düzeltmeleri

- Ön ekler, Türkçe yazılışları yerine uluslararası karşılıklarına göre Latin A–Z sırasıyla karşılaştırılır. Örneğin kloro/chloro, etil/ethyl'den; metil/methyl, fenil/phenyl'den önce gelir. Bu karşılaştırma ön eklerin yazılışında, eşit lokantları çözen numaralandırmada, halkalarda ve sınıf adlarında ortak kullanılır. Sonuç cihaz diline bağlı değildir.
- Basit grupların dış di-, tri-, tetra- çarpanları sıralamayı etkilemez. Bileşik dal adının içindeki çarpan korunur. Harfleri aynı olan dalların iç lokantları sayısal karşılaştırılır; 2, 10'dan küçüktür. Karmaşık grupların tekrarında bis/tris ve parantez kullanılır.
- Halkalı alkenlerde tek bir dal olsa bile gerekli dal lokantı korunur: **3-metilsiklopent-1-en**, konum numarası olmadan gösterilmez.
- Dalda bulunan halojen veya başka bir grup artık adlandırmada düşürülmez. Klorlu bir aromatik etere klorsuz bileşiğin sınıf adı verilmez. Keton sınıf adlarında ters alfabetik sıra kabul edilmez.
- Doymamış dialdehit/diasit ve çoklu ketonların eski lokant yerleşimiyle verilen eşdeğer adlarında da grup çokluğu korunur. Aynı karbona bağlı birden fazla OH/NH₂ ayrıca sayılır.
- Benzofenon için sorulan sistematik ad **difenilmetanon**dur; benzofenon, yaygın ad bilgisi olarak verilir. Bifenilin ana adı **1,1′-bifenil** olarak gösterilir. Metanamin/etanamin adlarında gereksiz 1 lokantı kaldırılmıştır; uygun eski yazımlar da kabul edilir.

Örnek: `1-etil-4-klorobenzen` yerine **1-kloro-4-etilbenzen**. `fenil metil eter` yerine **metil fenil eter**.

## Yaygın adlar ve cevap yazımı

Soru başlığı her zaman IUPAC adını ister. Bilinen yaygın veya basit sınıf adı varsa, soru ekranındaki **Yaygın adı** satırında ve cevap açıklamasında gösterilir. Bu bilgi tekrar sorularında ve uygulama yeniden açıldığında da bulunur. Örnekler: aseton, toluen, gliserol, asetaldehit, glisin, metil asetat ve etil alkol. Konum numarası değişen türevlerde ana bileşiğin yaygın adı gelişigüzel atanmaz.

Tire, boşluk, büyük/küçük harf ve Türkçe karakter toleransı sürer. `PROPAN 2 ON` ve `propan-2-on` aynı yanıt sayılır. `propan-1-ol` ile `propan-2-ol` farklı yapılardır. Önceden geçerli eşdeğer ve yaygın cevapların kabulü sürer; yanlış alfabetik sıra veya eksik kimyasal grup eşdeğer sayılmaz.

Benzen, fenol, anilin ve naftalin gibi bazı korunmuş adlar IUPAC tarafından da kullanılır. Yaygın ad ile IUPAC adı her bileşikte birbirini dışlayan iki kategori değildir. Uygulama bilinen adlar tablosunu öğrenme bilgisi için kullanır; sorular hazır bir soru bankasından seçilmez.

## Kontroller

**DOGRULAMA.json** ayrıntıları içerir. 81 bağımsız referans örneği, 32 hedefli adlandırma kontrolü, 7.800 yeni yapının değerliği/formülü ve 800 soruluk yakın tekrarsız oturum geçti. RDKit yalnızca değerlik, formül ve yapı kimliği için bağımsız doğrulayıcıdır; IUPAC adlandırma doğruluğunu tek başına kanıtlamaz.

Önceki sürümün 7.800 grafiği yeni motorla yeniden adlandırılabildi. Eski kayıtların puan ve yanlış geçmişini koruyarak açılması, isteğe bağlı tireler, yaygın ad satırı, doğru/yanlış/bilmiyorum akışları ve yedekleme ayrıca denendi.

Bağlantı kapalı Chromium'da 360×800, 390×844, 768×1024 ve 1024×768 ekranlarında kontroller geçti. APK gömülü varlıklarıyla karşılaştırıldı, v2/v3 imzası ve eski APK ile aynı sertifikayı kullandığı doğrulandı. İnternet izni yoktur. Fiziksel Android cihazında veya Android emülatöründe kurulum/çalıştırma testi yapılmadı.

