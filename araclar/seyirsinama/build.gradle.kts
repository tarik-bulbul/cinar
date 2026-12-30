// Seyir (GRU) eğitiminin sınamaları. APK'ya girmez. Yapay veriyle çalışır, sonuçları gerçek başarı değildir.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+). Bölüm seçmek için: gradle run --args="hata1 hata2 bozuk hata3 dosya depo". Ölçüm: "saat".
// Eski kodla karşılaştırma: gradle run -Peski=/eski/kopya/app/src/main/java
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
val eski = providers.gradleProperty("eski").orNull
val kaynak = file(eski ?: "../../app/src/main/java")
val uygulama = "com/tarikbulbul/cinar"
dependencies { implementation("org.json:json:20240303") }
sourceSets { main {
    // Uygulamanın kendi dosyaları olduğu gibi derlenir. Android sınıflarının yerine "taklit" klasöründekiler geçer.
    kotlin.setSrcDirs(listOf("src", "taklit", if (eski == null) "yeni" else "eski", kaynak))
    kotlin.include("*.kt", "android/**/*.kt", "$uygulama/cekirdek/*.kt", "$uygulama/Seyirci.kt", "$uygulama/AgDeposu.kt", "$uygulama/AkisDeposu.kt", "$uygulama/Metin.kt", "libsvm/*.java")
    if (eski == null) kotlin.include("$uygulama/OgrenciKati.kt", "$uygulama/Etiketleyici.kt")
    java.setSrcDirs(listOf(kaynak)); java.include("libsvm/*.java")
} }
if (eski != null) layout.buildDirectory = file("build/eski")
application { mainClass.set("sinama.AnaKt"); applicationDefaultJvmArgs = listOf("-Xmx4g", "-Dstdout.encoding=UTF-8") }
tasks.named<JavaExec>("run") { workingDir = projectDir; systemProperty("varliklar", kaynak.resolve("../assets").canonicalPath) }
