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
# l'avviso «togli la notifica» è già visto, così le schede restano dove lo script le cerca
adb shell "run-as $P sh -c 'mkdir -p shared_prefs && cat > shared_prefs/app.xml'" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name="avviso_notifica" value="true" /></map>
XML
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
# il testo deve essere sullo schermo, altrimenti la prova fallisce
vedo() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null
  adb exec-out cat /sdcard/u.xml | grep -qF "$1" || { echo "::error::non vedo «$1»"; foto errore; adb exec-out cat /sdcard/u.xml | grep -o 'text="[^"]\+"'; exit 1; }
}
indietro() { adb shell input keyevent BACK; sleep 1; }
# accessibilità accesa, per provare «apri un'app»
adb shell settings put secure enabled_accessibility_services $P/$P.Accesso
adb shell settings put secure accessibility_enabled 1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell am start -W -n $P/.MainActivity; foto 1-casa

# prova vera 5: foto e registrazione con il riquadro visibile; l'AI senza chiave non manda niente
adb shell pm grant $P android.permission.CAMERA
adb shell pm grant $P android.permission.RECORD_AUDIO
tocca "Foto e audio"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 2; foto 10-scatto; sleep 15
adb shell ls /sdcard/Pictures/Scorciatoie | grep -q jpg || { echo "manca: la foto"; exit 1; }
adb shell ls /sdcard/Music/Scorciatoie | grep -q m4a || { echo "manca: la registrazione"; exit 1; }
indietro; sleep 1; tocca "Diario"; sleep 2; vedo "manca la chiave"
tocca "Casa"; sleep 1

# prova vera 3: finestra di domanda, variabile, e tocco di una scritta sullo schermo
tocca "Prova domanda"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 3; foto 9-domanda
tocca "verde"; sleep 1; indietro; sleep 8
vedo "Tocca, poi ritocca"     # l'ha toccato l'automazione, non lo script
tocca "Diario"; sleep 2; vedo "scelto verde"

# prova vera 4: SMS in arrivo (finto, dell'emulatore)
adb emu sms send 3330000000 apri il cancello >/dev/null; sleep 6
tocca "Casa"; sleep 1; tocca "Diario"; sleep 2
vedo "sms arrivato: apri il cancello"
tocca "Casa"; sleep 1

# prova vera 1: variabili, ripeti e se/altrimenti, col tasto «Prova adesso»
tocca "Prova logica"; foto 2-modifica
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 3; indietro
tocca "Diario"; sleep 2; foto 3-diario
vedo "logica ok 3"

# prova vera 2: aprendo le Impostazioni del telefono l'automazione deve partire
adb shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 4
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 2
tocca "Casa"; sleep 1; tocca "Diario"; sleep 2
vedo "app vista"

tocca "Casa"; sleep 1
tocca "Cuffie"; sleep 1; tocca "Collegato"; sleep 1
tocca "Imposta il volume: musica, 75%"; foto 4-menu-riga
indietro; tocca "Aggiungi a Fai"; sleep 1; tocca "Applicazioni"; foto 5-categorie
indietro; indietro; indietro
tocca "Nuova scorciatoia"; sleep 1; tocca "Da zero"; sleep 2; foto 6-nuova
tocca "Aggiungi a Quando"; foto 7-eventi
indietro; indietro
tocca "Impostazioni"; sleep 1; tocca "Variabili"; foto 8-variabili
# seconda tornata: altre automazioni inventate, app riavviata
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati2.json
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 5
# prova vera 6: testi, elenchi, calcoli, JSON, interrompi, «una basta» e «non»
tocca "Prova testi"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 3; indietro; sleep 1
# prova vera 7: chiamata persa (finta) e localizzazione spenta
adb emu gsm call 3330000000 >/dev/null; sleep 5; adb emu gsm cancel 3330000000 >/dev/null; sleep 5
adb shell cmd location set-location-enabled false; sleep 4; adb shell cmd location set-location-enabled true; sleep 2
tocca "Diario"; sleep 2; foto 11-nuove
vedo "testi CIAO 5 json"
vedo "gps spento visto"
vedo "chiamata persa vista"
tocca "Casa"; sleep 1

