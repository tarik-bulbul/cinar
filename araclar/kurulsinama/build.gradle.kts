// Kurulun (yöntemlerin isabeti) sınamaları. APK'ya girmez. Yapay veriyle çalışır, sonuçları gerçek başarı değildir.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+): kesin sınamalar. Ölçüm: gradle run --args="olcum 16" (son sayı: kaç tohum).
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val kaynak = file("../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
sourceSets { main {
    // Uygulamanın kendi çekirdeği ve öteki sınamaların yapay kişisi olduğu gibi derlenir.
    kotlin.setSrcDirs(listOf("src", "../seyirsinama/src", kaynak))
    kotlin.include("Kurul*.kt", "YapayKisi.kt", "$uygulama/cekirdek/*.kt", "libsvm/*.java")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
application { mainClass.set("kurul.KurulAnaKt"); applicationDefaultJvmArgs = listOf("-Xmx3g", "-Dstdout.encoding=UTF-8") }
