package android.util

/** Android'in Base64 sınıfının sınamada kullanılan kadarı. */
object Base64 {
    const val DEFAULT = 0; const val NO_WRAP = 2
    fun decode(m: String, bayrak: Int): ByteArray = java.util.Base64.getMimeDecoder().decode(m)
    fun encodeToString(m: ByteArray, bayrak: Int): String = java.util.Base64.getEncoder().encodeToString(m)
}

object Log { fun e(ad: String, m: String, h: Throwable? = null): Int { System.err.println("$ad: $m"); h?.printStackTrace(); return 0 } }
