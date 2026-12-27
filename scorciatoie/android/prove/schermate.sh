#!/usr/bin/env bash
# Prova su un telefono finto (emulatore): installa l'app, la apre, tocca le schermate e le fotografa.
# Fallisce se l'app si chiude per un errore. Solo dati inventati (prove/dati.json).
set -euo pipefail
P=app.trofeo.scorciatoie
OUT=${1:?cartella}; mkdir -p "$OUT"
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb shell "run-as $P mkdir -p files"
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati.json
adb shell dumpsys deviceidle whitelist +$P >/dev/null
adb logcat -c
foto() { sleep 3; adb exec-out screencap -p > "$OUT/$1.png"; }
# tocca il primo elemento che ha quel testo (o quella descrizione)
tocca() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null
  adb exec-out cat /sdcard/u.xml > /tmp/u.xml
  xy=$(python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if sys.argv[1] in (n.get('text'), n.get('content-desc')):
        a = list(map(int, re.findall(r'\d+', n.get('bounds'))))
        print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2); break
else: sys.exit('non trovo ' + sys.argv[1])
PY
)
  adb shell input tap $xy
}
adb shell am start -W -n $P/.MainActivity; foto 1-casa
tocca "Cuffie"; foto 2-scheda
tocca "Collegato"; foto 3-modifica
adb shell input swipe 500 1800 500 500 300; sleep 2
tocca "Imposta il volume: musica, 75%"; foto 4-pannello
adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1
tocca "Nuova scorciatoia"; foto 5-nuova
tocca "Da zero"; sleep 2; tocca "＋ Aggiungi"; foto 6-catalogo
adb shell input keyevent BACK; sleep 1; adb shell input keyevent BACK; sleep 1
tocca "Idee"; foto 7-idee
tocca "Casa"; sleep 1; tocca "Impostazioni"; foto 8-impostazioni
if adb logcat -d -b crash | grep -q "$P"; then adb logcat -d -b crash; echo "::error::L'app si è chiusa per un errore"; exit 1; fi
adb shell pidof $P >/dev/null || { echo "::error::L'app non è più aperta"; exit 1; }
echo "Schermate fatte"
