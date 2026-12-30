import java.net.URI
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.tarikbulbul.cinar"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tarikbulbul.cinar"
        minSdk = 30
        targetSdk = 36
        versionCode = 26
        versionName = "4.9.4"
        ndk { abiFilters += providers.gradleProperty("abi").getOrElse("arm64-v8a") }
    }

    // Sabit imza dosyası varsa kullanılır. Bu dosya kişiseldir, depoya konmaz.
    val imza = file("cinar.keystore")
    if (imza.exists()) signingConfigs {
        getByName("debug") {
            storeFile = imza
            storePassword = "android"
            keyAlias = "cinar"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Kişisel kurulum için aynı anahtarla imzalanır.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Modeller sıkıştırılmadan paketlenir, doğrudan bellekten okunur.
    androidResources { noCompress += listOf("task", "tflite") }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES")
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.mediapipe.tasks.vision)
    implementation(libs.litert)
}

// ---- Yapay zekâ modelleri ----
// İlk derlemede bir kez iner, sonra internet gerekmez.
// Elle koymak istersen: aynı adlarla app/src/main/assets klasörüne kopyala.
val modeller = mapOf(
    "efficientdet_lite0_int8.tflite" to Triple(
        4_602_795L,
        "https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0/resolve/main/efficientdet_lite0_int8.tflite",
        "https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/int8/1/efficientdet_lite0.tflite",
    ),
    "face_landmarker.task" to Triple(
        3_758_596L,
        "https://huggingface.co/litert-community/MediaPipe-FaceLandmarker/resolve/main/face_landmarker.task",
        "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task",
    ),
    "pose_landmarker_lite.task" to Triple(
        5_777_746L,
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task",
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/latest/pose_landmarker_lite.task",
    ),
    "hand_landmarker.task" to Triple(
        7_819_105L,
        "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task",
        "https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/latest/hand_landmarker.task",
    ),
    "mobilenet_v3_small.tflite" to Triple(
        4_117_670L,
        "https://storage.googleapis.com/mediapipe-models/image_embedder/mobilenet_v3_small/float32/1/mobilenet_v3_small.tflite",
        "https://storage.googleapis.com/mediapipe-models/image_embedder/mobilenet_v3_small/float32/latest/mobilenet_v3_small.tflite",
    ),
)
val modelKlasoru = file("src/main/assets")

val modelleriIndir = tasks.register("modelleriIndir") {
    val klasor = modelKlasoru
    val liste = modeller
    doLast {
        klasor.mkdirs()
        for ((ad, m) in liste) {
            val (boy, birinci, ikinci) = m
            val hedef = File(klasor, ad)
            if (hedef.length() == boy) continue
            var hata: Exception? = null
            for (adres in listOf(birinci, ikinci)) {
                try {
                    val gecici = File(klasor, "$ad.indiriliyor")
                    val b = URI(adres).toURL().openConnection().apply { connectTimeout = 20_000; readTimeout = 60_000 }
                    b.getInputStream().use { g -> gecici.outputStream().use { c -> g.copyTo(c) } }
                    if (gecici.length() != boy) { gecici.delete(); error("$ad boyutu beklenenden farklı") }
                    hedef.delete()
                    gecici.renameTo(hedef)
                    hata = null
                    break
                } catch (e: Exception) {
                    hata = e
                }
            }
            hata?.let { throw GradleException("$ad inmedi. İnterneti aç ve yeniden derle. (${it.message})") }
        }
    }
}

tasks.named("preBuild") { dependsOn(modelleriIndir) }
