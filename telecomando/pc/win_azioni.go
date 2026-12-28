//go:build windows

package main

import (
	"math"
	"os/exec"
	"path/filepath"
	"runtime"
	"syscall"
	"unicode/utf16"
	"unsafe"
)

// Le DLL si caricano solo dalla cartella di sistema (niente file messi accanto all'exe).
func dll(nome string) *syscall.LazyDLL { return syscall.NewLazyDLL(filepath.Join(sistema(), nome)) }

func sistema() string {
	// kernel32 e' gia' caricata da Windows ed e' tra le «DLL note»
	buf := make([]uint16, 300)
	p := syscall.NewLazyDLL("kernel32.dll").NewProc("GetSystemDirectoryW")
	n, _, _ := p.Call(uintptr(unsafe.Pointer(&buf[0])), uintptr(len(buf)))
	return syscall.UTF16ToString(buf[:n])
}

var (
	user32   = dll("user32.dll")
	powrprof = dll("powrprof.dll")
	ole32    = dll("ole32.dll")

	sendInput           = user32.NewProc("SendInput")
	getCursorPos        = user32.NewProc("GetCursorPos")
	getSystemMetrics    = user32.NewProc("GetSystemMetrics")
	dpiFilo             = user32.NewProc("SetThreadDpiAwarenessContext")
	lockWorkStation     = user32.NewProc("LockWorkStation")
	getForegroundWindow = user32.NewProc("GetForegroundWindow")
	getWindowText       = user32.NewProc("GetWindowTextW")
	setSuspendState     = powrprof.NewProc("SetSuspendState")
	coInitializeEx      = ole32.NewProc("CoInitializeEx")
	coUninitialize      = ole32.NewProc("CoUninitialize")
	coCreateInstance    = ole32.NewProc("CoCreateInstance")
)

// INPUT di Windows a 64 bit: 40 byte.
type ingressoMouse struct {
	tipo   uint32
	_      uint32
	dx, dy int32
	dati   uint32
	flag   uint32
	tempo  uint32
	_      uint32
	extra  uintptr
}

type ingressoTasto struct {
	tipo  uint32
	_     uint32
	vk    uint16
	scan  uint16
	flag  uint32
	tempo uint32
	_     uint32
	extra uintptr
	_     [8]byte
}

func manda(p unsafe.Pointer) { sendInput.Call(1, uintptr(p), 40) }

func mouse(flag uint32, dx, dy int32, dati uint32) {
	in := ingressoMouse{tipo: 0, dx: dx, dy: dy, flag: flag, dati: dati}
	manda(unsafe.Pointer(&in))
}

func tastiera(vk, scan uint16, flag uint32) {
	in := ingressoTasto{tipo: 1, vk: vk, scan: scan, flag: flag}
	manda(unsafe.Pointer(&in))
}

const su, unicodeTasto, esteso = 2, 4, 1

func premi(vk uint16, flag uint32) { tastiera(vk, 0, flag); tastiera(vk, 0, flag|su) }

type pcWindows struct{}

func (pcWindows) Tasto(n string) {
	switch n {
	case "playpausa":
		premi(0xB3, esteso)
	case "indietro":
		premi(0x25, esteso)
	case "avanti":
		premi(0x27, esteso)
	case "muto":
		premi(0xAD, esteso)
	case "schermo":
		premi(0x46, 0) // F
	case "chiudi": // Alt+F4
		tastiera(0x12, 0, 0)
		premi(0x73, 0)
		tastiera(0x12, 0, su)
	case "invio":
		premi(0x0D, 0)
	case "cancella":
		premi(0x08, 0)
	case "esc":
		premi(0x1B, 0)
	}
}

func (pcWindows) Mouse(dx, dy int) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	// coordinate in pixel veri anche con schermi ingranditi diversamente (solo per questo filo)
	if dpiFilo.Find() == nil {
		if prima, _, _ := dpiFilo.Call(^uintptr(3)); prima != 0 { // -4: per ogni schermo
			defer dpiFilo.Call(prima)
		}
	}
	var p struct{ x, y int32 }
	if r, _, _ := getCursorPos.Call(uintptr(unsafe.Pointer(&p))); r == 0 {
		return
	}
	misura := func(i uintptr) int { v, _, _ := getSystemMetrics.Call(i); return int(int32(v)) }
	a := Area{misura(76), misura(77), misura(78), misura(79)} // tutti gli schermi
	if a.W <= 0 || a.H <= 0 {
		return
	}
	nx, ny := assoluto(a, int(p.x), int(p.y), dx, dy)
	mouse(0x0001|0x8000|0x4000, nx, ny, 0) // sposta, posizione assoluta, su tutti gli schermi
}

