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
hs = None
try:
    from hsemotion_onnx.facial_emotions import HSEmotionRecognizer
    hs = HSEmotionRecognizer(model_name="enet_b0_8_best_vgaf"); yaz("hs", hs.idx_to_class)
except Exception as e: yaz("hsemotion yok", repr(e)[:300])
ES = {"happy": "mutlu", "happiness": "mutlu", "sad": "uzgun", "sadness": "uzgun", "anger": "kizgin", "angry": "kizgin", "surprise": "saskin", "surprised": "saskin",
      "neutral": "notr", "fear": "diger", "disgust": "diger", "contempt": "diger"}
SAY = 450; S = []; orn = collections.defaultdict(list)
for ad in ["Piro17/affectnethq", "FastJobs/Visual_Emotional_Analysis", "Mauregato/affectnet_short", "deanngkl/raf-db-7emotions", "chitradrishti/AffectNet", "tukey/human_face_emotions_roboflow"]:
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
            if hs is not None:
                p = r.face_landmarks[0]; H, W = z.shape[:2]; x = [q.x * W for q in p]; y = [q.y * H for q in p]
                k2 = z[max(0, int(min(y))):int(max(y)), max(0, int(min(x))):int(max(x))]
                if min(k2.shape[:2]) > 20:
                    _, sk = hs.predict_emotions(k2, logits=False)
                    for j, a in hs.idx_to_class.items(): d["hs_" + a] = round(float(sk[j]), 4)
            S.append(d)
            if len(orn[ad, e]) < 9: orn[ad, e].append(cv2.resize(b, (110, 110), interpolation=cv2.INTER_AREA))
        yaz(ad, dict(n))
        T = [np.hstack(l + [np.zeros((110, 110, 3), np.uint8)] * (9 - len(l))) for (a, e), l in sorted(orn.items()) if a == ad]
        if T: cv2.imwrite("sonuc/ifade-" + ad.split("/")[1] + ".jpg", cv2.cvtColor(np.vstack(T), cv2.COLOR_RGB2BGR), [cv2.IMWRITE_JPEG_QUALITY, 78]); yaz("sıra:", [e for (a, e) in sorted(orn) if a == ad])
    except Exception as e: yaz("!!", ad, repr(e)[:400])
al = sorted({k for s in S for k in s})
with open("sonuc/ifade.csv", "w") as f:
    c = csv.DictWriter(f, al); c.writeheader(); c.writerows(S)
