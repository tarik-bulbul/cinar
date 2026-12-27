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
kopya() { echo "  kopya: $(adb shell ls -la /data/data/$P/no_backup | grep kopya)" >> $D; }
say_() { niy SAY; adb logcat -d -v brief -s Cinar | grep "YUK kayit" | tail -1 | sed "s/^/  $1: /" >> $D; }
bil() { echo "  bildirim: $(adb shell dumpsys notification --noredact | grep -oE 'android.title=String \(Ölçüm[^)]*\)' | head -1)" >> $D; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
ilr() { adb logcat -d -v time -s Cinar | grep "YUK ileri" | cut -c1-900 | sed 's/^/  /' >> $D; adb logcat -c; }
say "önceki: $(adb shell dumpsys package $P | grep -m1 versionName)"; ac; cek 01; dokun "Başlat"; sleep 30; dokun "Durdur"; sleep 3
say "güncelleme"; adb install -r yeni.apk >> $D 2>&1; sleep 5; echo "  $(adb shell dumpsys package $P | grep -m1 versionName)" >> $D; ac; cek 02
say "ilk öğrenme"; adb logcat -c; dokun "Başlat"; sleep 110; cek 03
say "ileri eğitim, sayfanın düğmeleriyle"; niy ILERI; sleep 150; cek 04
for i in $(seq 1 100); do sleep 10; adb logcat -d -v brief -s Cinar > l.txt; n=$(grep -c "YUK ileri aşama" l.txt); [ "$n" != "$o" ] && { o=$n; cek "a$n"; }; grep -q "YUK ileri bitti\|YUK ileri HATA" l.txt && break; done
adb logcat -d -v time -s Cinar | grep " E/Cinar\|E Cinar" | cut -c1-500 | tail -20 >> $D; ilr
echo "  dosyalar: $(adb shell ls -la /data/data/$P/files/ileri | tr '\n' ' ')" >> $D
echo "  görüntü dosyası: $(adb shell "find /data/data/$P -type f 2>/dev/null | xargs grep -l \$'\xff\xd8\xff' 2>/dev/null" | grep -v '\.apk' | tr '\n' ' ')" >> $D
say "yarıda çökme"; niy ILERI; sleep 100; adb shell am force-stop $P; sleep 3; ilr; ac; sleep 2; echo "  yarım: $(adb shell ls -la /data/data/$P/files/ileri | grep yarim)" >> $D; dokun "Devam et"; dokun "Başlat"; sleep 60; niy ILERISUR; sleep 60; ilr; cek 05
say "dağılma"; niy DAL; for i in $(seq 1 45); do sleep 4; dump; grep -q "Dalmıştım" u.xml && echo "  uyarı $((i*4)) sn sonra" >> $D && break; done; cek 06; adb shell am force-stop $P; sleep 3; ac; niy DALMA
say "yük"; ac; niy YUK; sleep 140; yuk bitti; echo "  çökme: $(adb logcat -d | grep -A2 'FATAL EXCEPTION\|Fatal signal' | grep -c "$P")" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "MOTOR\|kare \|ms bekledi" | cut -c1-700 | tail -300 > sonuc/log.txt
exit 0
