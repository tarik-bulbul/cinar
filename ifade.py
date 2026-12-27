"""Hazır yüz modelinin 52 yüz ölçüsünü ifade etiketli fotoğraflarda toplar; hazır bir duygu modeliyle karşılaştırır."""
import os, csv, collections, urllib.request, traceback, numpy as np, cv2, requests
import mediapipe as mp
from mediapipe.tasks import python as t; from mediapipe.tasks.python import vision as v
from datasets import load_dataset, get_dataset_config_names
os.makedirs("sonuc", exist_ok=True); L = open("sonuc/ifade.txt", "w")
def yaz(*a): print(*a); print(*a, file=L, flush=True)
for q in ["affectnet", "facial expression", "facial emotion", "emotion face", "fer2013", "rafdb", "raf-db", "expw"]:
    r = requests.get("https://huggingface.co/api/datasets", params=dict(search=q, limit=14, full="true", sort="downloads", direction=-1), timeout=30).json()
    yaz("##", q); [yaz("  ", d["id"], d.get("downloads"), "KAPALI" if d.get("gated") else "", [x for x in d.get("tags", []) if x.startswith(("license", "size"))]) for d in r if isinstance(d, dict)]
urllib.request.urlretrieve("https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task", "m.task")
fl = v.FaceLandmarker.create_from_options(v.FaceLandmarkerOptions(base_options=t.BaseOptions(model_asset_path="m.task"),
     output_face_blendshapes=True, output_facial_transformation_matrixes=True, num_faces=1, min_face_detection_confidence=.3, min_face_presence_confidence=.3))
import requests as _q, time
open("hs.tflite", "wb").write(_q.get("https://huggingface.co/litert-community/HSEmotion-B0-LiteRT/resolve/main/hsemotion_b0_fp16.tflite").content)
from ai_edge_litert.interpreter import Interpreter
from ai_edge_litert import interpreter as _im
SINIF = ["Anger", "Contempt", "Disgust", "Fear", "Happiness", "Neutral", "Sadness", "Surprise"]
def ac(**k):
    i = Interpreter("hs.tflite", num_threads=4, **k); i.allocate_tensors(); return i
for ad, k in (("xnnpack", {}), ("xnnpacksiz", dict(experimental_op_resolver_type=_im.OpResolverType.BUILTIN_WITHOUT_DEFAULT_DELEGATES))):
    try:
        i = ac(**k); x = np.random.RandomState(0).randn(1, 3, 224, 224).astype(np.float32); i.set_tensor(i.get_input_details()[0]["index"], x); i.invoke(); t0 = time.time()
        for _ in range(10): i.invoke()
        yaz(ad, "ms", (time.time() - t0) * 100, i.get_tensor(i.get_output_details()[0]["index"]).round(3).tolist())
    except Exception as e: yaz(ad, "OLMADI", repr(e)[:300])
hs = ac()
def duygu(b, n, pay):
    H, W = b.shape[:2]; x = [q.x * W for q in n]; y = [q.y * H for q in n]; g = max(x) - min(x); h = max(y) - min(y)
    k = b[max(0, int(min(y) - pay * h)):int(max(y) + pay * h), max(0, int(min(x) - pay * g)):int(max(x) + pay * g)]
    if min(k.shape[:2]) < 20: return None
    k = cv2.resize(k, (224, 224), interpolation=cv2.INTER_LINEAR).astype(np.float32) / 255
    k = (k - [0.485, 0.456, 0.406]) / [0.229, 0.224, 0.225]
    hs.set_tensor(hs.get_input_details()[0]["index"], k.transpose(2, 0, 1)[None].astype(np.float32)); hs.invoke()
    z = hs.get_tensor(hs.get_output_details()[0]["index"])[0]; z = np.exp(z - z.max()); return z / z.sum()
ES = {"happy": "mutlu", "happiness": "mutlu", "sad": "uzgun", "sadness": "uzgun", "anger": "kizgin", "angry": "kizgin", "surprise": "saskin", "surprised": "saskin",
      "neutral": "notr", "fear": "diger", "disgust": "diger", "contempt": "diger"}
