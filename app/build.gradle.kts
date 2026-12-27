import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tarikbulbul.horoz"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tarikbulbul.horoz"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += (providers.gradleProperty("abi").getOrElse("arm64-v8a")).split(",") }
    }

    buildFeatures { compose = true }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "koruma.pro")
            // Sabit anahtarla dışarıda imzalanır. Anahtar depoya konmaz.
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
        // Ekran kartı hızlandırıcısı kullanılmıyor; yüz modelleri işlemcide yeterince hızlı.
        jniLibs.excludes += "**/libLiteRtClGlAccelerator.so"
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES", "META-INF/*.version")
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.08.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.camera:camera-camera2:1.6.1")
    implementation("androidx.camera:camera-lifecycle:1.6.1")
    implementation("androidx.camera:camera-view:1.6.1")
    implementation("com.google.mediapipe:tasks-vision:1.5.0")
    implementation("com.google.ai.edge.litert:litert:1.4.0")
}
