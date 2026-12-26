#!/bin/bash
set +x
mkdir -p sonuc; P=com.tarikbulbul.cinar
adb install eski.apk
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
say "sürüm 1"; ac; basla "Başlat"; sleep 45; basla "Durdur"; sleep 3; cek 0-eski; adb shell am force-stop $P
say "sürüm 2 üstüne"; adb install -r yeni.apk >> $D 2>&1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
ac; sleep 2; cek 1-acilis
basla "Başlat"; T=$SECONDS; sleep 20; cek 2-ogrenme
ara "Öğrenme tamam\|öğrenildi" 20
basla "Dikkat"; sleep 3; cek 3-dikkat; basla "Eğitim"; sleep 2; basla "Kaydet"; sleep 12; cek 4-egitim
bekle 205; cek 5-egitim-bitti; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1
basla "Genel"; sleep 2; cek 6-isler; adb shell input keyevent BACK
ara "Dikkat da" 40; cek 7-uyari; basla "Çalışıyordum"
bekle 400; ara "Bakış yeri" 60; cek 8-yer; basla "Evet"; sleep 5
basla "Dikkat"; sleep 4; cek 9-yandan; adb shell input keyevent BACK; sleep 1
basla "Ara ver"; sleep 5; cek 10-ara; basla "Devam et"; sleep 4
basla "Ayarlar"; sleep 2; cek 11-ayarlar; adb shell input keyevent BACK; sleep 1
basla "Geçmiş"; sleep 2; cek 12-gecmis; adb shell input keyevent BACK; sleep 1
basla "Durdur"; sleep 3; cek 13-durdu
say "hızlı kutu"; adb shell cmd statusbar add-tile $P/.HizliKutu; adb shell input keyevent HOME; sleep 3; adb shell cmd statusbar click-tile $P/.HizliKutu; sleep 12; cek 14-kutu
adb shell dumpsys alarm | grep -A3 cinar | head -12 >> $D
adb shell "run-as $P cat shared_prefs/cinar.xml" | cut -c1-300 > sonuc/ayar.txt
adb shell am force-stop $P; for f in cinar.db cinar.db-wal; do adb exec-out run-as $P cat databases/$f > sonuc/$f; done
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|AndroidRuntime|CONSOLE|chromium|libc *:|DEBUG *:" log-tam.txt | grep -v "I/AndroidRuntime\|D/AndroidRuntime" | tail -200 > sonuc/log.txt
exit 0
