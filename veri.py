"""Open Images'tan musluk / musluk değil fotoğraflarını seçer ve indirir."""
import csv, os, random, subprocess, sys, json, io, collections, concurrent.futures as cf
import requests, cv2, numpy as np
random.seed(7)
K = "https://storage.googleapis.com/openimages/"
S3 = "https://open-images-dataset.s3.amazonaws.com/"
D = "veri"; os.makedirs(D, exist_ok=True)

ad = {}
for s in csv.reader(io.StringIO(requests.get(K + "v7/oidv7-class-descriptions-boxable.csv", timeout=60).text)):
    if s[0].startswith("/"): ad[s[0]] = s[1]
kod = {v: k for k, v in ad.items()}
TAP = kod["Tap"]; print("Tap", TAP, flush=True)

# Musluk da görünebilecek sınıflar: yalnızca insan "musluk yok" dediyse kullanılır.
RISKLI = {"Toilet", "Bathtub", "Shower", "Sink", "Bathroom cabinet", "Soap dispenser", "Countertop", "Plumbing fixture",
          "Bathroom accessory", "Kitchen appliance", "Dishwasher", "Washing machine", "Bidet", "Gas stove"}
EV = ["Mirror", "Towel", "Bed", "Door handle", "Door", "Cabinetry", "Window", "Lamp", "Toilet paper", "Bottle", "Kettle",
      "Human hand", "Human face", "Chair", "Table", "Shelf", "Light switch", "Pillow", "Computer keyboard", "Mobile phone",
      "Book", "Curtain", "Stairs", "Drawer", "Nightstand", "Couch", "Refrigerator", "Microwave oven", "Oven", "Power plugs and sockets",
      "Ceiling fan", "Clock", "Mug", "Coffee cup", "Toothbrush", "Human foot", "Window blind", "Desk", "Television", "Remote control",
      "Alarm clock", "Wardrobe", "Infant bed", "Houseplant", "Scissors", "Spoon", "Teapot", "Jug", "Corded phone", "Headphones", "Computer mouse",
      "Bicycle handlebar", "Pen", "Tin can", "Wall clock", "Hair dryer", "Pressure cooker", "Frying pan", "Vase", "Light bulb", "Cat", "Tool", "Wrench"]
print("adı bulunmayan:", [e for e in EV if e not in kod])
EVK = {kod[e] for e in EV if e in kod}; RK = {kod[e] for e in RISKLI if e in kod}

def satirlar(url):
    p = subprocess.Popen(["curl", "-sSfL", "--retry", "5", url], stdout=subprocess.PIPE)
    r = csv.DictReader(io.TextIOWrapper(p.stdout, "utf8"))
    yield from r
    if p.wait(): raise SystemExit("inmedi " + url)

KAYNAK = {
  "train": ("v6/oidv6-train-annotations-bbox.csv", "v5/train-annotations-human-imagelabels-boxable.csv"),
  "validation": ("v5/validation-annotations-bbox.csv", "v5/validation-annotations-human-imagelabels-boxable.csv"),
  "test": ("v5/test-annotations-bbox.csv", "v5/test-annotations-human-imagelabels-boxable.csv"),
}
liste = []
for bolum, (kutu_u, etiket_u) in KAYNAK.items():
    kutu = collections.defaultdict(list); atla = set()
    for s in satirlar(K + kutu_u):
        if s["LabelName"] == TAP:
            if s["IsDepiction"] == "1" or s["IsGroupOf"] == "1": atla.add(s["ImageID"]); continue
            kutu[s["ImageID"]].append([float(s[a]) for a in ("XMin", "YMin", "XMax", "YMax")])
    var, yok = set(), set(); sinif = collections.defaultdict(list); riskli = set(); hepsi = set()
    for s in satirlar(K + etiket_u):
        i, l, c = s["ImageID"], s["LabelName"], s["Confidence"]
        if l == TAP: (var if float(c) > 0 else yok).add(i)
        elif float(c) > 0:
            if l in RK: riskli.add(i)
            if l in EVK: sinif[l].append(i)
        if random.random() < 0.004: hepsi.add(i)
    var |= set(kutu) | atla
    print(bolum, "kutulu", len(kutu), "etiket var", len(var), "etiket yok", len(yok), "yok&banyo", len(yok & riskli), flush=True)
    egitim = bolum == "train"
    poz = [i for i in kutu if i not in atla]; random.shuffle(poz); poz = poz[:6000]
    zor = list(yok & riskli - var); random.shuffle(zor)
    zor2 = list(yok - riskli - var); random.shuffle(zor2)
    n = []
    n += [(i, "banyo") for i in zor[:3500 if egitim else 900]]
    n += [(i, "yok") for i in zor2[:2500 if egitim else 500]]
    for l in sorted(sinif):
        b = [i for i in sinif[l] if i not in var and i not in riskli]; random.shuffle(b)
        n += [(i, "ev:" + ad[l]) for i in b[:130 if egitim else 15]]
    r = [i for i in hepsi if i not in var and i not in riskli]; random.shuffle(r)
    n += [(i, "rastgele") for i in r[:1800 if egitim else 500]]
    gor = set()
    for i in poz: liste.append(dict(id=i, bolum=bolum, y=1, grup="musluk", kutu=kutu[i])); gor.add(i)
    for i, g in n:
        if i not in gor: gor.add(i); liste.append(dict(id=i, bolum=bolum, y=0, grup=g, kutu=[]))

