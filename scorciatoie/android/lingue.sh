#!/usr/bin/env bash
# Scarica i dati per leggere il testo (Tesseract, ufficiali) e ne controlla l'impronta. Se non coincide, si ferma.
set -euo pipefail
# Whisper (trascrizione): sorgenti della versione 1.9.6, fermati a quel preciso commit
w="$(dirname "$0")/whisper.cpp"
if [ ! -d "$w" ]; then git clone -q --depth 1 --branch v1.9.6 https://github.com/ggml-org/whisper.cpp "$w"; fi
[ "$(git -C "$w" rev-parse HEAD)" = 96ec4d9823e9d0211944172da35f9f29134af990 ] || { echo "whisper.cpp non è la versione prevista"; exit 1; }
d="$(dirname "$0")/app/src/main/assets/tessdata"
mkdir -p "$d"
for l in ita eng; do
  curl -sSfL --retry 8 --retry-delay 15 --retry-all-errors -o "$d/$l.traineddata" "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/4.1.0/$l.traineddata"
done
cd "$d" && sha256sum -c <<'IMPRONTE'
b8f89e1e785118dac4d51ae042c029a64edb5c3ee42ef73027a6d412748d8827  ita.traineddata
7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2  eng.traineddata
IMPRONTE
