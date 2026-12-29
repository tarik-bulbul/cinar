package com.tarikbulbul.cinar

import com.tarikbulbul.cinar.cekirdek.Oturum
import com.tarikbulbul.cinar.cekirdek.OturumDakikasi

/** Ayarların yalnız anahtar ve metin saklayan bölümü. Yeni Seyirci aynı nesneyle kurulunca uygulama yeniden açılmış gibi olur. */
class Ayarlar {
    private val m = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun oku(ad: String): String? = m[ad]
    fun sakla(ad: String, deger: String?) { if (deger == null) m.remove(ad) else m[ad] = deger }
}

/** Veritabanı bu sınamada kullanılmaz. */
class Depo {
    fun oturumDakikaYaz(d: OturumDakikasi) {}
    fun oturumYaz(o: Oturum) {}
    fun oturumlar(bas: Long = 0): List<Oturum> = emptyList()
    fun oturumDakikalari(bas: Long = 0): List<OturumDakikasi> = emptyList()
}
