#!/bin/bash
set +x
mkdir -p sonuc; P=com.tarikbulbul.cinar; D=sonuc/dokun.txt
adb install yeni.apk
adb shell settings put global hide_error_dialogs 1; sleep 40
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell pm grant $P android.permission.CAMERA; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb logcat -c
dump() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1; }
dokun() { dump; python3 - "$1" ${2:-0} >> $D 2>&1 <<'P'
import re,sys,subprocess
s=open('u.xml',encoding='utf8').read(); sure=sys.argv[2]
for ad in ('text','content-desc'):
    m=re.search(ad+r'="'+re.escape(sys.argv[1])+r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
    if m:
        a=list(map(int,m.groups())); x,y=str((a[0]+a[2])//2),str((a[1]+a[3])//2)
        subprocess.run(['adb','shell','input']+(['tap',x,y] if sure=='0' else ['swipe',x,y,x,y,sure])); print('dokundu',sys.argv[1],a); break
else: print('BULUNAMADI',sys.argv[1])
P
}
cek() { adb exec-out screencap -p > sonuc/$1.png; }
say() { echo "== $1" >> $D; }
var() { dump; grep -q "$1" u.xml && echo "  $2 var: $1" >> $D || echo "  $2 yok: $1" >> $D; }
ust() { echo "  üstte: $(adb shell dumpsys activity activities | grep -m1 topResumedActivity | sed 's/.*u0 //;s/ t[0-9].*//')" >> $D; }
zen() { echo "  zen $1: $(adb shell settings get global zen_mode)" >> $D; }
ac() { adb shell am start -W -n $P/.AnaEkran >/dev/null; for i in $(seq 1 15); do sleep 3; dump; grep -q 'Durdur\|Başlat\|Bitir' u.xml && break; done; }

kam() { echo "  kamera $1: $(adb shell dumpsys media.camera | sed -n '/Active Camera Clients/,/Allowed user/p' | grep -oE 'Client Package Name: [a-z.A-Z0-9]+|Camera ID: [0-9]+' | tr '\n' ' ')" >> $D; }
yuk() { adb logcat -d -v brief -s Cinar | grep "YUK $1" | tail -${2:-1} | sed 's/^/  /' >> $D; }
niy() { adb shell am start -n $P/.AnaEkran -a $1 >/dev/null 2>&1; sleep 1; }
sure() { niy SURE; adb logcat -d -v brief -s Cinar | grep "YUK sure" | tail -1 | sed "s/^/  $1: /" >> $D; }
say "başlangıç"; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P; adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell "head -8 /data/anr/*" >> $D 2>&1
for i in CAMERA RECORD_AUDIO ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_MEDIA_IMAGES READ_MEDIA_VIDEO; do adb shell pm grant com.android.camera2 android.permission.$i 2>/dev/null; done
adb shell am start -a android.media.action.STILL_IMAGE_CAMERA >/dev/null; sleep 6; adb shell input tap 1590 940; sleep 3; adb shell input keyevent HOME; sleep 3; kam "başta"
say "kamera çakışması"; ac; dokun "Başlat"; sleep 14; kam ölçerken
adb shell am start -a android.media.action.STILL_IMAGE_CAMERA >/dev/null; sleep 9; ust; kam "kamera uygulaması açıkken"; cek k1; sleep 8; kam "17 sn sonra hâlâ"
adb shell am start -n $P/.AnaEkran >/dev/null; sleep 9; kam "Çınar'a dönünce"; cek k2; sure "dönünce"; dokun "Durdur"; sleep 3
say "ses"; dokun "Derin çalışma"; sleep 2; dokun "Yağmur"; sleep 1; dokun "Başla"; sleep 12; adb shell dumpsys audio | grep -A8 "  players:" | cut -c1-260 >> $D; niy SES; sleep 4; adb shell dumpsys audio | grep -A8 "  players:" | cut -c1-260 >> $D; sleep 9; yuk once; yuk baska; yuk sonra; dokun "Bitir" 5800; sleep 4
for t in 1 2 3; do say "yük testi $t"; ac; niy YUK; sleep 150; adb logcat -d -v brief -s Cinar | grep "YUK" | grep -v "ms bekledi" | tail -8 | sed 's/^/  /' >> $D; cek y$t; zen "sonra"; echo "  çökme: $(adb logcat -d | grep -c "FATAL EXCEPTION: main\|>>> $P")" >> $D; echo "  servis: $(adb shell dumpsys activity services $P | grep -c 'ServiceRecord.*OlcumServisi'), işlem $(adb shell pidof $P)" >> $D; kam "yükten sonra"; done
say "sonra çalışıyor mu"; ac; dokun "Başlat"; sleep 14; cek y3; kam ölçerken; dokun "Durdur"; sleep 3; kam durunca
echo "  çökme sayısı: $(adb logcat -d | grep -c "Process: $P")" >> $D; adb shell "ls /data/anr" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