# prova vera 8: video, cronometro, cifratura e «un'automazione finisce»
tocca "Casa"; sleep 1; tocca "Prova video"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 14
adb shell ls /sdcard/Movies/Scorciatoie | grep -q mp4 || { echo "manca: il video"; exit 1; }
indietro; sleep 1; tocca "Diario"; sleep 2; foto 12-video
vedo "video fatto segreto"
vedo "fine vista"
# prova vera 9: QR creato e riletto, JavaScript, SMS uscito, comando dalla rete e da un'app
adb shell pm grant $P android.permission.READ_MEDIA_IMAGES
adb shell pm grant $P android.permission.READ_SMS
adb shell am force-stop $P
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 4
tocca "Prova codici"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 14
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 2; indietro; sleep 1
adb forward tcp:8723 tcp:8723
curl -s -m 5 "http://127.0.0.1:8723/aaaaaaaaaaaaaaaaaaaaaaaa?v=ciao" || true; sleep 2
curl -s -m 5 "http://127.0.0.1:8723/cccccccccccccccccccccccc?v=ladro" || true; sleep 2
adb shell am broadcast -a $P.ESTERNO -p $P --es codice bbbbbbbbbbbbbbbbbbbbbbbb --es testo salve >/dev/null; sleep 4
tocca "Diario"; sleep 2; foto 13-codici
vedo "codici ABC-QR"
vedo "uscito prova inviata"
vedo "dalla rete ciao"
vedo "da un'app salve"
if adb shell uiautomator dump /sdcard/v.xml >/dev/null && adb exec-out cat /sdcard/v.xml | grep -q "ladro"; then echo "::error::un codice sbagliato è passato"; exit 1; fi
# terza tornata: testo letto da un'immagine, e Shizuku vero (app ufficiale, impronta controllata; solo sul telefono finto)
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati3.json
sleep 2; adb push prove/testo.png /sdcard/Pictures/testo.png >/dev/null
adb shell content call --uri content://media --method scan_file --arg /storage/emulated/0/Pictures/testo.png; sleep 5
curl -sSfL --retry 3 -o /tmp/shizuku.apk https://github.com/RikkaApps/Shizuku/releases/download/v13.6.0/shizuku-v13.6.0.r1086.2650830c-release.apk
echo "6e273ab0e991c4e79bc8b1bbb9b9dd739ccac1a8712a541a214078886b7b790f  /tmp/shizuku.apk" | sha256sum -c
adb install /tmp/shizuku.apk
adb shell am start -W -n moe.shizuku.privileged.api/moe.shizuku.manager.MainActivity >/dev/null || true; sleep 5
S=$(adb shell pm path moe.shizuku.privileged.api | head -1 | sed 's/^package://' | tr -d '\r')
timeout 60 adb shell "${S%/base.apk}/lib/x86_64/libshizuku.so"; sleep 5
adb shell am force-stop $P
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 5
tocca "Prova lettura"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 15; indietro; sleep 1
tocca "Diario"; sleep 2; foto 14-lettura
vedo "telefono"
vedo "12345"
tocca "Casa"; sleep 1
tocca "Tocca per sistemare"; sleep 2; foto 15-permessi
tocca "Shizuku"; sleep 4; foto 16-consenso
tocca "Allow all the time"; sleep 3; indietro; sleep 1
tocca "Prova shizuku"; sleep 1
adb shell input swipe 500 1900 500 300 300; sleep 1; adb shell input swipe 500 1900 500 300 300; sleep 2
tocca "Prova adesso"; sleep 20; indietro; sleep 1
tocca "Diario"; sleep 2; foto 17-shizuku
vedo "shell uid=2000"
vedo "wifi spento"
[ "$(adb shell settings get global wifi_on | tr -d '\r')" = 0 ] || { echo "::error::il Wi-Fi non si è spento"; exit 1; }
# quarta tornata: gli eventi della categoria «Applicazioni»
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati4.json
adb shell settings put secure enabled_accessibility_services $P/$P.Accesso
adb shell settings put secure accessibility_enabled 1
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 6
adb shell dumpsys shortcut | grep -q "lunga_q13" || { echo "::error::manca la scorciatoia sull'icona"; exit 1; }
adb shell am start -W -a android.settings.SETTINGS >/dev/null; sleep 5
tocca "Network & internet"; sleep 3; adb shell input keyevent HOME; sleep 2
adb shell mkdir -p /sdcard/Pictures/Screenshots
adb push prove/testo.png /sdcard/Pictures/Screenshots/cattura.png >/dev/null
adb shell content call --uri content://media --method scan_file --arg /storage/emulated/0/Pictures/Screenshots/cattura.png >/dev/null; sleep 10
ID=$(adb shell content query --uri content://media/external/images/media --projection _id:_display_name | grep "testo.png" | head -1 | sed 's/.*_id=\([0-9]*\),.*/\1/')
adb shell "am start -a android.intent.action.SEND -t image/png --eu android.intent.extra.STREAM content://media/external/images/media/$ID -n $P/'.FileRicevuto\$Condividi'" >/dev/null; sleep 3
adb shell "am start -a android.intent.action.VIEW -t image/png -d content://media/external/images/media/$ID -n $P/.FileRicevuto" >/dev/null; sleep 3
adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT https://example.com/a -n $P/.TestoCondiviso >/dev/null; sleep 3
adb shell am broadcast -a com.spotify.music.metadatachanged --es artist Prova --es track Brano >/dev/null; sleep 3
adb shell pm disable-user --user 0 com.google.android.deskclock >/dev/null; sleep 3; adb shell pm enable com.google.android.deskclock >/dev/null; sleep 3
adb shell pkill -f shizuku_server; sleep 4
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
adb shell settings put secure enabled_accessibility_services none; sleep 5
tocca "Diario"; sleep 2; foto 19-applicazioni
for v in v-schermata v-clic v-testo v-screenshot "v-condiviso testo.png" "v-aperto testo.png" v-link "v-brano Prova - Brano" v-disattivata v-riattivata v-shizukuoff v-accessooff; do vedo "$v"; done

# quinta tornata: Wi-Fi, rotazione, tastiera, lettura dello schermo, automazione spenta da un'altra
adb shell am force-stop $P
adb shell svc wifi enable; sleep 5
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati5.json
adb shell settings put secure enabled_accessibility_services $P/$P.Accesso
adb shell settings put secure accessibility_enabled 1
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 6
adb shell svc wifi disable; sleep 6
adb shell svc wifi enable; sleep 6
# spenta e riaccesa qui: il telefono finto la rimette da solo
adb shell settings put system accelerometer_rotation 0; sleep 4
# la scorciatoia di un'altra app (qui le impostazioni della data) deve essersi aperta
adb shell dumpsys activity activities | grep -m3 -i resumedactivity | grep -q com.android.settings || { echo "::error::la scorciatoia non si è aperta"; exit 1; }
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
adb shell settings put system accelerometer_rotation 1; sleep 4
tocca "Nuova scorciatoia"; sleep 1; tocca "Da zero"; sleep 2; tocca "Nome"; sleep 6
indietro; indietro; adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
tocca "Diario"; sleep 2; foto 20-primo-gruppo
for v in "g-wifioff Nessun impegno" g-spenta g-wifion g-rotazione g-tastiera g-secondo g-voce-uno g-voce-due "g-ping-sì"; do vedo "$v"; done
adb shell settings put secure enabled_accessibility_services none; sleep 2

# file nuovo in una cartella. Il selettore cambia da un telefono all'altro: se non lo trovo avviso soltanto
cat > /tmp/cartella.json <<'J'
{"automazioni":[{"id":"c1","nome":"Prova cartella","attiva":true,"quando":[{"tipo":"FILE_NUOVO","p":{"cartella":"","contiene":""}}],"se":[],"fai":[{"tipo":"REGISTRO","p":{"testo":"g-file {testo}"}}]}]}
J
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < /tmp/cartella.json
adb shell mkdir -p /sdcard/Documents/prova
adb shell settings put secure enabled_accessibility_services $P/$P.Accesso
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 5
tocca_con() {
  adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb exec-out cat /sdcard/u.xml > /tmp/u.xml
  xy=$(python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as E
for n in E.parse('/tmp/u.xml').iter('node'):
    if sys.argv[1].lower() in ((n.get('text') or '') + ' ' + (n.get('content-desc') or '')).lower():
        a = list(map(int, re.findall(r'\d+', n.get('bounds'))))
        print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2); break
else: sys.exit('non trovo ' + sys.argv[1])
PY
) || { adb exec-out cat /sdcard/u.xml | grep -o 'text="[^"]\+"\|content-desc="[^"]\+"' | tr '\n' ' '; echo; return 1; }
  adb shell input tap $xy; sleep 2
}
if tocca_con "Prova cartella" && tocca_con "File nuovo" && tocca_con "Modifica" && { foto 21-selettore; tocca_con "Documents" || { tocca_con "Show roots" && tocca_con "Android SDK" && tocca_con "Documents"; }; } \
   && { tocca_con "prova" || true; } && tocca_con "Use this folder" && tocca "ALLOW"; then
  sleep 2; foto 22-cartella
  tocca "Fatto"; sleep 2     # la domanda «Nel nome», lasciata vuota
  tocca "Salva"; sleep 2
  sleep 45; adb shell "echo ciao > /sdcard/Documents/prova/nuovo.txt"; sleep 100
  adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
  tocca "Diario"; sleep 2; foto 23-file
  vedo "g-file nuovo.txt"
