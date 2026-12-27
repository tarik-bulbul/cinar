#!/bin/bash
set +x
mkdir -p sonuc; P=com.tarikbulbul.cinar; D=sonuc/dokun.txt
adb install eski.apk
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
say "2.1 ile kayıt"; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
ac; dokun "Derin çalışma"; sleep 3; dokun "Uygulama seç"; sleep 5; dokun "Calendar"; sleep 1; adb shell input keyevent BACK; sleep 2; dokun "1 sa"; sleep 1; dokun "Başla"; sleep 80; dokun "Bitir" 5800; sleep 4; var "Derin çalışma: 1" özet; dokun "Tamam"
say "2.2 üstüne"; adb install -r yeni.apk >> $D 2>&1; adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; ac; dokun "Geçmiş"; sleep 3; adb shell input swipe 2300 1300 2300 300 300; sleep 2; cek 01; adb shell input keyevent BACK; sleep 1
say "sayfa işlemi kapanınca"; dokun "Derin çalışma"; sleep 2; dokun "Başla"; sleep 15; sure önce; PID1=$(adb shell pidof $P)
adb shell "ps -A -o PID,NAME | grep -i 'sandboxed\|webview_zygote\|webview:s'" | head -5 >> $D; adb shell "ps -A -o PID,NAME | grep sandboxed | awk '{print \$1}' | xargs kill -9"; sleep 6; cek 02; PID2=$(adb shell pidof $P); echo "  uygulama işlemi aynı mı: $PID1 $PID2" >> $D; sure sonra; var "Bitir" "sayfa geri geldi,"
say "sayfa arkadayken kapanınca"; dokun "Calendar"; sleep 4; adb shell "ps -A -o PID,NAME | grep sandboxed | awk '{print \$1}' | xargs kill -9"; sleep 3; cek 03; adb shell input tap 2400 780; sleep 5; cek 04; var "Bitir" "dönünce sayfa,"
say "saat ileri alınınca"; sure önce; S=$(adb shell date +%s | tr -d '\r'); adb shell settings put global auto_time 0; adb shell date @$((S+3600)) >/dev/null; sleep 12; sure "1 sa ileri"; adb shell date @$((S+12)) >/dev/null; sleep 12; sure "geri alınınca"
say "yine de aç, kalan süre"; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 4; dokun "Yine de aç"; sleep 23; dokun "3 dakika aç"; sleep 6; cek 05; dump; niy SURE; sleep 2
say "izin kapatılınca"; adb shell appops set $P GET_USAGE_STATS deny; sleep 7; cek 06; var "Engelleme kapalı" ekran; adb shell appops set $P GET_USAGE_STATS allow; sleep 7; var "Engelleme kapalı" "izin dönünce"
say "çökme"; zen önce; adb shell am crash $P; sleep 4; zen "çökünce, 0 olmalı"; ac; sleep 3; cek 07; var "kesildi" kart; dokun "Hata kaydını paylaş"; sleep 4; cek 08; adb shell input keyevent BACK; sleep 2; dokun "Kapat"; sleep 2; cek 09; dokun "Tamam"
say "sistem kapatınca"; dokun "Başlat"; sleep 30; adb shell "kill -9 \$(pidof $P)"; sleep 3; ac; sleep 2; cek 10; var "kesildi" kart; dokun "Kapat"; sleep 1
say "kapatıp açınca kart olmamalı"; dokun "Başlat"; sleep 30; adb shell am force-stop $P; sleep 2; ac; sleep 2; var "kesildi" kart
say "yedek"; niy YEDEK; sleep 5; yuk yedek; sleep 1
say "bozulan veritabanı"; adb shell ls -la /data/data/$P/no_backup /data/data/$P/databases >> $D; adb shell am force-stop $P; adb shell "cp /data/data/$P/databases/cinar.db /data/local/tmp/once.db"; adb shell "dd if=/dev/urandom of=/data/data/$P/databases/cinar.db bs=4096 count=12 conv=notrunc" >/dev/null 2>&1; ac; sleep 2; cek 11; adb shell ls -la /data/data/$P/databases >> $D; niy YEDEK; sleep 5; yuk yedek; niy YEDEK; sleep 5; yuk yedek
say "iki yıllık kayıt"; niy COK; for i in $(seq 1 40); do sleep 5; adb logcat -d -s Cinar | grep -q "YUK cok" && break; done; yuk cok; ac; sleep 2; cek 12; dokun "Başlat"; sleep 15; cek 13; dokun "Durdur"
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
