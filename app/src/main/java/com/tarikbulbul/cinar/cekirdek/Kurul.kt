package com.tarikbulbul.cinar.cekirdek

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Kurul: kararı veren beş yöntemin (üyenin) her soruda ne dediği ve kullanıcının yanıtı.
 *
 * Başta söz, elle kurulmuş zincirindir (öneri): belirtiler, hareket modeli, derin ağ, seyir ve öğrenci sırayla birbirinin üstüne katılır.
 * Yanıtlar biriktikçe her üyenin iki yanıtta ne kadar isabetli olduğu, hangi durumda (göz görünüyor mu, ortam, saat, iş,
 * davranış tanıdık mı) daha çok yanıldığı öğrenilir. Az isabetli üyenin payı küçülür, çok isabetlininki büyür. Öğrenilen
 * birleşim, görmediği günlerde öneriden belirgin biçimde iyi çıkmazsa kullanılmaz.
 *
 * Eğitilen üye söz hakkını sınavından alır (Belge): kullanıcının onayladığı, üyenin görmediği bölümlerdeki isabeti. Önerinin
 * payları ona göre dağılır, yanıtlar da ona göre tartılır. Yanıtlar üyeyi yalanlarsa sözü birkaç yanıtta geri alınır.
 *
 * Öğrenci sınavını geçene dek sessizdir: ne dediği yazılır, payı sıfırdır. Sözü alınca yanıtlarda bir geçmişi hazır olur.
 *
 * Kayıtlar soru sorulduğu andaki yargılardır. Üyeler o yanıtı daha öğrenmemiştir: buradaki isabet ezberle yükselmez.
 */
class Kurul {
    /**
     * l: üyelerin ham logiti, dağılma lehine (bilinmeyen NaN). w0: önerinin o anki payları. son: sistemin son logiti.
     * k: o anki duyarlılık kaydırması. denge: Karne'nin o anki kayması; yalnız önerinindir, öğrenilen birleşim kaymayı kendi öğrenir. b: bağlam, BOYUT sırasıyla, -1 bilinmiyor.
     * oturum: yanıtın verildiği serbest eğitimin başlangıcı. 0: olağan soru ya da uyarı.
     */
    class Not(val z: Long, val rastgele: Boolean, val etiket: Int, val l: FloatArray, val w0: FloatArray, val son: Float, val k: Float, val b: IntArray, val oturum: Long = 0L, val denge: Float = 0f) {
        val dagilma: Boolean get() = etiket == Etiket.DAGILMA
        val kesin: Boolean get() = etiket == Etiket.ODAK || etiket == Etiket.DAGILMA
        val sinif: Int get() = if (dagilma) 1 else 0
        fun gorus(i: Int) = l[i].isFinite()
        fun dogru(i: Int) = (l[i] + k > 0f) == dagilma
    }

    /**
     * Eğitilmiş bir üyenin sınavı: eğitimine girmemiş, kullanıcının onayladığı bölümler. Üst üste binen pencereler tek bölümdür.
     * surum: üyenin yeni verilerle kurulduğu zaman. Ondan önceki yanıtlar başka bir modeli anlatır, az sayılır. tepe: gördüğü en geniş sınav.
     */
    class Belge(val surum: Long, val odak: AgModeli.Sayi, val dagilma: AgModeli.Sayi, val tepe: Int = odak.n + dagilma.n) {
        /** Sınıf başına başlangıç inancı. Az bölümde olağan önsele çekilir. */
        fun onsel(sinif: Int): Float { val q = if (sinif == 1) dagilma else odak; return (q.dogru + KAPPA * PI) / (q.n + KAPPA) }
        val guven: Float get() = (onsel(0) + onsel(1)) / 2
        val ayni: String get() = "$surum ${odak.dogru} ${odak.n} ${dagilma.dogru} ${dagilma.n} $tepe"
    }

    /** Öğrenilen sayılar. sinif: üyenin iki yanıttaki isabeti (odak, dağılma). baglam: aynı isabet bir bağlamda. a, b: kalibrasyon. g, c: yığma. */
    class Parametre(val sinif: Array<FloatArray>, val baglam: HashMap<Long, FloatArray>, val a: FloatArray, val b: FloatArray, val g: FloatArray, val c: Float, val sustur: BooleanArray, val n: Int, /** Üyelerin başlangıçtaki güveni: sınavları, yoksa ortak önsel. */ val onsel: FloatArray = FloatArray(UYE) { PI }, private val belgeli: BooleanArray = BooleanArray(UYE)) {
        /** Dengeli güven: iki yanıtın isabetinin ortalaması. */
        fun guven(i: Int) = (sinif[i][0] + sinif[i][1]) / 2
        fun guven(i: Int, bag: IntArray): Float { val r = guven(i); var s = r
            for (d in 0 until BOYUT) { if (bag[d] < 0) continue; val q = baglam[anahtar(i, d, bag[d])] ?: continue; s += (q[0] + q[1]) / 2 - r }
            return s.coerceIn(0f, 1f) }
        /** Önerideki payın çarpanı. Önsel isabette 1, yazı turada 0. Belirtiler hiç susmaz: öteki üyeler yokken karar onundur. */
        fun carpan(i: Int, bag: IntArray, haric: Int = -1): Float {
            if (i == haric) return 0f
            val m = ((guven(i, bag) - 0.5f) / (onsel[i] - 0.5f)).coerceIn(0f, 1.5f)
            return if (i == ESKI) max(m, 0.25f) else if (sustur[i]) 0f else m
        }
        /**
         * Sınavla söz almış üyenin önerideki payının ne kadarı duruyor, 0-1. Deneyimin payını ve kapısını beklemez: sözü sınavla hemen
         * verilen üye, yanıtlar onu yalanlarsa hemen susar. Büyütmez; sınavı olmayan üyede 1'dir.
         */
        val geri = FloatArray(UYE) { i -> if (!belgeli[i]) 1f else ((guven(i) - GERI_ALT) / (min(onsel[i], GERI_UST) - GERI_ALT)).coerceIn(0f, 1f) }
        fun oneri(l: FloatArray, w0: FloatArray): Float = Kurul.oneri(l, if (belgeli.any { it }) FloatArray(UYE) { w0[it] * geri[it] } else w0)
        /** Öğrenilen birleşim, kaydırmasız. Payların toplamı 1'dir, g en çok 1,5. */
        fun ogrenilen(l: FloatArray, w0: FloatArray, bag: IntArray, haric: Int = -1): Float? {
            val u = FloatArray(UYE) { i -> if (w0[i] > 0f && l[i].isFinite()) w0[i] * carpan(i, bag, haric) else 0f }; val s = u.sum()
            if (s < 1e-4f) return null
            var z = c; for (i in 0 until UYE) if (u[i] > 0f) z += u[i] / s * g[i] * (a[i] * l[i] + b[i]); return z
        }
    }

