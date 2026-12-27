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
say "önceki: $(adb shell dumpsys package $P | grep -m1 versionName)"; ac; dokun "Başlat"; sleep 200; cek 01; dokun "Durdur"; sleep 4
say "güncelleme"; adb install -r yeni.apk >> $D 2>&1; sleep 5; echo "  $(adb shell dumpsys package $P | grep -m1 versionName)" >> $D; ac; cek 02
tn() { dump; grep -oE 'text="(Tanıma[^"]*|Konum[^"]*|Öğren[^"]*|Eğitim[^"]*|Yeni kamera[^"]*|Odak[^"]*|Daha eğit[^"]*|[0-9]+/[0-9]+ dk)"' u.xml | sort -u | tr '\n' ' ' | sed "s/^/  $1: /" >> $D; echo >> $D; }
dokun "Dikkat"; sleep 3; dokun "Eğitim"; sleep 3; cek 03; tn "eğitim ekranı"; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 2; ac
say "tanıma"; dokun "Başlat"; sleep 100; tn "100 sn"; sleep 90; tn "190 sn"; cek 04
kapa() { for i in 1 2 3; do dump; grep -q 'text="Durdur"\|text="Başlat"' u.xml && ! grep -q 'text="✕"\|content-desc="Kapat"' u.xml && break; adb shell input keyevent BACK; sleep 1; done; }
egit() { dokun "Dikkat"; sleep 3; dokun "Eğitim"; sleep 3; }
say "dağılma örneği"; egit; niy DAL; sleep 1; dokun "Başlat"; sleep 25; cek 05; dump; grep -oE 'text="(Dağılma örneği|[0-9]+ sn|[0-9]+ örnek|Örneği bitir|Önce[^"]*)"' u.xml | sort -u | tr '\n' ' ' >> $D; sleep 60; dokun "Örneği bitir"; niy DALMA; sleep 6; dump; grep -oE 'text="([0-9]+ örnek|Örnek yok|Etiket yok)"' u.xml | tr '\n' ' ' >> $D; cek 06
say "fotoğraf"; dokun "Aç"; sleep 2; cek 07; dokun "Fotoğraf çek"; sleep 3; dump; grep -oE 'text="([0-9]|Çekiliyor|[0-9] kare kaldı|Son kare|Önce[^"]*)"' u.xml | tr '\n' ' ' >> $D; sleep 22; dump; grep -oE 'text="(Şu anki[^"]*|Odak|Dağılma|Sil|Yüz gör[^"]*|Bakış sabit[^"]*)"' u.xml | tr '\n' ' ' >> $D; echo >> $D
echo "  ekran görüntüsü engeli: $(adb shell dumpsys window windows | grep -A12 "$P/.AnaEkran" | grep -c SECURE)" >> $D; adb exec-out screencap -p > sonuc/08.png
dokun "Dağılma"; sleep 2; dump; grep -oE 'text="(Bu an[^"]*|Yine de[^"]*|Kaydedildi[^"]*)"' u.xml | tr '\n' ' ' >> $D; dokun "Vazgeç"; sleep 1; dokun "Odak"; sleep 3; dump; grep -oE 'text="(Kaydedildi[^"]*|Öğreniyor|Çalışma %[^"]*|Örnek yetersiz)"' u.xml | tr '\n' ' ' >> $D; dokun "Dağılma"; sleep 1; dokun "Yine de dağılma"; sleep 5; dump; grep -oE 'text="(Kaydedildi[^"]*|Öğreniyor|Çalışma %[^"]*|Örnek yetersiz|Şu anki[^"]*)"' u.xml | tr '\n' ' ' >> $D; echo >> $D
echo "  görüntü dosyası: $(adb shell "find /data/data/$P /data/user_de/0/$P /sdcard/Android/data/$P -type f 2>/dev/null | xargs grep -l \$'\xff\xd8\xff' 2>/dev/null" | grep -v '\.apk' | tr '\n' ' ')" >> $D
adb shell input keyevent HOME; sleep 3; ac; dump; grep -c 'Fotoğraflı eğitim' u.xml | sed 's/^/  dönünce açık foto penceresi: /' >> $D; echo "  engel sonrası: $(adb shell dumpsys window windows | grep -A12 "$P/.AnaEkran" | grep -c SECURE)" >> $D; kapa
say "yeni oturum, tanınmalı"; dokun "Durdur"; sleep 5; adb shell am force-stop $P; sleep 3; ac; dokun "Başlat"; sleep 90; tn "90 sn"; cek 09; sleep 120; niy DAL; for i in $(seq 1 40); do sleep 4; dump; grep -q "Dalmıştım" u.xml && echo "  uyarı $((i*4)) sn sonra" >> $D && break; done; cek 10; dokun "Dalmıştım"; niy DALMA; sleep 10
adb logcat -d -v time -s Cinar | grep "MOTOR UYUM\|MOTOR YERI" | cut -c1-300 | tail -20 >> $D; adb logcat -d -v time -s Cinar | grep "MOTOR O" | awk 'NR%8==0' | cut -c1-330 | tail -30 >> $D
dokun "Dikkat"; sleep 3; cek 11; dump; grep -oE 'text="(Çalışma %[^"]*|Örnek yetersiz|Etiket yok|[0-9]+/20 sa)"' u.xml | tr '\n' ' ' >> $D; kapa; dokun "Durdur"; sleep 4
echo "  kayıt: $(adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select isi, yer, length(veri) from hafiza'" | tr '\n' ' ')" >> $D; adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select veri from hafiza where isi=1'" | cut -c1-60 | sed 's/^/    /' >> $D; echo "  yanıt: $(adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select y, agirlik, yer from yanit'" | tr '\n' ' ')" >> $D
niy YEDEK; sleep 8; yuk yedek; echo "  yedekten sonra: $(adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select isi, yer, length(veri) from hafiza'" | tr '\n' ' ')" >> $D
say "yük"; ac; niy YUK; sleep 140; yuk bitti; kam sonra; echo "  çökme: $(adb logcat -d | grep -A2 'FATAL EXCEPTION\|Fatal signal' | grep -c "$P")" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "MOTOR\|kare \|ms bekledi" | cut -c1-700 | tail -300 > sonuc/log.txt
exit 0
