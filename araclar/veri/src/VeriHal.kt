package veri

/** Hâlin ayarları. Açılar derece, bakış ve baş çalışma yerine göre (yukarı ve sağ artı), süreler saniye, sıklıklar dakikada. */
object H {
    const val TX = 0; const val TY = 1; /** Satır izleme payı. */ const val SATIR = 2; /** Satırın yarı eni. */ const val EN = 3; /** Sabitleme süresi. */ const val SABIT = 4
    const val SX = 5; const val SY = 6; /** Uzağa kısa bakış. */ const val KACIS = 7; const val KACUZ = 8
    const val BYAN = 9; const val BDIK = 10; const val BOYNA = 11; const val EGIM = 12
    /** Öne eğilme, çökme, gövdenin yönü ve oynaması. */ const val ONE = 13; const val COK = 14; const val GYON = 15; const val GOYNA = 16
    /** Elin yüzde olması 0-1, masadan yüksekliği 0-1, oynaması, bakışla birlikteliği. */ const val ELYUZ = 17; const val ELYUK = 18; const val ELOYNA = 19; const val ELBAG = 20
    const val KAPAK = 21; const val KIRP = 22; const val UZUNK = 23; /** Oturuş değiştirme. */ const val KIPIR = 24; const val TEL = 25
    const val N = 26
    /** Bir ayarda "belirgin fark". Kişi, gün ve gösteri farkları bu birimledir. */
    val OLCEK = floatArrayOf(3f, 2.5f, 0.12f, 1.2f, 0.10f, 1.0f, 0.7f, 0.6f, 3f, 2.5f, 3f, 0.35f, 3f, 0.13f, 0.12f, 4f, 0.12f, 0.12f, 0.08f, 0.025f, 0.12f, 0.08f, 2.5f, 0.3f, 0.2f, 0f)
    private val EN_AZ = floatArrayOf(-30f, -30f, 0f, 2f, 0.16f, 0.4f, 0.3f, 0f, 8f, -30f, -50f, 0.2f, -20f, -0.8f, -0.4f, -30f, 0.05f, 0f, -0.3f, 0.004f, 0f, 0f, 2f, 0f, 0.05f, 0f)
    private val EN_COK = floatArrayOf(30f, 20f, 0.97f, 12f, 4f, 14f, 9f, 14f, 40f, 30f, 20f, 5f, 20f, 0.9f, 1.1f, 30f, 2f, 1f, 1f, 0.4f, 1f, 1f, 45f, 14f, 4f, 0.95f)
    fun sinirla(p: FloatArray): FloatArray { for (k in 0 until N) p[k] = p[k].coerceIn(EN_AZ[k], EN_COK[k]); return p }
    fun ara(a: FloatArray, b: FloatArray, w: Float) = FloatArray(N) { a[it] + (b[it] - a[it]) * w }
}

