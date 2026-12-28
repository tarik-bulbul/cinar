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
ilr() { adb logcat -d -v time -s Cinar | grep "YUK ag" | cut -c1-900 | sed 's/^/  /' >> $D; adb logcat -c; }
hal() { niy AGHAL; sleep 2; ilr; }
basla() { for i in 1 2 3 4 5 6; do dokun "Başlat" >/dev/null; sleep 6; dump; grep -q "Durdur" u.xml && break; done; }
olc() { for i in $(seq 1 70); do niy AGHAL; adb logcat -d -s Cinar | tail -3 | grep -q "evre OLCUYOR yer [1-9]" && { sleep 5; break; }; sleep 8; done; adb logcat -c; }
say "önceki: $(adb shell dumpsys package $P | grep -m1 versionName)"; ac; basla; niy AG
for i in $(seq 1 80); do sleep 5; adb logcat -d -s Cinar | grep -q "YUK ag eğitirken" && break; done; sleep 40; ilr; adb shell am force-stop $P; echo "  $(adb shell ls -la /data/data/$P/files/ag | tr '\n' ' ')" >> $D
say "güncelleme"; adb install -r yeni.apk >> $D 2>&1; sleep 4; echo "  $(adb shell dumpsys package $P | grep -m1 versionName)" >> $D; ac; sleep 4; hal
say "eğitim sırasında kapanma"; basla; olc; niy AGISTE; sleep 60; hal; adb shell am force-stop $P; sleep 3; ac; sleep 4; hal; say "kaldığı istekle yeniden"; basla; olc; niy AGBEKLE
for i in $(seq 1 200); do sleep 8; adb logcat -d -s Cinar | grep -q "YUK ag eğitim bitti" && break; done; ilr; cek egitim
say "bozuk dosyalar"; adb shell am force-stop $P; F=/data/data/$P/files/ag; B=$(adb shell ls $F | grep b_ | head -1 | tr -d '\r'); echo "  $(adb shell ls -la $F | tr '\n' ' ')" >> $D
adb shell "printf 'BOZUKBOZUK' | dd of=$F/model bs=1 seek=5000 conv=notrunc 2>/dev/null; dd if=$F/$B of=$F/x bs=1000 count=50 2>/dev/null; cat $F/x > $F/$B; rm $F/x"; ac; sleep 4; hal
say "açı silme"; basla; olc; niy AGBEKLE; for i in $(seq 1 200); do sleep 8; adb logcat -d -s Cinar | grep -q "YUK ag eğitim bitti" && break; done; ilr; niy AGYER; sleep 5; ilr
say "yük"; niy YUK; sleep 145; adb logcat -d -v brief -s Cinar | grep "YUK bitti" | sed 's/^/  /' >> $D; echo "  çökme: $(adb logcat -d | grep -A2 'FATAL EXCEPTION\|Fatal signal' | grep -c "$P")" >> $D
adb logcat -d -v time | grep -E " E/Cinar|FATAL" | cut -c1-400 | tail -40 > sonuc/log.txt
exit 0
