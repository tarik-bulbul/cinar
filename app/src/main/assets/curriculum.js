window.CURRICULUM = {
  title: 'Organik Kimya Çalışmaları',
  intro: 'Adlandırma ve yapı okuma çalışmaları.',
  limits:
    'Düz ana zincir en çok 10 karbonludur. Dallar toplam karbon sayısını artırabilir. Naftalin ve bifenil aromatik tanıma çalışmalarına dahildir. R/S stereokimyası ve ileri heterohalka adlandırması üretilmez. Cis/trans soruları, her çift bağ karbonunda bir H bulunan basit alkenlerle sınırlıdır.',
  note: 'Adlandırma ve fonksiyonel grup oyunları ayrı puan ve yanlış kayıtları tutar. Tepkime, fiziksel özellik, hibritleşme ve hesaplama çalışmaları bu oyunların dışında kalır. Açil halojenür grup çalışmalarında ve bileşik örneklerinde bulunur; amid bu kapsamda yer almaz.',
  rules: [
    {
      title: '1. Önce ana fonksiyonel grubu bul',
      text: 'Bu kapsamdaki son ek önceliği: karboksilik asit > ester > aldehit > keton > alkol > amin. Daha düşük öncelikteki gruplar hidroksi-, amino- veya okso- gibi ön ek olur. Halojen, nitro ve alkoksi grupları ön ekle yazılır.',
      example: 'HO–CH₂–CH₂–CHO → 3-hidroksipropanal. Son ek -al; OH, hidroksi ön ekidir.'
    },
    {
      title: '2. Ana iskeleti seç',
      text: 'Son ekle adlandırılan grupları kapsayan uygun ana zinciri seç; basit dallanmış alkanlarda en uzun kesintisiz karbon yolunu kullan. Kağıtta yatay duran çizgi her zaman ana zincir değildir. Çoklu bağların yerlerini ayrıca belirle.',
      example: 'CH₃–CH(CH₃)–CH₂–CH₃ → 2-metilbütan; 1-metilpropan adıyla zinciri gereksiz kısaltma.'
    },
    {
      title: '3. En küçük lokant dizisini seç',
      text: 'Lokant, atom veya grubun yer numarasıdır. Numara dizilerini küçükten büyüğe sırala; ilk farklı yerde küçük olanı seç. Lokant toplamlarını karşılaştırma. Halka için mümkün başlangıçlar ve iki yön karşılaştırılır.',
      example: '2,2,4 dizisi 2,3,3 dizisinden önce gelir: ilk fark ikinci sayıda, 2 < 3.'
    },
    {
      title: '4. Numaralandırma önceliği',
      text: 'Önce son ekle adlandırılan ana grup, sonra çoklu bağlar, sonra ön ekle adlandırılan gruplar küçük numara alır. Çift ve üçlü bağ lokantlarında eşitlik kalırsa çift bağ düşük numarayı alır. Diğer eşitliklerde adın alfabetik sırasına bakılır.',
      example: 'CH₂=CH–CH₂–CH₂OH → büt-3-en-1-ol; numaralandırma OH tarafından başlar.'
    },
    {
      title: '5. Dalları alfabetik sırala',
      text: 'Sıralamada ön eklerin uluslararası adlarını Latin A–Z sırasıyla karşılaştır: kloro = chloro, etil = ethyl, floro = fluoro, metil = methyl, fenil = phenyl. Türkçe yazılışa veya cihaz diline göre sıralama yapma. Basit grupların di-, tri-, tetra- çarpanları sıralamaya katılmaz. Bileşik bir dalın kendi adındaki di/tri ise adın parçasıdır. Harfler aynıysa dalın iç lokantları sayısal karşılaştırılır. Aynı kural numaralandırmada son eşitliği de çözer. Tek karbonlu dalda iç lokant yazılmaz: 2-(bromometil), 2-(1-bromometil) değil.',
      example:
        '1-kloro-4-etilbenzen: chloro, ethyl’den önce gelir. 3-etil-2,4-dimetilhekzan: ethyl, methyl’den önce gelir; di sayılmaz.'
    },
    {
      title: '6. Son eki yapıyla eşleştir',
      table: [
        ['Yapı / sınıf', 'Adlandırma', 'Örnek'],
        ['C–C / alkan', '-an', 'pentan'],
        ['C=C / alken', '-en', 'pent-2-en (2-penten)'],
        ['C≡C / alkin', '-in', 'pent-2-in (2-pentin)'],
        ['C–OH / alkol', '-ol, -diol, -triol', 'bütan-2-ol (2-bütanol)'],
        ['–CHO / aldehit', '-al, -dial', 'bütanal'],
        ['–C(=O)– / keton', '-on, -dion', 'pentan-2-on (2-pentanon)'],
        ['–COOH / asit', '-oik asit, -dioik asit', 'bütanoik asit'],
        ['–NH₂ / amin', '-amin; amino- ön eki', 'propan-1-amin; 2-aminopropanoik asit']
      ]
    },
    {
      title: '7. Eteri alkolden ayır',
      text: 'Alkolün OH oksijeni bir H taşır. Eterin oksijeni iki karbon bölümüne bağlıdır: C–O–C. Basit eterler alkoksi + ana iskelet biçiminde adlandırılır; uygun “etil metil eter” gibi sınıf adları da kullanılabilir.',
      example: 'CH₃–O–CH₂–CH₃ → metoksietan / etil metil eter. CH₃–CH₂–OH → etanol.'
    },
    {
      title: '8. Esteri iki taraftan oku',
      text: 'C(=O)–O–C grubunu bul. Önce oksijene bağlı alkol tarafının alkil adını, sonra asit tarafının -oat adını yaz. Karbonil karbonu asit tarafının karbon sayısına dahildir. Ester ile eter aynı grup değildir.',
      example: 'CH₃–C(=O)–O–CH₂–CH₃ → etil etanoat (etil asetat).'
    },
    {
      title: '9. Aromatik halkayı numaralandır',
      text: 'Benzen halkasındaki iki grup için 1,2 = orto; 1,3 = meta; 1,4 = para. Fenol, anilin, benzaldehit ve benzoik asitte ana grubun bağlı olduğu karbon 1 olur. Diğer ön ekler lokant ve alfabetik kurallarla yerleştirilir.',
      example:
        'Halkada OH ve komşu CH₃ → 2-metilfenol / o-metilfenol. CH₂OH halkaya bağlıysa fenilmetanol (benzil alkol).'
    },
    {
      title: '10. Çoklu bağ ve cis/trans',
      text: 'İki çift bağ için dien, üç çift bağ için trien; iki üçlü bağ için diin yazılır. Basit iç alkenlerde iki karbon zinciri aynı taraftaysa cis, karşı taraftaysa trans olur. Geometrisi belirtilmeyen çizimlerden cis/trans sonucu çıkarılmaz.',
      example: 'CH₂=CH–CH=CH₂ → büta-1,3-dien (1,3-bütadien). Cis/trans sorularında geometri açık çizilir.'
    },
    {
      title: '11. Çizgi–bağ formülünü oku',
      text: 'Etiketsiz uç ve köşeler bir karbon atomudur. Karbona bağlı H genelde yazılmaz; karbonun dört bağını tamamlayacak kadar H vardır. O, N ve halojen etiketleri görünür. Aromatik çember delokalizasyonu gösterir.',
      example:
        'Tek bağ = bir σ; çift bağ = bir σ + bir π; üçlü bağ = bir σ + iki π. Bu bilgi yapı okuma sorularında kullanılır.'
    },
    {
      title: '12. Yazım ve yaygın adlar',
      text: 'Harf grupları ile sayılar arasına tire, ardışık lokantlar arasına virgül gelir. Esterin alkil ve asit tarafı ayrı kelimedir. Sorular IUPAC adını ister; bilinen yaygın adlar her soruda ayrı bilgi olarak gösterilir. IUPAC’ın koruduğu benzen, fenol ve naftalin gibi adlar da geçerli IUPAC adlarıdır. Oyunda büyük/küçük harf, boşluk, tire, parantez, virgül ve küçük harf hataları tolere edilir; hatalı yazım başka bir gerçek ada denk geliyorsa kabul edilmez; yanlış karbon sayısı veya lokant düzeltilmiş sayılmaz.',
      example: 'bütan-2-ol ile 2-bütanol eşdeğerdir. 1-bütanol farklı bir yapıyı adlandırır.'
    }
  ],
  roots: [
    ['1', 'metan'],
    ['2', 'etan'],
    ['3', 'propan'],
    ['4', 'bütan'],
    ['5', 'pentan'],
    ['6', 'hekzan'],
    ['7', 'heptan'],
    ['8', 'oktan'],
    ['9', 'nonan'],
    ['10', 'dekan']
  ]
};