else
  echo "::warning::selettore delle cartelle diverso: «file nuovo» non provato"
fi
adb shell settings put secure enabled_accessibility_services none
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3

# trascrizione sul telefono: file della lingua controllato, un audio di esempio (in inglese) e Whisper vero
curl -sSfL --retry 3 -o /tmp/lingua.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin
echo "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898  /tmp/lingua.bin" | sha256sum -c
adb shell am force-stop $P
adb push /tmp/lingua.bin /data/local/tmp/lingua.bin >/dev/null
adb push whisper.cpp/samples/jfk.wav /data/local/tmp/audio.wav >/dev/null
adb shell "run-as $P sh -c 'mkdir -p files/modelli cache && cp /data/local/tmp/lingua.bin files/modelli/ggml-base-q5_1.bin && cp /data/local/tmp/audio.wav cache/ricevuto'"
cat > /tmp/voce.json <<'J'
{"automazioni":[{"id":"v1","nome":"Prova voce","attiva":true,"quando":[{"tipo":"WIFIRADIO_OFF","p":{}}],"se":[],"fai":[{"tipo":"TRASCRIVI","p":{"da":"il file condiviso o aperto","lingua":"inglese","uscita":"nella lingua parlata","modello":"veloce (60 MB)","anche":"copialo negli appunti","nome":"voce"}},{"tipo":"REGISTRO","p":{"testo":"g-voce {v:voce}"}}]}]}
J
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < /tmp/voce.json
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 6
adb shell svc wifi disable; sleep 60; adb shell svc wifi enable; sleep 5
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
tocca "Diario"; sleep 2; foto 24-voce
vedo "fellow Americans"

