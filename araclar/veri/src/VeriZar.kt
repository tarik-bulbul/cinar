package veri

/**
 * Tohumdan her makinede aynı sayıları veren rastgele kaynak (SplitMix64). Üs, logaritma ve sinüs StrictMath'tendir: aynı tohum aynı
 * dosyayı bit bit üretir.
 */
class Zar(tohum: Long) {
    private var s = karistir(tohum)
    fun uzun(): Long { s += -0x61c8864680b583ebL; return karistir(s) }
    /** [0, 1) */
    fun u(): Float = (uzun() ushr 40).toFloat() / (1L shl 24)
    fun u(a: Float, b: Float): Float = a + (b - a) * u()
    fun tam(n: Int): Int = ((uzun() ushr 33) % n).toInt()
    fun olur(p: Float): Boolean = u() < p
    /** Yaklaşık normal: dört düzgün sayının toplamı, ±3,5 ile sınırlı. */
    fun g(): Float { val x = uzun(); return ((x and 0xffff) + (x ushr 16 and 0xffff) + (x ushr 32 and 0xffff) + (x ushr 48) - 131_070L).toFloat() * (1.7320508f / 65_535f) }
    /** Ortancası m olan logaritmik normal. */
    fun ln(m: Float, sigma: Float): Float = m * us(g() * sigma)
    fun <T> sec(l: List<T>): T = l[tam(l.size)]
    /** Ağırlığa göre sıra numarası. */
    fun tart(a: FloatArray): Int { var t = 0f; for (x in a) t += x; var q = u() * t; for (i in a.indices) { q -= a[i]; if (q < 0f) return i }; return a.indices.last { a[it] > 0f } }

    companion object {
        fun karistir(x: Long): Long { var z = x; z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L; z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L; return z xor (z ushr 31) }
        /** Birkaç sayıdan tek tohum. */
        fun tohum(vararg p: Long): Long { var h = 0x2545F4914F6CDD1DL; for (x in p) h = karistir(h * 31 + x + 0x9E37L); return h }
        fun us(x: Float): Float = StrictMath.exp(x.toDouble()).toFloat()
        fun log(x: Float): Float = StrictMath.log(x.toDouble()).toFloat()
        fun sin(x: Float): Float = StrictMath.sin(x.toDouble()).toFloat()
        fun kok(x: Float): Float = StrictMath.sqrt(x.toDouble()).toFloat()
    }
}
