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
say "2.2 kurulu: $(adb shell dumpsys package $P | grep -m1 versionName)"; ac
dokun "Derin çalışma"; sleep 3; dokun "Yağmur"; sleep 1; dokun "1 sa"; sleep 1; dokun "Başla"; sleep 200; sure "ilk oturum"; ac; dokun "Bitir" 5600; sleep 4; cek 01; dokun "Tamam"; sleep 2; say_ "2.2 kayıt"
dokun "Derin çalışma"; sleep 3; dokun "Başla"; sleep 100; sure "güncelleme öncesi"; zen önce; cek 02
say "güncelleme"; adb install -r yeni.apk >> $D 2>&1; sleep 5; echo "  $(adb shell dumpsys package $P | grep -m1 versionName)" >> $D; zen "güncellenince"; ac; sleep 2; cek 03; say_ "2.3 kayıt"; dokun "Devam et"; sleep 15; sure devam; zen devam; cek 04
sleep 60; niy YOK; sleep 30; niy VAR; sleep 60; sure "kısa ayrılık"; ac; dokun "Bitir" 5600; sleep 4; cek 06; dump; grep -oE 'text="(Odak [0-9][^"]*|Derin çalışma: [^"]*)"' u.xml | tr '\n' ' ' >> $D; echo >> $D; dokun "Tamam"; sleep 2
say "dağılma"; dokun "Derin çalışma"; sleep 3; dokun "Başla"; sleep 110; niy DAL; for i in $(seq 1 40); do sleep 4; dump; grep -q "Dalmıştım" u.xml && break; done; cek 05; dokun "Dalmıştım"; niy DALMA; sleep 45; niy COKME; sleep 9; ac; cek 07; dokun "Devam et"; sleep 30; cek 08; niy DAL; for i in $(seq 1 1); do sleep 1; done; niy DALMA; sleep 20; ac; dokun "Bitir" 5600; sleep 4; cek 09; dump; grep -oE 'text="(Odak [0-9][^"]*|Derin çalışma: [^"]*)"' u.xml | tr '\n' ' ' >> $D; echo >> $D; dokun "Tamam"; sleep 2
dokun "Geçmiş"; sleep 4; cek 10; ac
echo "  çökme: $(adb logcat -d | grep -c 'FATAL EXCEPTION\|Fatal signal')" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
