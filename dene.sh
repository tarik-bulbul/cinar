#!/bin/bash
set +x
mkdir -p sonuc; P=com.tarikbulbul.cinar
adb install yeni.apk
adb shell settings put global hide_error_dialogs 1; sleep 40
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

D=sonuc/dokun.txt
say() { echo "== $1" >> $D; }
ac() { adb shell am start -W -n $P/.AnaEkran >/dev/null; for i in $(seq 1 15); do sleep 3; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -q 'Durdur\|Başlat' && break; done; }
bekle() { while [ $((SECONDS-T)) -lt $1 ]; do sleep 1; done; }
ara() { for i in $(seq 1 $2); do sleep 4; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1; grep -q "$1" u.xml && break; done; echo "$1: $((SECONDS-T)) sn" >> $D; }
basla() { dokun "$1" x >> $D 2>&1; }

adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
ac; basla "Başlat"; T=$SECONDS; ara "öğrenildi" 25; basla "Kamera görüntüsü"; sleep 4
adb shell settings put system accelerometer_rotation 0
for r in 0 1 2 3; do adb shell settings put system user_rotation $r; sleep 6; cek y-$r; done
adb shell settings put system user_rotation 0; sleep 3; basla "Kamera görüntüsü"
bekle 160; basla "Dikkat"; sleep 2; basla "Eğitim"; sleep 2
python3 - <<'PY' >> $D 2>&1
import re,subprocess
subprocess.run('adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml u.xml',shell=True,capture_output=True)
s=open('u.xml',encoding='utf8').read(); m=re.findall(r'text="Kaydet"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
a=list(map(int,m[2])); subprocess.run(['adb','shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)]); print('not al',len(m),a)
PY
sleep 128; cek n-1; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1; basla "Genel"; sleep 2; cek n-2; adb shell input keyevent BACK; sleep 1; basla "Dikkat"; sleep 4; cek n-3; adb shell input keyevent BACK; sleep 1
basla "Durdur"; sleep 3; basla "Başlat"; sleep 12; cek d-1; basla "Durdur"; sleep 3
adb shell am force-stop $P; adb shell am start -W -n $P/.AnaEkran -a DENE >/dev/null; sleep 15; cek e-1
basla "Başlat"; sleep 25; echo "zen ölçerken: $(adb shell settings get global zen_mode)" >> $D; basla "Durdur"; sleep 4; echo "zen durunca: $(adb shell settings get global zen_mode)" >> $D
basla "Başlat"; sleep 12; cek f-1; adb shell am force-stop $P; sleep 1; ac; sleep 3; cek f-2; echo "zen kapanınca: $(adb shell settings get global zen_mode)" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG" log-tam.txt | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
