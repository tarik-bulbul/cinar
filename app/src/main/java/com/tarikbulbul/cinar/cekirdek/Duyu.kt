package com.tarikbulbul.cinar.cekirdek

/**
 * Algının geniş kaydı: saniyede bir satır. [Akis]'in 20 ölçüsünün yerine geçmez, yanında durur; eski kayıtlar ve modeller değişmez.
 * Bütün sayılar o saniyenin karelerinden özetlenir. Görüntü içermez. Bilinmeyen NaN'dır.
 *
 * SÖZLEŞME: algı katmanı (Algilayici, OlcumServisi) bu satırı üretir, etiketçiler ve öğrenci yalnız bunu okur. Alanların sırası ve
 * anlamı değişirse [SURUM] artar.
 */
object Duyu {
    const val SURUM = 1
    /** Satırlar arası süre, ms. */
    const val ADIM = 1_000L
    /** Bir an: 24 saniye. [Akis.PENCERE] ile aynı süre. */
    const val PENCERE = 24

    // Göz. Kırpma kare hızında sayılır, satır hızında değil.
    /** Bu saniyede biten kırpma sayısı. */ const val KIRPMA = 0
    /** En uzun kapanma, saniye. */ const val KAPALI_SURE = 1
    /** Kapalı geçen pay, 0-1. */ const val KAPALI_PAY = 2
    /** Yüzün görüldüğü kare sayısı: kırpmanın ne kadar güvenilir sayıldığı. */ const val KARE = 3
    /** Bakış ve baş yönünün saniye içi oynaması, derece. */ const val BAKIS_OYNAMA = 4; const val BAS_OYNAMA = 5
    // Yüz ifadesi, 0-1, saniyenin ortalaması. Sırası [IFADELER].
    const val IFADE = 6
    /** Kullanılan ifadeler. Sağ ve sol ortalanır. */
    val IFADELER = arrayOf("eyeSquint", "eyeWide", "eyeLookDown", "eyeLookUp", "eyeLookIn", "eyeLookOut", "browDown", "browInnerUp", "browOuterUp", "jawOpen", "mouthPucker", "mouthPress", "mouthSmile", "mouthFrown")
    /** Duygu: göz kısma ve açma, kaş, ağız, gülümseme. Kaydedilir ama hiçbir karara ve eğitime girmez: keyif dağılma değildir. Göz yönü kalır. */
    fun duygu(k: Int) = k in IFADE until EL && k - IFADE !in 2..5
    // Eller. Her el için EL_BOY sayı: önce kullanıcının sağ eli, sonra sol eli.
    const val EL = 20; const val EL_BOY = 7
    /** Göründüğü pay 0-1; kalem tutuşuna benzerlik 0-1; hız (omuz genişliği / sn); yüze uzaklık; omuz çizgisine göre yükseklik (omuz genişliği, aşağı eksi); parmakların kapalılığı 0-1; ince hareket (parmak ucu titreşimi). */
    const val EL_VAR = 0; const val EL_KALEM = 1; const val EL_HIZ = 2; const val EL_YUZ = 3; const val EL_YUKSEK = 4; const val EL_KAPALI = 5; const val EL_INCE = 6
    // Nesneler: saniyedeki en iyi güven, 0-1. Kullanıcının elinin ya da önünün yakınındaysa.
    const val NESNE = 34
    val NESNELER = arrayOf("cell phone", "book", "laptop", "keyboard", "mouse", "cup")
    // Gövde eksenine döndürülmüş 3B iskelet: omuz ortası başlangıç, omuz çizgisi x, omuz genişliği 1 birim. Kameranın yerinden bağımsızdır.
    const val ISKELET = 40
    /** Burun, kulaklar, dirsekler, bilekler. MediaPipe numaraları. */
    val EKLEMLER = intArrayOf(0, 7, 8, 13, 14, 15, 16)
    /** Gövdenin kameraya göre dönüşü: sağa sola, öne arkaya, yana; derece. */ const val GOVDE = 61
    /** Masada kimse ya da yüz yok, payı. */ const val YOK = 64
    /** Uygulamanın bildiği: oyalayan uygulama açık mı, ekran çalışma uygulamasında mı. */ const val OYALAYAN = 65; const val CALISMA_EKRANI = 66
    const val BOY = 67

    /** Görüntü omurgasının özeti: önceden eğitilmiş ağın çıktısı, sabit rastgele izdüşümle küçültülür, birim boydadır. Yoksa satırın özeti null'dır. */
    const val GOMU = 96

    class Satir(/** Duvar saati, ms. */ val z: Long, val v: FloatArray, val gomu: FloatArray?)
    /** Alıcı. Algı katmanı her saniye çağırır. */
    fun interface Alici { fun duyu(s: Satir) }
}
