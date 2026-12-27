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
adb logcat -c
for p in com.google.android.contacts com.android.chrome com.google.android.youtube com.google.android.apps.photos com.google.android.apps.maps com.google.android.apps.messaging com.google.android.gm; do
 say "$p"; adb shell monkey -p $p -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 14; var "Derin çalışmada kapalı" "14 sn sonra"; cek "a-$p"; dokun "Çınar'a dön"; sleep 5; ust; adb logcat -d -v time -s Cinar | grep -E "perde|liste" | cut -c7-190 | sed "s/^/    /" >> $D; adb logcat -c
done
say "ana ekrana çıkınca"; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 6; adb shell input keyevent HOME; sleep 3; cek b1; var "Derin çalışmada kapalı" "ana ekranda"; adb logcat -d -v time -s Cinar | grep -E "perde|liste" | cut -c7-190 | sed "s/^/    /" >> $D; adb logcat -c
say "yine de aç"; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 4; dokun "Yine de aç"; sleep 4; cek b2; sleep 20; dump; grep -oE 'text="[^"]+"' u.xml | tail -8 | tr '\n' ' ' >> $D; echo >> $D; cek b3; dokun "3 dakika aç"; sleep 5; cek b4; sleep 185; var "Derin çalışmada kapalı" "3 dk sonra"; cek b5; adb logcat -d -v time -s Cinar | grep -E "perde|liste" | cut -c7-190 | sed "s/^/    /" >> $D; adb logcat -c
ac; say "bitiş"; dokun "Bitir" 5600; sleep 4; cek b6; dump; grep -oE 'text="[^"]*deneme[^"]*"' u.xml >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