ot = requests.Session(); ot.mount("https://", requests.adapters.HTTPAdapter(pool_maxsize=64, max_retries=3))
def indir(k):
    yol = f"{D}/{k['id']}.jpg"
    if os.path.exists(yol): return k
    try:
        r = ot.get(f"{S3}{k['bolum']}/{k['id']}.jpg", timeout=40)
        if r.status_code != 200: return None
        g = cv2.imdecode(np.frombuffer(r.content, np.uint8), cv2.IMREAD_COLOR)
        h, w = g.shape[:2]; o = 720 / max(h, w)
        if o < 1: g = cv2.resize(g, (round(w * o), round(h * o)), interpolation=cv2.INTER_AREA)
        cv2.imwrite(yol, g, [cv2.IMWRITE_JPEG_QUALITY, 88]); return k
    except Exception: return None
with cf.ThreadPoolExecutor(48) as h: tamam = [k for k in h.map(indir, liste) if k]
json.dump(tamam, open(f"{D}/liste.json", "w"))
s = collections.Counter((k["bolum"], k["y"], k["grup"].split(":")[0]) for k in tamam)
os.makedirs("sonuc", exist_ok=True)
with open("sonuc/veri.txt", "w") as f:
    print("istenen", len(liste), "inen", len(tamam), file=f)
    for a, b in sorted(s.items()): print(*a, b, file=f)
print(open("sonuc/veri.txt").read())

def tabaka(sec, yol, kutulu=False):
    T = []
    for k in sec[:63]:
        g = cv2.imread(f"{D}/{k['id']}.jpg"); h, w = g.shape[:2]
        for x0, y0, x1, y1 in k["kutu"]: cv2.rectangle(g, (int(x0*w), int(y0*h)), (int(x1*w), int(y1*h)), (0, 0, 255), 5)
        o = 170 / max(h, w); g = cv2.resize(g, (int(w*o), int(h*o)), interpolation=cv2.INTER_AREA)
        z = np.full((170, 170, 3), 30, np.uint8); z[:g.shape[0], :g.shape[1]] = g; T.append(z)
    while len(T) % 9: T.append(np.zeros((170, 170, 3), np.uint8))
    cv2.imwrite(yol, np.vstack([np.hstack(T[i:i+9]) for i in range(0, len(T), 9)]), [cv2.IMWRITE_JPEG_QUALITY, 75])
random.shuffle(tamam)
tabaka([k for k in tamam if k["y"] and k["bolum"] == "train"], "sonuc/tabaka-musluk.jpg")
tabaka([k for k in tamam if k["y"] and k["bolum"] != "train"], "sonuc/tabaka-musluk-sinav.jpg")
tabaka([k for k in tamam if k["grup"] == "banyo"], "sonuc/tabaka-banyo-yok.jpg")
tabaka([k for k in tamam if k["grup"].startswith("ev")], "sonuc/tabaka-ev.jpg")