    /** katki: üye çıkarılınca dengeli isabetteki kayıp ve %90 aralığı. Eksiyse üye zarar veriyordur. */
    class UyeOzet(val dogru: IntArray, val sayi: IntArray, val guven: Float, val carpan: Float, val a: Float, val b: Float, val g: Float, val katki: FloatArray?, val susturuldu: Boolean, val belge: Belge? = null, /** Payın geldiği yer: sınav, yeterince yanıt gelince yanıt. Sınavı olmayanda null. */ val kaynak: String? = null)
    /** İki üyenin yanılgıları ne kadar birlikte: phi katsayısı. */
    class Iliski(val i: Int, val j: Int, val phi: Float, val n: Int)
    /** uye == UYE: sistemin son kararı. genel: o üyenin bütün kayıtlardaki isabeti, yüzde. */
    class Oruntu(val uye: Int, val boyut: Int, val deger: Int, val dogru: Int, val n: Int, val genel: Int)
    /** Yalnız rastgele sorular. dogru, sayi: üye başına, sonda sistem. */
    class Hafta(val hafta: Int, val dogru: IntArray, val sayi: IntArray)
    /** Görmediği günlerdeki rastgele sorularda dengeli isabet: öneri ve öğrenilen birleşim. */
    class Sinama(val n: Int, val oneri: Float, val kurul: Float, /** Farkın hatası. */ val hata: Float, /** İki yanıttan da yeterince var mı. */ val yeter: Boolean)

    /** pay: deneyimin karardaki payı. kapi kapalıysa 0: söz önerinindir. */
    class Durum(val p: Parametre, val uyeler: List<UyeOzet>, val iliskiler: List<Iliski>, val oruntuler: List<Oruntu>, val haftalar: List<Hafta>, val sinama: Sinama?, val kapi: Boolean, val deneyim: Float) {
        val pay: Float get() = if (kapi) deneyim else 0f
        /** Deneyim önerinin önüne geçti: karnenin derin ağ çarpanı artık gerekmez, iki kez düzeltilmesin. */
        val etkin: Boolean get() = pay >= 0.5f
    }

    val notlar = ArrayList<Not>()
    /** Yazan iş parçacığı hesaplar, hazır olunca yerine konur. */
    @Volatile var durum: Durum? = null
    /** Şimdiki bağlam: saniyede bir verilir. */
    @Volatile var ortam = -1
    @Volatile var isi = -1
    /** Son birleştirmede üyelerin payının öneriye göre çarpanı. 1: değişmedi. */
    val carpanlar = FloatArray(UYE) { 1f }

    /** Üye başına sınav, yoksa null. Değişince yeni dizi konur. */
    @Volatile var belgeler: Array<Belge?> = arrayOfNulls(UYE)
        private set
    /**
     * Üyenin şimdiki modelinin sınavı. Sınav belirgin genişlediyse model yeni verilerle kurulmuştur, yeni sürüm sayılır; günlük ince
     * ayar ve açı değişimi sürümü değiştirmez. Dönüş: değişti mi.
     */
    fun belgele(i: Int, z: Long, odak: AgModeli.Sayi, dagilma: AgModeli.Sayi): Boolean { val e = belgeler[i]; val n = odak.n + dagilma.n
        val b = if (odak.n == 0 || dagilma.n == 0) null else if (e == null || n > e.tepe * 1.2f + 4) Belge(z, odak, dagilma) else Belge(e.surum, odak, dagilma, e.tepe)
        if (b?.ayni == e?.ayni) return false
        belgeler = belgeler.copyOf().also { it[i] = b }; return true }

    /**
     * Önerinin payları. Sınavı olan üye yoksa zincirdir. Varsa: belirtilerin payı zincirdeki kadardır, geri kalanı üyelere güçleriyle
     * ve sınavdaki becerilerinin karesiyle orantılı dağılır. Zincirdeki sıra pay vermez, sınavda iyi olan verir.
     */
    fun paylar(wh: Float, wa: Float, ws: Float, w: FloatArray, wo: Float = 0f) { Kurul.paylar(wh, wa, ws, w, wo)
        val b = belgeler; if (b.all { it == null }) return
        val q = floatArrayOf(0f, wh, wa, ws, wo); var t = 0f
        for (i in 1 until UYE) { val k = 2 * (b[i]?.guven ?: PI) - 1; q[i] *= max(k, 0.02f).let { it * it }; t += q[i] }
        if (t > 0f) { val s = 1 - w[ESKI]; for (i in 1 until UYE) w[i] = s * q[i] / t } }

