package com.tarikbulbul.horoz.cekirdek

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Selfiede istenen yüzler. */
enum class Ifade(val istek: String, val ipucu: String) {
    GULUMSE("Gülümse", "Biraz daha gülümse."),
    UZGUN("Üzgün bak", "Dudaklarını aşağı sarkıt."),
    KIZGIN("Kızgın bak", "Kaşlarını iyice çat."),
    SASIR("Şaşır", "Ağzını aç, kaşlarını kaldır."),
    AGIZ("Ağzını kocaman aç", "Biraz daha aç."),
    YANA("Başını yana yatır", "Biraz daha yatır."),
}

/** Tek karedeki yüzün ölçüleri. duygu sırası: kızgın, küçümseyen, tiksinen, korkan, mutlu, nötr, üzgün, şaşkın. */
class YuzOlcumu(val kapalilik: Float, val agiz: Float, val gulus: Float, val duygu: FloatArray, val egim: Float?, val yatiyor: Boolean)

enum class SelfieSonucu { YUZ_YOK, KARANLIK, YATIYOR, GOZ, IFADE, TAMAM }

object Selfie {
    /** Göz bu yüzdenin altındaysa uykulu sayılır. */
    const val YETER = 55

    /** 0 kapalı, 100 iyice açık. Gülerken ve ağlamaklıyken göz doğal olarak kısılır; pay bırakılır. */
    fun gozYuzdesi(o: YuzOlcumu, i: Ifade): Int {
        val pay = when (i) {
            Ifade.GULUMSE -> 0.10f
            Ifade.UZGUN -> 0.07f
            Ifade.KIZGIN -> 0.05f
            else -> 0f
        }
        return ((0.50f - (o.kapalilik - pay)) / 0.40f * 100).roundToInt().coerceIn(0, 100)
    }

    fun ifadeVar(o: YuzOlcumu, i: Ifade): Boolean {
        val d = o.duygu // eşikler 6 195 etiketli fotoğrafta, nötr yüz geçmesin diye ayarlandı
        return when (i) {
            Ifade.GULUMSE -> d[4] > 0.45f || o.gulus > 0.45f
            Ifade.UZGUN -> d[6] > 0.40f
            Ifade.KIZGIN -> d[0] + d[2] * 0.5f > 0.40f
            Ifade.SASIR -> d[7] + d[3] * 0.6f > 0.35f || o.agiz > 0.3f && d[4] < 0.3f
            Ifade.AGIZ -> o.agiz > 0.40f
            Ifade.YANA -> abs(o.egim ?: 0f) in 14f..60f
        }
    }

    /** Art arda çekilen birkaç kareden tek karar. Kırpma tek karede olur, uyku hepsinde. */
    fun karar(kareler: List<YuzOlcumu?>, i: Ifade, isik: Float): Pair<SelfieSonucu, Int> {
        val y = kareler.filterNotNull()
        if (y.size * 2 <= kareler.size) return (if (isik < 28f) SelfieSonucu.KARANLIK else SelfieSonucu.YUZ_YOK) to 0
        val p = y.map { gozYuzdesi(it, i) }.average().roundToInt()
        return when {
            y.count { it.yatiyor } * 2 > y.size -> SelfieSonucu.YATIYOR
            p < YETER -> SelfieSonucu.GOZ
            y.none { ifadeVar(it, i) } -> SelfieSonucu.IFADE
            else -> SelfieSonucu.TAMAM
        } to p
    }

    /**
     * Baş ile yer çekimi arasındaki açı. yx, yy: yüzün ekrandaki yukarı yönü; gx, gy, gz: ekrana göre ivme.
     * Telefon düz yatıyorsa açı ölçülemez, null döner.
     */
    fun basAcisi(yx: Float, yy: Float, gx: Float, gy: Float, gz: Float): Float? {
        if (sqrt(gx * gx + gy * gy) < 3.5f) return null
        var a = Math.toDegrees((atan2(yx, yy) - atan2(gx, gy)).toDouble()).toFloat()
        while (a > 180) a -= 360
        while (a < -180) a += 360
        return a
    }

    /** Sırtüstü yatarken telefonun ekranı yere bakar; yan yatarken baş yere paraleldir. */
    fun yatiyor(aci: Float?, gz: Float) = gz < -4.5f || aci != null && abs(aci) > 62f

    /** Yüz hiç tanınmazsa insan mahsur kalmasın: 8 deneme ve 3 dakika sonra soruyla kapatılabilir. */
    fun soruyaGec(deneme: Int, gecen: Long) = deneme >= 8 && gecen >= 180_000
}
