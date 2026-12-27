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
say "izinler ve pil"; adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P; adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
ac; dokun "Derin çalışma"; sleep 3; dokun "Kaldır"; sleep 4; cek 01; dokun "Allow"; sleep 3; cek 02; var "Pil kısıtlaması" "izin sonrası"
say "derin çalışma"; dokun "Yağmur"; sleep 1; dokun "Başla"; sleep 85; sure "çökmeden önce"; zen önce
say "çökme"; niy COKME; sleep 1; adb shell dumpsys window | grep -m1 mCurrentFocus >> $D; sleep 8; zen "çökünce, 0 olmalı"; bil; cek 03; adb shell cmd statusbar expand-notifications; sleep 3; cek 04; dump; dokun "Ölçüm kesildi, dokun ve devam et"; sleep 14; cek 05; sure "bildirimden devam"; zen "devam edince"
sleep 20; sure "20 sn sonra"; say_ "devam ederken"
say "sistem kapatınca"; adb shell "kill -9 \$(pidof $P)"; sleep 8; bil; ac; sleep 2; cek 06; dokun "Devam et"; sleep 12; sure "karttan devam"; cek 07
say "sürerken güncelleme"; adb install -r yeni.apk >> $D 2>&1; sleep 3; ac; sleep 2; cek 08; dokun "Devam et"; sleep 12; sure "güncellemeden sonra devam"
dokun "Bitir" 5800; sleep 4; cek 09; say_ "bitince tek derin kayıt olmalı"; dokun "Tamam"; sleep 1
say "hata kaydı"; dokun "Başlat"; sleep 25; niy COKME; sleep 8; ac; sleep 2; cek 10; dokun "Hata kaydını paylaş"; sleep 5; cek 11; adb shell input keyevent BACK; sleep 2; ac; dokun "Kapat"; sleep 1
say "otomatik yedek"; dokun "Başlat"; sleep 15; dokun "Durdur"; sleep 8; adb shell ls -la /sdcard/Download/Cinar >> $D 2>&1; adb shell "head -c 200 /sdcard/Download/Cinar/*.json" >> $D 2>&1; echo >> $D
say "bozulan veritabanı"; adb shell rm -f /data/data/$P/no_backup/cinar-kopya.db; adb shell am force-stop $P; ac; sleep 3; kopya; say_ önce; adb shell am force-stop $P; adb shell "dd if=/dev/urandom of=/data/data/$P/databases/cinar.db bs=4096 count=12 conv=notrunc" >/dev/null 2>&1; ac; sleep 2; say_ "bozulduktan sonra"; cek 12; niy YEDEK; sleep 4; yuk yedek
say "karanlık kamera"; adb shell cmd sensor_privacy enable 0 camera >> $D 2>&1; dokun "Başlat"; sleep 35; cek 13; adb shell cmd sensor_privacy disable 0 camera >> $D 2>&1; sleep 10; cek 14; dokun "Durdur"
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare \|\sat android\|ms bekledi" | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
