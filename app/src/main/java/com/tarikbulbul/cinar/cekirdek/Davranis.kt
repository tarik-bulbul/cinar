package com.tarikbulbul.cinar.cekirdek

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random
import libsvm.svm
import libsvm.svm_model
import libsvm.svm_node
import libsvm.svm_parameter
import libsvm.svm_problem

/** Davranış adları. Numaralar kayıtta saklanır, değiştirilmez. */
object Ad {
    const val ADSIZ = 0; const val OKUMA = 1; const val YAZMA = 2; const val DUSUNME = 3; const val BASKA = 4; const val NOT = 5
    /** Kullanıcının "dağılma" dediği an. */
    const val DAGILMA = 100
    /** Dağılma bölümünün adımları 101'den başlar. */
    const val ADIM = 101
    val CALISMA = intArrayOf(OKUMA, NOT, YAZMA, DUSUNME, BASKA)
}

/**
 * Hareket modeli. Tek kareye değil, 24 saniyelik davranışa bakar: satır izleme, yazma, düşünme, boş bakış, kafa çevirme.
 *
 * İleri eğitimin tamamıyla eğitilir. Kararı destek vektör makinesi verir (LIBSVM). Hangi ayarın işe yaradığını, modelin
 * görmediği bölümler belirler: saklanan eğitim oturumları ve hiç gösterilmemiş sayılan dağılma türleri. Tek oturum varsa
 * çalışmanın saklanan beş dakikaları ve gösterilen dağılmaların öteki turu. Sınır, görülmemiş çalışmanın en çok yüzde beşini yanlış sayacak biçimde konur.
 */
