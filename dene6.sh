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
mem() { echo "  bellek $1: $(adb shell dumpsys meminfo $P | grep -E 'TOTAL PSS|Views:|Activities:' | tr -s ' ' | tr '\n' ' ')" >> $D; }
say "bölünmüş ekran"; ac; dokun "Derin çalışma"; sleep 2; dokun "Başla"; sleep 14; adb shell input keycombination META_LEFT CTRL_LEFT DPAD_LEFT; sleep 5; cek 01; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 6; cek 02; var "Derin çalışmada kapalı" perde; dokun "Çınar'a dön"; sleep 6; cek 03; ust; var "Derin çalışmada kapalı" "dönünce"
say "uzun koşu"; ac; for i in 0 1 2 3 4 5 6 7 8 9; do mem $i; sleep 60; done; mem 10; sure "10 dk sonra"; cek 04
say "başka uygulamada uzun koşu"; adb shell am start -a android.settings.SETTINGS >/dev/null; for i in 1 2 3; do sleep 50; mem "ayarlar $i"; done; cek 05
say "yeniden başlatma"; sure önce; zen önce; adb reboot; sleep 20; adb wait-for-device; for i in $(seq 1 40); do sleep 4; [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; done; sleep 35; zen "açılınca, uygulama hiç açılmadan"; adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell wm dismiss-keyguard; adb logcat -G 8M; ac; sleep 2; cek 06; var "kesildi" "kart olmamalı,"; say_ sonra; dokun "Tamam"
say "depolama dolu"; dokun "Başlat"; sleep 12; adb shell "fallocate -l \$((\$(df -k /data | tail -1 | awk '{print \$4}')*1024-300000)) /data/local/tmp/dolu; dd if=/dev/zero of=/data/local/tmp/dolu2 bs=4096 2>/dev/null; df -k /data | tail -1" >> $D 2>&1; dokun "Durdur"; sleep 3; dokun "Başlat"; sleep 25; dokun "Durdur"; sleep 3; cek 07; adb shell rm -f /data/local/tmp/dolu /data/local/tmp/dolu2; sleep 2; dokun "Başlat"; sleep 12; dokun "Durdur"; sleep 3; cek 08; say_ "yer açılınca"
say "kamera izni geri alınınca"; dokun "Başlat"; sleep 12; adb shell pm revoke $P android.permission.CAMERA; sleep 4; ac; sleep 2; cek 09; dokun "Başlat"; sleep 4; cek 10
echo "  çökme: $(adb logcat -d | grep -c "FATAL EXCEPTION: main\|>>> $P")" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
