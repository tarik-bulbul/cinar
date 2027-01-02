// Eğitim dosyası (dışa aktarma, geri yükleme, birleştirme) ve ilk açılış kopyasının sınamaları. APK'ya girmez. Veriler yapaydır.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+).
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
dependencies { implementation("org.json:json:20240303") }
sourceSets { main {
    // Uygulamanın kendi dosyaları olduğu gibi derlenir. Ayarlar ve Depo yerine src/Taklit.kt geçer.
    kotlin.setSrcDirs(listOf("src", "../seyirsinama/taklit", kaynak))
    kotlin.include("*.kt", "$uygulama/cekirdek/*.kt", "$uygulama/EgitimAktarim.kt", "$uygulama/AgDeposu.kt", "$uygulama/AkisDeposu.kt", "$uygulama/Isler.kt", "libsvm/*.java")
    kotlin.exclude("Uygulama.kt", "Baglam.kt")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("sinama.AnaKt"); applicationDefaultJvmArgs = listOf("-Xmx1g", "-Dstdout.encoding=UTF-8") }
