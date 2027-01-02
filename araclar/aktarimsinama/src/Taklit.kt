package com.tarikbulbul.cinar

/** Ayarların yalnız anahtar ve metin saklayan bölümü. */
class Ayarlar {
    val m = HashMap<String, String>()
    fun oku(ad: String): String? = m[ad]
    fun sakla(ad: String, deger: String?) { if (deger == null) m.remove(ad) else m[ad] = deger }
}

/** Veritabanının kalıcı eğitim tablosu. */
class Depo {
    val h = HashMap<Pair<Int, Int>, String>()
    fun hafizalar(): Map<Pair<Int, Int>, String> = HashMap(h)
    fun hafizaYaz(isi: Int, yer: Int, veri: String) { h[isi to yer] = veri }
    fun hafizaSil(isi: Int?, yer: Int?) { h.keys.removeAll { (isi == null || it.first == isi) && (yer == null || it.second == yer) } }
}
