// Etiketçilerin, etiket modelinin ve uç havuzunun kesin sınaması: birkaç saniye, yalnız mantık. APK'ya girmez. Başarı ölçmez.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+).
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
sourceSets { main {
    kotlin.setSrcDirs(listOf("src", kaynak))
    kotlin.include("Etiket*.kt", "$uygulama/cekirdek/*.kt", "libsvm/*.java")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("etiket.EtiketSinamaKt"); applicationDefaultJvmArgs = listOf("-Xmx1g", "-Dstdout.encoding=UTF-8") }
