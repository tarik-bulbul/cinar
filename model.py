import requests, os, subprocess, sys
os.makedirs("sonuc", exist_ok=True); f = open("sonuc/model.txt", "w")
a = "litert-community/HSEmotion-B0-LiteRT"
j = requests.get(f"https://huggingface.co/api/models/{a}", params={"blobs": "true"}).json()
for s in j["siblings"]:
    print(s["rfilename"], s.get("size"), file=f)
    if s["rfilename"].endswith((".tflite", ".txt", ".md", ".kt", ".py", ".json")) and (s.get("size") or 0) < 40e6:
        open("sonuc/" + s["rfilename"].replace("/", "__"), "wb").write(requests.get(f"https://huggingface.co/{a}/resolve/main/{s['rfilename']}").content)
open("sonuc/face_landmarker.task", "wb").write(requests.get("https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task").content)
from ai_edge_litert.interpreter import Interpreter
import glob
for t in glob.glob("sonuc/*.tflite"):
    i = Interpreter(t); i.allocate_tensors()
    print(t, i.get_input_details(), i.get_output_details(), sorted({o["op_name"] for o in i._get_ops_details()}), file=f)
