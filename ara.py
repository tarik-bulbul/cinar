import requests, json, os
os.makedirs("sonuc", exist_ok=True); f = open("sonuc/ara.txt", "w")
for q in ["closed eyes", "closed_eyes", "eye state", "eyes open closed", "drowsiness", "drowsy", "CEW", "sleepy face", "blink", "yawn"]:
    r = requests.get("https://huggingface.co/api/datasets", params=dict(search=q, limit=25, full="true"), timeout=30).json()
    print("##", q, file=f)
    for d in r:
        if isinstance(d, dict): print("  ", d["id"], d.get("downloads"), "gated" if d.get("gated") else "", [t for t in d.get("tags", []) if t.startswith(("license", "size", "modality", "format"))], file=f)
for u in ["http://parnec.nuaa.edu.cn/_upload/tpl/02/db/731/template731/pages/xtan/databases/ClosedEyeDatabases/dataset_B_FacialImages.zip",
          "http://parnec.nuaa.edu.cn/xtan/data/datasets/dataset_B_FacialImages.zip", "http://parnec.nuaa.edu.cn/_upload/tpl/02/db/731/template731/pages/xtan/ClosedEyeDatabases.html"]:
    try:
        r = requests.get(u, timeout=25, stream=True); print(u, r.status_code, r.headers.get("content-length"), r.headers.get("content-type"), file=f)
    except Exception as e: print(u, type(e).__name__, file=f)
f.close(); print(open("sonuc/ara.txt").read())
