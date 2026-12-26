#!/data/data/com.termux/files/usr/bin/bash
# Çınar'ı Termux ile tablette çalıştırır. Kullanımı: bash baslat.sh
cd "$(dirname "$0")" || exit 1

if ! command -v python >/dev/null; then
  echo "Python kuruluyor. Bu sadece ilk seferde olur."
  pkg install -y python || exit 1
fi

command -v termux-wake-lock >/dev/null && termux-wake-lock
trap 'command -v termux-wake-unlock >/dev/null && termux-wake-unlock' EXIT

ADRES="http://localhost:8080"
echo "Çınar hazır: $ADRES"
echo "Kapatmak için Ctrl+C'ye bas."
(sleep 1 && termux-open-url "$ADRES" 2>/dev/null) &
python -m http.server 8080 --bind 127.0.0.1
