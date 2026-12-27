package com.tarikbulbul.cinar

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.json.JSONObject

/** Yalnızca deneme: ileri eğitimi sayfanın gerçek düğmeleriyle baştan sona yürütür. */
object IleriYuk {
    @Volatile var asama = ""
    private fun say(m: String) = Log.i("Cinar", "YUK ileri $m")
    fun basla(a: AnaEkran, surdur: Boolean) = thread(name = "ileriYuk") {
        val ana = Handler(Looper.getMainLooper())
        fun js(k: String): String { val l = CountDownLatch(1); var s = ""; ana.post { a.web.evaluateJavascript("(()=>{try{return String($k)}catch(e){return 'JSHATA '+e}})()") { s = it; l.countDown() } }; l.await(15, TimeUnit.SECONDS); return s.trim('"') }
        fun d() = JSONObject(Merkez.durumJson()).optJSONObject("ileri")
        try {
            js("(ileriAc(),1)"); Thread.sleep(800); say("liste ${js("$('i-liste').innerText.replace(/\\n/g,'|')")}")
            say("başlat ${js(if (surdur) "([...document.querySelectorAll('#i-liste button')].find(x=>x.textContent==='Sürdür').click(),1)" else "([...document.querySelectorAll('#i-liste .satir')].find(x=>x.textContent.includes('Okuma')&&!x.textContent.includes('Önce')).querySelector('button').click(),1)")}")
            var son = ""; var n = 0; val b = System.currentTimeMillis(); var ds = 0; var ks = 0; var etiketAni = 0L; var kotuAni = 0L
            while (System.currentTimeMillis() - b < 26 * 60_000) {
                Thread.sleep(1000); n++; val i = d(); val s = i?.optString("asama") ?: "yok"; asama = s
                if (s != son) { say("aşama $s açık ${js("$('ileri').open+' '+[...document.querySelectorAll('#ileri section')].filter(x=>!x.hidden).map(x=>x.id)")} ${i.toString().take(700)}"); son = s; kotuAni = System.currentTimeMillis() }
                if (i == null) { if (n > 20) break; continue }
                when (s) {
                    "calisma" -> {
                        if (n % 45 == 0) say("durum ${i.toString().take(420)} yazı ${js("$('i-durum').textContent+' '+$('i-davranislar').children.length+' kutu '+document.querySelectorAll('#i-davranislar img').length+' resim'")}")
                        if (i.has("davranis") || i.has("soru")) { Thread.sleep(1200); js("$('ileri').close()"); val yazi = js("$('kart').hidden+' '+$('kart-baslik').textContent+' '+$('kart-dugmeler').innerText.replace(/\\n/g,'|')+' '+document.querySelectorAll('#kart-serit img').length+' '+$('kart-resim').src.length")
                            if (i.has("davranis")) ds++ else ks++; if (ds + ks <= 6) say("soru $yazi"); Thread.sleep(500); js("$('kart-dugmeler').children[${if (i.has("davranis")) ds % 4 else 0}].click()"); Thread.sleep(700); js("(ileriAc(),1)") }
                        if (n % 100 == 0) { js("(document.querySelector('#i-davranislar button').click(),1)"); say("listeden ad verildi") }
                    }
                    "hazir" -> { Thread.sleep(6000); say("hazırım ${js("$('i-kotuye').click(),1")}") }
                    "kotu" -> { Yuk.dal = true; Yuk.yon = n / 7 % 3; if (n % 30 == 0) say("kötü ${js("$('i-kotu-sure').textContent+' '+$('i-kotu-durum').textContent+' '+$('i-kotu-bitir').disabled")}") }
                    "etiket" -> { Yuk.dal = false; if (etiketAni == 0L) etiketAni = System.currentTimeMillis()
                        if (System.currentTimeMillis() - etiketAni > 12_000) { say("etiket ${js("document.querySelectorAll('#i-sinir figure').length+' sınır '+document.querySelectorAll('#i-sinir img').length+' resim '+document.querySelectorAll('#i-kareler figure').length+' kare'")}")
                            js("(document.querySelectorAll('#i-sinir figure').forEach(f=>{const b=f.querySelectorAll('button');b[f.textContent.startsWith('Dağılma')?1:0].click()}),document.querySelectorAll('#i-kareler figure button:first-child').forEach((b,n)=>n<4&&b.click()),1)"); Thread.sleep(1500)
                            say("basılı ${js("document.querySelectorAll('#ileri [aria-pressed=true]').length")}"); js("(document.querySelector('[data-komut=ileriBitir]').click(),1)"); Thread.sleep(3000) } }
                    "hesap" -> if (n % 5 == 0) say("hesap ${js("$('i-sonuc-durum').textContent")}")
                    "sonuc" -> { Thread.sleep(1500); say("sonuç ${js("$('i-sonuc-durum').textContent+' '+$('i-tablo').innerText.replace(/\\n/g,'|').replace(/\\t/g,'=')")}"); Thread.sleep(8000); js("$('i-kullan').click()"); Thread.sleep(1500); say("kullan ${js("$('i-liste').innerText.replace(/\\n/g,'|')")}"); break }
                }
            }
            say("bitti davranış sorusu $ds kare sorusu $ks model ${Merkez.hareketli}")
        } catch (e: Throwable) { say("HATA $e ${e.stackTrace.take(4)}") }
    }
}
