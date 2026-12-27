# Horoz

Çevrimdışı alarm uygulaması. Alarm, seçilen görevler bitince kapanır: matematik, sallama, selfie, hafıza, sayı avı, adım.

- İnternet izni yok. Selfie telefonda incelenir, kaydedilmez.
- `alarm` dalına her yüklemede APK derlenir (`.github/workflows/derle.yml`), imzasız olarak `alarm-sonuc` dalına konur.
- İmza anahtarı depoda değildir.

## Kullanılan hazır parçalar

| Parça | İş | Lisans |
|---|---|---|
| [MediaPipe Face Landmarker](https://ai.google.dev/edge/mediapipe/solutions/vision/face_landmarker) | göz kapağı, ağız, baş duruşu | Apache 2.0 |
| [HSEmotion / EmotiEffLib B0](https://huggingface.co/litert-community/HSEmotion-B0-LiteRT) | yüz ifadesi | Apache 2.0 |
| [Fredoka](https://github.com/google/fonts/tree/main/ofl/fredoka) | yazı tipi | OFL 1.1 |
