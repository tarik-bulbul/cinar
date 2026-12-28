package com.tarikbulbul.cinar.deneme
import com.tarikbulbul.cinar.cekirdek.*
import kotlin.math.*
import java.util.Random

/** Yapay kullanıcı. Davranışların biçimi gerçekçi, sayıları uydurmadır. */
class Kisi(tohum: Long) {
    val r = Random(tohum)
    fun g(s: Float) = r.nextGaussian().toFloat() * s
    // odak: 0 tablet okuma, 1 kitap, 2 yazma, 3 düşünme(yukarı, durgun), 4 seyrek: yandaki nota bakma
    // dağılma: 10 pencere, 11 kucakta telefon, 12 etrafa bakma, 13 işin üstünde dalma, 14 seyrek: kısa kısa uyuklama, 15 seyrek: el yüzde, kalemle oynama
    fun davranis(dagilma: Boolean): Int { val p = r.nextFloat(); return if (!dagilma) when { p < .42f -> 0; p < .68f -> 1; p < .85f -> 2; p < .95f -> 3; else -> 4 } else when { p < .3f -> 10; p < .55f -> 11; p < .75f -> 12; p < .88f -> 13; p < .94f -> 14; else -> 15 } }
    /** n satır. gun: o güne özgü oturuş kayması. */
    fun uret(d: Int, n: Int, gun: FloatArray, yer: FloatArray): List<FloatArray> {
        var gx = 0f; var gy = 0f; val faz = r.nextFloat() * 100; val hiz = .8f + r.nextFloat() * .5f; var hx = 0f; var hy = 0f; var hedefX = 0f; var hedefY = 0f; var kapanis = -1; val yan = if (r.nextBoolean()) 1f else -1f
        return List(n) { i -> val t = i / 5f * hiz + faz; val v = FloatArray(Akis.KANAL)
            var kap = .3f; var el = .9f; var dis = 0f; var tel = 0f; var bh = .35f
            when (d) {
                0 -> { gx = ((t % 3f) / 3f - .5f) * 1.3f; gy = -.3f + ((t % 60f) / 60f) * -.6f }
                1 -> { gx = ((t % 3.6f) / 3.6f - .5f) * 1.1f; gy = -2.4f - ((t % 70f) / 70f) * .5f; kap = .75f }
                2 -> { gx = .3f + sin(t * .7f) * .35f; gy = -2.6f + g(.15f); kap = .75f; el = .7f }
                3 -> { if (i % 45 == 0) { hedefX = g(.9f); hedefY = 1.1f + g(.4f) }; gx += (hedefX - gx) * .3f; gy += (hedefY - gy) * .3f; dis = if (gy > .7f) 1f else 0f }
                4 -> { gx = 3f * yan + ((t % 3f) / 3f - .5f); gy = -1.4f; dis = 1f }
                10 -> { if (i % 60 == 0) { hedefX = 3.2f * yan + g(.7f); hedefY = .5f + g(.4f) }; gx += (hedefX - gx) * .25f; gy += (hedefY - gy) * .25f; dis = 1f }
                11 -> { gx = .5f * yan + sin(t * 2.3f) * .15f; gy = -3.3f + g(.12f); kap = .85f; dis = 1f; tel = if (r.nextFloat() < .12f) 1f else 0f; el = .8f }
                12 -> { if (r.nextFloat() < .12f) { hedefX = g(3f); hedefY = g(1.5f) }; gx += (hedefX - gx) * .5f; gy += (hedefY - gy) * .5f; dis = if (hypot(gx, gy) > 1.3f) 1f else 0f }
                13 -> { if (i % 80 == 0) { hedefX = g(.5f); hedefY = -.6f + g(.3f) }; gx += (hedefX - gx) * .1f; gy += (hedefY - gy) * .1f }
                14 -> { gx = ((t % 5f) / 5f - .5f) * .8f; gy = -.6f; if (kapanis < 0 && r.nextFloat() < .02f) kapanis = 8 + r.nextInt(8); if (kapanis >= 0) { kap = 2.2f; kapanis-- } }
                15 -> { gx = sin(t * .5f) * .5f; gy = -.7f + g(.1f); el = .25f + abs(sin(t * 3f)) * .25f; bh = .5f }
            }
            hx += (gx * bh * 1.2f - hx) * .3f; hy += (gy * bh - hy) * .3f
            v[0] = gx + g(.12f) + gun[0]; v[1] = gy + g(.14f) + gun[1]; v[2] = hx + g(.05f) + gun[0] * .5f; v[3] = hy + g(.05f) + gun[1] * .5f
            v[4] = gun[2] + yer[4] + g(.03f); v[5] = gun[3] + yer[5] + g(.03f); v[6] = yer[6] + gun[4] + g(.04f); v[7] = yer[7] + g(.05f) + gun[5]; v[8] = kap + max(0f, g(.12f)) + if (r.nextFloat() < .05f) 1.5f else 0f
            for (k in 9..11) v[k] = yer[k] + gun[k - 5] + g(.06f); v[12] = el + g(.08f); for (k in 13..16) v[k] = yer[k] + g(.12f)
            v[17] = dis; v[18] = tel; v[19] = 0f
            if (v[8] > 1.4f) { v[0] = Float.NaN; v[1] = Float.NaN; v[17] = Float.NaN }
            if (gunVucutYok) for (k in 9..16) v[k] = Float.NaN
            v }
    }
    var gunVucutYok = false
    fun gunluk() = FloatArray(8) { if (it < 2) g(.15f) else g(.25f) }.also { gunVucutYok = r.nextFloat() < .2f }
    fun yer() = FloatArray(20) { g(.8f) }
}
const val GUN = 86_400_000L
/** Eldeki yöntemin benzeri: çalışma yerinin dışında geçen süreye ve telefona bakar. */
fun eskiYargi(l: List<FloatArray>, r: Random): Float { val s = l.takeLast(120); var d = 0f; var n = 0; var tel = 0f; var kap = 0f; for (v in s) { if (!v[17].isNaN()) { d += v[17]; n++ }; tel += v[18]; if (v[8] > 1.4f) kap++ }
    return -2.2f + 4f * d / max(1, n) + 6f * tel / s.size + 8f * max(0f, kap / s.size - .15f) + r.nextGaussian().toFloat() * .4f }
