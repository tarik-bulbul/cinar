# Organik Atölye 1.2 · 6 Ekim 2026

**Fonksiyonel Grup Çalışmaları**, alt menüde **Gruplar** adıyla ayrı bir paneldir. Mevcut adlandırma oyununun üretim motoru, adlandırma kuralları, çizim motoru, soru/cevap akışı, puanlama ve tekrar işleyişi değiştirilmemiştir. `chemistry.js` ve `render.js` önceki sürümle bayt düzeyinde aynıdır. İki oyun arasında geçiş, adlandırma sorusunu ve yazılmakta olan yanıtı korur.

## Grup oyunu

Ekranda tam bir fonksiyonel grup taşıyan bileşik gösterilir. Kullanıcı grubun veya uygun bileşik sınıfının adını yazar. Örneğin alkol/hidroksil, amin/amino ve karboksilik asit/karboksil eşdeğer cevapları kabul edilir. Aldehit ve keton ayrılmalıdır; genel “karbonil” cevabı tek başına yeterli değildir. Harf büyüklüğü, Türkçe karakter, tire ve boşluk toleransı sürer.

Doğru yanıttan sonra grup, kısa açıklaması, bileşiğin IUPAC adı ve bilinen farklı yaygın adları açılır. Yanlış veya “bilmiyorum” yanıtı da bu bilgileri açar ve yalnız **Grup yanlışlarım** bölümüne kayıt oluşturur. İsimler, doğru grup başlığı veya ana zincir numaraları yanıt öncesinde yapının çizimine veya erişilebilirlik etiketlerine konulmaz. Yapıyı büyütme ve yarı açık/çizgi–bağ görünümü vardır.

Grup oyununun puanı, doğruluk serisi, son sorusu, yazılmakta olan cevabı, tekrar aralığı ve yanlışları adlandırma oyunundan ayrıdır. Her iki oyunun verileri tek yedekte korunur. Grup sorusunda temel/karma düzeyde doğru yanıt 10, ileri düzeyde 15 puandır. Yanlış/bilmiyorum 0; aynı gün ödüllendirilmemiş doğru tekrar 4 puandır. İki farklı günde başarılı tekrar öğrenildi sayılır. Aynı cevap ikinci kez puan kazandırmaz.

## Yazılımla üretim ve müfredat

Yeni oyun bir bileşik listesi kullanmaz. `functional-chemistry.js`, mevcut `Chem.generate` işleviyle atom/bağ grafikleri üretir. Konu etiketinden bağımsız ikinci bir tarama, gerçekten bulunan fonksiyonel grupları bağlardan belirler. Tam bir grup bulunmayan aday elenir. Gruplar dengeli seçilir; kanonik grafik kimlikleri yakın tekrarları azaltır. Küçük gruplarda yapı havuzu sonludur; gerektiğinde tekrar penceresi küçülür ve oyun devam eder.

Kitabın 125–128. PDF sayfalarındaki gruplar/sınıflar kullanılır: alken, alkin, aren, alkil halojenür, alkol, eter, aldehit, keton, karboksilik asit, ester, amin, nitro ve açil halojenür. Açil halojenür 126. sayfadaki grup tablosundadır; yeni grup oyununda doymuş, açık zincirli tek asit halojenürleri üretilir. Amid yalnız soru seçeneklerinde geçer; yapı tanıma/adlandırma dizisi bulunmadığı için soru üretimine alınmaz. Ortak asit adlandırıcısı ana zincir/dal/lokant seçimini yapar; -oil halojenür adlandırma kuralı uygulanır. Mevcut adlandırma oyununa yeni bir konu eklenmez.

Ester, karboksil ve açil halojenür birer bütün sayılır; içlerindeki O/N/halojen ayrıca alkol, eter, amin veya alkil halojenür sayılmaz. Aynı grubun iki kez bulunduğu diol/dialdehit gibi yapılar da elenir. Kitabın tanımında çift/üçlü bağ ve aren de sayıldığı için fenol, benzil alkol, aromatik ketonlar veya doymamış alkoller bu tek gruplu oyuna seçilmez. Bunlar mevcut adlandırma oyununda kalır. Doymuş alkan ve karbon halkası tek başına fonksiyonel grup sayılmaz.


## Kontroller ve sınırları

- Mevcut adlandırma oyunu: 81 referans yapı, 32 hedefli adlandırma kontrolü, 7.800 üretilmiş yapı ve 800 soruluk yakın tekrarsız oturum.
- Grup oyunu: her grupta 360, toplam 4.680 üretilmiş yapı; 420 soruluk sürekli oturum; bileşik grup sayımı ve açil türevi referans adları.
- Ayrı RDKit/SMARTS denetimi: 4.680 grup yapısında tam bir grup, doğru grup etiketi, kimyasal değerlik, formül ve yapı kimliği. RDKit bir IUPAC adlandırma doğruluk kanıtı değildir.
- İki oyunda puan, yanlış/bilmiyorum, aynı soruda çift ödül engeli, farklı günlerde tekrar, kapanıp açılma, yedek doğrulama ve eski yedekten geçiş. Grup panelinde eski yedek yükleme ve sıfırlama da kontrol edildi.
- Bağlantı kapalı Chromium: 360×800, 390×844, 768×1024 ve 1024×768 ekranları; cevap düğmesi görünürlüğü, taşma, grup adlarının cevaptan sonra açılması ve adlandırma durumunun korunması. 455 mevcut ve 260 yeni grup çizimi, ayrıca 162 referans çizim kontrolü.
- APK gömülü varlıklarıyla eşleştirilir; imza, paket, sürüm kodu, Android alt sınırı ve internet izninin bulunmaması kontrol edilir.

**Fiziksel Android cihazında veya Android emülatöründe kurulum/çalıştırma testi yapılmadı.** Ayrıntılı sonuçlar `DOGRULAMA.json` dosyasındadır.

## Güncelleme

`Organik_Atolye_1.2.apk` dosyasını mevcut uygulamayı kaldırmadan üzerine kur. Paket kimliği ve imza sertifikası aynıdır; sürüm kodu 3'tür. Eski adlandırma ilerlemesi korunur ve yeni oyun sıfır puanla başlar. Yedek alıp uygulama verisini silmediğin sürece iki oyun da yerel olarak devam eder.

