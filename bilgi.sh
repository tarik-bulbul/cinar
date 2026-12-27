#!/bin/bash
mkdir -p sonuc
son() { echo "$1 $(curl -sf https://dl.google.com/android/maven2/$2/maven-metadata.xml | grep -oP '(?<=<version>)[^<]+' | grep -vE 'alpha|beta|rc|dev' | tail -4 | tr '\n' ' ')" >> sonuc/surumler.txt; }
son compose-bom androidx/compose/compose-bom
son activity-compose androidx/activity/activity-compose
son camera-camera2 androidx/camera/camera-camera2
son camera-view androidx/camera/camera-view
son litert com/google/ai/edge/litert/litert
son agp com/android/application/com.android.application.gradle.plugin
son lifecycle androidx/lifecycle/lifecycle-runtime-compose
son core-ktx androidx/core/core-ktx
echo "compose-plugin $(curl -sf https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/plugin/compose/org.jetbrains.kotlin.plugin.compose.gradle.plugin/maven-metadata.xml | grep -oP '(?<=<version>)[^<]+' | grep -vE 'Beta|RC|dev' | tail -5 | tr '\n' ' ')" >> sonuc/surumler.txt
ls $ANDROID_HOME/platforms >> sonuc/surumler.txt
curl -sfL -o sonuc/fredoka.ttf "https://github.com/google/fonts/raw/main/ofl/fredoka/Fredoka%5Bwdth,wght%5D.ttf"
curl -sfL -o sonuc/fredoka-lisans.txt "https://github.com/google/fonts/raw/main/ofl/fredoka/OFL.txt"
ls -la sonuc; cat sonuc/surumler.txt
