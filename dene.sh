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
dokun "Derin çalışma"; sleep 3; dokun "Uygulama seç"; sleep 5; dokun "Calendar"; sleep 1; dokun "Clock"; sleep 1; adb shell input keyevent BACK; sleep 2; dokun "Yağmur"; sleep 1; dokun "1 sa"; sleep 1; dokun "Başla"; T=$SECONDS; sleep 14; cek 06; zen derinde; sure "başlangıç"
say "izinli uygulama"; dokun "Calendar"; sleep 9; cek 07; ust; adb shell input tap 2400 780; sleep 3; ust
say "masadan kalkma"; sure "kalkmadan önce"; niy YOK; sleep 75; sure "75 sn sonra"; sleep 30; sure "105 sn sonra"; cek 08; niy VAR; sleep 5; sure "dönünce"; sleep 20; sure "20 sn sonra"; cek 09
say "uyarı"; sleep 25; niy DAL; for i in $(seq 1 30); do sleep 4; dump; grep -q "Dalmıştım" u.xml && break; done; cek 10; var "Mola ver" uyarı; dokun "Dalmıştım"; niy DALMA; sleep 3
say "başka uygulamadayken uyarı"; dokun "Clock"; sleep 6; niy DAL; dokun "Clock"; sleep 100; cek 11; adb shell dumpsys notification --noredact | grep -E "title=String \(Dikkat" | head -2 >> $D; niy DALMA; sleep 2
say "pencereler"; dokun "Ortam sesi"; sleep 2; dokun "Dere"; sleep 3; cek 12; adb shell input keyevent BACK; sleep 1; dokun "Dikkat"; sleep 4; cek 13; adb shell input keyevent BACK; sleep 1
say "döndürme"; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 7; cek 14; adb shell settings put system user_rotation 0; sleep 5
say "ekran kapalı"; adb shell input keyevent SLEEP; sleep 20; adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 4; ust; sure "ekran açılınca"
say "bitirme"; dokun "Bitir"; sleep 2; var "Bitir" "kısa basış,"; dokun "Bitir" 5800; sleep 5; cek 15; var "Derin çalışma: " özet; zen bitince; echo "  ses bitince: $(adb shell dumpsys audio | grep -c 'state:started.*USAGE_MEDIA')" >> $D
dokun "Tamam"; sleep 1; dokun "Geçmiş"; sleep 3; adb shell input swipe 2300 1300 2300 300 300; sleep 2; cek 16; adb shell input keyevent BACK; sleep 1
say "ölçüm sürerken derin çalışma"; dokun "Başlat"; sleep 12; dokun "Derin çalışma"; sleep 2; dokun "Başla"; sleep 6; cek 17; dokun "Bitir" 5800; sleep 4; cek 18; var "Ara ver" "ölçüm sürüyor,"; dokun "Durdur"; sleep 2
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare " | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
