#!/usr/bin/env bash
# Telefono finto: installa la home, la mette predefinita, la fotografa, prova a cambiare colore e ad aprire un'app.
set -Eeuo pipefail
P=app.trofeo.icone
OUT=${1:?cartella}; mkdir -p "$OUT"
adb install app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb logcat > /tmp/lc.log 2>&1 &
adb shell cmd package set-home-activity $P/.MainActivity
adb shell input keyevent HOME
foto() { sleep 4; adb exec-out screencap -p > "$OUT/$1.png"; }
leggi() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb exec-out cat /sdcard/u.xml > /tmp/u.xml; }
guasto() {
  foto errore
  python3 -c "import xml.etree.ElementTree as E; print('SCRITTE:',[n.get('text') or n.get('content-desc')+' '+n.get('bounds') for n in E.parse('/tmp/u.xml').iter('node') if n.get('text') or n.get('content-desc')])"
  adb shell dumpsys appwidget | grep -iE -B2 -A4 'trofeo' | head -60
  adb logcat -d -s IconeHome:I AndroidRuntime:E | tail -30
}
trap guasto ERR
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
vedo() { leggi; grep -qF "$1" /tmp/u.xml || { echo "::error::non vedo «$1»"; foto errore; adb logcat -d -s IconeHome:I AndroidRuntime:E ActivityManager:W | tail -40; exit 1; }; }
sleep 20   # al primo avvio il telefono finto e' ancora occupato
# il permesso per i widget lo da' l'utente con una finestra; nel telefono finto si da' da qui
adb shell appwidget grantbind --package $P --user 0 || true
# centro di cio' che ha quella scritta o descrizione
punto() { leggi; python3 -c "
import re,sys,xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if sys.argv[1] in (n.get('text'), n.get('content-desc')):
        a=list(map(int,re.findall(r'\d+',n.get('bounds')))); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
else: sys.exit('non trovo '+sys.argv[1])" "$1"; }
non_vedo() { leggi; if grep -qF "\"$1\"" /tmp/u.xml; then echo "::error::vedo ancora «$1»"; foto errore; exit 1; fi; }
premi() { xy=$(punto "$1"); adb shell input swipe $xy $xy 1200; sleep 3; }
porta() { da=$(punto "$1"); a="$2"; adb shell input draganddrop $da $a 2000; sleep 2; }
# tutte le app sono gia' sulla home
vedo "Cerca"; vedo "Phone"; vedo "Settings"; vedo "Chrome"; vedo "Maps"; foto 1-home
# un'app lasciata sopra un'altra fa una cartella
porta "Chrome" "$(punto Drive)"; vedo "Cartella"; foto 2-cartella
tocca "Cartella"; sleep 1; vedo "Chrome"; vedo "Drive"; foto 3-cartella-aperta; adb shell input keyevent BACK; sleep 1
# spostare in un posto vuoto (in basso nella pagina)
prima=$(punto Gmail); porta "Gmail" "900 1650"; dopo=$(punto Gmail); [ "$prima" != "$dopo" ] || { echo "::error::non si sposta"; foto errore; exit 1; }
# tenendo premuto e lasciando compare il menu
premi "Contacts"; vedo "Togli dalla home"; vedo "Informazioni app"; foto 4-menu; adb shell input keyevent BACK; sleep 1
# trascinata in alto si toglie, e non torna
porta "Maps" "540 120"; non_vedo "Maps"
adb logcat -d -s IconeHome:I
adb shell run-as $P cat shared_prefs/home.xml | grep -q 'n|com.google.android.apps.maps' || { echo "::error::trascinata in alto non si toglie"; foto errore; exit 1; }
adb shell am force-stop $P; adb shell input keyevent HOME; sleep 6; non_vedo "Maps"; vedo "Cartella"; foto 5-tolta
# tenendo premuto su un punto vuoto si entra in modifica; si scelgono due app e si fa una cartella
vuoto="540 1500"; adb shell input swipe $vuoto $vuoto 900; sleep 3; vedo "Sfondo e stile"; vedo "Pagina principale"; foto 6-modifica
tocca_d() { xy=$(punto "$1"); adb shell input tap $xy; sleep 1; }
tocca_d "Files"; tocca_d "Google"; vedo "✓"; vedo "Crea cartella"; foto 7-scelte; tocca_d "Crea cartella"; non_vedo "Files"; vedo "Sfondo e stile"
# nuova pagina e widget dal pulsante in basso
tocca_d "Widget"; sleep 2; foto 8-elenco-widget; tocca "Calendar · Calendar month view"; sleep 6
adb logcat -d -s IconeHome:I
adb shell dumpsys appwidget | grep -A6 'pkg:app.trofeo.icone' | grep -q 'widgets.size=[1-9]' || { echo "::error::il widget non si aggancia"; foto errore; exit 1; }
adb shell input keyevent BACK; sleep 2; vedo "Cerca"; foto 9-widget
# il widget del calendario mostra il mese in corso: il nome si chiede al telefono finto
MESE=$(adb shell date +%B | tr -d "\r")
# widget tenuto premuto: cornice; si tira su la maniglia di sotto e diventa piu' basso
riga_w() { adb shell run-as $P cat shared_prefs/home.xml | grep -o 'w|[0-9|-]*' | head -1; }
prima=$(riga_w); premi "$MESE"; vedo "Cornice del widget"; foto 9b-cornice
leggi; maniglia=$(python3 -c "
import re,xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if n.get('content-desc')=='Cornice del widget':
        a=list(map(int,re.findall(r'\d+',n.get('bounds')))); x=(a[0]+a[2])//2; print(x,a[3]-3,x,a[1]+(a[3]-a[1])//2); break")
adb shell input swipe $maniglia 800; sleep 3; dopo=$(riga_w); echo "widget: $prima -> $dopo"; [ "$prima" != "$dopo" ] || { echo "::error::il widget non cambia misura"; foto errore; exit 1; }
foto 9c-ridotto; adb shell input keyevent BACK; sleep 1
# un widget puo' tenere i suoi colori, e poi tornare colorato
premi "$MESE"; tocca "Lascia i suoi colori"; sleep 3; adb shell run-as $P cat shared_prefs/home.xml | grep -q 'widget_originali' || { echo "::error::la scelta del widget non si salva"; foto errore; exit 1; }
foto 9d-suoi-colori; cmp -s "$OUT/9-widget.png" "$OUT/9d-suoi-colori.png" && { echo "::error::il widget non cambia colore"; exit 1; }
premi "$MESE"; vedo "Colora come le icone"; foto 9e-cornice-scelta
# con sei righe il widget grande sta nella seconda pagina: si toglie, e la pagina rimasta vuota sparisce
tocca "✕  Togli il widget"; sleep 2; vedo "Clock"
# un'app portata nella barra in basso
porta "Clock" "$(punto Phone)"; adb shell run-as $P cat shared_prefs/home.xml | grep -q 'a|-1|[0-9]|0|com.google.android.deskclock\|c|-1|.*deskclock' || { echo "::error::non entra nella barra"; foto errore; exit 1; }
# app portata sul bordo destro: si apre una seconda pagina
disposizione() { adb shell run-as $P cat shared_prefs/home.xml > /tmp/casa.xml; }
in_pagina() { disposizione; grep -q "a|$2|[0-9]|[0-9]|$1" /tmp/casa.xml || { echo "::error::«$1» non e' nella pagina $2"; cat /tmp/casa.xml; foto errore; exit 1; }; }
adb shell input draganddrop $(punto Gmail) 1070 1200 4000; sleep 3; in_pagina com.google.android.gm 1; foto 15-pagina-due
# in modifica si trascina la pagina a sinistra: cambia l'ordine, e la casetta segue la principale
adb shell input swipe 540 1600 540 1600 900; sleep 3; vedo "Sfondo e stile"; foto 16-due-schede
adb shell input draganddrop 540 1600 30 1600 4000; sleep 3; in_pagina com.google.android.gm 0; grep -q 'p|1' /tmp/casa.xml || { echo "::error::la pagina principale non segue"; cat /tmp/casa.xml; exit 1; }
adb shell input keyevent HOME; sleep 2; adb shell input keyevent HOME; sleep 3; vedo "Cartella"
# elenco delle app con ricerca
tocca "⌕  Cerca"; sleep 2; vedo "Maps"; tocca "Settings"; sleep 3
adb shell dumpsys activity activities | grep -m1 -i resumed | grep -q com.android.settings || { echo "::error::l'app non si apre"; exit 1; }
adb shell input keyevent HOME; sleep 3; vedo "Cartella"
# sfondo scelto = vetro sfocato (qui la foto si copia da fuori: un disegno a fasce colorate)
python3 - > /tmp/sfondo.png <<'PY'
import struct, sys, zlib
L, A = 540, 1200
righe = b''.join(b'\0' + bytes(v for x in range(L) for v in (((x + y) // 60 % 3) * 110, (x // 90 % 2) * 180, (y // 70 % 4) * 70)) for y in range(A))
def pezzo(t, d): return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
sys.stdout.buffer.write(b'\x89PNG\r\n\x1a\n' + pezzo(b'IHDR', struct.pack('>IIBBBBB', L, A, 8, 2, 0, 0, 0)) + pezzo(b'IDAT', zlib.compress(righe)) + pezzo(b'IEND', b''))
PY
adb push /tmp/sfondo.png /data/local/tmp/s.png >/dev/null
adb shell "cat /data/local/tmp/s.png | run-as $P sh -c 'mkdir -p files && cat > files/sfondo.jpg'"
adb shell am force-stop $P; adb shell input keyevent HOME; sleep 6; vedo "Cartella"; foto 10-vetro
tocca "Cartella"; sleep 1; foto 10b-cartella-vetro; adb shell input keyevent BACK; sleep 2; vedo "Cartella"; foto 10c-rientro
premi "⌕  Cerca"; tocca_d "Trasparenza"; vedo "Sfocatura"; foto 11-regolazioni; tocca "Fatto"; sleep 1
echo "GRANDEZZA"; tocca_d "Impostazioni"; tocca "Grandezza delle icone"; sleep 1; vedo "Più piccole ← → più grandi"; tocca "Fatto"; sleep 1; vedo "Cartella"
# il foglio «Personalizza»: i quattro aspetti e le barre del colore
entra_stile() { echo "STILE modifica"; adb shell input swipe 540 1500 540 1500 900; sleep 3; vedo "Sfondo e stile"; echo "STILE foglio"; tocca_d "Sfondo e stile"; sleep 4; echo "STILE aperto"; vedo "Colorate"; }
entra_stile; foto 12-colorate
barra() { leggi; xy=$(python3 -c "
import re,sys,xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if n.get('content-desc')==sys.argv[1]:
        a=list(map(int,re.findall(r'\d+',n.get('bounds')))); print(int(a[0]+(a[2]-a[0])*float(sys.argv[2])),(a[1]+a[3])//2); break" "$1" "$2"); adb shell input tap $xy; sleep 3; }
barra "Colore" 0.04; foto 13-rosso
cmp -s "$OUT/12-colorate.png" "$OUT/13-rosso.png" && { echo "::error::il colore non cambia"; exit 1; }
barra "Colore" 0.36; foto 13b-verde
tocca_d "Scure"; sleep 3; foto 13c-scure; non_vedo "Colore"
tocca_d "Chiare"; sleep 3; foto 13d-chiare
tocca_d "Colorate"; sleep 2; tocca "Grandi"; sleep 3; foto 13e-grandi; tocca "Piccole"; sleep 2
disposizione; adb shell run-as $P cat shared_prefs/home.xml | grep -q 'name="modo" value="3"' || { echo "::error::l'aspetto non si salva"; exit 1; }
adb shell input keyevent BACK; sleep 2; vedo "Cartella"
# il fumetto di un'app
premi "Contacts"; vedo "Informazioni app"; foto 14-fumetto; adb shell input keyevent BACK; sleep 1
adb shell input keyevent BACK; sleep 1; vedo "Cartella"
if adb logcat -d | grep -A8 "FATAL EXCEPTION" | grep -q $P; then adb logcat -d | grep -A20 "FATAL EXCEPTION"; exit 1; fi
# non predefinita: si apre come una normale app, «indietro» e il tasto Home devono portare fuori
altra=$(adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r' | grep / | grep -v $P | grep -vi fallback | head -1 | xargs)
adb shell cmd package set-home-activity "$altra"
adb shell input keyevent HOME; sleep 3
adb shell am force-stop $P; adb shell am start -n $P/.MainActivity; sleep 5; vedo "Cerca"
adb shell input keyevent BACK; sleep 3; leggi
grep -qF "⌕  Cerca" /tmp/u.xml && { echo "::error::«indietro» non chiude l'app (altra home: $altra)"; adb shell dumpsys activity activities | grep -iE "resumed|Hist #"; adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME; exit 1; }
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
