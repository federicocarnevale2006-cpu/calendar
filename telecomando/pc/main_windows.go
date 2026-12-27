//go:build windows

package main

import (
	"crypto/rand"
	"errors"
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strconv"
	"syscall"
	"time"
	"unsafe"

	"telecomando/qr"
)

var numeroBuild = "0" // lo scrive la compilazione

var (
	gdi32   = dll("gdi32.dll")
	shell32 = dll("shell32.dll")
	crypt32 = dll("crypt32.dll")
	k32     = dll("kernel32.dll")
	advapi  = dll("advapi32.dll")

	registerClass  = user32.NewProc("RegisterClassExW")
	createWindow   = user32.NewProc("CreateWindowExW")
	defWindowProc  = user32.NewProc("DefWindowProcW")
	showWindow     = user32.NewProc("ShowWindow")
	setForeground  = user32.NewProc("SetForegroundWindow")
	getMessage     = user32.NewProc("GetMessageW")
	translateMsg   = user32.NewProc("TranslateMessage")
	dispatchMsg    = user32.NewProc("DispatchMessageW")
	postQuit       = user32.NewProc("PostQuitMessage")
	postMessage    = user32.NewProc("PostMessageW")
	sendMessage    = user32.NewProc("SendMessageW")
	beginPaint     = user32.NewProc("BeginPaint")
	endPaint       = user32.NewProc("EndPaint")
	fillRect       = user32.NewProc("FillRect")
	invalidateRect = user32.NewProc("InvalidateRect")
	messageBox     = user32.NewProc("MessageBoxW")
	loadIcon       = user32.NewProc("LoadIconW")
	loadCursor     = user32.NewProc("LoadCursorW")
	createMenu     = user32.NewProc("CreatePopupMenu")
	appendMenu     = user32.NewProc("AppendMenuW")
	trackMenu      = user32.NewProc("TrackPopupMenu")
	destroyMenu    = user32.NewProc("DestroyMenu")
	cursorPos      = user32.NewProc("GetCursorPos")
	dpiAware       = user32.NewProc("SetProcessDPIAware")
	findWindow     = user32.NewProc("FindWindowW")
	createBrush    = gdi32.NewProc("CreateSolidBrush")
	deleteObject   = gdi32.NewProc("DeleteObject")
	trayNotify     = shell32.NewProc("Shell_NotifyIconW")
	protect        = crypt32.NewProc("CryptProtectData")
	unprotect      = crypt32.NewProc("CryptUnprotectData")
	localFree      = k32.NewProc("LocalFree")
	createMutex    = k32.NewProc("CreateMutexW")
	regSet         = advapi.NewProc("RegSetKeyValueW")
	regDelete      = advapi.NewProc("RegDeleteKeyValueW")
	regGet         = advapi.NewProc("RegGetValueW")
)

func u(s string) *uint16  { p, _ := syscall.UTF16PtrFromString(s); return p }
func up(s string) uintptr { return uintptr(unsafe.Pointer(u(s))) }

// ---- chiave di abbinamento, protetta con l'account di Windows (DPAPI) ----

type blob struct {
	n uint32
	p *byte
}

func dpapi(proc *syscall.LazyProc, in []byte) ([]byte, error) {
	if len(in) == 0 {
		return nil, errors.New("vuoto")
	}
	ib := blob{uint32(len(in)), &in[0]}
	var ob blob
	r, _, _ := proc.Call(uintptr(unsafe.Pointer(&ib)), 0, 0, 0, 0, 1, uintptr(unsafe.Pointer(&ob)))
	if r == 0 {
		return nil, errors.New("protezione non riuscita")
	}
	defer localFree.Call(uintptr(unsafe.Pointer(ob.p)))
	return append([]byte(nil), unsafe.Slice(ob.p, ob.n)...), nil
}

func fileChiave() string { return filepath.Join(os.Getenv("APPDATA"), "TelecomandoPC", "chiave.bin") }

func nuovaChiave() ([]byte, error) {
	k := make([]byte, 32)
	if _, err := rand.Read(k); err != nil {
		return nil, err
	}
	enc, err := dpapi(protect, k)
	if err != nil {
		return nil, err
	}
	if err := os.MkdirAll(filepath.Dir(fileChiave()), 0o700); err != nil {
		return nil, err
	}
	return k, os.WriteFile(fileChiave(), enc, 0o600)
}

