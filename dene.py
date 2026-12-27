import subprocess, re, time, os, sys, socket, html, traceback
P = "com.tarikbulbul.horoz"; os.makedirs("sonuc", exist_ok=True); L = open("sonuc/deneme.txt", "w"); T0 = time.time()
def yaz(*a): print(*a, flush=True); print(f"[{time.time()-T0:5.0f}]", *a, file=L, flush=True)
def sh(k, s=60):
    try: return subprocess.run(["adb", "shell", k], capture_output=True, text=True, timeout=s).stdout.strip()
    except subprocess.TimeoutExpired: return "ZAMAN AŞIMI"
def adb(*k, s=120): return subprocess.run(["adb", *k], capture_output=True, text=True, timeout=s).stdout.strip()
def cek(ad): open(f"sonuc/{ad}.png", "wb").write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
def bak():
    for _ in range(4):
        sh("rm -f /data/local/tmp/u.xml; uiautomator dump /data/local/tmp/u.xml", 40); x = sh("cat /data/local/tmp/u.xml")
        if "<node" in x: break
        time.sleep(1)
    l = []
    for n in re.findall(r"<node [^>]*>", x):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', n)); b = list(map(int, re.findall(r"\d+", a.get("bounds", "0"))))
        if len(b) == 4: l.append((html.unescape(a.get("text", "")), html.unescape(a.get("content-desc", "")), (b[0]+b[2])//2, (b[1]+b[3])//2, b))
    return l
def yazilar(l=None): return [t or d for t, d, *_ in (l or bak()) if t or d]
def bul(ad, l=None, tam=True):
    for t, d, x, y, b in (l or bak()):
        if (ad in (t, d)) if tam else (ad in t or ad in d): return x, y
def dokun(ad, sure=15, tam=True):
    s = time.time()
    while True:
        p = bul(ad, tam=tam)
        if p: sh(f"input tap {p[0]} {p[1]}"); return True
        if time.time() - s > sure: yaz("!! BULUNAMADI", ad, yazilar()[:25]); return False
        time.sleep(.5)
def bekle(ad, sure=60, tam=False):
    s = time.time()
    while time.time() - s < sure:
        l = bak()
        if bul(ad, l, tam): return l
        time.sleep(.6)
    yaz("!! GELMEDİ", ad, yazilar()[:25])
def konsol():
    s = socket.create_connection(("localhost", 5554)); time.sleep(.3); s.recv(9999)
    s.sendall(("auth " + open(os.path.expanduser("~/.emulator_console_auth_token")).read().strip() + "\n").encode()); time.sleep(.3); s.recv(9999); return s
def ivme(*v):
    s = konsol()
    for x, y, z, b in v: s.sendall(f"sensor set acceleration {x}:{y}:{z}\n".encode()); time.sleep(b)
    s.close()
def iz(k="", n=8): return "\n".join(adb("logcat", "-d", "-s", "Horoz:*", "-v", "time").splitlines()[-n:]) if not k else "\n".join([s for s in adb("logcat", "-d", "-s", "Horoz:*", "-v", "time").splitlines() if k in s][-n:])
def saat(s): sh(f"date {s}"); yaz("saat", sh("date"))
def ses(): return sh("dumpsys audio | grep -A8 'STREAM_ALARM' | grep -iE 'streamVolume|Current' | head -2").replace("\n", " ")
def poster(ad): yaz("poster", ad, adb("emu", "virtualscene-image", "wall", os.path.abspath(f"yuzler/{ad}.png"))); time.sleep(2.5)
def ustte(): return sh("dumpsys activity activities | grep -E 'ResumedActivity' | head -1")

def matematik():
    for i in range(6):
        l = bak(); t = [x for x, *_ in l if x]
        s = next((x for x in t if (re.fullmatch(r"\d+ [+−×÷] \d+", x) or re.fullmatch(r"\d+: rakamlarını topla", x))), None)
        if s is None: return
        if ":" in s: c = sum(map(int, s.split(":")[0]))
        else:
            a, o, b = s.split(); a, b = int(a), int(b); c = {"+": a+b, "−": a-b, "×": a*b, "÷": a//b}[o]
        if i == 1:   # bir kez yanlış yaz
            for h in "1": sh("input tap %d %d" % bul(h, l))
            sh("input tap %d %d" % bul("Tamam", l)); time.sleep(.8); l = bak()
        yaz("  ", s, "=", c)
        k = "; ".join("input tap %d %d" % bul(h, l) for h in str(c)); sh(k + "; input tap %d %d" % bul("Tamam", l)); time.sleep(.9)
        if i == 1: cek("06-matematik")
def salla(n):
    ivme(*([(24, 9.8, 0, .11), (-24, 9.8, 0, .11)] * n + [(0, 9.8, 0, .1)]))
ESLE = {"Gülümse": "gulumse", "Üzgün bak": "uzgun", "Kızgın bak": "kizgin", "Şaşır": "sasir", "Ağzını kocaman aç": "sasir", "Başını yana yatır": "yana"}
def selfie(sonra, ek=""):
    kapali = False; s0 = time.time(); once = ilk = ""; yanlis = 0
    while time.time() - s0 < 300:
        l = bak(); t = yazilar(l)
        if any(sonra in x for x in t): cek("09-gunaydin" + ("-" + ek if ek else "")); return True
        i = next((x for x in t if x in ESLE), None)
        if any("açılamadı" in x for x in t): yaz("!! MODEL AÇILMADI", iz(n=12)); return False
        if not i: time.sleep(1); continue
        if not kapali: poster("kapali")
        elif not ek and yanlis < 3:
            if yanlis == 0: ilk = i; poster("gulumse" if i in ("Şaşır", "Ağzını kocaman aç", "Başını yana yatır") else "sasir")
            yanlis += 1
        elif once != i:
            if ilk: yaz("  üç yanlıştan sonra istek:", ilk, "->", i); ilk = ""
            poster(ESLE[i]); once = i
        if not dokun("Selfie çek"): continue
        time.sleep(1.8); cek(f"08-selfie-{ek}{'kapali' if not kapali else ESLE[i]}")
        yaz("  istek", i, "|", [x for x in yazilar() if x not in ("Selfie çek",)][-3:]); kapali = True; time.sleep(1.5)
    yaz("!! selfie bitmedi"); cek("hata-selfie")

yaz("SURUM", os.environ.get("GITHUB_SHA", ""))
def bolum(ad, f):
    yaz("=====", ad)
    try: f()
    except Exception: yaz("!! HATA", traceback.format_exc()[-900:]); cek("hata-" + ad.split()[0])
    subprocess.run(["./gonder.sh", "alarm-bilgi"], capture_output=True, timeout=120)

def a_ilk():
    yaz(adb("install", "-r", "horoz.apk", s=300)); adb("root"); time.sleep(4); adb("wait-for-device")
    sh("settings put global hide_error_dialogs 1; settings put global auto_time 0; settings put global auto_time_zone 0; service call alarm 3 s16 Europe/Istanbul; settings put system screen_off_timeout 600000")
    saat("122722302026.00"); adb("logcat", "-c")
    yaz(sh(f"am start -W -n {P}/.AnaEkran")); time.sleep(6); cek("01-ilk"); yaz(yazilar())
    if P not in ustte():
        yaz("!! AÇILMADI"); open("sonuc/log.txt", "w").write(adb("logcat", "-d", "-v", "time", "-b", "crash") + "\n=====\n" + adb("logcat", "-d", "-v", "time", "-b", "main,system", "-s", "AndroidRuntime:*", "ActivityTaskManager:*", "ActivityManager:*", "Horoz:*", "DEBUG:*", "libc:*", "Zygote:*")[-60000:]); subprocess.run(["./gonder.sh", "alarm-bilgi"]); os._exit(1)
    for p in ("CAMERA", "POST_NOTIFICATIONS", "ACTIVITY_RECOGNITION"): sh(f"pm grant {P} android.permission.{p}")
    sh(f"appops set {P} SYSTEM_ALERT_WINDOW allow; dumpsys deviceidle whitelist +{P}")
def b_kur():
    dokun("Yeni alarm"); time.sleep(3); cek("02-duzenle-1"); yaz(yazilar())
    w, h = map(int, re.findall(r"\d+", sh("wm size"))[:2])
    for i in (2, 3, 4): sh(f"input swipe {w//2} {h*3//4} {w//2} {h//4} 500"); time.sleep(1.5); cek(f"02-duzenle-{i}")
    dokun("Kaydet"); time.sleep(3); cek("03-liste"); yaz(yazilar()); yaz(iz("kuruldu", 2)); yaz(sh("dumpsys alarm | grep -A3 'Next alarm clock' | head -5"))
def c_cal():
    sh("media volume --stream 4 --set 2; input keyevent 26"); time.sleep(2)
    saat("122806592026.45"); time.sleep(24)
    yaz(ustte()); yaz("ekran", sh("dumpsys power | grep -m1 mWakefulness=")); cek("04-caliyor"); yaz(yazilar()); yaz("ses", ses())
    sh("input keyevent 25; input keyevent 25; input keyevent 25; input keyevent 4"); time.sleep(2); yaz("ses tuşundan sonra", ses(), ustte())
    sh("input keyevent 3"); time.sleep(9); yaz("ana ekran tuşundan sonra", ustte())
    yaz(iz()); dokun("Başla"); time.sleep(2); cek("05-matematik"); matematik(); time.sleep(2.5)
    cek("07-salla-1"); salla(12); cek("07-salla-2"); yaz(yazilar()); salla(14)
    if "salla" in " ".join(yazilar()): yaz("sallama eksik, bir tur daha", yazilar()[-1]); salla(16)
    time.sleep(.5); cek("07-salla-3"); time.sleep(3); yaz(yazilar())
    selfie("Günaydın"); yaz(yazilar()); time.sleep(7); yaz(iz(n=14)); yaz("servis", sh(f"dumpsys activity services {P} | grep -c ServiceRecord")); yaz("ses geri", ses()); yaz(ustte())
def d_yokla():
    saat("1228" + sh("date +%H") + "%02d" % ((int(sh("date +%M")) + 5) % 60) + "2026." + sh("date +%S")); time.sleep(12); cek("10-yoklama"); yaz(ustte(), yazilar()); time.sleep(62)
    yaz(iz("yanıt", 2)); cek("11-yeniden"); yaz(yazilar())
def e_oldur():
    sh(f"kill -9 $(pidof {P})"); yaz("öldürüldü", sh(f"pidof {P}")); t = time.time()
    while time.time() - t < 100 and not (sh(f"pidof {P}") and "Calma" in ustte()): time.sleep(3)
    yaz("geri geldi sn", round(time.time() - t), ustte()); time.sleep(3); cek("12-oldurulunca")
def f_yeniden():
    sh("locksettings set-pin 1234"); time.sleep(1); adb("reboot"); time.sleep(20); adb("wait-for-device", s=300); t = time.time()
    while time.time() - t < 240 and sh("getprop sys.boot_completed") != "1": time.sleep(3)
    time.sleep(28); yaz("kilit hiç açılmadan:", ustte(), "kullanıcı", sh("dumpsys user | grep -m1 -E 'State: '")); cek("13-yeniden-baslayinca"); yaz(yazilar()); yaz(iz(n=8)); yaz("ses", ses())
    dokun("Başla"); time.sleep(2); matematik(); time.sleep(2.5); salla(34); time.sleep(3.5)
    selfie("Günaydın", "kilitli-"); time.sleep(7); yaz(iz(n=6))
def g_ekler():
    sh("input keyevent 224; wm dismiss-keyguard"); time.sleep(1); sh("input text 1234; input keyevent 66"); time.sleep(3); sh("locksettings clear --old 1234")
    sh(f"am start -W -n {P}/.AnaEkran"); time.sleep(4); cek("15-liste-sonra"); yaz(yazilar()); dokun("Yeni alarm"); time.sleep(2)
    w, h = map(int, re.findall(r"\d+", sh("wm size"))[:2]); sh(f"input swipe {w//2} {h*3//4} {w//2} {h*2//5} 600"); time.sleep(1.5)
    for ad, d in (("Hafıza", "16-hafiza"), ("Sayı avı", "17-sayi"), ("Adım", "18-adim")):
        if not bul(ad + " dene"): dokun(ad); time.sleep(1.2)
        if not bul(ad + " dene"): sh(f"input swipe {w//2} {h*3//5} {w//2} {h*2//5} 500"); time.sleep(1.2)
        if not dokun(ad + " dene"): continue
        time.sleep(2.2); cek(d)
        if ad == "Sayı avı":
            l = bak(); n = {int(t): (x, y) for t, _, x, y, _ in l if t.isdigit()}; yaz("sayılar", len(n)); sh("; ".join("input tap %d %d" % n[i] for i in sorted(n))); time.sleep(2.5); yaz("sonra", ustte())
        elif ad == "Adım":
            ivme(*([(0, 12.4, 3, .16), (0, 7.4, 3, .16), (0, 9.4, 3, .22)] * 36 + [(0, 9.8, 0, .1)])); cek("18-adim-2"); time.sleep(3); yaz("adım sonra", ustte(), yazilar()[:6])
        if bul("Denemeyi kapat"): dokun("Denemeyi kapat")
        time.sleep(2)
def h_tablet():
    dokun("Geri"); sh("wm size 1848x2960; wm density 320"); time.sleep(4); cek("19-tablet"); dokun("Yeni alarm"); time.sleep(3); cek("20-tablet-duzenle"); sh("wm size reset; wm density reset")
def i_arm():
    sh(f"am force-stop {P}"); yaz("üstüne kurulum:", adb("install", "-r", "horoz-telefon.apk", s=400)); yaz(sh("getprop ro.product.cpu.abilist"), sh(f"dumpsys package {P} | grep -E 'primaryCpuAbi|versionName'"))
    sh(f"am start -W -n {P}/.AnaEkran"); time.sleep(8); cek("21-telefon-paketi"); yaz(ustte(), yazilar()); dokun("Her gün"); time.sleep(4)
    w, h = map(int, re.findall(r"\d+", sh("wm size"))[:2]); dokun("Selfie dene"); time.sleep(12); poster("gulumse"); cek("22-telefon-selfie"); yaz(yazilar())
    dokun("Selfie çek"); time.sleep(9); cek("23-telefon-selfie"); yaz(yazilar()); yaz(iz(n=8))
def j_hafiza():
    import numpy as np
    sh(f"am force-stop {P}; am start -W -n {P}/.AnaEkran"); time.sleep(6); dokun("Her gün"); time.sleep(3)
    w, h = map(int, re.findall(r"\d+", sh("wm size"))[:2]); sh(f"input swipe {w//2} {h*3//4} {w//2} {h*2//5} 600"); time.sleep(1.5); dokun("Hafıza"); time.sleep(1.5); dokun("Hafıza dene"); time.sleep(.2)
    s0 = time.time(); dizi = []; son = -1; tur = 0
    RENK = np.array([[0xE4,0x48,0x3F],[0xF7,0xB3,0x2B],[0x2E,0x9C,0x8F],[0x4C,0x6F,0xBF],[0xE2,0x70,0x3A],[0x8A,0x6B,0xC1],[0x63,0xA9,0x4E],[0xD9,0x67,0x9B],[0x3B,0xA3,0xC9]])
    def kare():
        b = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=30).stdout; gw, gh = int.from_bytes(b[:4], "little"), int.from_bytes(b[4:8], "little")
        return np.frombuffer(b[len(b) - gw * gh * 4:], np.uint8).reshape(gh, gw, 4)
    X = [int(w * v) for v in (.225, .5, .775)]; Y = [int(h * v) for v in (.4555, .578, .704)]; yer = [(X[n % 3], Y[n // 3]) for n in range(9)]; bos = 0; n0 = 0
    while time.time() - s0 < 100 and tur < 3:
        g = kare(); n0 += 1; d = [np.abs(g[y, x, :3].astype(int) - RENK[n]).sum() for n, (x, y) in enumerate(yer)]; k = int(np.argmin(d))
        if d[k] < 60:
            if k != son: dizi.append(k)
            son = k; bos = time.time()
        if len(dizi) == 3 + tur and time.time() - bos > .8:
            yaz("sıra", [q + 1 for q in dizi]); time.sleep(.3); sh("; ".join(f"input tap {yer[q][0]} {yer[q][1]}; sleep 0.15" for q in dizi)); time.sleep(.45); dizi = []; son = -1; tur += 1
    yaz("kare sayısı", n0, "sn", round(time.time() - s0))
    time.sleep(1.2); cek("24-hafiza-son"); yaz(tur, yazilar()[:5])
for ad, f in (("a ilk açılış", a_ilk), ("b alarm kur", b_kur), ("c kilitliyken çal", c_cal), ("d uyanık mısın", d_yokla), ("e süreç öldür", e_oldur), ("f yeniden başlat", f_yeniden), ("g öteki görevler", g_ekler), ("h tablet", h_tablet), ("i telefon paketi", i_arm), ("j hafıza", j_hafiza)):
    if len(sys.argv) < 2 or ad[0] in sys.argv[1]: bolum(ad, f)
open("sonuc/log.txt", "w").write("\n".join([s[:700] for s in adb("logcat", "-d", "-v", "time").splitlines() if re.search(r"Horoz|AndroidRuntime|FATAL|F/libc|F/DEBUG|tflite|mediapipe|CameraX", s)][-500:]))
