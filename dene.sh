#!/bin/bash
set +x
mkdir -p sonuc; P=com.tarikbulbul.cinar
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell settings put global hide_error_dialogs 1; sleep 45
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
adb shell am start -W -n $P/.AnaEkran; sleep 10; for i in 1 2 3 4 5 6; do adb shell uiautomator dump /sdcard/u.xml; adb shell cat /sdcard/u.xml | grep -q 'Başlat' && break; sleep 4; done
bekle() { while [ $((SECONDS-T)) -lt $1 ]; do sleep 1; done; }
uyaribekle() { for i in $(seq 1 20); do sleep 4; adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; grep -q "Dikkat da" u.xml && break; done; echo "uyari $((SECONDS-T)) sn" >> sonuc/dokun.txt; }
dokun "Başlat" a >> sonuc/dokun.txt 2>&1; T=$SECONDS; bekle 115; dokun "Dikkat" b >> sonuc/dokun.txt 2>&1; sleep 4; cek 1-dikkat; adb shell input keyevent BACK
uyaribekle; cek 2-uyari
dokun "Çalışıyordum" c >> sonuc/dokun.txt 2>&1; sleep 2; cek 3-yanit; sleep 25; cek 4-yanit27
adb shell input keyevent HOME; sleep 2; bekle 345; for i in $(seq 1 24); do sleep 3; adb shell dumpsys notification --noredact | grep -q "Dikkat da" && break; done; echo "bildirim $((SECONDS-T)) sn" >> sonuc/dokun.txt; sleep 1; cek 5-baslik
adb shell cmd statusbar expand-notifications; sleep 3; cek 6-panel; dokun "Mola ver" d >> sonuc/dokun.txt 2>&1; sleep 3; cek 7-molada; adb shell cmd statusbar collapse
adb shell am start -W -n $P/.AnaEkran; sleep 5; cek 8-ac; dokun "Dikkat" e >> sonuc/dokun.txt 2>&1; sleep 3; cek 9-dikkat; adb shell input keyevent BACK; sleep 1
adb shell am force-stop $P; sleep 2; adb shell am start -W -n $P/.AnaEkran; sleep 8; cek 10-zorla
adb exec-out run-as $P cat databases/cinar.db > sonuc/son.db
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|AndroidRuntime.*E|CONSOLE" log-tam.txt | tail -200 > sonuc/log.txt
exit 0