func leggiChiave() ([]byte, error) {
	if b, err := os.ReadFile(fileChiave()); err == nil {
		if k, err := dpapi(unprotect, b); err == nil && len(k) == 32 {
			return k, nil
		}
	}
	return nuovaChiave()
}

// ---- avvio con Windows ----

const chiaveAvvio = `Software\Microsoft\Windows\CurrentVersion\Run`
const hkcu = uintptr(0x80000001)

func avvioAttivo() bool {
	r, _, _ := regGet.Call(hkcu, up(chiaveAvvio), up("TelecomandoPC"), 2, 0, 0, 0)
	return r == 0
}

func impostaAvvio(si bool) {
	if !si {
		regDelete.Call(hkcu, up(chiaveAvvio), up("TelecomandoPC"))
		return
	}
	exe, err := os.Executable()
	if err != nil {
		return
	}
	v, _ := syscall.UTF16FromString(`"` + exe + `" -nascosto`)
	regSet.Call(hkcu, up(chiaveAvvio), up("TelecomandoPC"), 1, uintptr(unsafe.Pointer(&v[0])), uintptr(len(v)*2))
}

// ---- finestra ----

type classe struct {
	dim, stile              uint32
	proc                    uintptr
	extraC, extraF          int32
	istanza, icona, cursore uintptr
	sfondo                  uintptr
	menu, nome              *uint16
	iconaPiccola            uintptr
}

type messaggio struct {
	finestra uintptr
	msg      uint32
	w, l     uintptr
	tempo    uint32
	x, y     int32
	_        uint32
}

type pittura struct {
	dc       uintptr
	cancella int32
	area     rettangolo
	riserva  [8]int32
	_        [8]byte
}

type rettangolo struct{ a, b, c, d int32 }

type vassoio struct {
	dim                 uint32
	finestra            uintptr
	id, flag, messaggio uint32
	icona               uintptr
	suggerimento        [128]uint16
	stato, maschera     uint32
	info                [256]uint16
	versione            uint32
	titoloInfo          [64]uint16
	flagInfo            uint32
	guid                [16]byte
	iconaGrande         uintptr
}

const (
	nomeClasse  = "TelecomandoPCFinestra"
	wmDistruggi = 0x0002
	wmDisegna   = 0x000F
	wmChiudi    = 0x0010
	wmComando   = 0x0111
	wmVassoio   = 0x8001
	wmMostra    = 0x8002
	idCodice    = 101
	idAvvio     = 102
	idAggiorna  = 103
	idApri      = 104
	idEsci      = 105
)

var (
	finestra uintptr
	codice   *qr.Code
	server   *Server
	chiave   = make(chan []byte, 1) // contiene sempre la chiave attuale
	casella  uintptr
)

func chiaveAttuale() []byte { k := <-chiave; chiave <- k; return k }

func rifaiCodice() {
	codice, _ = qr.Encode(testoAbbinamento(indirizziDiCasa(), porta, chiaveAttuale()), qr.M)
	invalidateRect.Call(finestra, 0, 1)
}

func avviso(testo string, flag uintptr) uintptr {
	r, _, _ := messageBox.Call(finestra, up(testo), up("Telecomando PC"), flag)
	return r
}

func disegna(h uintptr) {
	var p pittura
	dc, _, _ := beginPaint.Call(h, uintptr(unsafe.Pointer(&p)))
	defer endPaint.Call(h, uintptr(unsafe.Pointer(&p)))
	if codice == nil {
		return
	}
	bianco, _, _ := createBrush.Call(0xFFFFFF)
	nero, _, _ := createBrush.Call(0x1A0D0B)
	defer deleteObject.Call(bianco)
	defer deleteObject.Call(nero)
	lato := int32(360) / int32(codice.Size+8)
	tot := lato * int32(codice.Size+8)
	x0, y0 := (int32(440)-tot)/2, int32(20)
	r := rettangolo{x0, y0, x0 + tot, y0 + tot}
	fillRect.Call(dc, uintptr(unsafe.Pointer(&r)), bianco)
	for y := 0; y < codice.Size; y++ {
		for x := 0; x < codice.Size; x++ {
			if codice.Black(x, y) {
				px, py := x0+lato*int32(x+4), y0+lato*int32(y+4)
				q := rettangolo{px, py, px + lato, py + lato}
				fillRect.Call(dc, uintptr(unsafe.Pointer(&q)), nero)
			}
		}
	}
}

func icona() uintptr { i, _, _ := loadIcon.Call(0, 32512); return i }

