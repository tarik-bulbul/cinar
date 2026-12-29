// Dondurulmuş yapay veri deposu: üretici, denetim, kalite sınavı. APK'ya girmez. Yapay veridir, sonuçları gerçek başarı değildir.
// Kur: gradle run --args="kur" -Pdepo=/klasör    Denetle: "denetle"    Kalite sınavı: "sinav"    Çizim: "ciz <klasör>"
// Öteki araçlar src'yi kaynak olarak ekler: kotlin.setSrcDirs(... "../veri/src"), include("Veri*.kt").
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
sourceSets { main {
    // "sinav" yalnız burada derlenir. Eski üretici karşılaştırma içindir.
    kotlin.setSrcDirs(listOf("src", "sinav", "../seyirsinama/src", kaynak))
    kotlin.include("Veri*.kt", "Sinav*.kt", "YapayKisi.kt", "$uygulama/cekirdek/*.kt", "libsvm/*.java")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("veri.SinavAnaKt"); applicationDefaultJvmArgs = listOf("-Xmx3g", "-XX:ParallelGCThreads=2", "-Dstdout.encoding=UTF-8", "-Djava.awt.headless=true") }
tasks.named<JavaExec>("run") { workingDir = projectDir; (providers.gradleProperty("depo").orNull ?: System.getenv("CINAR_DEPO"))?.let { systemProperty("depo", it) } }
