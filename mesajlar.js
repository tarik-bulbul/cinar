// mesajlar.js: programın bütün sözleri burada. İstediğin gibi değiştirebilirsin.
// Kural: kısa cümle, sıcak dil, suçlama yok.

const HAVUZ = {
  basladi: [
    'Fidanın dikildi. Kolay gelsin.',
    'Hoş geldin. Yerleş, süreyi ben tutarım.',
    'Başladık. Acele yok.',
  ],
  ilk: [            // 0-10 dakika
    'Oturdun ve başladın. En zor kısmı geçtin.',
    'Küçük bir başlangıç yeter.',
    'Fidanın ilk yapraklarını açıyor.',
  ],
  ritim: [          // 10-25 dakika
    'Ritmini buldun.',
    'Adım adım gidiyorsun.',
    'Yeni yapraklar açtı. Senin sayende.',
    'Böyle iyi. Devam.',
  ],
  derin: [          // 25-50 dakika
    'Köklerin tuttu.',
    'Derine indin. Güzel gidiyor.',
    'Ağacın gözle görülür büyüdü.',
    'Sakin sakin ilerliyorsun.',
  ],
  uzun: [           // 50 dakikadan sonra
    'Uzun soluklu gidiyorsun.',
    'Gövden kalınlaştı. Emeğin görünüyor.',
    'Bu oturuş bugüne iyi geldi.',
    'Sabrın meyvesini veriyor.',
  ],
  ayrildi: [
    'İyi molalar. Ağacın seni bekler.',
    'Biraz hava almak iyidir. Burada bir şey kaybolmaz.',
    'Süren kaydedildi. Rahatça dinlen.',
  ],
  molaBitti: [
    'Masan hazır. Hazır olunca gel.',
    'Dönmek istersen beş dakika bile yeter.',
  ],
  dondu: [
    'Tekrar hoş geldin. Kaldığın yerden büyüyor.',
    'Döndün. Ağacın da sevindi.',
    'İyi ki geldin. Devam edelim.',
  ],
  kisaDonus: ['Buradasın. Süren bozulmadı.'],
  duraklatildi: ['Süre durdu. Devam deyince sürer.'],
  durdu: [
    'Bugünlük kaydedildi. Eline sağlık.',
    'Süren kaydedildi. İyi dinlenmeler.',
  ],
  kendiDurdu: ['Uzun süre dönmedin. Pil bitmesin diye durdum.'],
  agac: [
    'Bir ağacın tamamlandı. Korudaki yerini aldı.',
    'Bir ağaç daha büyüttün. Yeni fidan hazır.',
  ],
  gunRekoru: ['Bugünün en uzun oturuşu bu.'],
  rekor: ['Bu, şimdiye kadarki en uzun oturuşun.'],
  bosluk: ['Bir süre göremedim. O süreyi saymadım.'],
  karanlik: ['Ortam karanlık. Bir lamba açarsan seni daha iyi görürüm.'],
};

const sonSecilen = {};

export function sec(tur) {
  const liste = HAVUZ[tur];
  if (!liste) return '';
  if (liste.length === 1) return liste[0];
  let i;
  do { i = Math.floor(Math.random() * liste.length); } while (i === sonSecilen[tur]);
  sonSecilen[tur] = i;
  return liste[i];
}

export function ilerleme(dakika) {
  if (dakika < 10) return sec('ilk');
  if (dakika < 25) return sec('ritim');
  if (dakika < 50) return sec('derin');
  return sec('uzun');
}

// Aralıksız oturuşta kutlanan anlar (dakika).
export const DURAKLAR = [5, 15, 30, 45, 60, 90, 120, 150, 180, 240, 300, 360];

export function durakMesaji(dk) {
  if (dk === 5) return '5 dakika oldu. Isındın.';
  if (dk === 30) return 'Yarım saat oldu. Hiç ara vermeden.';
  if (dk === 60) return '1 saat oldu. Bu büyük iş.';
  if (dk < 60) return `${dk} dakika oldu. Aralıksız.`;
  const sa = Math.floor(dk / 60);
  const kalan = dk % 60;
  return kalan ? `${sa} saat ${kalan} dakika oldu. Aralıksız.` : `${sa} saat oldu. Aralıksız.`;
}

export function molaOnerisi(dk) {
  return `${dk} dakikadır oturuyorsun. Kalkıp esnemek iyi gelir. Ağacın bekler.`;
}
