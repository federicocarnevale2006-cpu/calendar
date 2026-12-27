#!/usr/bin/env bash
# Telefono finto: installa la home, la mette predefinita, la fotografa, prova a cambiare colore e ad aprire un'app.
set -euo pipefail
P=app.trofeo.icone
OUT=${1:?cartella}; mkdir -p "$OUT"
adb install app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell cmd package set-home-activity $P/.MainActivity
adb shell input keyevent HOME
foto() { sleep 4; adb exec-out screencap -p > "$OUT/$1.png"; }
leggi() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb exec-out cat /sdcard/u.xml > /tmp/u.xml; }
tocca() {
  leggi
  xy=$(python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if n.get('text') == sys.argv[1]:
        a = list(map(int, re.findall(r'\d+', n.get('bounds'))))
        print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2); break
else: sys.exit('non trovo ' + sys.argv[1])
PY
)
  adb shell input tap $xy
}
vedo() { leggi; grep -qF "$1" /tmp/u.xml || { echo "::error::non vedo «$1»"; foto errore; exit 1; }; }
sleep 8
vedo "Cambia home"; vedo "Settings"; foto 1-blu
# tocca un punto della ruota: $1 e $2 = spostamento dal centro, in centesimi del raggio
ruota() {
  leggi
  xy=$(python3 - "$1" "$2" <<'PY'
import re, sys, xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if n.get('content-desc') == 'Ruota dei colori':
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
        r = min(x2 - x1, y2 - y1) / 2 * 0.7
        print(int((x1 + x2) / 2 + r * int(sys.argv[1]) / 100), int((y1 + y2) / 2 + r * int(sys.argv[2]) / 100)); break
else: sys.exit('non trovo la ruota')
PY
)
  adb shell input tap $xy
}
tocca "Colore"; ruota -50 80; foto 2-ruota; tocca "APPLICA"; foto 2-verde
cmp -s "$OUT/1-blu.png" "$OUT/2-verde.png" && { echo "::error::il colore non cambia"; exit 1; }
tocca "Colore"; tocca "ORIGINALI"; foto 3-originali
tocca "Colore"; ruota 60 -20; tocca "APPLICA"
tocca "Settings"; sleep 3
adb shell dumpsys activity activities | grep -m1 -i resumed | grep -q com.android.settings || { echo "::error::l'app non si apre"; exit 1; }
adb shell input keyevent HOME; sleep 2; vedo "Cambia home"
adb shell input keyevent BACK; sleep 1; vedo "Cambia home"
if adb logcat -d | grep -A8 "FATAL EXCEPTION" | grep -q $P; then adb logcat -d | grep -A20 "FATAL EXCEPTION"; exit 1; fi
# non predefinita: si apre come una normale app, «indietro» e il tasto Home devono portare fuori
altra=$(adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r' | grep / | grep -v $P | grep -vi fallback | head -1 | xargs)
adb shell cmd package set-home-activity "$altra"
adb shell input keyevent HOME; sleep 3
adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 5; vedo "Cambia home"
adb shell input keyevent BACK; sleep 3; leggi
grep -qF "Cambia home" /tmp/u.xml && { echo "::error::«indietro» non chiude l'app (altra home: $altra)"; adb shell dumpsys activity activities | grep -iE "resumed|Hist #"; adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME; exit 1; }
# aggiornamento: con una versione gia' pubblicata, una copia «vecchia» deve proporla
if curl -sfL https://github.com/federicocarnevale2006-cpu/calendar/releases/download/icone-home-aggiornamento/icone-home.json >/dev/null; then
  adb uninstall $P >/dev/null
  adb install "$RUNNER_TEMP/vecchia.apk"
  adb shell cmd package set-home-activity $P/.MainActivity
  adb shell input keyevent HOME; sleep 10
  vedo "Nuova versione 0.1."; foto 4-aggiornamento
else
  echo "Nessuna versione pubblicata: popup non provato"
fi
echo "Tutto ok"