# traduzione sul telefono: i file veri (controllati) e una frase per direzione
base=https://huggingface.co/Xenova
adb shell am force-stop $P
python3 - <<'PY' > /tmp/file.txt
import re
for url, n, h in re.findall(r'"(https://huggingface.co/Xenova/[^"]+)", (\d+)L, "([0-9a-f]{64})"', open('app/src/main/java/app/trofeo/scorciatoie/Lingue.java').read()):
    coppia = url.split('opus-mt-')[1][:5]
    print(url, h, coppia + {'encoder_model_quantized.onnx': '-legge.onnx', 'decoder_model_quantized.onnx': '-scrive.onnx', 'source.spm': '.spm', 'vocab.json': '.json'}[url.rsplit('/', 1)[1]])
PY
[ "$(wc -l < /tmp/file.txt)" = 8 ] || { echo "::error::elenco dei file di traduzione"; exit 1; }
while read -r url h nome; do
  curl -sSfL --retry 3 -o "/tmp/$nome" "$url"; echo "$h  /tmp/$nome" | sha256sum -c
  adb push "/tmp/$nome" "/data/local/tmp/$nome" >/dev/null
  adb shell "run-as $P sh -c 'mkdir -p files/modelli && cp /data/local/tmp/$nome files/modelli/$nome'" </dev/null     # senza, adb si mangia l'elenco
  adb shell rm /data/local/tmp/$nome </dev/null; rm "/tmp/$nome"
done < /tmp/file.txt
cat > /tmp/traduci.json <<'J'
{"automazioni":[{"id":"t1","nome":"Prova lingue","attiva":true,"quando":[{"tipo":"WIFIRADIO_OFF","p":{}}],"se":[],"fai":[
{"tipo":"TRADUCI","p":{"testo":"Ciao, domani non posso venire alla riunione. Ci sentiamo la settimana prossima?","verso":"italiano → inglese","anche":"tienilo solo nella variabile","nome":"en"}},
{"tipo":"TRADUCI","p":{"testo":"Hello, I will be ten minutes late. Please start without me.","verso":"inglese → italiano","anche":"copialo negli appunti","nome":"it"}},
{"tipo":"REGISTRO","p":{"testo":"g-en {v:en}"}},{"tipo":"REGISTRO","p":{"testo":"g-it {v:it}"}}]}]}
J
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < /tmp/traduci.json
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 6
adb shell svc wifi disable; sleep 60; adb shell svc wifi enable; sleep 5
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
tocca "Diario"; sleep 2; foto 25-traduzione
vedo "meeting tomorrow"
vedo "minuti"
adb exec-out cat /sdcard/u.xml | grep -o 'text="[^"]*g-[^"]*"'

