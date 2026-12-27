package com.tarikbulbul.cinar

import com.tarikbulbul.cinar.cekirdek.Neden

/** Uygulamanın bütün bildirim ve uyarı metinleri. */
object Metin {
    fun sure(ms: Long): String {
        val dk = ms / 60_000
        val sa = dk / 60
        return when {
            sa == 0L -> "$dk dk"
            dk % 60 == 0L -> "$sa sa"
            else -> "$sa sa ${dk % 60} dk"
        }
    }

    fun neden(n: Neden) = when (n) {
        Neden.USTTE -> "Bakış çalışma alanının üstünde"
        Neden.YANDA -> "Bakış yana kaydı"
        Neden.ALTTA -> "Bakış çalışma alanının altında"
        Neden.GECIS -> "Bakış sık yer değiştiriyor"
        Neden.YORGUN -> "Göz kapanması arttı"
        Neden.TELEFON -> "Telefon görünüyor"
        Neden.DONUK -> "Yüz başka yöne dönük"
        Neden.UYGULAMA -> "Oyalayan uygulama açık"
        Neden.SABIT -> "Göz uzun süre aynı noktada"
        Neden.HAREKET -> "Hareketlerin dağılmaya benziyor"
    }

    fun oneri(n: Neden, oturus: Long, molaDk: Int): String = when {
        n == Neden.TELEFON -> "Telefonu uzağa koy."
        n == Neden.UYGULAMA -> "Uygulamayı kapat ya da 5 dk mola ver."
        n == Neden.YORGUN -> "Uzağa bak, gözlerini dinlendir."
        oturus >= 40 * 60_000L -> "${sure(oturus)} oldu. $molaDk dk mola ver."
        n == Neden.GECIS -> "Tek işe dön ya da 5 dk mola ver."
        else -> "Kaldığın yere dön ya da 5 dk mola ver."
    }

    /** Derin çalışmada mola yoktur, öneri işe döndürür. */
    fun derinOneri(n: Neden): String = when (n) {
        Neden.TELEFON -> "Telefonu uzağa koy."
        Neden.YORGUN -> "Uzağa bak, gözlerini dinlendir."
        Neden.GECIS -> "Tek işe dön."
        else -> "Kaldığın yere dön."
    }

    private fun fark(ms: Long) = if (kotlin.math.abs(ms) < 60_000) "" else if (ms > 0) " (+${sure(ms)})" else " (−${sure(-ms)})"

    /** Sayılardan oluşan kısa özet. */
    fun hafta(b: com.tarikbulbul.cinar.cekirdek.HaftaOzeti, g: com.tarikbulbul.cinar.cekirdek.HaftaOzeti, hedefVar: Boolean = false): String = buildString {
        append("Masada ${sure(b.masada)}").append(if (g.masada > 0) fark(b.masada - g.masada) else "").append('\n')
        append("Odak ${sure(b.odak)}").append(if (g.odak > 0) fark(b.odak - g.odak) else "").append('\n')
        append("En uzun odak ${sure(b.enUzunOdak)}")
        if (hedefVar) append("\nGünlük hedef ${b.hedefGunu} gün tamam")
        if (b.enIyiSaat >= 0) append("\nEn iyi saat ${b.enIyiSaat}.00–${(b.enIyiSaat + 1) % 24}.00")
    }

    const val KAMERA_DISARIDA = "Kamerayı başka uygulama kullanıyor"
    const val KAMERA_YOK = "Kamera açılamadı"
    const val KARANLIK = "Kamera kapalı ya da örtülü"
    const val MODEL_YOK = "Model dosyası eksik"
}