class Davranis private constructor(
    private val hareket: Hareket, private val orta: FloatArray, private val olcek: FloatArray,
    /** 0: doğrusal. */
    private val gama: Float, private val vektorler: Array<FloatArray>, private val alfa: FloatArray, private val sapma: Float,
    private val egim: Float, private val sinir: Float,
    private val temsil: Array<FloatArray>, private val temsilAd: IntArray, private val taniSinir: Float,
    /** Davranış başına, kesintisiz yaşanmış en uzun süre, saniye. */
    private val sureler: Map<Int, Int>, val sonuc: Sonuc,
) {
    /**
     * calisma: görülmemiş çalışmada doğru, bilinen: gösterilmiş türden dağılmayı yakalama, yeni: hiç gösterilmemiş türü
     * yakalama. Yüzde. adimlar: dağılma adımı başına yakalama. karisan: en çok karışan çalışma ile dağılma.
     */
    class Sonuc(val calisma: Int, val bilinen: Int, val yeni: Int, val adimlar: Map<Int, Int>, /** Davranış başına görülmemiş çalışmada doğru. */ val dogrular: Map<Int, Int>, /** Davranış başına toplam süre, saniye. */ val adlar: Map<Int, Int>, val pencere: Int, /** Dağılma bölümünün odak gibi göründüğü için ayıklanan yüzdesi. */ val ayik: Int,
        /** Kaç ayrı eğitim oturumuyla sınandı: her oturumu, onu hiç görmeyen model sınar. 0: aynı oturumun saklanan dakikalarıyla, daha kolaydır. */ val oturum: Int = 0,
        /** Pencerelerin hepsi sınıra sığmadı ve sınır boştaki eğitiminki değildi: boşta eğitim buna daha çok örnek katar. Sürüm 1 dosyasında bilinmez, false. */ val dar: Boolean = false) {
        /** Görülmemiş bölümlerdeki sınav, yaklaşık bölüm sayısıyla: pencereler üst üste biner, bir bölümden sınıf başına yirmi kadar çıkar. Boşta aynı
         * bölümlerden daha çok pencere alınır; o, sınavı daha kesin yapmaz. */
        val sinavOdak: AgModeli.Sayi get() = sinav(calisma)
        val sinavDagilma: AgModeli.Sayi get() = sinav(bilinen)
        private fun sinav(yuzde: Int): AgModeli.Sayi { val n = (min(pencere, EN_COK_SINAV) / 45).coerceAtLeast(1); return AgModeli.Sayi((n * yuzde / 100f).roundToInt().coerceIn(0, n), n) }
        /** Modelin karardaki en büyük payı. Ayırt edemeyen model söz sahibi olmaz. */
        val guc: Float get() = (((calisma + bilinen) / 200f - 0.62f) / 0.26f).coerceIn(0f, 1f) * EN_COK_PAY
    }

    /** İlk kaydın dağılma bölümünden seçilip bakılan pencereler (asıl satır numarası) ve içlerinden odak gibi göründüğü için ayıklananlar. Dosyaya yazılmaz, yalnız yeni eğitilmiş modelde vardır. */
    var bakilan: Set<Int> = emptySet(); private set
    var ayiklanan: Set<Int> = emptySet(); private set

    /** l: dağılma lehine log-olasılık oranı. pay: 0-0,85, bu ana ne kadar güvenilir. ad: en çok benzeyen davranış. */
    class Karar(val l: Float, val pay: Float, val ad: Int)

    fun karar(p: FloatArray): Karar {
        val z = olcekle(hareket.cikar(p), orta, olcek)
        val f = deger(z)
        // Tanıdıklık: eğitimdeki gerçek pencerelere uzaklık. Başka yakınlık, başka oturuş, başka iş tanıdık değildir.
        var e1 = Float.MAX_VALUE; val yakin = Array(5) { -1 }; val uz = FloatArray(5) { Float.MAX_VALUE }
        for (i in temsil.indices) {
            val d = uzaklik(temsil[i], z); if (d < e1) e1 = d
            if (d < uz[4]) { var j = 4; while (j > 0 && uz[j - 1] > d) { uz[j] = uz[j - 1]; yakin[j] = yakin[j - 1]; j-- }; uz[j] = d; yakin[j] = i }
        }
        val tanidik = (2f - e1 / taniSinir).coerceIn(0f, 1f)
        val oy = yakin.filter { it >= 0 }.groupBy { temsilAd[it] }.maxByOrNull { it.value.size }; val ad = oy?.key ?: Ad.ADSIZ
        val l = (egim * (f - sinir)).coerceIn(-4f, 4f)
        // En yakın beş örneğin en az üçü kullanıcının düşünme hâliyse dağılma denmez. Süresini izin() sınırlar.
        return Karar(if (ad == Ad.DUSUNME && oy!!.value.size >= 3) min(l, -0.3f) else l, tanidik * sonuc.guc, ad)
    }

    /** Pencerelerin yüzde kaçı bu modelin tanıdığı çalışmadır. Yeni ortamda neyin eksik olduğunu gösterir. */
    fun taninan(a: Akis, baslar: List<Int>): Int = baslar.count { b -> karar(a.pencere(b)).let { it.pay >= sonuc.guc * 0.5f && it.l < 0f } }

    /** Bu davranışın yaşandığı bilinen en uzun süreye göre hoş görülen süre, saniye. */
    fun izin(ad: Int): Int = ((sureler[ad] ?: 0) * 3 / 2).coerceIn(if (ad == Ad.DUSUNME) 600 else 60, 1_200)

    private fun deger(z: FloatArray): Float {
        var t = -sapma
        for (i in vektorler.indices) { val v = vektorler[i]; var s = 0f
            if (gama == 0f) { for (k in v.indices) s += v[k] * z[k]; t += alfa[i] * s }
            else { for (k in v.indices) { val d = v[k] - z[k]; s += d * d }; t += alfa[i] * exp(-gama * s) } }
        return t
    }

    fun yaz(): ByteArray {
        val b = ByteArrayOutputStream(); val c = DataOutputStream(b)
        fun dizi(a: FloatArray) { c.writeInt(a.size); for (x in a) c.writeFloat(x) }
        fun esleme(m: Map<Int, Int>) { c.writeInt(m.size); for ((k, v) in m) { c.writeInt(k); c.writeInt(v) } }
        c.writeInt(SURUM); dizi(hareket.yaz()); dizi(orta); dizi(olcek); c.writeFloat(gama); c.writeFloat(sapma); c.writeFloat(egim); c.writeFloat(sinir); c.writeFloat(taniSinir)
        dizi(alfa); c.writeInt(vektorler.size); vektorler.forEach(::dizi); c.writeInt(temsil.size); temsil.forEach(::dizi); temsilAd.forEach(c::writeInt)
        esleme(sureler); c.writeInt(sonuc.calisma); c.writeInt(sonuc.bilinen); c.writeInt(sonuc.yeni); esleme(sonuc.adimlar); esleme(sonuc.dogrular); esleme(sonuc.adlar); c.writeInt(sonuc.pencere); c.writeInt(sonuc.ayik); c.writeInt(sonuc.oturum); c.writeBoolean(sonuc.dar)
        return b.toByteArray()
    }

    /** Eğitimde kullanılan tek pencere. blok: beş dakikalık bölüm ya da dağılmanın kaçıncı turu. yapay: gerçek bir pencerenin değişik hâli, sınamaya girmez. */
    class Ornek(val f: FloatArray, val dagilma: Boolean, var ad: Int, val kayit: Int, val bas: Int, val blok: Int, var kat: Int, val yapay: Boolean = false, var davranis: Int = 0, /** Kullanıcı söyledi. */ val emin: Boolean = false, /** [oturumla]: birlikte saklanan pencereler. */ var oturum: Int = 0,
        /** Bilerek dağılma örneğinden ([Akis.Oturum.gosteri]): yalnız öğretir, hiçbir en az sayıda ve sınavda sayılmaz. */ val gosteri: Boolean = false, /** Oturumunun günü. */ val gun: Long = 0L)

    /** kat: bu kaydın ağırlığı. Kullanıcının yanıtları kendi gözleminden ağırdır. */
    class Kayit(val akis: Akis, val kat: Int = 1)

    companion object {
        /** 1: sınavın kaç oturumla yapıldığı ve sınırın dar gelip gelmediği yazılmıyordu. Okunur. */
        private const val SURUM = 2
        private const val EN_COK_PAY = 0.85f
        private const val EN_COK_CALISMA = 700; private const val EN_COK_DAGILMA = 420; private const val EN_COK_YAPAY = 420; private const val EN_COK_UZUN = 130; private const val EN_COK_KUME = 1_000; private const val EN_COK_SINAV = (EN_COK_CALISMA + EN_COK_DAGILMA + EN_COK_YAPAY + EN_COK_UZUN) * 3 / 2
        private const val EN_AZ_CALISMA = 60; private const val EN_AZ_DAGILMA = 20; private const val GUN = 86_400_000L
        private const val YANLIS_PAY = 0.05f; private const val YANLIS_TEK = 0.15f
        private const val TEMSIL_CALISMA = 170; private const val TEMSIL_DAGILMA = 130

        /** Eğitimin durması istendi. */
        private class Durduruldu : RuntimeException()
        /** LIBSVM binde bir adımda çıktı verir: uzun bir hesap oradan kesilir. Her iş parçacığının denetimi ayrıdır. */
        private val denetim = ThreadLocal<() -> Unit>()
        init { svm.svm_set_print_string_function { denetim.get()?.invoke() } }

        fun oku(m: ByteArray): Davranis? = try {
            val c = DataInputStream(ByteArrayInputStream(m))
            fun dizi() = FloatArray(c.readInt()) { c.readFloat() }
            fun esleme(): Map<Int, Int> { val h = LinkedHashMap<Int, Int>(); repeat(c.readInt()) { val k = c.readInt(); h[k] = c.readInt() }; return h }
            val surum = c.readInt(); if (surum !in 1..SURUM) null else {
                val h = Hareket.oku(dizi())!!; val o = dizi(); val s = dizi(); val g = c.readFloat(); val sp = c.readFloat(); val e = c.readFloat(); val si = c.readFloat(); val ts = c.readFloat()
                val a = dizi(); val v = Array(c.readInt()) { dizi() }; val t = Array(c.readInt()) { dizi() }; val ta = IntArray(t.size) { c.readInt() }
                Davranis(h, o, s, g, v, a, sp, e, si, t, ta, ts, esleme(), Sonuc(c.readInt(), c.readInt(), c.readInt(), esleme(), esleme(), esleme(), c.readInt(), c.readInt(), if (surum >= 2) c.readInt() else 0, surum >= 2 && c.readBoolean()))
            }
        } catch (e: Exception) { null }

        // ---- Ölçekleme ----

        /** Çok az oynamış ölçü, ertesi günkü küçük farkta "bambaşka" görünmesin. Yer ve duruş ölçülerinin alt sınırı geniştir. */
        val TABAN = FloatArray(Hareket.BOY) { i ->
            if (i >= Hareket.ANLAMLI) 0.12f else if (i < 17 * 4) when (i % 4) {
                0 -> when (i / 4) { in 0..3 -> 0.45f; 4, 5 -> 0.8f; 6 -> 0.7f; 7 -> 0.7f; 8 -> 0.35f; else -> 0.6f }
                1 -> 0.3f; 2 -> 0.12f; else -> 0.2f
            } else 0.2f
        }

        private fun olcekle(f: FloatArray, orta: FloatArray, olcek: FloatArray) = FloatArray(f.size) { ((f[it] - orta[it]) / olcek[it]).coerceIn(-5f, 5f) * if (it < Hareket.ANLAMLI) AGIR_A else AGIR_B }
        // İki özellik öbeği toplamda eşit söz sahibi olsun.
        private val AGIR_A = 1f / sqrt(Hareket.ANLAMLI.toFloat()); private val AGIR_B = 1f / sqrt((Hareket.BOY - Hareket.ANLAMLI).toFloat())

        private fun uzaklik(a: FloatArray, b: FloatArray): Float { var t = 0f; for (i in 0 until min(a.size, Hareket.ANLAMLI)) { val d = a[i] - b[i]; t += d * d }; return sqrt(t) }

        // ---- Eğitim ----

        /** Bir kaydın pencereleri: çalışma dört saniyede bir, daha kısa olan dağılma daha sık. */
        private fun pencereler(k: Int, y: Kayit, h: Hareket): List<Ornek> {
            val a = y.akis; val l = ArrayList<Ornek>()
            for (b in a.baslar(20)) { val r = a.aralik(b); if (r?.dagilma == true) continue; l.add(Ornek(h.cikar(a.pencere(b)), false, r?.ad ?: Ad.ADSIZ, k, b, a.asil(b) / 1500, y.kat * if (r?.etiketli == true) 2 else 1, emin = r?.etiketli == true, oturum = a.oturum(b).sira, gun = a.oturum(b).an / GUN)) }
            // Dağılma birer dakikalık dilimlerdir. Tek dakikalardan öğrenen model, çift dakikalarda sınanır.
            val tur = HashMap<Int, Int>()
            for (r in a.araliklar) if (r.dagilma && !(r.etiketli && a.araliklar.any { !it.etiketli && it.dagilma && it.b <= r.b && it.s >= r.s })) { val e = if (r.etiketli) 2 else 1; val n = if (r.sira >= 0) r.sira else tur.merge(r.ad, 1, Int::plus)!! - 1; for (b in a.baslar(4, r.b, r.s)) { val q = a.aralik(b); if (q?.dagilma == true) l.add(Ornek(h.cikar(a.pencere(b)), true, r.ad, k, b, n % 2, y.kat * if (q.etiketli) 2 else e, emin = q.etiketli, oturum = a.oturum(b).sira, gosteri = a.oturum(b).gosteri, gun = a.oturum(b).an / GUN)) } }
            return l
        }

        /**
         * Pencerelere birlikte saklanacakları oturumu yazar. Tek başına model kurmaya yetecek kadar çalışması ve dağılması olan her oturum
         * ayrıdır, eskiden yeniye 0'dan numaralanır. Ötekiler (yanıtlar, yarım yönergeler) aynı gün yapılmış böyle bir oturuma katılır;
         * yoksa kayıtlarının o günü birliktedir, anı bilinmeyenler de bir arada kalır. Dönüş: ayrı oturum sayısı.
         */
        private fun oturumla(l: List<Ornek>, kayitlar: List<Kayit>): Int {
            val g = l.groupBy { it.kayit to it.oturum }; val an = g.mapValues { (k, q) -> kayitlar[k.first].akis.oturum(q[0].bas).an }
            val tam = g.filter { (_, q) -> q.count { !it.dagilma } >= EN_AZ_CALISMA && q.count { it.dagilma } >= EN_AZ_DAGILMA }.keys.sortedWith(compareBy({ an.getValue(it) }, { it.first }, { it.second }))
            val oteki = HashMap<Pair<Int, Long>, Int>()
            // Gösteriler en son numaralanır, ötekilerin numarası değişmez.
            for ((k, q) in g.entries.sortedBy { it.value[0].gosteri }) { val z = an.getValue(k); var no = tam.indexOf(k)
                if (no < 0 && z > 0) no = tam.indices.filter { an.getValue(tam[it]) / GUN == z / GUN }.minByOrNull { kotlin.math.abs(an.getValue(tam[it]) - z) } ?: -1
                if (no < 0) no = tam.size + oteki.getOrPut(k.first to z / GUN) { oteki.size }
                for (o in q) o.oturum = no }
            return tam.size }

        /**
         * Gösterilen dağılmanın ayna görüntüsü. Sağdaki pencereye dalan, soldakine de dalabilir; yalnız bir yanı gösterildi diye
         * öteki yan çalışma sanılmasın. Aynadaki bakış çalışma yerine düşüyorsa kullanılmaz.
         */
        private fun ayna(p: FloatArray, mx: Float, mb: Float, disarida: (Boolean, Float, Float) -> Boolean): FloatArray? {
            val q = p.copyOf(); val n = p.size / Akis.KANAL; var dis = 0; var var_ = 0
            for (i in 0 until n) { val o = i * Akis.KANAL; q[o + Akis.GX] = 2 * mx - q[o + Akis.GX]; q[o + Akis.BX] = 2 * mb - q[o + Akis.BX]; q[o + Akis.BOYUN + 2] = -q[o + Akis.BOYUN + 2]
                val d = Akis.disHesapla(q, o, disarida); q[o + Akis.DISARI] = d; if (!d.isNaN()) { var_++; if (d > 0.5f) dis++ } }
            return if (var_ >= n / 2 && dis >= var_ * 0.6f) q else null
        }

        /**
         * Dağılma kısa aralıklarla gösterilir, günlük hayatta ise dakikalarca sürebilir. Beş on saniyelik bir bölüm ileri geri
         * oynatılarak 24 saniyeye uzatılır; model aynı dağılmanın kesintisiz hâlini de görür. Bakış çalışma yerindeyse kullanılmaz.
         */
        private fun uzat(p: FloatArray, r: Random): FloatArray? {
            val n = p.size / Akis.KANAL; val boy = 25 + r.nextInt(30); val b = r.nextInt(n - boy); var dis = 0; var olc = 0
            for (i in b until b + boy) { val d = p[i * Akis.KANAL + Akis.DISARI]; if (!d.isNaN()) { olc++; if (d > 0.5f) dis++ } }
            if (olc < boy / 2 || dis < olc * 0.7f) return null
            val q = FloatArray(p.size); for (i in 0 until n) { val u = i % (2 * boy - 2); val k = b + if (u < boy) u else 2 * boy - 2 - u; p.copyInto(q, i * Akis.KANAL, k * Akis.KANAL, (k + 1) * Akis.KANAL) }
            return q
        }

        private fun haritala(p: FloatArray, disarida: (Boolean, Float, Float) -> Boolean) { for (o in p.indices step Akis.KANAL) p[o + Akis.DISARI] = Akis.disHesapla(p, o, disarida) }

        /** Aynı an, biraz başka oturuşla: hiza bir iki derece, yakınlık yüzde birkaç kayabilir. Model tek bir oturuşu ezberlemesin. */
        private fun oynat(p: FloatArray, r: Random, yon: Boolean = false): FloatArray {
            fun g(s: Float) = (r.nextFloat() + r.nextFloat() + r.nextFloat() - 1.5f) * 2f * s
            // yon: düşünmede ve dalmada bakılan yön her seferinde değişir. Model yönü değil, hareketin biçimini öğrensin.
            val u = FloatArray(Akis.KANAL); u[0] = g(if (yon) 0.9f else 0.13f); u[1] = g(if (yon) 0.45f else 0.13f); u[2] = u[0] * 0.5f + g(0.08f); u[3] = u[1] * 0.5f + g(0.08f); u[4] = g(0.25f); u[5] = g(0.25f); u[6] = g(0.18f); u[7] = g(0.25f); u[8] = g(0.1f); for (k in 9 until Akis.DISARI) u[k] = g(0.15f)
            return FloatArray(p.size) { p[it] + u[it % Akis.KANAL] }
        }

        private fun seyrelt(l: List<Ornek>, n: Int) = if (l.size <= n) l else List(n) { l[(it.toLong() * l.size / n).toInt()] }

        /** Çok uzun kayıttan seçim: yarısı eşit aralıkla, yarısı o âna dek seçilenlere en az benzeyenler. Seyrek davranış böyle kaybolmaz. */
        private fun temsil(l: List<Ornek>, n: Int): List<Ornek> { if (l.size <= n) return l
            val aday = seyrelt(l, n * 4); val z = Gruplar.olcekli(aday.map { it.f }); val c = java.util.TreeSet<Int>(); val en = FloatArray(aday.size) { Float.MAX_VALUE }
            fun al(i: Int) { if (!c.add(i)) return; en[i] = -1f; for (j in aday.indices) if (en[j] >= 0f) en[j] = min(en[j], Gruplar.uzaklik(z[i], z[j])) }
            for (i in 0 until n / 2) al((i.toLong() * aday.size / (n / 2)).toInt()); while (c.size < n) al(en.indices.maxByOrNull { en[it] }!!)
            return c.map { aday[it] } }

        /**
         * Seçilen pencere sayısının katı. Kısa kayıtta bir. Hesap pencere sayısının karesiyle büyür: uzun kayıtta belleğin ve
         * işlemcinin elverdiği kadar artar, gerisini temsili seçim kapsar.
         */
        internal fun kat(satir: Int, bellek: Long, hiz: Float): Float { if (satir <= UZUN_KAYIT) return 1f
            val n = (EN_COK_CALISMA + EN_COK_DAGILMA + EN_COK_YAPAY + EN_COK_UZUN).toDouble(); return min(sqrt(bellek * 0.3 / (n * n * 28)), sqrt(YETER_HIZ / hiz.coerceAtLeast(0.01f)).toDouble()).toFloat().coerceIn(1f, 1.5f) }
        /** Boştayken sınır, pencerelerin hepsi sığana dek büyür. */
        private fun genisKat(calisma: Int, dagilma: Int, hiz: Float) = minOf(max(calisma.toFloat() / EN_COK_CALISMA, dagilma.toFloat() / EN_COK_DAGILMA), sqrt(BOSTA_HIZ / hiz.coerceAtLeast(0.01f)), BOSTA_KAT)
        /**
         * Katı, hesabın belleğe sığacağı kadar küçültür. n pencere için: iç çarpımlar 2n² bayt, LIBSVM matrisinin göstergeleri 4n² ve
         * hücreleri 12n² (bir kez kurulur, her çekirdekte üstüne yazılır), pencere ölçülerinin kopyaları ve iş parçacığı başına önbellek.
         */
        private fun sigan(kat: Float, calisma: Int, dagilma: Int, isParcacigi: Int, onbellek: Int): Float { if (kat <= 1f) return 1f
            val bos = Runtime.getRuntime().let { it.maxMemory() - (it.totalMemory() - it.freeMemory()) } * 0.6
            fun yer(k: Float): Double { val n = min(calisma, (EN_COK_CALISMA * k).toInt()) + min(dagilma, (EN_COK_DAGILMA * k).toInt()) + (EN_COK_YAPAY + EN_COK_UZUN) * k.toDouble(); return n * n * 18 + n * Hareket.BOY * 4 * 3 + isParcacigi * onbellek * 1_048_576.0 }
            return generateSequence(kat) { it - 0.1f }.takeWhile { it > 1f }.firstOrNull { yer(it) <= bos } ?: 1f }
        /** Bir milyon çarp-toplamın süresi, ms. */
        private fun hiz(): Float { val a = FloatArray(1_000) { it * 1e-3f }; var en = Float.MAX_VALUE; var top = 0f; repeat(6) { val b = System.nanoTime(); repeat(1_000) { var t = 0f; for (k in a.indices) t += a[k] * a[999 - k]; top += t }; en = min(en, (System.nanoTime() - b) / 1e6f) }; return if (top == 0f) 1f else en }
        private const val UZUN_KAYIT = 54_000; private const val YETER_HIZ = 2f; private const val BOSTA_HIZ = 10f; private const val BOSTA_KAT = 3f
        /** LIBSVM önbelleği, MB. Yalnız süreyi değiştirir. */
        private const val ONBELLEK = 24; private const val ONBELLEK_BOSTA = 8

        /**
         * Her göz (davranış ve duruş) eşit pay alır. Az olanın hepsi kalır ve ağırlığı artar, çok olan seyreltilir. oturumlu: gözün payını
         * da oturumlar eşit bölüşür, az olanın artanı ötekilere geçer: yeni eğitim eskileri, eskiler yeniyi silmez.
         */
        private fun dengele(l: List<Ornek>, goz: (Ornek) -> Int, n: Int, buyuk: Boolean, oturumlu: Boolean): List<Ornek> {
            fun sec(q: List<Ornek>, pay: Int) = if (buyuk) temsil(q, pay) else seyrelt(q, pay)
            fun paylas(q: List<Ornek>, pay: Int): List<Ornek> { if (!oturumlu || q.size <= pay) return sec(q, pay)
                val o = q.groupBy { it.oturum }.values.sortedBy { it.size }; var kalan = pay; return o.flatMapIndexed { i, u -> sec(u, max(kalan / (o.size - i), 1)).also { kalan -= it.size } } }
            val g = l.groupBy(goz).values.sortedBy { it.size }; val c = ArrayList<Ornek>(); var kalan = min(n, l.size)
            for ((i, q) in g.withIndex()) { val pay = kalan / (g.size - i); val s = paylas(q, max(pay, 1)); c.addAll(s); kalan -= s.size }
            val hedef = min(n, l.size) / g.size
            for (q in g) if (q.size < hedef) { val k = (hedef.toFloat() / q.size).roundToInt().coerceIn(1, 3); for (x in q) x.kat *= k }
            return c
        }

        /**
         * Dağılma bölümünde ister istemez odaklanmış gibi durulan anlar (Edited Nearest Neighbour, Wilson 1972). En yakın on
         * komşusunun sekizi çalışma olan ve onu hiç görmeden kurulan modelin de çalışma saydığı pencere dağılma örneği olmaz.
         * En çok üçte biri ayıklanır. Kullanıcının "dağılma" dediği an ayıklanmaz.
         */
        private fun ayikla(l: List<Ornek>, isParcacigi: Int, kos: (List<() -> List<Pair<Int, Int>>>) -> List<List<Pair<Int, Int>>>, bak: () -> Unit): Set<Pair<Int, Int>> {
            val z = Gruplar.olcekli(l.map { it.f }); val g = l.indices.filter { !l[it].yapay }; val k = g.filter { l[it].dagilma && l[it].ad != Ad.DAGILMA && !l[it].emin }
            val pay = kos((0 until isParcacigi).map { p -> { k.filterIndexed { i, _ -> i % isParcacigi == p }.map { i -> bak()
                val y = g.filter { l[it].kayit != l[i].kayit || kotlin.math.abs(l[it].bas - l[i].bas) >= Akis.PENCERE }.map { it to Gruplar.uzaklik(z[i], z[it]) }.sortedBy { it.second }.take(10)
                i to y.count { !l[it.first].dagilma }
            } } }).flatten().filter { it.second >= 8 }.sortedByDescending { it.second }
            return pay.take(k.size / 3).map { l[it.first].let { q -> q.kayit to q.bas } }.toSet()
        }

        /** Dağılmanın türlerini kullanıcı söylemez, program kümeler. Türler eşit ağırlık alır ve biri saklanıp sınanır. */
        private fun turlere(l: List<Ornek>) {
            val q = l.filter { it.ad == Ad.ADIM }; if (q.size < 30) return
            val az = seyrelt(q, 450); val z = Gruplar.olcekli(q.map { it.f }); val yer = HashMap<Ornek, Int>(); q.forEachIndexed { i, o -> yer[o] = i }; val m = az.map { z[yer[it]!!] }
            val k = Kume.kur(m.size, IntArray(m.size), { i, j -> Gruplar.uzaklik(m[i], m[j]) }, enAzYeni = 3, enCok = 8) ?: return
            for ((i, o) in q.withIndex()) o.ad = Ad.ADIM + k.merkezler.indices.minByOrNull { Gruplar.uzaklik(z[i], m[k.merkezler[it][0]]) }!!
        }

        private class Ayar(val gama: Float, val c: Double)

        /**
         * kayitlar: bu işin ileri eğitimi, varsa dayandığı işlerin eğitimleri ve yanıt kayıtları.
         * disarida: bugünkü bakış haritası. ilerle: 0-1. Hesap birkaç çekirdeği birlikte kullanır.
         * genis: tablet boşta; bellek ve işlemci elverdikçe daha çok pencereyle, daha uzun sürer. dur: true dönerse eğitim bırakılır; birkaç
         * iş parçacığından çağrılır. null: model kurulamadı, ya kayıt yetmiyor ya da dur istendi. Eldeki model bundan etkilenmez.
         */
        fun egit(kayitlar: List<Kayit>, disarida: (Boolean, Float, Float) -> Boolean, isParcacigi: Int = 4, genis: Boolean = false, dur: () -> Boolean = { false }, ilerle: (Float) -> Unit = {}): Davranis? {
            val ham = kayitlar.flatMap { y -> y.akis.baslar(100).map { y.akis.pencere(it) } }
            if (ham.size < 20) return null
            val h = Hareket.kur(ham)
            val havuz = Executors.newFixedThreadPool(isParcacigi) { Thread(it, "ileri").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
            // Durma isteği bir kez geldiyse geri alınmaz.
            val durdu = AtomicBoolean(false); val bak = { if (durdu.get() || dur()) { durdu.set(true); throw Durduruldu() } }
            fun <T, S> kos(l: List<T>, f: (T) -> S): List<S> = havuz.invokeAll(l.map { Callable { bak(); f(it) } }).map { try { it.get() } catch (e: ExecutionException) { throw e.cause ?: e } }
            try {
                val hepsi = kos(kayitlar.indices.toList()) { pencereler(it, kayitlar[it], h) }.flatten()
                ilerle(0.1f)
                val (kotuHam, iyiHam) = hepsi.partition { it.dagilma }
                if (iyiHam.size < EN_AZ_CALISMA || kotuHam.count { !it.gosteri } < EN_AZ_DAGILMA) return null
                val oturum = oturumla(hepsi, kayitlar)
                val (iyiAdli, sureler) = adlandir(iyiHam); bak(); turlere(kotuHam); bak()
                ilerle(0.2f)
                val r = Random(11); val satir = kayitlar.sumOf { it.akis.n }; val buyuk = satir > UZUN_KAYIT; val onbellek = if (genis) ONBELLEK_BOSTA else ONBELLEK
                // Kullanıcının çalışma sırasında "dağılma" dediği an ve onun kümesi dağılma örneğidir.
                val iyi0 = iyiAdli.filter { it.ad != Ad.DAGILMA }; if (iyi0.size < 60) return null
                // Boş bellek, atılmış pencereler toplanınca görünür.
                if (genis) System.gc()
                val kat = sigan(if (genis) genisKat(iyi0.size, kotuHam.size, hiz()) else if (buyuk) kat(satir, Runtime.getRuntime().maxMemory(), hiz()) else 1f, iyi0.size, kotuHam.size, isParcacigi, onbellek); fun sinir(n: Int) = (n * kat).toInt()
                val iyi = dengele(iyi0, { it.davranis }, sinir(EN_COK_CALISMA), buyuk, oturum >= 2); bak()
                val kotu0 = kotuHam + iyiAdli.filter { it.ad == Ad.DAGILMA }.map { Ornek(it.f, true, Ad.DAGILMA, it.kayit, it.bas, it.blok % 2, it.kat, oturum = it.oturum, gun = it.gun) }
                // Boştaki eğitimin sınırını bellek ve hız belirler: yinelemek daha çoğunu sığdırmaz.
                val dar = !genis && (iyi0.size > sinir(EN_COK_CALISMA) || kotu0.size > sinir(EN_COK_DAGILMA))
                val kotu = dengele(kotu0, { it.ad }, sinir(EN_COK_DAGILMA), buyuk, oturum >= 2); bak()
                val mx = kayitlar[0].akis.ortanca(Akis.GX).let { if (it.isNaN()) 0f else it }; val mb = kayitlar[0].akis.ortanca(Akis.BX).let { if (it.isNaN()) 0f else it }
                val ek = kos(kotu.filterIndexed { i, _ -> i % 2 == 0 }) { o -> ayna(kayitlar[o.kayit].akis.pencere(o.bas), mx, mb, disarida)?.let { Ornek(h.cikar(it), true, o.ad, o.kayit, o.bas, o.blok, o.kat, true, oturum = o.oturum, gosteri = o.gosteri, gun = o.gun) } }.filterNotNull() +
                    (iyi.filter { it.kat > 1 || r.nextFloat() < 0.2f }.map { it to false } + seyrelt(iyi.filter { it.ad == Ad.DUSUNME }, 40).flatMap { o -> List(3) { o to true } } + kotu.mapIndexed { i, o -> o to (i % 2 == 0) }).let { l -> val t = l.map { (o, y) -> o to oynat(kayitlar[o.kayit].akis.pencere(o.bas), r, y) }; kos(t) { (o, p) -> Ornek(h.cikar(p.also { haritala(it, disarida) }), o.dagilma, o.ad, o.kayit, o.bas, o.blok, 1, true, o.davranis, oturum = o.oturum, gosteri = o.gosteri, gun = o.gun) } }
                val uzun = kos(kotu.shuffled(r).take(sinir(EN_COK_UZUN) * 2).map { it to uzat(kayitlar[it.kayit].akis.pencere(it.bas), r) }.filter { it.second != null }.take(sinir(EN_COK_UZUN))) { (o, p) -> Ornek(h.cikar(p!!), true, o.ad, o.kayit, o.bas, o.blok, 1, true, oturum = o.oturum, gosteri = o.gosteri, gun = o.gun) }
                val butun = iyi + kotu + uzun + ek.shuffled(r).take(sinir(EN_COK_YAPAY))
                val ayik = ayikla(butun, isParcacigi, { kos(it) { f -> f() } }, bak)
                val l = butun.filter { q -> !q.dagilma || (q.kayit to q.bas) !in ayik }; val n = l.size
                if (l.count { it.dagilma && !it.yapay && !it.gosteri } < 20) return null
                // Dayanıklı ölçek: ortanca ve yüzde 80'lik yayılma.
                val orta = FloatArray(Hareket.BOY); val olcek = FloatArray(Hareket.BOY)
                for (i in 0 until Hareket.BOY) { val s = FloatArray(n) { l[it].f[i] }; s.sort(); orta[i] = s[n / 2]; olcek[i] = max(TABAN[i], (s[(n * 0.9f).toInt()] - s[(n * 0.1f).toInt()]) / 2.56f) }
                val z = Array(n) { olcekle(l[it].f, orta, olcek) }
                // Bütün çiftlerin iç çarpımı bir kez hesaplanır. Doğrusal ve RBF çekirdekleri bundan çıkar.
                val g = Array(n) { FloatArray(it + 1) }
                kos((0 until isParcacigi).toList()) { p -> var i = p; while (i < n) { bak(); val a = z[i]; for (j in 0..i) { val b = z[j]; var t = 0f; for (k in a.indices) t += a[k] * b[k]; g[i][j] = t }; i += isParcacigi } }
                ilerle(0.35f)

                val ayri = oturumBolumleri(l, oturum); val bolumler = ayri ?: bolumler(l)
                val adaylar = listOf(Ayar(0f, 0.03), Ayar(0f, 0.3), Ayar(0f, 3.0), Ayar(0.5f, 1.0), Ayar(0.5f, 10.0), Ayar(1.5f, 1.0), Ayar(1.5f, 10.0), Ayar(4f, 3.0))
                var en: Ayar? = null; var enPuan = -1f; var enF: Array<FloatArray>? = null; var bitti = 0
                val x = matris(n)
                for ((gm, ay) in adaylar.groupBy { it.gama }) {
                    doldur(x, g, gm); bak()
                    for (a in ay) {
                        val f = Array(2) { FloatArray(n) { Float.NaN } }
                        kos(bolumler) { q -> kurSvm(l, x, q.ogrenme, a, onbellek, bak)?.let { m -> for (i in q.sinama) f[q.tur][i] = cikti(m, x[i]) } }
                        // Karmaşık ayar, yalnızca görmediği anlarda belirgin biçimde daha iyiyse seçilir. Ezber böyle önlenir.
                        val p = puanla(l, f); if (p.puan > enPuan + 0.01f) { enPuan = p.puan; en = a; enF = f }
                        ilerle(0.35f + 0.55f * ++bitti / adaylar.size)
                    }
                }
                val a = en ?: return null; val p = puanla(l, enF!!)
                doldur(x, g, a.gama); val m = kurSvm(l, x, l.indices.toList(), a, onbellek, bak) ?: return null
                val sira = m.sv_indices; val isaret = if (m.label[0] == 1) 1f else -1f
                var alfa = FloatArray(m.l) { m.sv_coef[0][it].toFloat() * isaret }; var v = Array(m.l) { z[sira[it] - 1] }
                if (a.gama == 0f) { val w = FloatArray(Hareket.BOY); for (i in v.indices) for (k in w.indices) w[k] += alfa[i] * v[i][k]; alfa = floatArrayOf(1f); v = arrayOf(w) }
                // Sınır ve eğim, modelin görmediği pencerelerden.
                val egim = platt(l, enF, p.sinir)
                val gercek = l.indices.filter { !l[it].yapay }; val tm = temsilci(gercek, l, z)
                ilerle(1f)
                return Davranis(h, orta, olcek, a.gama, v, alfa, (m.rho[0] * isaret).toFloat(), egim, p.sinir, Array(tm.size) { z[tm[it]].copyOf(Hareket.ANLAMLI) }, IntArray(tm.size) { l[tm[it]].ad }, taniSiniri(gercek, l, z, tm), sureler, p.sonuc(iyiAdli.groupBy { it.ad }.mapValues { it.value.size * 4 }, l.count { !it.gosteri }, ayik.size * 100 / kotu.size, if (ayri == null) 0 else oturum, dar)).also { d -> val a0 = kayitlar[0].akis; d.bakilan = kotu.filter { it.kayit == 0 }.map { a0.asil(it.bas) }.toSet(); d.ayiklanan = ayik.filter { it.first == 0 }.map { a0.asil(it.second) }.toSet() }
            } catch (e: Durduruldu) { return null } finally { havuz.shutdownNow() }
        }

        /**
         * Kullanıcının adlandırdığı bölümlerin adı benzerlerine geçer, benzeri olmayanlar kendi kümesinde adsız kalır. Her pencereye
         * davranış ve duruş kümesi yazılır. Bütün eğitimde yalnız bir kez, benzeri de olmadan görülen elenir. Dönüş: pencereler ve
         * davranışların kesintisiz en uzun süresi, saniye.
         */
        private fun adlandir(l: List<Ornek>): Pair<List<Ornek>, Map<Int, Int>> {
            val az = if (l.size <= EN_COK_KUME) l else (l.filter { it.ad != Ad.ADSIZ } + seyrelt(l.filter { it.ad == Ad.ADSIZ }, EN_COK_KUME)).take(EN_COK_KUME * 3 / 2)
            val z = Gruplar.olcekli(l.map { it.f }); val yer = HashMap<Ornek, Int>(l.size * 2); l.forEachIndexed { i, o -> yer[o] = i }; val q = az.map { z[yer[it]!!] }
            val k = Kume.kur(az.size, IntArray(az.size) { az[it].ad }, { i, j -> Gruplar.uzaklik(q[i], q[j]) }) ?: return l to emptyMap()
            val d = Kume.kur(az.size, IntArray(az.size), { i, j -> var t = 0f; for (m in Gruplar.DURUS) { val u = q[i][m] - q[j][m]; t += u * u }; sqrt(t) }, enCok = 6)
            // Kümesine en uzak yüzde beşten de iki kat uzak olan, çok nadirdir.
            val sinir = k.yakin.sorted()[(k.yakin.size * 0.95f).toInt()] * 2f
            // "Dağılma" adı yalnız çok benzerine geçer.
            val dagSinir = k.yakin.sorted()[k.yakin.size / 2]
            val c = ArrayList<Ornek>(l.size)
            for ((i, o) in l.withIndex()) {
                var e = Float.MAX_VALUE; var s = 0; for (n in k.merkezler.indices) for (m in k.merkezler[n]) { val u = Gruplar.uzaklik(z[i], q[m]); if (u < e) { e = u; s = n } }
                if (o.ad == Ad.ADSIZ && !o.emin) { if (e > sinir) continue; val ad = k.adlar[s]; if (ad == Ad.DAGILMA) { if (e > dagSinir) continue }; o.ad = ad }
                var ds = 0; if (d != null) { var de = Float.MAX_VALUE; for (n in d.merkezler.indices) { var t = 0f; for (m in Gruplar.DURUS) { val u = z[i][m] - q[d.merkezler[n][0]][m]; t += u * u }; if (t < de) { de = t; ds = n } } }
                o.davranis = s * 10 + ds; c.add(o)
            }
            // Kesintisiz süre: aynı ad, aradaki en çok iki pencerelik sapmayı bağışlayarak.
            val uzun = HashMap<Int, Int>()
            for (g in c.groupBy { it.kayit }.values) for (ad in g.map { it.ad }.distinct()) { if (ad == Ad.ADSIZ || ad == Ad.DAGILMA) continue
                var b = -1; var son = -1; for (o in g.sortedBy { it.bas }) if (o.ad == ad) { if (b < 0 || o.bas - son > 60) b = o.bas; son = o.bas; uzun[ad] = max(uzun[ad] ?: 0, (son - b + Akis.PENCERE) / 5) } }
            return c to uzun
        }

        /** tur 0: gösterilmiş dağılma türleri, tur 1: hiç gösterilmemiş sayılan türler. */
        private class Bolum(val tur: Int, val ogrenme: List<Int>, val sinama: List<Int>)
        /** Sınanan bir günün dağılma örneği, o günü sınayan modelin öğrenmesine girmez. */
        private fun gunuSakla(l: List<Ornek>, b: Bolum): Bolum { val g = b.sinama.map { l[it].gun }.toSet(); return if (b.ogrenme.none { l[it].gosteri }) b else Bolum(b.tur, b.ogrenme.filter { !l[it].gosteri || l[it].gun !in g }, b.sinama) }

        private fun bolumler(l: List<Ornek>): List<Bolum> {
            val adlar = l.filter { it.dagilma && !it.gosteri }.map { it.ad }.distinct().sorted(); val b = ArrayList<Bolum>()
            fun ekle(tur: Int, sina: (Ornek) -> Boolean) {
                val s = l.indices.filter { !l[it].yapay && !l[it].gosteri && sina(l[it]) }; if (s.none { l[it].dagilma } || s.none { !l[it].dagilma }) return
                val uc = s.groupBy { l[it].kayit }.mapValues { e -> e.value.map { l[it].bas } }
                // Sınama penceresiyle çakışan pencere öğrenmeye girmez, yoksa model cevabı görmüş olur.
                val o = l.indices.filter { i -> val q = l[i]; !sina(q) && uc[q.kayit]?.none { kotlin.math.abs(it - q.bas) < Akis.PENCERE } != false }
                if (o.any { l[it].dagilma && !l[it].gosteri } && o.count { !l[it].dagilma } >= 30) b.add(gunuSakla(l, Bolum(tur, o, s)))
            }
            for (k in 0..3) ekle(0) { if (it.dagilma) it.blok == k % 2 else it.blok % 4 == k }
            val kac = min(4, adlar.size)
            if (kac >= 2) for (k in 0 until kac) ekle(1) { if (it.dagilma) adlar.indexOf(it.ad) % kac == k else it.blok % kac == k }
            return b
        }

        /**
         * En az iki ayrı oturum varsa: her bölüm bütün oturumları saklar, onu sınayan model o oturumların hiçbir penceresini görmez. Hiç
         * gösterilmemiş türün sınavında tür bütün oturumlardan çıkar, sınama yine saklanan oturumdandır. null: koşul yok, [bolumler] kullanılır.
         */
        private fun oturumBolumleri(l: List<Ornek>, oturum: Int): List<Bolum>? {
            val adlar = l.filter { it.dagilma && !it.gosteri }.map { it.ad }.distinct().sorted(); val tur = min(4, adlar.size); fun turu(o: Ornek) = adlar.indexOf(o.ad) % tur
            for (kac in min(4, oturum) downTo 2) {
                val (dag, cal) = l.indices.filter { !l[it].yapay && !l[it].gosteri }.partition { l[it].dagilma }.let { (d, c) -> d.groupBy { l[it].oturum % kac } to c.groupBy { l[it].oturum % kac } }
                fun ogrenme(k: Int, t: Int = -1) = l.indices.filter { l[it].oturum % kac != k && !(t >= 0 && l[it].dagilma && turu(l[it]) == t) }
                fun yeter(o: List<Int>, d: Int) = o.count { l[it].dagilma && !l[it].gosteri } >= d && o.count { !l[it].dagilma } >= 30
                val b = (0 until kac).map { k -> Bolum(0, ogrenme(k), dag[k].orEmpty() + cal[k].orEmpty()) }; if (b.any { !yeter(it.sinama, 10) || !yeter(it.ogrenme, 10) }) continue
                // Her tür bir bölümde sınanır. Aynı bölüme düşen türler onun çalışmasını bölüşür: bir pencereyi tek model yargılar.
                val yer = HashMap<Int, Int>(); if (tur >= 2) for (t in 0 until tur) (0 until kac).filter { k -> dag.getValue(k).any { turu(l[it]) == t } && yeter(ogrenme(k, t), 1) }.minByOrNull { k -> yer.values.count { it == k } * kac + (k - t).mod(kac) }?.let { yer[t] = it }
                return (b + yer.map { (t, k) -> val es = yer.filterValues { it == k }.keys.sorted(); Bolum(1, ogrenme(k, t), dag.getValue(k).filter { turu(l[it]) == t } + cal.getValue(k).filterIndexed { i, _ -> i % es.size == es.indexOf(t) }) }).map { gunuSakla(l, it) } }
            return null }

        private class Puan(val puan: Float, val sinir: Float, val calisma: Int, val bilinen: Int, val yeni: Int, val adimlar: Map<Int, Int>, val dogrular: Map<Int, Int>) {
            fun sonuc(sureler: Map<Int, Int>, n: Int, ayik: Int, oturum: Int, dar: Boolean) = Sonuc(calisma, bilinen, yeni, adimlar, dogrular, sureler, n, ayik, oturum, dar)
        }

        private fun puanla(l: List<Ornek>, f: Array<FloatArray>): Puan {
            // Eşik: görülmemiş çalışmanın yüzde beşi. Tek pencere uyarı vermez, dağınık yanılmaları süzgeç eler. Hiçbir davranış tek
            // başına yüzde on beşten çok yanılmayla karşılaşmaz, yoksa yüzde beşin tamamı seyrek olana, örneğin düşünmeye denk gelebilir.
            fun ucu(s: List<Float>, p: Float) = s.sorted()[((1 - p) * (s.size - 1)).toInt()]
            fun esik(t: Int): Float { val s = l.indices.filter { !l[it].dagilma && !f[t][it].isNaN() }; if (s.isEmpty()) return Float.NaN
                return (s.groupBy { l[it].davranis / 10 }.values.filter { q -> (q.size >= maxOf(25, s.size / 20) || q.size >= 12 && l[q[0]].ad == Ad.DUSUNME) && q.map { l[it].kayit * 100 + l[it].blok }.distinct().size >= 2 }.map { g -> ucu(g.map { f[t][it] }, YANLIS_TEK) } + ucu(s.map { f[t][it] }, YANLIS_PAY)).max() }
            val e = floatArrayOf(esik(0), esik(1)); val s = if (e[0].isNaN()) 0f else e[0]
            // Hiç gösterilmemiş tür ayrı modellerle sınanır, sınırı da onlarındır.
            fun yakala(t: Int, sec: (Ornek) -> Boolean = { true }): Float { val k = l.indices.filter { l[it].dagilma && !f[t][it].isNaN() && sec(l[it]) }; return if (k.isEmpty()) Float.NaN else k.count { f[t][it] > (if (e[t].isNaN()) 0f else e[t]) }.toFloat() / k.size }
            fun dogru(sec: (Ornek) -> Boolean = { true }): Float { val k = l.indices.filter { !l[it].dagilma && !f[0][it].isNaN() && sec(l[it]) }; return if (k.isEmpty()) Float.NaN else k.count { f[0][it] <= s }.toFloat() / k.size }
            fun yuz(x: Float) = if (x.isNaN()) -1 else (x * 100).roundToInt()
            val b = yakala(0); val y = yakala(1); val by = if (b.isNaN()) 0f else b; val yy = if (y.isNaN()) by else y
            return Puan(0.6f * by + 0.4f * yy, s, yuz(dogru()).coerceAtLeast(0), yuz(by), yuz(y), l.filter { it.dagilma && !it.gosteri }.map { it.ad }.distinct().sorted().associateWith { a -> yuz(yakala(0) { it.ad == a }) }, l.filter { !it.dagilma }.map { it.ad }.distinct().sorted().associateWith { a -> yuz(dogru { it.ad == a }) })
        }

        /** Çıktının olasılığa çevrilmesi (Platt). Yalnız eğim öğrenilir, sınır yanlış payından gelir. */
        private fun platt(l: List<Ornek>, f: Array<FloatArray>, s: Float): Float {
            val q = l.indices.filter { !f[0][it].isNaN() }; if (q.isEmpty()) return 1f
            val nb = q.count { l[it].dagilma }.coerceAtLeast(1); val ni = (q.size - nb).coerceAtLeast(1); var a = 1f
            repeat(200) { var g = 0f; var h = 0.05f; for (i in q) { val x = f[0][i] - s; val y = if (l[i].dagilma) 1f else 0f; val w = if (l[i].dagilma) 1f / nb else 1f / ni; val p = OdakModeli.sigmoid(a * x); g += w * (p - y) * x; h += w * p * (1 - p) * x * x }; a = (a - g / h * 0.5f).coerceIn(0.8f, 8f) }
            return a
        }

        /** LIBSVM'in hazır matris biçimi. Satırın başında sıra numarası durur. Matris bakışımlı olduğu için hücreler iki satırda ortaktır. */
        private fun matris(n: Int): Array<Array<svm_node>> {
            val x = Array(n) { i -> arrayOfNulls<svm_node>(n + 1).also { it[0] = svm_node().apply { value = (i + 1).toDouble() } } }
            for (i in 0 until n) for (j in 0..i) svm_node().let { x[i][j + 1] = it; x[j][i + 1] = it }
            @Suppress("UNCHECKED_CAST") return x as Array<Array<svm_node>>
        }
        /** Çekirdeği matrise yazar. Önceki çekirdekle kurulan modeller artık kullanılamaz. */
        private fun doldur(x: Array<Array<svm_node>>, g: Array<FloatArray>, gama: Float) {
            for (i in g.indices) for (j in 0..i) x[i][j + 1].value = if (gama == 0f) g[i][j].toDouble() else exp(-gama * max(0f, g[i][i] + g[j][j] - 2 * g[i][j])).toDouble() }

        private fun kurSvm(l: List<Ornek>, x: Array<Array<svm_node>>, sec: List<Int>, a: Ayar, onbellek: Int, bak: () -> Unit): svm_model? {
            val s = sec.flatMap { i -> List(l[i].kat) { i } }; val nb = s.count { l[it].dagilma }; if (nb == 0 || nb == s.size) return null
            val p = svm_problem().apply { this.l = s.size; this.x = Array(s.size) { x[s[it]] }; y = DoubleArray(s.size) { if (l[s[it]].dagilma) 1.0 else -1.0 } }
            val q = svm_parameter().apply { svm_type = svm_parameter.C_SVC; kernel_type = svm_parameter.PRECOMPUTED; C = a.c; cache_size = onbellek.toDouble(); eps = 0.005; shrinking = 1; nr_weight = 2; weight_label = intArrayOf(1, -1); weight = doubleArrayOf((s.size - nb).toDouble() / nb, 1.0) }
            denetim.set(bak); return try { svm.svm_train(p, q) } finally { denetim.remove() }.also { m -> for (i in m.SV.indices) m.sv_indices[i] = m.SV[i][0].value.toInt() }
        }

        private fun cikti(m: svm_model, x: Array<svm_node>): Float { val d = DoubleArray(1); svm.svm_predict_values(m, x, d); return (if (m.label[0] == 1) d[0] else -d[0]).toFloat() }

        /** Birbirinden en farklı gerçek pencereler. Her davranıştan en az birkaçı bulunur. */
        private fun temsilci(gercek: List<Int>, l: List<Ornek>, z: Array<FloatArray>): List<Int> {
            fun sec(s: List<Int>, n: Int): List<Int> { if (s.size <= n) return s
                val r = arrayListOf(s[0]); val d = FloatArray(s.size) { uzaklik(z[s[it]], z[s[0]]) }
                while (r.size < n) { val i = d.indices.maxByOrNull { d[it] }!!; r.add(s[i]); for (k in d.indices) d[k] = min(d[k], uzaklik(z[s[k]], z[s[i]])) }
                return r }
            fun pay(s: List<Int>, n: Int) = s.groupBy { l[it].ad }.values.flatMap { sec(it, max(8, n * it.size / s.size)) }
            return pay(gercek.filter { !l[it].dagilma }, TEMSIL_CALISMA) + pay(l.indices.filter { l[it].dagilma }, TEMSIL_DAGILMA)
        }

        /** Başka bir beş dakikanın penceresi en yakın temsilciye ne kadar uzak: yüzde 95'i bunun altında. */
        private fun taniSiniri(gercek: List<Int>, l: List<Ornek>, z: Array<FloatArray>, t: List<Int>): Float {
            val d = gercek.filter { !l[it].dagilma }.map { i -> t.filter { l[it].kayit != l[i].kayit || kotlin.math.abs(l[it].bas - l[i].bas) >= Akis.PENCERE * 2 }.minOfOrNull { uzaklik(z[it], z[i]) } ?: 1f }.sorted()
            return (if (d.isEmpty()) 1f else d[(d.size * 0.95f).toInt().coerceAtMost(d.size - 1)]) * 1.25f + 0.05f
        }
    }
}
