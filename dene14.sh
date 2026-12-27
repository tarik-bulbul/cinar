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
say "tanıma"; dokun "Başlat"; sleep 100; tn "100 sn"; sleep 40; tn "140 sn"; cek 04
kapa() { for i in 1 2 3; do dump; grep -q 'text="Durdur"\|text="Başlat"' u.xml && ! grep -q 'text="✕"\|content-desc="Kapat"' u.xml && break; adb shell input keyevent BACK; sleep 1; done; }
egit() { dokun "Dikkat"; sleep 3; dokun "Eğitim"; sleep 3; }
goster() { dump; grep -oE 'text="('"$2"')"' u.xml | sort -u | tr '\n' ' ' | sed "s/^/  $1: /" >> $D; echo >> $D; }
say "ileri eğitim"; egit; python3 - <<'P' >> $D
import re,subprocess
s=open('u.xml',encoding='utf8').read(); l=re.findall(r'text="Aç"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s); print('  Aç düğmesi',len(l))
if l: a=list(map(int,l[0])); subprocess.run(['adb','shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)])
P
sleep 2; cek 05; goster "liste" 'Genel|Okuma|Ders|Yapılmadı|Önce[^"]*|Başlat|Sürdür|Yarım[^"]*'
dokun "Başlat"; sleep 20; cek 06; goster "20 sn" 'Bekliyor|Konum[^"]*|[0-9]+ dk|[0-9]+ farklı duruş|Çalışmayı bitir|Yarıda bırak'; sleep 60; niy DAL; sleep 20; niy DALMA; sleep 40
for i in $(seq 1 30); do sleep 4; dump; grep -q "Bu anda çalışıyor muydun" u.xml && echo "  soru geldi" >> $D && break; done; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 2; dump; grep -q "Bu anda çalışıyor muydun" u.xml || for i in $(seq 1 30); do sleep 4; dump; grep -q "Bu anda çalışıyor muydun" u.xml && echo "  soru ana ekranda" >> $D && break; done
cek 07; goster "soru" 'Bu anda[^"]*|Odak|Dağılma'; dokun "Dağılma"; sleep 2; goster "yanıt" 'Kaydedildi[^"]*'; sleep 30
dokun "Dikkat"; sleep 3; goster "çalışma" '[0-9]+ dk|[0-9]+ farklı duruş|Çalışmayı bitir'; cek 08; dokun "Çalışmayı bitir"; sleep 4; goster "etiket" 'Bu anlarda[^"]*|Odak|Dağılma|Dağılma bölümüne geç|En az[^"]*'; dokun "Odak"; sleep 2; adb exec-out screencap -p > sonuc/09.png
dump; python3 - <<'P' >> $D
import re,subprocess
s=open('u.xml',encoding='utf8').read(); print('  etiketlenecek kare', len(re.findall('text="Odak"',s)))
P
for i in 1 2 3 4 5 6 7 8; do dump; grep -q 'text="Dağılma bölümüne geç"' u.xml && break; adb shell input swipe 2080 1300 2080 300 300; sleep 1; done; dokun "Dağılma bölümüne geç"; sleep 2; niy DAL; for i in $(seq 1 12); do sleep 5; goster "kötü" '[0-9]+/[0-9]+ sn|Hesaplanıyor|Hazır'; grep -q 'Hesaplanıyor\|Hazır\|Sınamayı\|Dağılmayı' u.xml && break; done; niy DALMA; sleep 15; cek 10; goster "sonuç" 'Hesaplanıyor|Hazır|Sınama[^"]*|Dağılmayı[^"]*|%[0-9]+|[0-9]+|Kullan|Sil'; dokun "Kullan"; sleep 3; goster "liste" 'Önde|[0-9]+ [A-Za-zığüşöçĞÜŞİÖÇ]+, [^"]*|Yarım[^"]*'; cek 11; kapa
echo "  görüntü dosyası: $(adb shell "find /data/data/$P /data/user_de/0/$P /sdcard/Android/data/$P -type f 2>/dev/null | xargs grep -l \$'\xff\xd8\xff' 2>/dev/null" | grep -v '\.apk' | tr '\n' ' ')" >> $D
say "yarıda bırakma"; egit; python3 - <<'P' >> $D
import re,subprocess
s=open('u.xml',encoding='utf8').read(); l=re.findall(r'text="Aç"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
if l: a=list(map(int,l[0])); subprocess.run(['adb','shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)])
P
sleep 2; dokun "Başlat"; sleep 75; goster "sürüyor" '[0-9]+ dk|[0-9]+ farklı duruş'; adb shell am force-stop $P; sleep 3; ac; echo "  çöküşten sonra" >> $D; dump; dokun "Devam et"; sleep 40; kapa; egit; python3 - <<'P' >> $D
import re,subprocess
s=open('u.xml',encoding='utf8').read(); l=re.findall(r'text="Aç"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
if l: a=list(map(int,l[0])); subprocess.run(['adb','shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)])
P
sleep 2; goster "yarım" 'Yarım[^"]*|Sürdür'; dokun "Sürdür"; sleep 15; goster "sürdürüldü" '[0-9]+ dk|[0-9]+ farklı duruş|Bekliyor'; dokun "Yarıda bırak"; sleep 1; dokun "Emin misin?"; sleep 2; kapa
say "sonra ölçüm"; sleep 60; niy DAL; for i in $(seq 1 40); do sleep 4; dump; grep -q "Dalmıştım" u.xml && echo "  uyarı $((i*4)) sn sonra" >> $D && break; done; dokun "Dalmıştım"; niy DALMA; sleep 5; cek 12
adb logcat -d -v time -s Cinar | grep "MOTOR UYUM\|MOTOR YERI" | cut -c1-260 | tail -12 >> $D; adb logcat -d -v time -s Cinar | grep "MOTOR O" | awk 'NR%10==0' | cut -c1-300 | tail -14 >> $D
dokun "Durdur"; sleep 4; echo "  kayıt: $(adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select isi, yer, length(veri) from hafiza'" | tr '\n' ' ')" >> $D; adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select veri from hafiza where isi=1'" | cut -c1-70 | sed 's/^/    /' >> $D
niy YEDEK; sleep 8; yuk yedek; echo "  yedekten sonra: $(adb shell "sqlite3 /data/data/$P/databases/cinar.db 'select isi, yer, length(veri) from hafiza'" | tr '\n' ' ')" >> $D
say "yük"; ac; niy YUK; sleep 140; yuk bitti; kam sonra; echo "  çökme: $(adb logcat -d | grep -A2 'FATAL EXCEPTION\|Fatal signal' | grep -c "$P")" >> $D
adb logcat -d -v time > log-tam.txt; grep -E "/Cinar|FATAL|E/AndroidRuntime|CONSOLE|F/libc|F/DEBUG|ANR in" log-tam.txt | grep -v "MOTOR\|kare \|ms bekledi" | cut -c1-700 | tail -300 > sonuc/log.txt
exit 0
