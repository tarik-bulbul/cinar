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

niy() { adb shell am start -n $P/.AnaEkran -a $1 >/dev/null 2>&1; sleep 1; }
sure() { niy SURE; adb logcat -d -v brief -s Cinar | grep "YUK sure" | tail -1 | sed "s/^/  $1: /" >> $D; }
say "başlangıç"; ac; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
kam() { echo "  kamera $1: $(adb shell dumpsys media.camera | grep -oE 'Client package: [a-z.A-Z0-9]+|\(PID [0-9]+[^)]*\)' | sort -u | head -4 | tr '\n' ' ')" >> $D; }
derine() { dokun "Derin çalışma"; sleep 2; dokun "Başla"; sleep ${1:-10}; }
bitir_() { dokun "Bitir" 5800; sleep 4; dokun "Tamam"; sleep 1; }
say "kamera çakışması"; dokun "Başlat"; sleep 14; kam ölçerken
adb shell am start -a android.media.action.STILL_IMAGE_CAMERA >/dev/null; sleep 10; ust; kam "kamera uygulaması açıkken"; cek k1
adb shell am start -n $P/.AnaEkran >/dev/null; sleep 3; cek k2; sleep 9; kam "Çınar'a dönünce"; cek k3
say "derin çalışma ve ses"; dokun "Derin çalışma"; sleep 2; dokun "Yağmur"; sleep 1; dokun "Başla"; sleep 10; cek d1
adb shell am start -n $P/.AnaEkran -a SES >/dev/null; sleep 13
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell am broadcast -a android.media.AUDIO_BECOMING_NOISY >/dev/null 2>&1; sleep 5; adb shell am start -n $P/.AnaEkran -a SES >/dev/null; sleep 12
say "çöken uygulama"; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 14; var "Derin çalışmada kapalı" perde
adb shell am crash com.google.android.contacts; sleep 4; ust; var "Derin çalışmada kapalı" "çökünce perde"; cek c1; adb shell input keyevent HOME; sleep 2; cek c2
say "alarm, ekran kapalı"; H=$(adb shell date -d "+2 minutes" +%H 2>/dev/null | tr -d '\r'); M=$(adb shell date -d "+2 minutes" +%M 2>/dev/null | tr -d '\r'); [ -z "$H" ] && { S=$(($(adb shell date +%s | tr -d '\r')+120)); H=$(adb shell date -d @$S +%H | tr -d '\r'); M=$(adb shell date -d @$S +%M | tr -d '\r'); }
echo "  alarm $H:$M, saat $(adb shell date +%H:%M:%S)" >> $D; adb shell am start -a android.intent.action.SET_ALARM --ei android.intent.extra.alarm.HOUR $((10#$H)) --ei android.intent.extra.alarm.MINUTES $((10#$M)) --ez android.intent.extra.alarm.SKIP_UI true >/dev/null; sleep 5
adb shell am start -n $P/.AnaEkran >/dev/null; sleep 2; adb shell input keyevent SLEEP
for i in $(seq 1 40); do sleep 4; adb shell dumpsys notification --noredact | grep -q "category=alarm.*fullscreen\|channel=Firing" && break; adb shell dumpsys power | grep -q "mWakefulness=Awake" && break; done; sleep 4; echo "  saat $(adb shell date +%H:%M:%S), $(adb shell dumpsys power | grep -m1 mWakefulness=)" >> $D; ust; cek a1; var "Derin çalışmada kapalı" "alarmda perde"
adb shell am force-stop com.google.android.deskclock; adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 2; ac; sleep 2; bitir_; zen "derin bitince"
say "Rahatsız Etme çakışması"; dokun "Durdur"; sleep 3; adb shell cmd notification set_dnd priority; sleep 1; zen "kullanıcı açtı"; derine 12; bitir_; zen "derin bitti, kullanıcınınki sürmeli"
adb shell cmd notification set_dnd off; sleep 1; zen "kullanıcı kapattı"; derine 12; zen derinde; adb shell cmd notification set_dnd alarms; sleep 1; bitir_; adb shell cmd notification set_dnd off; sleep 2; zen "ikisi de bitti, 0 olmalı"
say "yüklenirken vazgeçme"; adb shell am force-stop $P; ac; dokun "Derin çalışma"; sleep 2; dokun "Başla"; sleep 0.3; adb shell am start -n $P/.AnaEkran >/dev/null; sleep 12; bitir_; cek v1
say "yük testi"; adb shell am start -n $P/.AnaEkran -a YUK >/dev/null; sleep 60; kam yükte; cek y1; sleep 75; cek y2; sleep 5; zen "yükten sonra"; ust; echo "  servis: $(adb shell dumpsys activity services $P | grep -c 'ServiceRecord.*OlcumServisi')" >> $D
say "sonra çalışıyor mu"; dokun "Başlat"; sleep 12; cek y3; kam; dokun "Durdur"
adb shell dumpsys activity anr 2>/dev/null | head -5 >> $D; adb shell ls /data/anr | head >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in|ForegroundServiceDidNot" log-tam.txt | grep -v "kare " | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
