"""Ağı kurup app/src/main/assets/ogrenci.tflite dosyasını yazar. Çalıştırma: python kur.py [hedef]"""
import pathlib
import sys

import ag

hedef = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/ogrenci.tflite")
m = ag.cevir()
hedef.write_bytes(m)
print(f"{hedef}: {len(m)} bayt, {ag.BOY} ağırlık")
