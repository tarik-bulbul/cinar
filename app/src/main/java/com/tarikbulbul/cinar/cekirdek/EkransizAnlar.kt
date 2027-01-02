package com.tarikbulbul.cinar.cekirdek

import kotlin.random.Random

/**
 * Kullanıcıya gösterilmeden ayrılan, sonradan saatiyle sorulan anlar: derin çalışmadan ve ekran kapalı çalışılan süreden.
 * Anın saati de hangisinin sorulacağı da rastgeledir, modelin ne dediğine bakılmaz: yanıtı rastgele sorununki sayılır.
 * Yalnız bellekte durur. Kilidi yoktur, çağıranın kilidi altında kullanılır.
 */
class EkransizAnlar<T : EkransizAnlar.An> {
    interface An { val z: Long }

    private val ayrilan = ArrayDeque<T>(); private var vakit = 0L
    /** Kullanıcıya sorulan an ve sorulduğu saat. */
    var soru: T? = null; private set
    var soruldu = 0L; private set

    /** Sıradaki anın vakti geldi mi. Vakit, [ekle] çağrılana dek geçmiş sayılır. */
    fun vakti(t: Long): Boolean {
        if (vakit == 0L || vakit - t > 2 * ARA) { vakit = t + ARA / 2 + Random.nextLong(ARA); return false }
        return t >= vakit
    }
    fun ekle(t: Long, an: T) { vakit = 0L; ayrilan.removeAll { t - it.z !in 0..ESKI }; ayrilan.addLast(an) }
    /** Sıradaki anın vakti yeniden seçilir. */
    fun vaktiYenile() { vakit = 0L }
    /** Son dakikanın anları: kullanıcı tablete uzanıyordu. */
    fun yenileriAt(t: Long) { ayrilan.removeAll { t - it.z < YENI } }

    /** Ayrılanlardan biri sorulur, ötekiler bırakılır. null: sorulabilecek an yok. */
    fun sor(t: Long): T? { soru = ayrilan.filter { t - it.z in YENI..ESKI }.randomOrNull(); soruldu = t; birak(); return soru }
    /** Yanıt bekleyen an. Bekleme dolduysa yok: hatırlanan an eskidikçe yanıt da güvenilmez olur. */
    fun sorulan(t: Long): T? { if (t - soruldu !in 0..BEKLE) soru = null; return soru }

    fun kapat() { soru = null }
    fun birak() { ayrilan.clear(); vakit = 0L }
    fun sil() { kapat(); birak() }
    /** İşi ya da açısı silinen anlar. */
    fun cikar(f: (T) -> Boolean) { ayrilan.removeAll(f); if (soru?.let(f) == true) soru = null }

    private companion object {
        /** Ayrılan anların ortalama arası, sorulabilecek en yeni ve en eski an, sorunun bekleme süresi. */
        const val ARA = 180_000L; const val YENI = 60_000L; const val ESKI = 12 * 60_000L; const val BEKLE = 3 * 60_000L
    }
}
