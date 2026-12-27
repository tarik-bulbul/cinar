#!/bin/bash
set +x
mkdir -p sonuc; P=com.tarikbulbul.cinar; D=sonuc/dokun.txt
adb install eski.apk
adb shell settings put global hide_error_dialogs 1; sleep 40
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

say "eski sürümle kayıt"; ac; dokun "Başlat"; sleep 75; dokun "Durdur"; sleep 3
say "üstüne kurulum"; adb install -r yeni.apk >> $D 2>&1; ac; var "Derin çalışma" ana; cek 01
say "izinler eksik"; dokun "Derin çalışma"; sleep 3; var "Kullanım erişimi" izin; dokun "Başla"; sleep 3; var "Gerekli izinler" "başlamadı,"; cek 02
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell appops set $P GET_USAGE_STATS allow; adb shell cmd notification allow_dnd $P
adb shell input keyevent HOME; sleep 2; adb shell am start -n $P/.AnaEkran >/dev/null; sleep 4; var "Gerekli izinler" "izin sonrası"
say "uygulama seçimi"; dokun "Uygulama seç"; sleep 5; cek 03; dokun "Calendar"; sleep 1; dokun "Clock"; sleep 2; cek 04; adb shell input keyevent BACK; sleep 2
dokun "Yağmur"; sleep 3; echo "  dinleme: $(adb shell dumpsys audio | grep -c 'state:started.*USAGE_MEDIA')" >> $D
dokun "1 sa"; sleep 1; cek 05; dokun "Başla"; T=$SECONDS; sleep 14; cek 06; ust; zen derinde
echo "  ses: $(adb shell dumpsys audio | grep -c 'state:started.*USAGE_MEDIA')" >> $D
adb shell dumpsys notification --noredact | grep -E "android.title=|pkg=$P" | head -6 >> $D
say "izinli uygulama"; dokun "Calendar"; sleep 8; cek 07; ust; adb shell input tap 110 250; sleep 3; ust; cek 08
say "kapalı uygulama"; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 5; ust; var "Derin çalışmada kapalı" perde; cek 09
adb shell dumpsys audio | grep -A4 "Audio Focus stack" | cut -c1-200 >> $D
adb shell input keyevent BACK; sleep 2; var "Derin çalışmada kapalı" "geri sonrası perde"
dokun "Yine de aç"; sleep 9; cek 10; sleep 14; var "3 dakika aç" bekledi; dokun "3 dakika aç"; A=$SECONDS; sleep 3; cek 11; var "Derin çalışmada kapalı" "açılınca perde"
say "ayarlar ve ana ekran"; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 4; var "Derin çalışmada kapalı" "ayarlarda perde"; adb shell input keyevent HOME; sleep 3; cek 12; ust
adb shell input swipe 110 250 2540 900 900; sleep 3; cek 13; adb shell input tap 2500 900; sleep 4; ust
say "döndürme"; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 7; cek 14; adb shell settings put system user_rotation 0; sleep 5
say "geri tuşu"; adb shell input keyevent BACK; sleep 2; ust
say "süre dolunca perde"; adb shell monkey -p com.google.android.contacts -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 3; var "Derin çalışmada kapalı" "süre içinde perde"
while [ $((SECONDS-A)) -lt 186 ]; do sleep 1; done; var "Derin çalışmada kapalı" "3 dk sonra perde"; dokun "Çınar'a dön"; sleep 4; ust
say "uyarı"; for i in $(seq 1 30); do dump; grep -q "Dalmıştım" u.xml && break; sleep 4; done; echo "  uyarı $((SECONDS-T)). sn" >> $D; cek 15; var "Mola ver" uyarı; dokun "Dalmıştım"; sleep 2
say "ses ve dikkat pencereleri"; dokun "Ortam sesi"; sleep 2; dokun "Dere"; sleep 3; cek 16; adb shell input keyevent BACK; sleep 1; dokun "Dikkat"; sleep 4; cek 17; adb shell input keyevent BACK; sleep 1
say "ekran kapalı"; adb shell input keyevent SLEEP; sleep 20; adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 4; cek 18; ust
say "bitirme"; dokun "Bitir"; sleep 2; var "Bitir" "kısa basış,"; dokun "Bitir" 5800; sleep 5; cek 19; var "Derin çalışma: " özet; zen bitince
echo "  ses bitince: $(adb shell dumpsys audio | grep -c 'state:started.*USAGE_MEDIA')" >> $D
dokun "Tamam"; sleep 1; dokun "Geçmiş"; sleep 3; adb shell input swipe 2300 1300 2300 300 300; sleep 2; cek 20; adb shell input keyevent BACK; sleep 1
say "kapanınca kurtarma"; dokun "Derin çalışma"; sleep 2; dokun "Başla"; sleep 85; adb shell am force-stop $P; sleep 1; ac; sleep 2; var "Derin çalışma: " "kurtarılan özet"; cek 21; zen kapanınca
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "kare " | cut -c1-1500 | tail -200 > sonuc/log.txt
exit 0
