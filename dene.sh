#!/bin/bash
set -x
mkdir -p sonuc; P=com.tarikbulbul.cinar
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w $P.test/$P.Dene > sonuc/model.txt 2>&1
adb shell pm grant $P android.permission.CAMERA; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb logcat -c
dokun() { # metin
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1; cp u.xml sonuc/u-$2.xml
  python3 - "$1" <<'P'
import re,sys,subprocess
s=open('u.xml',encoding='utf8').read()
for ad in ('text','content-desc'):
    m=re.search(ad+r'="'+re.escape(sys.argv[1])+r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
    if m:
        a=list(map(int,m.groups())); subprocess.run(['adb','shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)]); print('dokundu',sys.argv[1],a); break
else: print('BULUNAMADI',sys.argv[1])
P
}
cek() { adb exec-out screencap -p > sonuc/$1.png; }
adb shell am start -W -n $P/.AnaEkran; sleep 12; cek 1-acilis
dokun "Başlat" a >> sonuc/dokun.txt 2>&1; sleep 12; cek 2-olcum
dokun "Kamera görüntüsü" b >> sonuc/dokun.txt 2>&1; sleep 5; cek 3-onizleme
adb shell dumpsys activity services $P > sonuc/servis.txt
dokun "Ayarlar" c >> sonuc/dokun.txt 2>&1; sleep 3; cek 4-ayarlar
adb shell input keyevent BACK; sleep 1
dokun "Geçmiş" d >> sonuc/dokun.txt 2>&1; sleep 3; cek 5-gecmis; adb shell input keyevent BACK; sleep 1
dokun "Dikkat" e >> sonuc/dokun.txt 2>&1; sleep 3; cek 6-dikkat; adb shell input keyevent BACK; sleep 1
adb shell input keyevent HOME; sleep 6; adb shell cmd statusbar expand-notifications; sleep 3; cek 7-bildirim; adb shell cmd statusbar collapse
adb shell dumpsys activity services $P > sonuc/servis2.txt
adb shell am start -W -n $P/.AnaEkran; sleep 4; cek 8-donus
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 5; cek 9-dondu
dokun "Duraklat" f >> sonuc/dokun.txt 2>&1; sleep 3; cek 10-duraklat
dokun "Devam et" g >> sonuc/dokun.txt 2>&1; sleep 5; cek 11-devam
dokun "Durdur" h >> sonuc/dokun.txt 2>&1; sleep 4; cek 12-durdu
adb shell dumpsys package $P | grep -A40 "requested permissions" > sonuc/izin.txt
adb logcat -d -v time > sonuc/log-tam.txt; grep -E "Cinar|AndroidRuntime|FATAL|chromium|mediapipe|tflite|native|transport|cinar" sonuc/log-tam.txt | tail -400 > sonuc/log.txt
adb shell pidof $P > sonuc/pid.txt
exit 0