func nelVassoio(azione uintptr) {
	v := vassoio{finestra: finestra, id: 1, flag: 1 | 2 | 4, messaggio: wmVassoio, icona: icona()}
	v.dim = uint32(unsafe.Sizeof(v))
	t, _ := syscall.UTF16FromString("Telecomando PC")
	copy(v.suggerimento[:], t)
	trayNotify.Call(azione, uintptr(unsafe.Pointer(&v)))
}

func mostra() {
	showWindow.Call(finestra, 9)
	setForeground.Call(finestra)
	rifaiCodice()
}

func comando(id uintptr) {
	switch id {
	case idCodice:
		if avviso("Creare un codice nuovo? Il telefono collegato dovrà inquadrarlo di nuovo.", 0x24) != 6 {
			return
		}
		k, err := nuovaChiave()
		if err != nil {
			avviso("Non riesco a salvare il codice nuovo.", 0x10)
			return
		}
		<-chiave
		chiave <- k
		server.ScollegaTutti()
		rifaiCodice()
	case idAvvio:
		r, _, _ := sendMessage.Call(casella, 0x00F0, 0, 0)
		impostaAvvio(r == 1)
	case idAggiorna:
		cercaAggiornamento(true)
	case idApri:
		mostra()
	case idEsci:
		nelVassoio(2)
		postQuit.Call(0)
	}
}

func finestraProc(h uintptr, msg uint32, w, l uintptr) uintptr {
	switch msg {
	case wmDisegna:
		disegna(h)
		return 0
	case wmChiudi: // la finestra si nasconde; il programma resta accanto all'orologio
		showWindow.Call(h, 0)
		return 0
	case wmDistruggi:
		postQuit.Call(0)
		return 0
	case wmComando:
		comando(w & 0xFFFF)
		return 0
	case wmMostra:
		mostra()
		return 0
	case wmVassoio:
		switch l & 0xFFFF {
		case 0x202: // clic sinistro
			mostra()
		case 0x205: // clic destro
			m, _, _ := createMenu.Call()
			appendMenu.Call(m, 0, idApri, up("Mostra il codice"))
			appendMenu.Call(m, 0, idEsci, up("Esci"))
			var p struct{ x, y int32 }
			cursorPos.Call(uintptr(unsafe.Pointer(&p)))
			setForeground.Call(h)
			trackMenu.Call(m, 0, uintptr(p.x), uintptr(p.y), 0, h, 0)
			destroyMenu.Call(m)
		}
		return 0
	}
	r, _, _ := defWindowProc.Call(h, uintptr(msg), w, l)
	return r
}

func pezzo(tipo, testo string, stile uintptr, x, y, w, h, id int) uintptr {
	r, _, _ := createWindow.Call(0, up(tipo), up(testo), 0x50000000|stile,
		uintptr(x), uintptr(y), uintptr(w), uintptr(h), finestra, uintptr(id), 0, 0)
	return r
}

// ---- aggiornamento ----

func scarica(indirizzo string, max int64) ([]byte, error) {
	c := &http.Client{Timeout: 3 * time.Minute, CheckRedirect: func(r *http.Request, via []*http.Request) error {
		if len(via) > 5 || !indirizzoConsentito(r.URL) {
			return errors.New("indirizzo non consentito")
		}
		return nil
	}}
	r, err := c.Get(indirizzo)
	if err != nil {
		return nil, err
	}
	defer r.Body.Close()
	if r.StatusCode != 200 {
		return nil, errors.New("risposta " + strconv.Itoa(r.StatusCode))
	}
	b, err := io.ReadAll(io.LimitReader(r.Body, max+1))
	if int64(len(b)) > max {
		return nil, errors.New("file troppo grande")
	}
	return b, err
}

var occupato = make(chan struct{}, 1)

func cercaAggiornamento(aMano bool) {
	select {
	case occupato <- struct{}{}:
	default:
		return
	}
	go func() {
		defer func() { <-occupato }()
		runtime.LockOSThread()
		defer runtime.UnlockOSThread()
		b, err := scarica(baseRelease+"telecomando-aggiornamento/telecomando.json", 2000)
		var v versione
		if err == nil {
			v, err = leggiVersione(b)
		}
		if err != nil {
			if aMano {
				avviso("Non riesco a controllare gli aggiornamenti.", 0x30)
			}
			return
		}
		mia, _ := strconv.Atoi(numeroBuild)
		if v.Build <= mia {
			if aMano {
				avviso("Hai già l'ultima versione (1.0."+numeroBuild+").", 0x40)
			}
			return
		}
		if avviso("C'è la versione 1.0."+strconv.Itoa(v.Build)+". Installarla adesso?", 0x40024) != 6 {
			return
		}
		if err := installa(v); err != nil {
			avviso("Aggiornamento non riuscito: "+err.Error(), 0x10)
		}
	}()
}