SAY = 450; S = []; orn = collections.defaultdict(list)
for ad in ["FastJobs/Visual_Emotional_Analysis", "Mauregato/affectnet_short", "deanngkl/raf-db-7emotions"]:
    try:
        ds = load_dataset(ad, split="train", streaming=True); oz = ds.features; yaz("==", ad, oz)
        ls = next(k for k in oz if "label" in k.lower() or "emotion" in k.lower()); rs = next(k for k in oz if "image" in k.lower())
        n = collections.Counter(); i = 0
        for k in ds.shuffle(seed=3, buffer_size=3000):
            i += 1
            if i > 16000 or (len([1 for x in n if n[x] >= SAY]) >= 6): break
            e = k[ls]; e = oz[ls].int2str(e) if hasattr(oz[ls], "int2str") and isinstance(e, int) else str(e)
            e = ES.get(e.lower().strip()); 
            if e is None: n["bilinmeyen"] += 1; continue
            if n[e] >= SAY: continue
            b = np.array(k[rs].convert("RGB")); h, w = b.shape[:2]
            if max(h, w) < 256: b = cv2.resize(b, None, fx=256 / max(h, w), fy=256 / max(h, w), interpolation=cv2.INTER_CUBIC); h, w = b.shape[:2]
            z = cv2.copyMakeBorder(b, h // 5, h // 5, w // 5, w // 5, cv2.BORDER_REPLICATE)
            r = fl.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.ascontiguousarray(z)))
            if not r.face_landmarks: n[e + " yuz yok"] += 1; continue
            n[e] += 1
            d = {"kume": ad, "etiket": e}; d |= {c.category_name: round(c.score, 4) for c in r.face_blendshapes[0]}
            m = np.array(r.facial_transformation_matrixes[0])[:3, :3]; m = m / np.linalg.norm(m, axis=0); d["egim"] = round(float(np.degrees(np.arcsin(-m[1, 2]))), 1); d["don"] = round(float(np.degrees(np.arcsin(m[0, 2]))), 1)
            for pay in (0.0, 0.12):
                p = duygu(z, r.face_landmarks[0], pay)
                if p is not None:
                    for j, a in enumerate(SINIF): d[f"hs{int(pay * 100)}_{a}"] = round(float(p[j]), 4)
            S.append(d)
            if len(orn[ad, e]) < 9: orn[ad, e].append(cv2.resize(b, (110, 110), interpolation=cv2.INTER_AREA))
        yaz(ad, dict(n))
        T = [np.hstack(l + [np.zeros((110, 110, 3), np.uint8)] * (9 - len(l))) for (a, e), l in sorted(orn.items()) if a == ad]
        if T: cv2.imwrite("sonuc/ifade-" + ad.split("/")[1] + ".jpg", cv2.cvtColor(np.vstack(T), cv2.COLOR_RGB2BGR), [cv2.IMWRITE_JPEG_QUALITY, 78]); yaz("sıra:", [e for (a, e) in sorted(orn) if a == ad])
    except Exception as e: yaz("!!", ad, repr(e)[:400])
al = sorted({k for s in S for k in s})
with open("sonuc/ifade.csv", "w") as f:
    c = csv.DictWriter(f, al); c.writeheader(); c.writerows(S)

# Yapay zekâ ile üretilmiş açık/kapalı gözlü yüzler (ODC-BY): deneme örnekleri
ds = load_dataset("MichalMlodawski/closed-open-eyes", split="train", streaming=True); Y = []; EN = {}
for i, k in enumerate(ds.shuffle(seed=9, buffer_size=400).take(4500)):
    if k["Label"] != "open_eyes": continue
    b = np.array(k["Image_data"]["file"].convert("RGB")); r = fl.detect(mp.Image(image_format=mp.ImageFormat.SRGB, data=np.ascontiguousarray(b)))
    if not r.face_landmarks: continue
    n = r.face_landmarks[0]
    if max(q.x for q in n) - min(q.x for q in n) < .2: continue
    p = duygu(b, n, 0.0)
    if p is None: continue
    s = {c.category_name: c.score for c in r.face_blendshapes[0]}
    Y.append([*p.round(4), round((s["eyeBlinkLeft"] + s["eyeBlinkRight"]) / 2, 4), round(s["jawOpen"], 4), round((s["mouthSmileLeft"] + s["mouthSmileRight"]) / 2, 4)])
    for j, a in enumerate(SINIF):
        L2 = EN.setdefault(a, []); L2.append((float(p[j]), i, b)); L2.sort(key=lambda q: -q[0]); del L2[4:]
np.savetxt("sonuc/yapay.csv", np.array(Y), delimiter=",", fmt="%.4f", header=",".join(SINIF + ["blink", "jaw", "smile"]))
for a, l in EN.items():
    yaz(a, [round(q[0], 3) for q in l]); [cv2.imwrite(f"sonuc/yuz-{a}-{j}.jpg", cv2.cvtColor(q[2], cv2.COLOR_RGB2BGR), [cv2.IMWRITE_JPEG_QUALITY, 93]) for j, q in enumerate(l)]
