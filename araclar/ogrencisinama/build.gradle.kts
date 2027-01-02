// Öğrencinin kesin sınamaları, birkaç saniye. APK'ya girmez. Yapay sayılarla çalışır, sonuçları gerçek başarı değildir.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+). Gerçek ağın sınaması araclar/ogrenciagi/sinama.py içindedir.
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
sourceSets { main {
    kotlin.setSrcDirs(listOf("src", kaynak))
    kotlin.include("Ogrenci*.kt", "com/tarikbulbul/cinar/cekirdek/*.kt", "libsvm/*.java")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("ogrenci.OgrenciKesinKt"); applicationDefaultJvmArgs = listOfNotNull(System.getProperty("agir")?.let { "-Dagir=$it" }, "-Xmx2g", "-Dstdout.encoding=UTF-8") }