func (pcWindows) Clic(destro bool) {
	if destro {
		mouse(0x0008, 0, 0, 0)
		mouse(0x0010, 0, 0, 0)
		return
	}
	mouse(0x0002, 0, 0, 0)
	mouse(0x0004, 0, 0, 0)
}

func (pcWindows) Scorri(n int) { mouse(0x0800, 0, 0, uint32(int32(n*120))) }

func (pcWindows) Testo(s string) {
	for _, u := range utf16.Encode([]rune(s)) {
		tastiera(0, u, unicodeTasto)
		tastiera(0, u, unicodeTasto|su)
	}
}

func spegnimento(arg string) {
	exec.Command(filepath.Join(sistema(), "shutdown.exe"), arg, "/t", "0").Start()
}

func (pcWindows) Spegni()   { spegnimento("/s") }
func (pcWindows) Riavvia()  { spegnimento("/r") }
func (pcWindows) Sospendi() { setSuspendState.Call(0, 0, 0) }
func (pcWindows) Blocca()   { lockWorkStation.Call() }

// ---- volume (Core Audio) ----

type guid struct {
	a    uint32
	b, c uint16
	d    [8]byte
}

var (
	clsidEnum   = guid{0xBCDE0395, 0xE52F, 0x467C, [8]byte{0x8E, 0x3D, 0xC4, 0x57, 0x92, 0x91, 0x69, 0x2E}}
	iidEnum     = guid{0xA95664D2, 0x9614, 0x4F35, [8]byte{0xA7, 0x46, 0xDE, 0x8D, 0xB6, 0x36, 0x17, 0xE6}}
	iidEndpoint = guid{0x5CDF2C82, 0x841E, 0x4546, [8]byte{0x97, 0x22, 0x0C, 0xF7, 0x40, 0x78, 0x22, 0x9A}}
)

type oggetto struct{ tabella *[24]uintptr }

func (o *oggetto) chiama(i int, a ...uintptr) uintptr {
	r, _, _ := syscall.SyscallN(o.tabella[i], append([]uintptr{uintptr(unsafe.Pointer(o))}, a...)...)
	return r
}

// conVolume apre il volume delle casse predefinite, esegue f e richiude tutto.
func conVolume(f func(v *oggetto)) {
	runtime.LockOSThread()
	defer runtime.UnlockOSThread()
	if r, _, _ := coInitializeEx.Call(0, 0); int32(r) >= 0 {
		defer coUninitialize.Call()
	}
	var enum, dev, vol *oggetto
	r, _, _ := coCreateInstance.Call(uintptr(unsafe.Pointer(&clsidEnum)), 0, 23, uintptr(unsafe.Pointer(&iidEnum)), uintptr(unsafe.Pointer(&enum)))
	if int32(r) < 0 || enum == nil {
		return
	}
	defer enum.chiama(2)
	if int32(enum.chiama(4, 0, 1, uintptr(unsafe.Pointer(&dev)))) < 0 || dev == nil {
		return
	}
	defer dev.chiama(2)
	if int32(dev.chiama(3, uintptr(unsafe.Pointer(&iidEndpoint)), 23, 0, uintptr(unsafe.Pointer(&vol)))) < 0 || vol == nil {
		return
	}
	defer vol.chiama(2)
	f(vol)
}

func (pcWindows) Volume(p int) {
	conVolume(func(v *oggetto) {
		v.chiama(7, uintptr(math.Float32bits(float32(p)/100)), 0)
		v.chiama(14, 0, 0)
	})
}

func (pcWindows) Stato() (int, bool, string) {
	var livello float32
	var muto int32
	conVolume(func(v *oggetto) {
		v.chiama(9, uintptr(unsafe.Pointer(&livello)))
		v.chiama(15, uintptr(unsafe.Pointer(&muto)))
	})
	buf := make([]uint16, 200)
	h, _, _ := getForegroundWindow.Call()
	n, _, _ := getWindowText.Call(h, uintptr(unsafe.Pointer(&buf[0])), uintptr(len(buf)))
	return int(livello*100 + 0.5), muto != 0, syscall.UTF16ToString(buf[:n])
}
