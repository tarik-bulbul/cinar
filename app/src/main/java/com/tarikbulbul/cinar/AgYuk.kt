package com.tarikbulbul.cinar

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.*
import com.tarikbulbul.cinar.deneme.Kisi
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.json.JSONObject

/** Yalnızca deneme: derin öğrenmeyi baştan sona yürütür. */
object AgYuk {
    private fun say(m: String) = Log.i("Cinar", "YUK ag $m")
    fun ozet() = say("özet ${Merkez.agJson()}")
    fun basla(a: AnaEkran) = thread(name = "agYuk") {
        val ana = Handler(Looper.getMainLooper())
        fun js(k: String): String { val l = CountDownLatch(1); var s = ""; ana.post { a.web.evaluateJavascript("(()=>{try{return String($k)}catch(e){return 'JSHATA '+e}})()") { s = it; l.countDown() } }; l.await(15, TimeUnit.SECONDS); return s.trim('"') }
        fun dik() = JSONObject(Merkez.durumJson()).getJSONObject("dikkat")
        try {
            for (i in 0..200) { if (dik().getString("evre") == "olcuyor" && Merkez.motor.yer != 0) break; Thread.sleep(1000) }
            Thread.sleep(35_000)
            val k = Kisi(4); val r = java.util.Random(4); val simdi = System.currentTimeMillis(); val yer = k.yer(); val isi = Merkez.isler.secili.id
            var b0 = 0; synchronized(Merkez) { val b = Merkez.bellek!!; b0 = b.anilar.size; for (g in 12 downTo 1) { val gun = k.gunluk(); val z0 = simdi - g * 86_400_000L
                repeat(25) { b.ekle(Ani(z0 + it * 600_000L, isi, Merkez.motor.yer, Etiket.YOK, 0, false, Ani.sikistir(Bellek.duz(k.uret(k.davranis(r.nextFloat() < .2f), 120, gun, yer), 0)))) }
                repeat(8) { val d = r.nextFloat() < .25f; b.ekle(z0 + it * 3_000_000L + 7, isi, Merkez.motor.yer, if (d) Etiket.DAGILMA else Etiket.ODAK, false, k.uret(k.davranis(d), 300, gun, yer)) } }
                Merkez.ayar.sakla("agHemen", "1"); Merkez.agErtele = 0L }
            say("bellek önce $b0, sonra ${Merkez.bellek!!.anilar.size}, olay ${Merkez.bellek!!.olaySayisi}"); val t = System.currentTimeMillis(); js("(egitimAc(),$('e-ag').click(),1)")
            Thread.sleep(3000); say("eğitirken ${js("$('n-durum').textContent")} / özet ${js("$('e-ag-ozet').textContent")}")
            while (System.currentTimeMillis() - t < 1_700_000 && (Merkez.agEgitiyor || Merkez.ayar.oku("agGunluk") == null)) Thread.sleep(500)
            say("eğitim ${(System.currentTimeMillis() - t) / 1000} sn, model ${Merkez.motor.ag != null}, günlük ${Merkez.ayar.oku("agGunluk")}"); Thread.sleep(2500)
            say("pencere ${js("$('n-durum').textContent+' | '+$('n-tablo').innerText.replace(/\\n/g,'|').replace(/\\t/g,'=')+' | '+$('n-egitimler').innerText.replace(/\\t/g,'=')")}"); Thread.sleep(4000)
            Merkez.motor.ag?.let { m -> val p = Bellek.duz(k.uret(0, 120, k.gunluk(), yer), 0); val s = System.nanoTime(); repeat(50) { m.karar(p, 1, 1, null) }; say("bir karar ${(System.nanoTime() - s) / 50 / 1000} mikrosaniye") }
            js("($('ag').close(),$('egitim').close(),1)")
            for ((n, ad) in listOf("Kısmen", "Dalmıştım", "Odaktaydım").withIndex()) { val once = Merkez.bellek!!.olaySayisi; val kn = Merkez.karne.notlar.size; synchronized(Merkez) { Merkez.soruVer(Merkez.simdi(), true) }; Thread.sleep(1500)
                say("soru $ad ${js("$('kart-baslik').textContent+' '+$('kart-dugmeler').innerText.replace(/\\n/g,'|')")}"); if (n == 0) Thread.sleep(5000); js("([...document.querySelectorAll('#kart-dugmeler button')].find(x=>x.textContent==='$ad').click(),1)"); Thread.sleep(2500)
                say("  olay $once -> ${Merkez.bellek!!.olaySayisi}, karne $kn -> ${Merkez.karne.notlar.size} son ${Merkez.karne.notlar.lastOrNull()?.let { "${it.etiket} ${it.eski} ${it.derin} ${it.son} ${it.dalgin}" }}, denge ${Merkez.motor.denge} çarpan ${Merkez.motor.agCarpani} kart ${js("$('kart').hidden")}"); Thread.sleep(30_000) }
            val s0 = Triple(Merkez.bellek!!.anilar.size, Merkez.karne.notlar.size, Merkez.motor.ag?.sonuc?.odak?.dogru); val y = System.currentTimeMillis(); val m = Merkez.yedekMetni(); say("yedek ${m.length / 1024} KB ${System.currentTimeMillis() - y} ms")
            synchronized(Merkez) { Merkez.agSil() }; Thread.sleep(800); val s1 = Triple(Merkez.bellek!!.anilar.size, Merkez.karne.notlar.size, Merkez.motor.ag?.sonuc?.odak?.dogru); Merkez.yedekYukle(m); Thread.sleep(4000)
            say("önce $s0 silinince $s1 geri ${Triple(Merkez.bellek!!.anilar.size, Merkez.karne.notlar.size, Merkez.motor.ag?.sonuc?.odak?.dogru)}"); say("bitti")
        } catch (e: Throwable) { say("HATA $e ${e.stackTrace.take(5)}") }
    }