    fun ekle(n: Not) { notlar.add(n); while (notlar.size > EN_COK) notlar.removeAt(0) }

    /** Kayıtlardaki bir bağlam değeri değişir: ortam birleşti (yeni numarası) ya da iş silindi (-1). Yanıtlar kalır. Dönüş: değişen var mı. */
    fun degistir(boyut: Int, eski: Int, yeni: Int): Boolean { var d = false
        for (i in notlar.indices) { val n = notlar[i]; if (n.b[boyut] == eski) { d = true; notlar[i] = Not(n.z, n.rastgele, n.etiket, n.l, n.w0, n.son, n.k, n.b.copyOf().also { it[boyut] = yeni }, n.oturum, n.denge) } }
        return d }

    /** Kullanıcı yanıtını düzeltti, [Etiket.YOK]: sildi. Serbest eğitimin notlarına dokunulmaz. Dönüş: değişen var mı. */
    fun duzelt(z: Long, eski: Int, yeni: Int): Boolean { var d = false
        for (i in notlar.indices.reversed()) { val n = notlar[i]; if (n.z == z && n.etiket == eski && n.oturum == 0L) { d = true; if (yeni == Etiket.YOK) notlar.removeAt(i) else notlar[i] = Not(n.z, n.rastgele, yeni, n.l, n.w0, n.son, n.k, n.b, n.oturum, n.denge) } }
        return d }

    /** ortam, isi: soru sorulduğu andaki; verilmezse şimdiki. */
    fun baglam(z: Long, goz: Float, tanidik: Float, ortam: Int = this.ortam, isi: Int = this.isi): IntArray = intArrayOf(if (goz.isNaN()) -1 else if (goz >= 0.5f) 1 else 0,
        if (ortam > 0) ortam else -1, saatDilimi(z), if (isi > 0) isi else -1, if (tanidik.isNaN()) -1 else if (tanidik < TANIDIK) 0 else 1)

    /** Öneri ile öğrenilenin karışımı, kaydırmasız. Deneyim yoksa null: söz önerinindir. */
    fun birlestir(l: FloatArray, w0: FloatArray, bag: IntArray): Float? {
        val d = durum ?: run { carpanlar.fill(1f); return null }
        val e = d.pay; val k = if (e <= 0f) null else d.p.ogrenilen(l, w0, bag)
        if (k == null) { for (i in 0 until UYE) carpanlar[i] = d.p.geri[i]; return if (d.p.geri.all { it == 1f }) null else d.p.oneri(l, w0) }
        for (i in 0 until UYE) carpanlar[i] = (1 - e) * d.p.geri[i] + e * d.p.carpan(i, bag)
        return (1 - e) * d.p.oneri(l, w0) + e * k
    }

    /** İlk satır sürümdür. Sürüm 1 (4.4) sürüm satırı taşımaz. Olağan yanıtın satırı iki sürümde aynıdır, serbest eğitimin yanıtında sona oturum eklenir. Sürüm 3: sınavlar, 'b' ile başlayan satırlarda. Sürüm 4: oturumdan sonra denge; ondan önce kaydırmanın içindeydi. Sürüm 5: öğrenci beşinci üyedir; eski satırlarda görüşü bilinmez, payı sıfırdır. */
    fun yaz(): String = if (notlar.isEmpty() && belgeler.all { it == null }) "" else (listOf("kurul $SURUM") + belgeler.withIndex().mapNotNull { (i, b) -> b?.let { "b $i ${it.ayni}" } } + notlar.map { n -> (listOf(n.z, if (n.rastgele) 1 else 0, n.etiket) + n.l.toList() + n.w0.toList() + listOf(n.son, n.k) + n.b.toList() + (if (n.denge != 0f) listOf(n.oturum, n.denge) else if (n.oturum == 0L) emptyList() else listOf(n.oturum))).joinToString(" ") }).joinToString("\n")
    fun oku(m: String) { notlar.clear(); belgeler = arrayOfNulls(UYE)
        val u = if ((m.substringBefore('\n').removePrefix("kurul ").toIntOrNull() ?: 1) >= 5) UYE else OGRENCI; val alan = alan(u)
        for (s in m.split('\n')) { val p = s.split(' ')
        if (p[0] == "b") { val q = p.drop(1).mapNotNull { it.toLongOrNull() }; if (q.size == 7 && q[0] in 1L until UYE && q[2] in 0..q[3] && q[4] in 0..q[5] && q[3] > 0 && q[5] > 0) belgeler[q[0].toInt()] = Belge(q[1], AgModeli.Sayi(q[2].toInt(), q[3].toInt()), AgModeli.Sayi(q[4].toInt(), q[5].toInt()), q[6].toInt()); continue }
        if (p.size !in alan..alan + 2) continue
        val f = p.subList(3, 5 + 2 * u).map { it.toFloatOrNull() ?: Float.NaN }
        val n = Not(p[0].toLongOrNull() ?: continue, p[1] == "1", p[2].toIntOrNull() ?: continue, FloatArray(UYE) { if (it < u) f[it] else Float.NaN }, FloatArray(UYE) { if (it < u) f[u + it] else 0f }, f[2 * u], f[2 * u + 1], IntArray(BOYUT) { p[5 + 2 * u + it].toIntOrNull() ?: -1 }, if (p.size == alan) 0L else p[alan].toLongOrNull()?.takeIf { it > 0 || it == 0L && p.size == alan + 2 } ?: continue, if (p.size < alan + 2) 0f else p[alan + 1].toFloatOrNull()?.takeIf { it.isFinite() } ?: continue)
        if (n.z > 0 && n.etiket in Etiket.ODAK..Etiket.DAGILMA && n.l.none { it.isInfinite() } && n.w0.all { it in 0f..1f } && n.k.isFinite() && !n.son.isInfinite()) notlar.add(n) } }

