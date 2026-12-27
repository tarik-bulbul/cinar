"""Yüz modelinin göz ölçülerini açık/kapalı gözlü gerçek fotoğraflarda ölçer."""
import os, io, csv, json, itertools, collections, urllib.request, numpy as np, cv2
from datasets import load_dataset, Image as Resim
import mediapipe as mp
from mediapipe.tasks import python as t; from mediapipe.tasks.python import vision as v
os.makedirs("sonuc", exist_ok=True); L = open("sonuc/olcum.txt", "w")
def yaz(*a): print(*a); print(*a, file=L, flush=True)
urllib.request.urlretrieve("https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task", "m.task")
fl = v.FaceLandmarker.create_from_options(v.FaceLandmarkerOptions(base_options=t.BaseOptions(model_asset_path="m.task"),
     output_face_blendshapes=True, output_facial_transformation_matrixes=True, num_faces=1))
SOL = [33, 160, 158, 133, 153, 144]; SAG = [362, 385, 387, 263, 373, 380]
def oran(n, g, h, uc):
    p = np.array([[n[i].x * g, n[i].y * h, n[i].z * g * uc] for i in range(478)])
    f = lambda q: (np.linalg.norm(p[q[1]] - p[q[5]]) + np.linalg.norm(p[q[2]] - p[q[4]])) / (2 * np.linalg.norm(p[q[0]] - p[q[3]]))
    return f(SOL), f(SAG)
def olc(b):
    h, w = b.shape[:2]
    r = fl.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(b, cv2.COLOR_BGR2RGB)))
    if not r.face_landmarks: return None
    n = r.face_landmarks[0]; s = {c.category_name: c.score for c in r.face_blendshapes[0]}
    m = np.array(r.facial_transformation_matrixes[0]); R = m[:3, :3]; R = R / np.linalg.norm(R, axis=0)
    a2, b2 = oran(n, w, h, 0); a3, b3 = oran(n, w, h, 1)
    yb = (max(q.x for q in n) - min(q.x for q in n))
    return dict(e2=(a2 + b2) / 2, e2l=a2, e2r=b2, e3=(a3 + b3) / 2, bl=s["eyeBlinkLeft"], br=s["eyeBlinkRight"], sq=(s["eyeSquintLeft"] + s["eyeSquintRight"]) / 2,
                asagi=(s["eyeLookDownLeft"] + s["eyeLookDownRight"]) / 2, cene=s["jawOpen"], egim=float(np.degrees(np.arcsin(-R[1, 2]))), don=float(np.degrees(np.arcsin(R[0, 2]))), yuz=yb)
def coz(x):
    if isinstance(x, dict): x = x.get("bytes")
    if isinstance(x, (bytes, bytearray)): return cv2.imdecode(np.frombuffer(x, np.uint8), 1)
    return None
ds = load_dataset("MichalMlodawski/closed-open-eyes", split="train", streaming=True)
ilk = next(iter(ds)); yaz({k: (type(x).__name__, (list(x) if isinstance(x, dict) else str(x)[:80])) for k, x in ilk.items()})
yaz(ds.features)
ds = ds.cast_column("Image_data", Resim(decode=False)) if "Image" in str(type(ds.features.get("Image_data"))) else ds
S = []; orn = collections.defaultdict(list); say = collections.Counter()
for k in ds.shuffle(seed=5, buffer_size=400).take(4200):
    e = str(k.get("Label")); b = coz(k.get("Image_data"))
    if b is None: say["okunmadi"] += 1; continue
    say[e] += 1
    if say[e] > 1500: continue
    r = olc(b)
    if r is None: say[e + " yuz yok"] += 1; continue
    r["etiket"] = e; r["boy"] = b.shape[0]; S.append(r)
    if len(orn[e]) < 40: orn[e].append((b, r))
yaz(dict(say))
with open("sonuc/olcum.csv", "w") as f:
    c = csv.DictWriter(f, S[0].keys()); c.writeheader(); [c.writerow({a: (round(x, 4) if isinstance(x, float) else x) for a, x in s.items()}) for s in S]
for e, l in orn.items():
    T = []
    for b, r in l:
        z = cv2.resize(b, (190, 190), interpolation=cv2.INTER_AREA); cv2.putText(z, f"{r['e2']:.2f} {max(r['bl'], r['br']):.2f} {r['egim']:.0f}", (4, 182), 0, .55, (0, 0, 0), 4); cv2.putText(z, f"{r['e2']:.2f} {max(r['bl'], r['br']):.2f} {r['egim']:.0f}", (4, 182), 0, .55, (80, 255, 255), 1); T.append(z)
    while len(T) % 8: T.append(np.zeros((190, 190, 3), np.uint8))
    cv2.imwrite(f"sonuc/tabaka-{e.replace(' ', '_')}.jpg", np.vstack([np.hstack(T[i:i + 8]) for i in range(0, len(T), 8)]), [cv2.IMWRITE_JPEG_QUALITY, 80])
    for i, (b, r) in enumerate(l[:6]): cv2.imwrite(f"sonuc/ornek-{e.replace(' ', '_')}-{i}.jpg", b, [cv2.IMWRITE_JPEG_QUALITY, 92])