    private fun hal() = synchronized(Merkez) { "an ${Merkez.bellek?.anilar?.size} olay ${Merkez.bellek?.olaySayisi} model ${Merkez.motor.ag != null} istek ${Merkez.ayar.oku("agHemen")} yarım ${Merkez.ayar.oku("agYarim")} eğitiyor ${Merkez.agEgitiyor} evre ${Merkez.motor.evre} yer ${Merkez.motor.yer} günlük ${Merkez.ayar.oku("agGunluk")}" }
    fun halYaz() = say("hâl ${hal()}")
    /** İstek konur ve beklenir. Kapanma dışarıdan gelir. */
    fun iste() { synchronized(Merkez) { if (Merkez.bellek!!.olaySayisi < 50) { val k = Kisi(4); val r = java.util.Random(4); val yer = k.yer(); val simdi = System.currentTimeMillis(); val isi = Merkez.isler.secili.id; for (g in 9 downTo 1) { val gun = k.gunluk(); val z0 = simdi - g * 86_400_000L; repeat(15) { Merkez.bellek!!.ekle(Ani(z0 + it * 600_000L, isi, Merkez.motor.yer, Etiket.YOK, 0, false, Ani.sikistir(Bellek.duz(k.uret(k.davranis(r.nextFloat() < .2f), 120, gun, yer), 0)))) }; repeat(8) { val d = r.nextFloat() < .3f; Merkez.bellek!!.ekle(z0 + it * 3_000_000L + 7, isi, Merkez.motor.yer, if (d) Etiket.DAGILMA else Etiket.ODAK, false, k.uret(k.davranis(d), 300, gun, yer)) } } }; Merkez.bellekSakla(System.currentTimeMillis()); Merkez.ayar.sakla("agHemen", "7"); Merkez.agErtele = 0L }; halYaz() }
    fun bekle() = thread { val t = System.currentTimeMillis(); while (System.currentTimeMillis() - t < 1_500_000 && Merkez.motor.ag == null) Thread.sleep(1000); Thread.sleep(2000); say("eğitim bitti ${(System.currentTimeMillis() - t) / 1000} sn ${hal()}") }
    fun yerSil() = thread { val y = Merkez.motor.yer; synchronized(Merkez) { Merkez.agCikar(null, y) }; Thread.sleep(1500); say("açı $y silindi: ${hal()} olağan hâl ${Merkez.motor.ag?.let { m -> m.javaClass.getDeclaredField("baglamlar").also { it.isAccessible = true }.get(m) as Map<*, *> }?.size}") }
}