    companion object {
        /** DikkatMotoru.yargi dizisinin boyu. */
        const val YARGI = 17
        const val SURUM = 5
        /** Yargıların alan alan ortalaması. Ondan az saniyeden yargı çıkmaz, beşten az saniyede bilinen alan bilinmiyor sayılır. */
        fun ortala(l: List<FloatArray>): FloatArray? = if (l.size < 10) null else FloatArray(YARGI) { i -> l.map { it[i] }.filter { !it.isNaN() }.let { if (it.size < 5) Float.NaN else it.average().toFloat() } }
        /** Bir anın kaydı. v: [ortala]nın sonucu, DikkatMotoru.yargi sırasıyla. */
        fun not(z: Long, rastgele: Boolean, etiket: Int, v: FloatArray, b: IntArray, oturum: Long = 0L) = Not(z, rastgele, etiket, floatArrayOf(v[0], v[6], v[2], v[5], v[15]), floatArrayOf(v[7], v[8], v[9], v[10], v[16]), v[3], v[13], b, oturum, v[14])
        const val UYE = 5; const val ESKI = 0; const val HAREKET = 1; const val DERIN = 2; const val SEYIR = 3; const val OGRENCI = 4
        val UYE_ADI = arrayOf("Belirtiler", "Hareket modeli", "Derin ağ", "Seyir", "Öğrenci", "Son karar")
        /** Bağlam boyutları: göz görünüyor mu, ortam, saat dilimi, iş, davranış tanıdık mı. */
        const val BOYUT = 5; const val GOZ = 0; const val ORTAM = 1; const val SAAT = 2; const val IS = 3; const val TANI = 4
        /** Dosyada bir olağan yanıtın alan sayısı. */
        private fun alan(uye: Int) = 5 + 2 * uye + BOYUT
        const val PI = 0.7f; const val KAPPA = 6f; const val KAPPA_B = 6f
        const val YARI_OMUR = 30 * 86_400_000f
        const val TANIDIK = 0.35f
        /** Sınavın yanıt karşısındaki etkin sayısı, sınıf başına. Sınav kaç bölümden gelirse gelsin bu kadardır: gösteri doğal davranışın yerine sayılmaz. */
        const val KAPPA_S = 4f
        /** Sınavla verilen sözün geri alınması: dengeli isabet inancı üst sınırdayken söz tamdır, alt sınırda biter. */
        const val GERI_UST = 0.75f; const val GERI_ALT = 0.6f
        /** Yeni verilerle kurulan üyenin eski sürümüne verilmiş yanıtların ağırlığı. Toplamı sınıf başına bir yanıtı geçmez. */
        const val ESKI_SURUM = 0.3f
        const val EN_COK = 3_000; const val EN_AZ_YIGMA = 40
        const val LAMBDA = 3f; const val LAMBDA_Y = 4f
        /** Bir serbest eğitim, kaç anı sorulursa sorulsun en çok bu kadar yanıt sayılır. */
        const val OTURUM = 5f
        const val GUN = 86_400_000L
        /** Öğrenilen birleşim, öneriden iyi olduğu tek yönlü %90 kanıtla görülünce kullanılır. */
        const val KANIT = 1.28f

        fun anahtar(i: Int, d: Int, v: Int): Long = (i.toLong() shl 56) or (d.toLong() shl 48) or (v.toLong() and 0xFFFFFFFFL)
        fun saatDilimi(z: Long): Int = Calendar.getInstance().apply { timeInMillis = z }.get(Calendar.HOUR_OF_DAY) / 6

        /** Sınavsız ve başka günlerin yanıtı daha yetmeyen üyenin payı. SINAV_PAY: gösteriden gelen sınavın verebileceği en çok pay, ötesini doğal yanıtlar açar. */
        const val ILK_PAY = 0.15f; const val SINAV_PAY = 0.45f
        /** Güven aralığının alt sınırı yazı turayı aştıkça büyür, 0-1. */
        fun guvenPayi(o: AgModeli.Sayi, d: AgModeli.Sayi) = (((o.alt + d.alt) / 2 - 0.5f) / 0.3f).coerceIn(0f, 1f)
        /**
         * Eğitilmiş bir üyenin söz hakkı. Eğitim biter bitmez sınavından gelir: görmediği, kullanıcının onayladığı bölümler (hep: onlarla
         * birlikte bütün yanıtlar). Gösteri doğal davranış değildir, bu yüzden tavanı SINAV_PAY'dir. olgun: başka günlerin rastgele
         * yanıtları tek başına konuşmaya ne kadar yakın, 0-1. Söz, basamaksız olarak sınavdan yanıtlara (dogal, tavanı enCok) geçer.
         */
        fun soz(dogalO: AgModeli.Sayi, dogalD: AgModeli.Sayi, olgun: Float, hepO: AgModeli.Sayi, hepD: AgModeli.Sayi, sinavO: AgModeli.Sayi, sinavD: AgModeli.Sayi, enCok: Float, tavan: Float = SINAV_PAY): Float {
            val n = min(sinavO.n, sinavD.n).toFloat(); val t = olgun.coerceIn(0f, 1f)
            return (1 - t) * guvenPayi(hepO, hepD) * (ILK_PAY + (tavan - ILK_PAY) * n / (n + 5f)) + t * guvenPayi(dogalO, dogalD) * enCok
        }

        /** Bu kadar açık konuşan üyenin sözü belirgindir, logit. */
        private const val BELIRGIN = 1f
        /**
         * Söz hakkı olan iki üye o saniyede belirgin ve ters yönde konuşuyor mu. y: DikkatMotoru.yargi sırasıyla; eskimiş görüş orada NaN'dır.
         * Yön, kararınki gibi duyarlılık kaydırmasıyla okunur. carpan: [carpanlar]; Kurul'un susturduğu üye ve sessiz öğrenci sayılmaz.
         */
        fun celiski(y: FloatArray, carpan: FloatArray? = null): Boolean { val n = not(0L, false, Etiket.YOK, y, IntArray(0)); var odak = false; var dagilma = false
            for (i in 0 until UYE) { if (!n.gorus(i) || n.w0[i] * (carpan?.get(i) ?: 1f) <= 0f) continue
                val l = n.l[i] + n.k; if (l > BELIRGIN) dagilma = true else if (l < -BELIRGIN) odak = true }
            return odak && dagilma }

        /** Zincirin açılımı: hareket modeli belirtilerin, derin ağ ikisinin, seyir üçünün, öğrenci (wo) hepsinin üstüne katılır. Toplam 1'dir. */
        fun paylar(wh: Float, wa: Float, ws: Float, w: FloatArray, wo: Float = 0f) { w[ESKI] = (1 - wh) * (1 - wa) * (1 - ws) * (1 - wo); w[HAREKET] = wh * (1 - wa) * (1 - ws) * (1 - wo); w[DERIN] = wa * (1 - ws) * (1 - wo); w[SEYIR] = ws * (1 - wo); w[OGRENCI] = wo }

        /** Önerinin kararı, kaydırmasız: payların ağırlıklı ortalaması. */
        fun oneri(l: FloatArray, w0: FloatArray): Float { var s = 0f; var w = 0f
            for (i in 0 until UYE) if (w0[i] > 0f && l[i].isFinite()) { s += w0[i] * l[i]; w += w0[i] }
            return if (w > 0f) s / w else if (l[ESKI].isFinite()) l[ESKI] else 0f }

        /** Rastgele soru bütün günü temsil eder. Seçilmiş anlar ve uyarılar daha hafif sayılır. Eski yanıt yavaşça unutulur. */
        private fun agirlik(n: Not, simdi: Long) = exp(-(simdi - n.z).coerceAtLeast(0) / (YARI_OMUR / 0.6931f)) * if (n.rastgele) 1f else 0.6f
        /** Yanıt başına etkin sayı. Bir serbest eğitimin yanıtları aynı saatin ve aynı oturuşundur, birbirini yineler. Olağan yanıt 1'dir. */
        private fun etkin(q: List<Not>): FloatArray { val m = q.filter { it.oturum != 0L }.groupingBy { it.oturum }.eachCount(); return FloatArray(q.size) { j -> m[q[j].oturum]?.let { min(1f, OTURUM / it) } ?: 1f } }

        /** e: deneyimin payı. haric: çıkarılan üye. Sonuç kaydırmalı. */
        private fun tahmin(p: Parametre, n: Not, e: Float, haric: Int = -1): Float { val o = p.oneri(n.l, n.w0)
            val k = p.ogrenilen(n.l, n.w0, n.b, haric) ?: return o + n.denge + n.k; return (1 - e) * (o + n.denge) + e * k + n.k }

        /** Dengeli isabet: iki yanıtın isabeti ayrı ayrı, sonra ortalaması. Dağılma yanıtı seyrektir, böylece ezilmez. */
        private fun dengeli(d: BooleanArray, y: BooleanArray): Float { val t = IntArray(2); val q = IntArray(2)
            for (j in d.indices) { val c = if (y[j]) 1 else 0; t[c]++; if (d[j]) q[c]++ }
            val o = (0..1).filter { t[it] > 0 }.map { q[it].toFloat() / t[it] }; return if (o.isEmpty()) 0f else o.average().toFloat() }

        /** Küçük lojistik bağlanım, Newton adımlarıyla. merkez: önselin ortası, lam: ona çekme gücü. off: sabit kaydırma. */
        private fun newton(x: List<FloatArray>, y: List<Boolean>, w: List<Float>, off: List<Float>, merkez: FloatArray, lam: Float): FloatArray {
            val m = merkez.size; val p = DoubleArray(m) { merkez[it].toDouble() }
            for (adim in 0 until 15) {
                val gr = DoubleArray(m) { 2.0 * lam * (p[it] - merkez[it]) }; val h = Array(m) { r -> DoubleArray(m).also { it[r] = 2.0 * lam } }
                for (j in x.indices) { var z = off[j].toDouble(); for (k in 0 until m) z += p[k] * x[j][k]
                    val s = 1 / (1 + exp(-z)); val e = s - (if (y[j]) 1.0 else 0.0); val v = s * (1 - s)
                    for (k in 0 until m) { gr[k] += w[j] * e * x[j][k]; for (r in 0 until m) h[k][r] += w[j] * v * x[j][k] * x[j][r] } }
                val d = coz(h, gr) ?: break; var en = 0.0
                for (k in 0 until m) { val q = d[k].coerceIn(-1.0, 1.0); p[k] -= q; en = max(en, abs(q)) }
                if (en < 1e-4) break
            }
            return FloatArray(m) { p[it].toFloat() }
        }
        private fun coz(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? { val n = b.size; val m = Array(n) { a[it].copyOf() }; val v = b.copyOf()
            for (c in 0 until n) { val p = (c until n).maxBy { abs(m[it][c]) }; if (abs(m[p][c]) < 1e-12) return null
                val t = m[c]; m[c] = m[p]; m[p] = t; val u = v[c]; v[c] = v[p]; v[p] = u
                for (r in c + 1 until n) { val f = m[r][c] / m[c][c]; for (k in c until n) m[r][k] -= f * m[c][k]; v[r] -= f * v[c] } }
            val x = DoubleArray(n); for (r in n - 1 downTo 0) { var s = v[r]; for (k in r + 1 until n) s -= m[r][k] * x[k]; x[r] = s / m[r][r] }; return x }

        /** İki yanıtın toplam ağırlığı eşitlenir (en çok 4 kat). Kararın logiti kanıttır, dağılmanın seyrekliğini motorun süzgeci ayrıca sayar: burada da öğrenilseydi iki kez sayılırdı. */
        private fun dengele(q: List<Not>, w: List<Float>): List<Float> { val t = FloatArray(2); q.forEachIndexed { j, n -> t[n.sinif] += w[j] }
            if (t[0] == 0f || t[1] == 0f) return w
            val k = FloatArray(2) { ((t[0] + t[1]) / (2 * t[it])).coerceAtMost(4f) }; return q.mapIndexed { j, n -> w[j] * k[n.sinif] } }

        /** Bir öğrenmenin tamamı. p: kullanılan birleşim, susturma kararı ve ondan sonra öğrenilen yığmayla. */
        private class Ogrenim(val p: Parametre, val katki: Array<FloatArray?>, val iliski: List<Iliski>)

        /**
         * Üyelerin isabeti (Beta önseli, 30 günde yarıya inen unutma), bağlamdaki sapmaları, kalibrasyonu, susturma ve yeterli yanıt
         * varsa yığma. Hepsi önsele çekilir: az yanıtla sonuç öneriden pek ayrılmaz. Yalnız l'deki yanıtlara bakar.
         */
        private fun egit(l: List<Not>, simdi: Long, belge: Array<Belge?>): Ogrenim {
            val onsel = FloatArray(UYE) { max(belge[it]?.guven ?: PI, GERI_ALT + 0.05f) }; val belgeli = BooleanArray(UYE) { belge[it] != null }
            val q = l.filter { it.kesin }; val es = etkin(q); val w = q.mapIndexed { j, n -> agirlik(n, simdi) * es[j] }; val wd = dengele(q, w)
            // Üye yeni verilerle kurulduysa eski modelin yanıtları onu az anlatır: ne kötü geçmiş yenisini susturur, ne iyi geçmiş kötüsünü taşır.
            fun eski(i: Int, n: Not) = belge[i]?.let { n.z < it.surum } == true
            val ek = Array(UYE) { i -> FloatArray(2) { c -> var t = 0f; for (j in q.indices) if (q[j].sinif == c && eski(i, q[j])) t += w[j]; min(ESKI_SURUM, 1f / max(t, 1e-3f)) } }
            fun carp(i: Int, n: Not) = if (eski(i, n)) ek[i][n.sinif] else 1f
            val uw = List(UYE) { i -> if (belge[i] == null) w else w.mapIndexed { j, x -> x * carp(i, q[j]) } }
            fun say(ix: Iterable<Int>, dagilma: Boolean): Float { var s = 0f; for (j in ix) if (q[j].dagilma == dagilma) s += es[j]; return s }
            val sinif = Array(UYE) { FloatArray(2) }; val baglam = HashMap<Long, FloatArray>()
            for (i in 0 until UYE) {
                val d = FloatArray(2); val t = FloatArray(2); val w = uw[i]
                q.forEachIndexed { j, n -> if (n.gorus(i)) { t[n.sinif] += w[j]; if (n.dogru(i)) d[n.sinif] += w[j] } }
                for (s in 0..1) { val kp = if (belgeli[i]) KAPPA_S else KAPPA; sinif[i][s] = (d[s] + kp * (belge[i]?.onsel(s) ?: PI)) / (t[s] + kp) }
                for (b in 0 until BOYUT) {
                    val m = HashMap<Int, FloatArray>()
                    q.forEachIndexed { j, n -> val v = n.b[b]; if (v >= 0 && n.gorus(i)) { val x = m.getOrPut(v) { FloatArray(4) }; x[2 * n.sinif + 1] += w[j]; if (n.dogru(i)) x[2 * n.sinif] += w[j] } }
                    for ((v, x) in m) baglam[anahtar(i, b, v)] = FloatArray(2) { s -> (x[2 * s] + KAPPA_B * sinif[i][s]) / (x[2 * s + 1] + KAPPA_B) }
                }
            }
            // Kalibrasyon: üyenin logiti ne kadar abartılı ya da çekingen, ne yana kaymış. Yanıt azsa (1, 0) kalır.
            val a = FloatArray(UYE) { 1f }; val b = FloatArray(UYE)
            for (i in 0 until UYE) {
                val ix = q.indices.filter { q[it].gorus(i) }
                val nd = say(ix, true); val no = say(ix, false); if (nd + no < 10 || nd < 3 || no < 3) continue
                val p = newton(ix.map { floatArrayOf(q[it].l[i], 1f) }, ix.map { q[it].dagilma }, ix.map { wd[it] * carp(i, q[it]) }, ix.map { q[it].k }, floatArrayOf(1f, 0f), LAMBDA)
                a[i] = p[0].coerceIn(0.2f, 2f); b[i] = p[1].coerceIn(-1.5f, 1.5f)
            }
            fun kur(g: FloatArray, c: Float, sus: BooleanArray) = Parametre(sinif, baglam, a, b, g, c, sus, q.size, onsel, belgeli)
            // Yığma: payları çarpılmış üyelerin bir arada nasıl tartılacağı. g = 1'e çekilir, eksi olamaz.
            fun yig(sus: BooleanArray): Parametre {
                val on = kur(FloatArray(UYE) { 1f }, 0f, sus)
                val nd = say(q.indices, true); val no = say(q.indices, false); if (nd + no < EN_AZ_YIGMA || nd < 8 || no < 8) return on
                val x = q.map { n -> val u = FloatArray(UYE) { i -> if (n.w0[i] > 0f && n.gorus(i)) n.w0[i] * on.carpan(i, n.b) else 0f }; val s = u.sum()
                    FloatArray(UYE + 1) { i -> if (i == UYE) 1f else if (s < 1e-4f || u[i] == 0f) 0f else u[i] / s * (a[i] * n.l[i] + b[i]) } }
                val p = newton(x, q.map { it.dagilma }, wd, q.map { it.k }, FloatArray(UYE + 1) { if (it < UYE) 1f else 0f }, LAMBDA_Y)
                return kur(FloatArray(UYE) { p[it].coerceIn(0f, 1.5f) }, p[UYE].coerceIn(-1f, 1f), sus)
            }
            // Susturma ağır karardır: yalnız olağan yanıtlardan çıkar, tek oturumun birbirine benzeyen anlarından değil.
            val p = yig(BooleanArray(UYE)); val son = q.filter { it.oturum == 0L && simdi - it.z < 90 * GUN }; val sus = BooleanArray(UYE)
            val kat = arrayOfNulls<FloatArray>(UYE)
            for (i in 0 until UYE) { val o = son.filter { !eski(i, it) }; if (o.count { it.w0[i] > 0f && it.gorus(i) } >= 15) kat[i] = katki(p, o, i) }
            // Çıkarılınca birleşim belirgin biçimde iyileşiyorsa üye zarar veriyordur.
            for (i in 1 until UYE) kat[i]?.let { if (it[2] < 0f) sus[i] = true }
            // Yanılgıları hep birlikte olan iki üye aynı şeyi iki kez söyler. Katkısı belirsiz olan zayıfı susar.
            val iliski = ArrayList<Iliski>()
            for (i in 0 until UYE) for (j in i + 1 until UYE) {
                // Sessiz öğrenci kimseyi susturmaz: yerine konuşamaz.
                val c = son.filter { it.gorus(i) && it.gorus(j) && (j != OGRENCI || it.w0[j] > 0f) && !eski(i, it) && !eski(j, it) }; if (c.size < 15) continue
                var a11 = 0; var a10 = 0; var a01 = 0; var a00 = 0
                for (n in c) { val x = !n.dogru(i); val z = !n.dogru(j); if (x && z) a11++ else if (x) a10++ else if (z) a01++ else a00++ }
                val pay = sqrt((a11 + a10).toDouble() * (a01 + a00) * (a11 + a01) * (a10 + a00)); if (pay == 0.0) continue
                val phi = ((a11.toDouble() * a00 - a10.toDouble() * a01) / pay).toFloat(); iliski.add(Iliski(i, j, phi, c.size))
                if (phi > 0.8f) { val z = if (p.guven(i) < p.guven(j)) i else j; if (z != ESKI && kat[z]?.let { it[1] > 0f } != true) sus[z] = true }
            }
            // Üye sustuysa kalanların tartısı onsuz yeniden öğrenilir.
            return Ogrenim(if (sus.any { it }) yig(sus) else p, kat, iliski)
        }

        /** Deneyimin payı, yanıtların etkin sayısından. */
        private fun deneyim(kesin: List<Not>): Float { val n = etkin(kesin).sum(); return n / (n + 20f) }

        /**
         * Günlere göre ileriye doğru sınama: her gün, yalnız önceki günlerden öğrenilenle (susturma dahil) tahmin edilir. Son 30 gün.
         * Yalnız rastgele sorular sayılır: seçilmiş anlar bütün günü temsil etmez.
         */
        fun sina(l: List<Not>, simdi: Long, belge: Array<Belge?> = arrayOfNulls(UYE)): Sinama? {
            val q = l.filter { it.kesin && it.z <= simdi }.sortedBy { it.z }; val gun = q.associateWith { Analiz.gunBasi(it.z) }
            val gunler = q.map { gun[it]!! }.distinct(); if (gunler.size < 3) return null
            val y = ArrayList<Boolean>(); val o = ArrayList<Boolean>(); val k = ArrayList<Boolean>()
            for (g in gunler.drop(2).takeLast(30)) {
                val sorular = q.filter { it.rastgele && gun[it] == g }; if (sorular.isEmpty()) continue
                val once = q.filter { it.z < g }; val p = egit(once, g, belge).p; val e = deneyim(once)
                for (n in sorular) { y.add(n.dagilma); o.add((p.oneri(n.l, n.w0) + n.denge + n.k > 0f) == n.dagilma); k.add((tahmin(p, n, e) > 0f) == n.dagilma) }
            }
            if (y.isEmpty()) return null
            val yy = y.toBooleanArray(); val oo = o.toBooleanArray(); val kk = k.toBooleanArray(); val nd = yy.count { it }
            return Sinama(y.size, dengeli(oo, yy), dengeli(kk, yy), hata(kk, oo, yy), y.size >= 20 && nd >= 5 && y.size - nd >= 5)
        }

        /** İki yargının aynı yanıtlardaki dengeli isabet farkının hatası. Fark yalnız birinin bildiği yanıtlardan doğar. */
        private fun hata(a: BooleanArray, b: BooleanArray, y: BooleanArray): Float { val t = IntArray(2); val f = IntArray(2)
            for (j in y.indices) { val c = if (y[j]) 1 else 0; t[c]++; if (a[j] != b[j]) f[c]++ }
            var v = 0.0; var m = 0; for (c in 0..1) if (t[c] > 0) { v += (f[c] + 1.0) / (t[c] + 2) / t[c]; m++ }; return if (m == 0) 0f else (sqrt(v) / m).toFloat() }

        /** Üye çıkarılınca öğrenilen birleşimin dengeli isabeti ne kadar düşer ve %90 aralığı. İki yanıttan da en az 5 yoksa söz söylenmez. */
        private fun katki(p: Parametre, l: List<Not>, i: Int): FloatArray? {
            val y = BooleanArray(l.size) { l[it].dagilma }; val nd = y.count { it }; if (nd < 5 || y.size - nd < 5) return null
            val tam = BooleanArray(l.size) { (tahmin(p, l[it], 1f) > 0f) == y[it] }; val siz = BooleanArray(l.size) { (tahmin(p, l[it], 1f, i) > 0f) == y[it] }
            val f = dengeli(tam, y) - dengeli(siz, y); val h = 1.645f * hata(tam, siz, y); return floatArrayOf(f, f - h, f + h)
        }

        /** Bütün öğrenme: yanıt geldiğinde yazan iş parçacığında çalışır. */
        fun ogren(notlar: List<Not>, simdi: Long, belge: Array<Belge?> = arrayOfNulls(UYE)): Durum {
            val og = egit(notlar, simdi, belge); val p = og.p; val kat = og.katki; val iliski = og.iliski
            val q = notlar.filter { it.kesin }; val son = q.filter { it.oturum == 0L && simdi - it.z < 90 * GUN }
            val e0 = deneyim(q)
            val s = sina(notlar, simdi, belge); val yeter = s?.yeter == true
            val kapi = !yeter || s!!.kurul - s.oneri >= KANIT * s.hata
            val deneyim = if (yeter) e0 else min(e0, 0.3f)
            val bos = IntArray(BOYUT) { -1 }
            val uyeler = (0 until UYE).map { i -> val g = q.filter { it.gorus(i) }
                UyeOzet(IntArray(2) { c -> g.count { it.sinif == c && it.dogru(i) } }, IntArray(2) { c -> g.count { it.sinif == c } }, p.guven(i), p.carpan(i, bos).let { c -> if (belge[i] == null) c else (if (kapi) deneyim else 0f).let { e -> (1 - e) * p.geri[i] + e * c } }, p.a[i], p.b[i], p.g[i], kat[i], p.sustur[i], belge[i], belge[i]?.let { b -> if (g.count { it.z >= b.surum } < 2 * KAPPA_S) "sınav ${b.odak.dogru + b.dagilma.dogru}/${b.odak.n + b.dagilma.n}" else "yanıt" }) }
            val h0 = Ani.haftasi(simdi)
            val haftalar = q.filter { it.rastgele && Ani.haftasi(it.z) > h0 - 8 }.groupBy { Ani.haftasi(it.z) }.toSortedMap().map { (h, g) ->
                Hafta(h, IntArray(UYE + 1) { i -> g.count { if (i == UYE) (it.son > 0f) == it.dagilma else it.gorus(i) && it.dogru(i) } }, IntArray(UYE + 1) { i -> g.count { i == UYE || it.gorus(i) } }) }
            return Durum(p, uyeler, iliski, oruntuler(son), haftalar, s, kapi, deneyim)
        }

        /** İsabetin belirgin biçimde değiştiği bağlamlar: en az 6 yanıt, en az 15 puan fark. Sistemin kendisi de dahil. */
        fun oruntuler(son: List<Not>): List<Oruntu> {
            val r = ArrayList<Pair<Float, Oruntu>>()
            for (i in 0..UYE) {
                fun d(n: Not) = if (i == UYE) (n.son > 0f) == n.dagilma else n.dogru(i)
                val l = son.filter { if (i == UYE) it.son.isFinite() else it.gorus(i) }; if (l.size < 12) continue
                val genel = l.count(::d).toFloat() / l.size
                for (b in 0 until BOYUT) for ((v, g) in l.filter { it.b[b] >= 0 }.groupBy { it.b[b] }) {
                    if (g.size < 6) continue; val o = g.count(::d).toFloat() / g.size
                    if (abs(o - genel) >= 0.15f) r.add(abs(o - genel) to Oruntu(i, b, v, g.count(::d), g.size, (genel * 100).roundToInt()))
                }
            }
            return r.sortedByDescending { it.first }.take(12).map { it.second }
        }

        private val SAATLER = arrayOf("gece", "sabah", "öğleden sonra", "akşam")
        fun metin(o: Oruntu, ortamAdi: (Int) -> String, isAdi: (Int) -> String): String {
            val b = when (o.boyut) { GOZ -> if (o.deger == 1) "göz görünürken" else "göz görünmüyorken"; ORTAM -> ortamAdi(o.deger) + " ortamında"
                SAAT -> SAATLER.getOrElse(o.deger) { "?" } + " saatlerinde"; IS -> "\"" + isAdi(o.deger) + "\" işinde"; else -> if (o.deger == 0) "alışılmadık davranışta" else "tanıdık davranışta" }
            return UYE_ADI[o.uye] + ", " + b + " " + o.dogru + "/" + o.n + " doğru (genelde %" + o.genel + ")"
        }
    }
}