# terzo gruppo: pulsanti di notifica, testo toccato, impostazione cambiata, cronometro
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati7.json
adb shell appops set $P WRITE_SETTINGS allow
adb shell settings put system screen_off_timeout 60000
adb shell settings put secure enabled_accessibility_services $P/$P.Accesso
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 6
adb shell svc wifi disable; sleep 8
foto 26-veli
# il riquadro sopra lo schermo non compare nell'elenco degli elementi: si tocca dov'è, in alto al centro, stando sulla home
adb shell input keyevent HOME; sleep 2
dpi=$(adb shell wm density | grep -o '[0-9]*' | tail -1); larga=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f1)
for dp in 80 95 110 125; do adb shell input tap $((larga / 2)) $((dp * dpi / 160)); sleep 1; done
adb shell cmd statusbar expand-notifications; sleep 3; foto 27-pulsanti
# i pulsanti si vedono solo con la notifica aperta: prima si apre il gruppo di Scorciatoie, poi la notifica
premuto=
for giro in 1 2 3 4; do
  if tocca "Vai" || tocca "VAI"; then premuto=1; break; fi
  adb exec-out cat /sdcard/u.xml > /tmp/u.xml
  xy=$(python3 - <<'PY'
import re, xml.etree.ElementTree as E
nodi = list(E.parse('/tmp/u.xml').iter('node'))
def freccia(dopo):
    vista = False
    for n in nodi:
        if n.get('text') == dopo: vista = True
        elif vista and n.get('text') in ('Silent', 'Android System'): return None
        if vista and n.get('content-desc') == 'Expand':
            a = list(map(int, re.findall(r'\d+', n.get('bounds'))))
            return (a[0] + a[2]) // 2, (a[1] + a[3]) // 2
p = freccia('Scegli') or freccia('Scorciatoie')
if p: print(*p)
PY
)
  [ -n "$xy" ] && adb shell input tap $xy; sleep 2
done
[ -n "$premuto" ] || adb exec-out cat /sdcard/u.xml | grep -o 'text="[^"]\+"\|content-desc="[^"]\+"' | tr '\n' ' '
sleep 2
adb shell cmd statusbar collapse; sleep 2
adb shell settings put system screen_off_timeout 120000; sleep 20
adb shell svc wifi enable; sleep 4
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
tocca "Diario"; sleep 2; foto 28-terzo-gruppo
for v in g-fatto g-pulsante g-toccato "g-impostazione 120000" g-crono g-solo; do vedo "$v"; done
if adb exec-out cat /sdcard/u.xml | grep -qF "✖"; then adb exec-out cat /sdcard/u.xml | grep -o 'text="[^"]*✖[^"]*"'; echo "::error::un'azione è fallita"; exit 1; fi
adb shell settings put system screen_off_timeout 600000
adb shell settings put secure enabled_accessibility_services none

# ultimo gruppo
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati8.json
adb shell settings put secure enabled_accessibility_services none; sleep 2
adb shell settings put secure enabled_accessibility_services $P/$P.Accesso
adb emu sensor set pressure 1000
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 6
adb emu sensor set pressure 1090; sleep 3
adb shell svc wifi disable; sleep 4; foto 29-conferma
tocca "Sì, cancella" || adb exec-out cat /sdcard/u.xml | grep -o 'text="[^"]\+"' | tr '\n' ' '
sleep 25
adb shell svc wifi enable; sleep 3
adb shell am start -W -a android.intent.action.ASSIST -n $P/.Assistente >/dev/null || true; sleep 5; foto 30-grafico
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
tocca "Diario" || { indietro; tocca "Diario"; }; sleep 2; foto 31-ultimo-gruppo
for v in g-giri-3 "g-colore-#" g-schermata-ok "g-rumore-ok" g-cancellata g-pressione g-assistente; do vedo "$v"; done
adb shell settings put secure enabled_accessibility_services none

