// Serbest eğitimin sınamaları. APK'ya girmez. Yapay veriyle çalışır, sonuçları gerçek başarı değildir.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+): kesin sınamalar. Ölçüm: gradle run --args="etiket 6" ya da "egitim 6" (son sayı: kaç yapay kişi).
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
sourceSets { main {
    // Uygulamanın kendi çekirdeği ve öteki sınamanın yapay kişisi olduğu gibi derlenir.
    kotlin.setSrcDirs(listOf("src", "../seyirsinama/src", "../veri/src", kaynak))
    kotlin.include("Serbest*.kt", "Veri*.kt", "YapayKisi.kt", "$uygulama/cekirdek/*.kt", "libsvm/*.java")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("serbest.SerbestAnaKt"); applicationDefaultJvmArgs = listOf("-Xmx6g", "-Dstdout.encoding=UTF-8") }
tasks.named<JavaExec>("run") { systemProperty("varliklar", kaynak.resolve("../assets").canonicalPath) }
