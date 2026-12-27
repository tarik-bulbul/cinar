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
kopya() { echo "  kopya: $(adb shell ls -la /data/data/$P/no_backup | grep kopya)" >> $D; }
say_() { niy SAY; adb logcat -d -v brief -s Cinar | grep "YUK kayit" | tail -1 | sed "s/^/  $1: /" >> $D; }
bil() { echo "  bildirim: $(adb shell dumpsys notification --noredact | grep -oE 'android.title=String \(Ölçüm[^)]*\)' | head -1)" >> $D; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
say "API $(adb shell getprop ro.build.version.sdk)"; ac; cek 01
dokun "Derin çalışma"; sleep 3; dokun "Uygulama seç"; sleep 5; dokun "Calendar"; sleep 1; adb shell input keyevent BACK; sleep 2; dokun "Yağmur"; sleep 1; dokun "1 sa"; sleep 1; dokun "Başla"; sleep 14; cek 02; zen derinde; sure başta
dokun "Calendar"; sleep 8; cek 03; ust; adb shell input tap 2400 780; sleep 4; ust
say "kapalı uygulama"; adb logcat -c; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; for i in 1 2 3 4 5 6 7 8; do sleep 1; cek 04$i; done; adb logcat -d -v time | grep -E "Displayed com.google.android.contacts|perde açıldı|wm_on_resume.*contacts" | cut -c1-160 >> $D; sleep 2; dokun "Çınar'a dön"; sleep 4; ust; var "Derin çalışmada kapalı" "dönünce perde"
say "masadan kalkma"; sure önce; niy YOK; sleep 80; sure "80 sn yok"; niy VAR; sleep 15; sure "döndü"
say "uyarı"; sleep 95; niy DAL; for i in $(seq 1 30); do sleep 4; dump; grep -q "Dalmıştım" u.xml && break; done; cek 05; dokun "Dalmıştım"; niy DALMA; sleep 15; cek 06
say "çökme ve devam"; sure önce; niy COKME; sleep 9; bil; zen "çökünce"; ac; sleep 2; cek 07; dokun "Hata kaydını paylaş"; sleep 5; cek 08; adb shell input keyevent BACK; sleep 2; ac; dokun "Devam et"; sleep 12; sure devam; zen devam
say "ekran kapalı"; adb shell input keyevent SLEEP; sleep 25; adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 4; sure "ekran açılınca"; ust
dokun "Bitir" 5800; sleep 5; cek 09; zen bitince; dokun "Tamam"; sleep 1
say "günlük hedef"; dokun "Ayarlar"; sleep 2; adb shell input swipe 2300 1300 2300 600 300; sleep 2; cek 10; adb shell input keyevent BACK; sleep 1; dokun "Geçmiş"; sleep 3; cek 11; adb shell input swipe 2300 1300 2300 300 300; sleep 2; cek 12; adb shell input keyevent BACK; sleep 1
say "yüklenirken durdurma"; for i in 1 2 3 4 5; do dokun "Başlat"; sleep 0.$((i*2)); adb shell am startservice -n $P/.OlcumServisi -a durdur >/dev/null 2>&1; sleep 4; kam $i; niy SURE; yuk sure 1; done; adb logcat -d -v time -s Cinar | grep "komut" | tail -12 | cut -c1-140 >> $D
say "yük"; niy YUK; sleep 140; yuk bitti; kam sonra; echo "  çökme: $(adb logcat -d | grep -c "FATAL EXCEPTION: main\|>>> $P")" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
