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
    }

    fun oneri(n: Neden, oturus: Long, molaDk: Int): String = when {
        n == Neden.TELEFON -> "Telefonu uzağa koy."
        n == Neden.YORGUN -> "Uzağa bak, gözlerini dinlendir."
        oturus >= 40 * 60_000L -> "${sure(oturus)} oldu. $molaDk dk mola ver."
        n == Neden.GECIS -> "Tek işe dön ya da 5 dk mola ver."
        else -> "Kaldığın yere dön ya da 5 dk mola ver."
    }

    const val KAMERA_DISARIDA = "Kamerayı başka uygulama kullanıyor"
    const val KAMERA_YOK = "Kamera açılamadı"
    const val MODEL_YOK = "Model dosyası eksik"
}
