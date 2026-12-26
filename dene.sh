#!/bin/bash
set +x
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
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
veri() { adb shell "run-as $P ls -la databases" ; adb exec-out run-as $P cat databases/cinar.db > sonuc/$1.db; adb exec-out run-as $P cat databases/cinar.db-wal > sonuc/$1.db-wal; }
adb shell am start -W -n $P/.AnaEkran; sleep 10; adb shell uiautomator dump /sdcard/u.xml; sleep 2; cek 1-acilis
dokun "Başlat" a >> sonuc/dokun.txt 2>&1; T=$SECONDS; sleep 30; cek 2-ogreniyor
while [ $((SECONDS-T)) -lt 110 ]; do sleep 1; done; cek 3-olcuyor
dokun "Dikkat" b >> sonuc/dokun.txt 2>&1; sleep 4; cek 4-dikkat; adb shell input keyevent BACK
for i in $(seq 1 26); do sleep 5; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; grep -q "Dikkat da" u.xml && break; done; echo "uyari $((SECONDS-T)) sn" >> sonuc/dokun.txt; cek 5-uyari
dokun "Çalışıyordum" c >> sonuc/dokun.txt 2>&1; sleep 5; cek 6-yanit
adb shell input keyevent HOME; sleep 5; cek 7-ana; adb shell cmd statusbar expand-notifications; sleep 3; cek 8-bildirim; adb shell cmd statusbar collapse; sleep 1
adb shell dumpsys activity services $P/.OlcumServisi > sonuc/servis.txt; adb shell dumpsys cpuinfo > sonuc/cpu.txt; adb shell dumpsys meminfo $P > sonuc/bellek.txt
adb shell am start -W -n $P/.AnaEkran; sleep 4
dokun "Mola" d >> sonuc/dokun.txt 2>&1; sleep 4; cek 9-mola; dokun "Molayı bitir" e >> sonuc/dokun.txt 2>&1; sleep 2
dokun "Duraklat" f >> sonuc/dokun.txt 2>&1; sleep 4; cek 10-duraklat; dokun "Devam et" g >> sonuc/dokun.txt 2>&1; sleep 6; cek 11-devam
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 6; cek 12-dondu; dokun "Geçmiş" h >> sonuc/dokun.txt 2>&1; sleep 4; cek 13-gecmis; adb shell input keyevent BACK; sleep 1
dokun "Durdur" i >> sonuc/dokun.txt 2>&1; sleep 5; cek 14-durdu; adb shell dumpsys activity services $P/.OlcumServisi > sonuc/servis2.txt
veri son
adb logcat -d -v time > log-tam.txt; PID=$(adb shell pidof $P); grep -E "\( *$PID\)|FATAL|AndroidRuntime.*E" log-tam.txt | tail -600 > sonuc/log.txt
exit 0
