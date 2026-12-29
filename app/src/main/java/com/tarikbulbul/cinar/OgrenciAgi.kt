package com.tarikbulbul.cinar

import android.content.Context
import android.util.Log
import com.tarikbulbul.cinar.cekirdek.OgrenciCalistirici
import com.tarikbulbul.cinar.cekirdek.OgrenciDurumu
import com.tarikbulbul.cinar.cekirdek.OgrenciGirisi
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import java.nio.channels.FileChannel
import org.tensorflow.lite.Interpreter

/**
 * Öğrenci ağının LiteRT ile çalıştırılması. Eğitim de yargı da ogrenci.tflite içindeki imzalardır, türevi TensorFlow almıştır.
 * Kitaplık MediaPipe'ın zaten getirdiğidir. Eğitim için bir, canlı karar için üye başına bir tane açılır; hepsi aynı dosyayı bellekten okur.
 */
class OgrenciAgi private constructor(dosya: ByteBuffer, isParcacigi: Int) : OgrenciCalistirici {
    private val ag = Interpreter(dosya, Interpreter.Options().setNumThreads(isParcacigi))
    override val boy: Int
    private val kayip = FloatArray(1)

    init { try {
        boy = ag.getInputTensorFromSignature("z", "kur").numElements()
        // Kodun girişi dosyanınkinden başkaysa ağ hiç açılmaz: yanlış sütunla karar vermektense baş konuşur.
        val x = ag.getInputTensorFromSignature("x", "egit").shape(); val m = ag.getInputTensorFromSignature("maske", "onegit").shape(); val k = ag.getInputTensorFromSignature("kapi", "egit").shape()
        require(x.contentEquals(intArrayOf(OgrenciGirisi.YIGIN, OgrenciGirisi.T, OgrenciGirisi.GIR)) && m.contentEquals(intArrayOf(OgrenciGirisi.YIGIN, OgrenciGirisi.T, OgrenciGirisi.CIK)) && k[0] == OgrenciGirisi.YIGIN && k[1] * k[2] == OgrenciGirisi.KAPI) { "ogrenci.tflite başka bir girişle kurulmuş" }
    } catch (e: Throwable) { ag.close(); throw e } }

    private fun kos(imza: String, giris: Map<String, FloatArray>, cikis: Map<String, FloatArray>) = ag.runSignature(giris.mapValues { FloatBuffer.wrap(it.value) }, cikis.mapValues { FloatBuffer.wrap(it.value) }, imza)
    private fun tek(x: Float) = floatArrayOf(x)

    override fun kur(z: FloatArray) = FloatArray(boy).also { kos("kur", mapOf("z" to z), mapOf("w" to it)) }
    override fun koy(d: OgrenciDurumu) = kos("agirlik_koy", mapOf("w" to d.w, "m" to d.m, "v" to d.v, "t" to tek(d.t), "d" to d.d), mapOf("tamam" to FloatArray(1)))
    override fun al(): OgrenciDurumu { val w = FloatArray(boy); val m = FloatArray(boy); val v = FloatArray(boy); val t = FloatArray(1)
        kos("agirlik_al", mapOf("bos" to FloatArray(1)), mapOf("w" to w, "m" to m, "v" to v, "t" to t)); return OgrenciDurumu(w, m, v, t[0], FloatArray(0)) }
    override fun onegit(x: FloatArray, tam: FloatArray, maske: FloatArray, kapi: FloatArray, hiz: Float, sonum: Float): Float {
        kos("onegit", mapOf("x" to x, "tam" to tam, "maske" to maske, "kapi" to kapi, "hiz" to tek(hiz), "sonum" to tek(sonum)), mapOf("kayip" to kayip)); return kayip[0] }
    override fun egit(x: FloatArray, y: FloatArray, a: FloatArray, kapi: FloatArray, hiz: Float, sonum: Float, bag: Float): Float {
        kos("egit", mapOf("x" to x, "y" to y, "a" to a, "kapi" to kapi, "hiz" to tek(hiz), "sonum" to tek(sonum), "bag" to tek(bag)), mapOf("kayip" to kayip)); return kayip[0] }
    override fun yargila(x: FloatArray): Float { val p = FloatArray(1); kos("yargila", mapOf("x" to x), mapOf("puan" to p)); return p[0] }
    override fun close() = ag.close()

    companion object {
        private const val DOSYA = "ogrenci.tflite"
        /** Açılamazsa null: öğrenci başla sürer. Yerel kitaplığın yüklenememesi de buraya düşer. */
        fun ac(b: Context, isParcacigi: Int = 1): OgrenciAgi? = try {
            val m = b.assets.openFd(DOSYA).use { d -> FileInputStream(d.fileDescriptor).use { it.channel.map(FileChannel.MapMode.READ_ONLY, d.startOffset, d.declaredLength) } }
            OgrenciAgi(m, isParcacigi)
        } catch (e: Throwable) { Log.e("Cinar", "öğrenci ağı açılamadı", e); null }
    }
}
