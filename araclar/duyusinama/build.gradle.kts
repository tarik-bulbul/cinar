// Geniş algının (Duyu) kesin sınamaları: kırpma sayımı, dönme değişmezliği, el ölçüleri, eksik veri. APK'ya girmez, birkaç saniye sürer.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+).
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
sourceSets { main {
    kotlin.setSrcDirs(listOf("src", kaynak))
    kotlin.include("DuyuKesin.kt", "$uygulama/cekirdek/*.kt", "libsvm/*.java")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("duyu.DuyuKesinKt"); applicationDefaultJvmArgs = listOf("-Dstdout.encoding=UTF-8") }