func installa(v versione) error {
	exe, err := os.Executable()
	if err != nil {
		return err
	}
	nuovo, err := scarica(baseRelease+"telecomando-1.0."+strconv.Itoa(v.Build)+"/TelecomandoPC.exe", 40<<20)
	if err != nil {
		return err
	}
	if err := controllaExe(chiavePubblica, v, nuovo); err != nil {
		return err
	}
	if err := os.WriteFile(exe+".nuovo", nuovo, 0o700); err != nil {
		return err
	}
	os.Remove(exe + ".vecchio")
	if err := os.Rename(exe, exe+".vecchio"); err != nil {
		return err
	}
	if err := os.Rename(exe+".nuovo", exe); err != nil {
		os.Rename(exe+".vecchio", exe)
		return err
	}
	if err := exec.Command(exe, "-dopo").Start(); err != nil {
		return err
	}
	nelVassoio(2)
	os.Exit(0)
	return nil
}

func main() {
	runtime.LockOSThread()
	dpiAware.Call()
	if len(os.Args) == 2 && os.Args[1] == "-prova" {
		os.Exit(prova())
	}
	nascosto, dopo := false, false
	for _, a := range os.Args[1:] {
		nascosto = nascosto || a == "-nascosto"
		dopo = dopo || a == "-dopo"
	}
	if dopo {
		time.Sleep(2 * time.Second)
	}
	_, _, errMutex := createMutex.Call(0, 0, up("Local\\TelecomandoPC"))
	if errMutex == syscall.ERROR_ALREADY_EXISTS { // e' gia' aperto: mostra quello
		if h, _, _ := findWindow.Call(up(nomeClasse), 0); h != 0 {
			postMessage.Call(h, wmMostra, 0, 0)
		}
		return
	}
	if exe, err := os.Executable(); err == nil {
		os.Remove(exe + ".vecchio") // la copia precedente del programma, dopo un aggiornamento
	}

	cur, _, _ := loadCursor.Call(0, 32512)
	c := classe{proc: syscall.NewCallback(finestraProc), cursore: cur, icona: icona(), sfondo: 16, nome: u(nomeClasse)}
	c.dim = uint32(unsafe.Sizeof(c))
	registerClass.Call(uintptr(unsafe.Pointer(&c)))
	finestra, _, _ = createWindow.Call(0, up(nomeClasse), up("Telecomando PC 1.0."+numeroBuild), 0x00CA0000,
		200, 120, 456, 560, 0, 0, 0, 0)

	k, err := leggiChiave()
	if err != nil {
		avviso("Non riesco a creare il codice di collegamento.", 0x10)
		return
	}
	chiave <- k
	server = NuovoServer(pcWindows{}, chiaveAttuale)
	l, err := net.Listen("tcp4", ":"+strconv.Itoa(porta))
	if err != nil {
		avviso("La porta "+strconv.Itoa(porta)+" è già usata da un altro programma.", 0x10)
		return
	}
	go server.Servi(l)

	pezzo("STATIC", "Inquadra il codice con l'app sul telefono. Non fotografarlo e non mostrarlo ad altri.", 1, 20, 392, 400, 40, 0)
	pezzo("BUTTON", "Codice nuovo", 0, 20, 440, 195, 32, idCodice)
	pezzo("BUTTON", "Cerca aggiornamenti", 0, 225, 440, 195, 32, idAggiorna)
	casella = pezzo("BUTTON", "Avvia insieme a Windows", 3, 20, 484, 300, 24, idAvvio)
	if avvioAttivo() {
		sendMessage.Call(casella, 0x00F1, 1, 0)
	}
	nelVassoio(0)
	if !nascosto {
		mostra()
	}
	cercaAggiornamento(false)

	var m messaggio
	for {
		r, _, _ := getMessage.Call(uintptr(unsafe.Pointer(&m)), 0, 0, 0)
		if int32(r) <= 0 {
			return
		}
		translateMsg.Call(uintptr(unsafe.Pointer(&m)))
		dispatchMsg.Call(uintptr(unsafe.Pointer(&m)))
	}
}
