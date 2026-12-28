#!/bin/bash
# Emülatörde kurulum ve açılış denemesi
P=org.organikatolye.offline
adb install apk/*.apk > sonuc/emulator.txt 2>&1
adb logcat -c; adb shell am start -W -n $P/.MainActivity >> sonuc/emulator.txt 2>&1; sleep 25
adb exec-out screencap -p > sonuc/ekran1.png
adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml sonuc/u.xml >/dev/null 2>&1
adb shell pidof $P >> sonuc/emulator.txt
adb logcat -d | grep -iE "FATAL|chromium.*(error|Uncaught)|$P.*(crash|died)" | head -20 >> sonuc/emulator.txt
true