/** Davranış türleri. dagilma: tek başına alındığında hangi sınıfa ait. Bazıları (düşünme, kalem, yavaşlama) iki sınıfta da görülür. */
enum class Tur(val dagilma: Boolean, val ad: String, vararg p: Number) {
    //                                       TX   TY   SAT  EN  SAB   SX   SY   KAC  KUZ BY  BD   BOY  EGM ONE   COK  GY GOY  ELYZ ELYK  ELOY  ELBAG KAP  KIRP UZK KIP  TEL
    OKUMA(false, "okuma",                    0,   -7,  .92, 8,  .235, 2,   1.2, .5,  14, 0,  -14, .8,  0,  .10,  .15, 0, .3,  .10, .05,  .03,  0,    .15, 7,   0,  .35, 0),
    NOTLAR(false, "notlara göz atma",        0,   -5,  .50, 7,  .28,  6,   4,   3,   14, 0,  -10, 1.2, 0,  .10,  .10, 0, .4,  .05, .10,  .08,  .1,   .15, 9,   0,  .5,  0),
    YAZMA(false, "yazma",                    2,   -11, .25, 6,  .38,  2.5, 1.5, .8,  14, 0,  -19, .9,  3,  .35,  .25, 3, .4,  0,   .05,  .10,  .9,   .25, 9,   0,  .4,  0),
    EKRAN(false, "ekranda çalışma",          0,   -1,  .55, 7,  .28,  5,   3,   .4,  14, 0,  -5,  .7,  0,  0,    .10, 0, .3,  .15, .05,  .03,  0,    .08, 8,   0,  .35, 0),
    DUSUNME(false, "düşünme",                6,   1,   .05, 6,  .70,  5,   3.5, 2.5, 16, 4,  -4,  1.2, 2,  -.1,  .10, 1, .4,  .45, .20,  .04,  0,    .10, 15,  0,  .5,  0),
    YAVAS(false, "yavaşlama",                0,   -7,  .55, 7,  .50,  2,   1.2, .5,  14, 0,  -14, .7,  1,  .08,  .22, 0, .25, .20, .05,  .025, 0,    .25, 11,  .2, .35, 0),
    DONMA(true, "donuk bakış",               0,   -6,  .04, 6,  1.9,  1.2, .8,  .2,  12, 0,  -13, .5,  1,  .05,  .30, 0, .2,  .15, .05,  .02,  0,    .35, 17,  .6, .3,  0),
    OKUR_GIBI(true, "okur gibi dalma",       0,   -7,  .78, 8,  .31,  2,   1.3, .5,  14, 0,  -14, .75, 0,  .10,  .20, 0, .3,  .12, .05,  .03,  0,    .20, 11,  .1, .4,  0),
    KUCAK(true, "kucağa bakma",              1,   -19, .10, 5,  .50,  3,   2,   .5,  16, 0,  -27, .9,  0,  .20,  .40, 0, .3,  0,   -.20, .06,  0,    .45, 12,  0,  .4,  0),
    ETRAF(true, "etrafa bakma",              0,   2,   0,   6,  .55,  9,   4,   9,   28, 0,  -3,  2.6, 0,  -.05, .05, 0, .8,  .05, .05,  .05,  0,    .08, 18,  0,  1,   0),
    UZAK(true, "uzağa bakma",                14,  4,   0,   6,  1.2,  3,   2,   1,   18, 9,  -1,  .9,  2,  -.15, .15, 5, .3,  .30, .10,  .03,  0,    .10, 17,  .1, .4,  0),
    EL_DALMA(true, "ele dayanıp dalma",      0,   -5,  .06, 6,  1.4,  1.8, 1.2, .3,  12, 2,  -11, .5,  9,  .10,  .50, 2, .2,  .95, .50,  .02,  0,    .35, 15,  .8, .3,  0),
    KIPIR(true, "kıpırdanma",                0,   -5,  .15, 6,  .45,  5,   4,   4,   20, 0,  -9,  2.3, 0,  0,    .15, 0, 1.3, .20, .20,  .20,  0,    .12, 16,  0,  2.3, 0),
    KARALAMA(true, "karalama",               2,   -11, .08, 4,  .75,  1.5, 1.2, .7,  14, 0,  -19, .7,  5,  .30,  .40, 3, .3,  .10, .05,  .10,  .5,   .30, 13,  .1, .35, 0),
    KALEM(true, "kalemle oynama",            1,   -6,  .10, 6,  .80,  3,   2.5, 1.5, 16, 0,  -10, 1.0, 2,  0,    .25, 1, .4,  .15, .35,  .20,  0,    .20, 15,  .1, .5,  0),
    UYUKLAMA(true, "uyuklama",               0,   -9,  .02, 6,  2.3,  1.5, 1.5, .1,  10, 0,  -18, 1.0, 4,  .10,  .70, 0, .3,  .35, .15,  .01,  0,    .75, 16,  5,  .2,  0),
    TELEFON(true, "telefon",                 1,   -18, .30, 3,  .35,  1.5, 2,   .6,  14, 0,  -25, .7,  0,  .20,  .40, 0, .3,  0,   .15,  .06,  0,    .40, 9,   0,  .3,  .7),
    GERINME(true, "gerinme",                 0,   6,   0,   6,  .80,  5,   4,   1,   15, 0,  8,   2.6, 0,  -.5,  -.3, 0, 1.4, .20, .90,  .25,  0,    .30, 15,  3,  2,   0),
    MASA(true, "başı masada",                0,   -22, 0,   6,  2,    2,   2,   0,   10, 0,  -46, .8,  8,  .60,  1,   0, .2,  .60, .20,  .01,  0,    .85, 14,  9,  .2,  0),
    /** Masada kimse yok. */
    YOK(false, "masada değil",               0,   -7,  0,   8,  .5,   2,   2,   0,   14, 0,  -10, 1,   0,  0,    0,   0, .5,  0,   0,    .05,  0,    .1,  15,  0,  .5,  0);
    val p = FloatArray(H.N) { p[it].toFloat() }
    /** Dışarıdan en çok benzeyen karşı hâl. Zor kişide dağılma buna yaklaşır. */
    val ikiz: Tur get() = when (this) { DONMA, UYUKLAMA, OKUR_GIBI -> OKUMA; KUCAK, KARALAMA, TELEFON, MASA -> YAZMA; ETRAF, KIPIR, GERINME -> NOTLAR; UZAK, KALEM, EL_DALMA -> DUSUNME; else -> this }
}
