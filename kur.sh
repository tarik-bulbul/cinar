P=com.tarikbulbul.cinar
v() { adb shell dumpsys package $P | grep -m1 versionName; }
{ adb install eski.apk; v; adb shell am start -W -n $P/.AnaEkran; sleep 15; echo "== üstüne"; adb install -r cinar-4.0.apk; v; adb logcat -c; adb shell am start -W -n $P/.AnaEkran; sleep 25; echo "süreç $(adb shell pidof $P)"; adb logcat -d | grep -A6 "FATAL EXCEPTION" | head -20; } > s/kur.txt 2>&1
adb exec-out screencap -p > s/ekran.png
exit 0
