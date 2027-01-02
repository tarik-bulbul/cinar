// Seyir modelinin başlangıç eğitimi. APK'ya girmez; yalnız ürettiği app/src/main/assets/seyir_on.txt girer.
// Çalıştırma: bu klasörde "gradle run" (Gradle 8+, JDK 17+).
plugins {
    kotlin("jvm") version "2.3.21"
    application
}
sourceSets { main { kotlin.srcDirs("src", "../../app/src/main/java/com/tarikbulbul/cinar/cekirdek"); java.srcDirs("../../app/src/main/java/libsvm") } }
application { mainClass.set("onegitim.OnEgitimKt"); applicationDefaultJvmArgs = listOf("-Xmx4g") }
tasks.named<JavaExec>("run") { workingDir = projectDir }
