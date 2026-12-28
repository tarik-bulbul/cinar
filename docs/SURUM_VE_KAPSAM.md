# Sürüm ve kapsam bilgisi

Güncel sürüm **Organik Atölye 1.7**, Android sürüm kodu **8** (değişiklikler: `GUNCELLEME_1.7.md`). Aşağıdaki bilgiler 1.6 paketini anlatır: Android sürüm kodu **7**, paket kimliği **org.organikatolye.offline** içindir. Paket 19 Ekim 2026 tarihinde son kaydedilmiş kaynaklardan hazırlanmıştır. Yeni bir uygulama sürümü oluşturulmamıştır.

## Korunan içerik

Özgün 57 dosyanın tümü değiştirilmeden korunur: uygulama kaynakları, Android yapılandırması, derleme betiği, imza dosyası, testler, referans veriler, README, 1.1–1.6 güncelleme notları ve mevcut doğrulama raporu. Ek teknik belgeler uygulama varlıklarının dışındadır.

`GUNCELLEME_1.1.md`–`GUNCELLEME_1.6.md` geçmiş değişiklikleri anlatır. Güncel durum için `README.md`, mevcut kod ve `DOGRULAMA.json` birlikte değerlendirilmelidir; eski sürüm notları güncel davranışın tek başına tanımı değildir.

## Mevcut çalışma kapsamı

Adlandırma motoru alkan, alken, alkin/en-in, karbon halkaları, aromatikler, halojenli bileşikler, alkol, eter, aldehit, keton, karboksilik asit, ester, amino ve nitro konularını kapsar. Ayrıntılı alt aileler README'de yer alır.

Fonksiyonel grup oyunu 13 sınıf kullanır: alken, alkin, aren, halojen, alkol, eter, aldehit, keton, karboksilik asit, ester, amin, nitro ve açil halojenür. Öğretici üretimde 10 isteğe bağlı ana sınıf ile bağımsız halojen/ikili bağ/üçlü bağ seçimleri bulunur. Konu ve yapı sınırları korunur; amid üretimi, R/S veya genel ileri heterohalka adlandırması eklenmemiştir. Desteklenen cis/trans örnekleri basit alkenlerle sınırlıdır.

## Doğrulama raporunu okuma

`DOGRULAMA.json` 1.6 sürümünde çalıştırılan referans, üretim, alternatif ad, lokant, UI ve tarayıcı denetimlerini kaydeder. Önceki 1.5 sürümündeki bağımsız yapısal denetimler `previousIndependentStructureValidation` alanında ayrı tutulur; `rerunForThisRelease` değeri `false` olarak korunmuştur. Bu kayıtlar yeni çalıştırılmış gibi sunulmaz.

Fiziksel Android cihazı veya Android emülatöründe kurulum/çalıştırma testi yapılmış değildir. Tarayıcı testleri, APK imza doğrulaması ve gömülü varlık karşılaştırması bu testlerin yerine geçtiği iddiasını taşımaz. Rapor, olası bütün molekül ve adlandırma biçimlerinin matematiksel ispatı değildir.

## Arşiv hazırlanırken yapılan denetimler

1. Son kaydedilmiş kaynak ZIP'i ve 1.6 APK'sı esas alındı.
2. Kaynakların tümü değiştirilmeden aktarıldı; her biri özgün içerikle karşılaştırıldı.
3. Uygulamanın 10 web varlığı, mevcut APK içindeki dosyalarla karşılaştırıldı.
4. Sürüm adı/kodu, paket kimliği ve özgün imza dosyasının korunması denetlendi.
5. Dosya SHA-256 listesi üretildi; ZIP girdilerinin yolu, tekilliği ve CRC bütünlüğü kontrol edildi.

Makine tarafından okunabilir sonuç `docs/PAKET_DOGRULAMA.json` içindedir. Bu paketleme denetimi uygulama kodunu çalıştırmaz veya değiştirmez.
