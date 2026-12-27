package com.tarikbulbul.horoz.cekirdek

import kotlin.random.Random

enum class Islem { TOPLA, CIKAR, CARP, BOL, RAKAM }

/** Zincirin bir halkası: önceki sonuca uygulanan işlem. */
data class Halka(val islem: Islem, val giris: Int, val sayi: Int, val sonuc: Int) {
    val metin: String get() = if (islem == Islem.RAKAM) "$giris: rakamlarını topla" else "$giris $ortulu"

    /** Önceki sonuç henüz bilinmezken gösterilen hâli. */
    val ortulu: String
        get() = when (islem) {
            Islem.TOPLA -> "+ $sayi"
            Islem.CIKAR -> "− $sayi"
            Islem.CARP -> "× $sayi"
            Islem.BOL -> "÷ $sayi"
            Islem.RAKAM -> "rakamlarını topla"
        }
}

/** Her adımı bir öncekinin sonucunu kullanan tek problem. Zor değil, ama uyuyarak çözülmez. */
object Zincir {
    fun uret(adim: Int, r: Random = Random.Default): List<Halka> {
        while (true) dene(adim, r)?.let { return it }
    }

    private fun dene(adim: Int, r: Random): List<Halka>? {
        val a = r.nextInt(17, 69)
        val b = r.nextInt(17, 69)
        if (a % 10 + b % 10 < 10 || a % 10 == 0 || b % 10 == 0) return null // elde olsun
        val liste = mutableListOf(Halka(Islem.TOPLA, a, b, a + b))
        while (liste.size < adim) {
            val v = liste.last().sonuc
            val son = liste.last().islem
            val secenek = buildList {
                if (v in 8..130 && son != Islem.CARP && son != Islem.BOL) {
                    val n = r.nextInt(3, if (v < 40) 9 else 5)
                    add(Halka(Islem.CARP, v, n, v * n))
                }
                if (v >= 60 && son != Islem.CIKAR) {
                    val n = r.nextInt(17, minOf(v - 12, 98))
                    if (n % 10 != 0) add(Halka(Islem.CIKAR, v, n, v - n))
                }
                if (v < 300 && son != Islem.TOPLA && son != Islem.CIKAR) {
                    val n = r.nextInt(16, 88)
                    if (n % 10 != 0) add(Halka(Islem.TOPLA, v, n, v + n))
                }
                if (son != Islem.CARP && son != Islem.BOL) {
                    (3..9).filter { v % it == 0 && v / it >= 6 }.randomOrNull(r)?.let { add(Halka(Islem.BOL, v, it, v / it)) }
                }
                if (v >= 100 && liste.size < adim - 1 && liste.none { it.islem == Islem.RAKAM }) {
                    val t = v.toString().sumOf { it - '0' }
                    if (t >= 8) add(Halka(Islem.RAKAM, v, 0, t))
                }
            }
            liste += secenek.randomOrNull(r) ?: return null
        }
        return if (adim >= 3 && liste.none { it.islem == Islem.CARP }) null else liste
    }
}