# comandi da internet (con un segreto a caso, nel vero servizio: solo testo inventato), codice Java, appunti, bolla, schermata
adb shell am force-stop $P
SEGRETO=$(openssl rand -hex 24)
CANALE=$(printf %s "$SEGRETO" | sha256sum | cut -d' ' -f1)
sed "s/@SEGRETO@/$SEGRETO/" prove/dati9.json | adb shell "run-as $P sh -c 'cat > files/automazioni.json'"
adb shell "run-as $P sh -c 'mkdir -p shared_prefs && cat > shared_prefs/scene.xml'" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name="tutte">[{"id":"sc1","nome":"Prova","pezzi":[{"tipo":"titolo","p":{"testo":"La mia schermata"}},{"tipo":"pulsante","p":{"testo":"Premi qui","azione":"v6","azione_nome":"V6","chiudi":"no"}},{"tipo":"campo","p":{"testo":"Scrivi qualcosa","var":"c"}},{"tipo":"interruttore","p":{"testo":"Acceso","var":"i"}},{"tipo":"cursore","p":{"testo":"Quanto","var":"q"}}]}]</string></map>
XML
adb shell cmd notification allow_listener $P/$P.Notifiche
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 5
curl -sS --max-time 20 -X POST https://ittsmkvywqnoqyugfckh.supabase.co/rest/v1/rpc/sc_comando_invia \
  -H "apikey: $(grep -o 'CHIAVE = "[^"]*"' app/src/main/java/app/trofeo/scorciatoie/Internet.java | cut -d'"' -f2)" \
  -H "Content-Type: application/json" -d "{\"p_codice\":\"$CANALE\",\"p_testo\":\"ciao\"}"; echo
adb shell input keyevent HOME; sleep 1
adb shell svc wifi disable; sleep 9; foto 32-bolla
adb shell input tap 126 600; sleep 1; adb shell input tap 126 560
sleep 12; foto 33-mia-schermata
tocca "Premi qui" || true; sleep 2
adb shell svc wifi enable; sleep 55
indietro
adb forward tcp:8723 tcp:8723
curl -sS --max-time 10 http://127.0.0.1:8723/0123456789abcdef01234567 | tee /tmp/web.txt; echo
grep -q g-web /tmp/web.txt || { echo "::error::la risposta al comando di rete non arriva"; exit 1; }
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3
tocca "Diario" || { indietro; tocca "Diario"; }; sleep 2; foto 34-diario
for v in g-simp-ferma "g-java-42-ok" "manca la posta" g-appunti-parola-copiata g-bolla g-pulsante g-internet-ciao g-rete; do vedo "$v"; done
if adb exec-out cat /sdcard/u.xml | grep -qF "g-simp-suona"; then echo "::error::la condizione sulla musica di una app è sbagliata"; exit 1; fi

# la pausa va solo all'app della condizione (lettore finto), e la ripresa riparte da quella
adb shell am force-stop $P
adb shell "run-as $P sh -c 'cat > files/automazioni.json'" < prove/dati10.json
adb shell svc wifi enable; sleep 3
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 5
adb shell am start -n $P/.LettoreFinto >/dev/null; sleep 3
adb shell svc wifi disable; sleep 6
adb shell svc wifi enable; sleep 6
tocca "Diario" || { indietro; tocca "Diario"; }; sleep 2; foto 35-musica
for v in "lettore-pausa" "lettore-play" "pausa solo a Scorciatoie" "riprendi solo a Scorciatoie"; do vedo "$v"; done

# popup dell'aggiornamento: app vecchia, senza rete all'apertura, e poi la rete torna mentre si è in un'altra schermata
adb shell am force-stop $P
adb install -r -d -g "$RUNNER_TEMP/vecchia.apk" >/dev/null
adb shell svc wifi disable; adb shell svc data disable; sleep 3
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 4
tocca "Diario"; sleep 2
adb shell svc wifi enable; adb shell svc data enable; sleep 50
foto 18-popup
vedo "Nuova versione"
vedo "Aggiorna"
# «Più tardi», si esce e si rientra: deve ripresentarsi
tocca "Più tardi"; sleep 1
adb shell input keyevent HOME; sleep 65
adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 5
vedo "Nuova versione"
if adb logcat -d -b crash | grep -q "$P"; then adb logcat -d -b crash; echo "::error::L'app si è chiusa per un errore"; exit 1; fi
adb shell pidof $P >/dev/null || { echo "::error::L'app non è più aperta"; exit 1; }
echo "Schermate fatte"
