//go:build windows

package main

import (
	"bytes"
	"fmt"
	"os"
	"strings"
	"time"
	"unsafe"

	"telecomando/qr"
)

// prova: controlli veloci su un Windows vero (li usa la compilazione). Scrive l'esito in prova.txt.
func prova() int {
	var r strings.Builder
	esito := 0
	nota := func(nome string, ok bool) {
		fmt.Fprintf(&r, "%s: %v\n", nome, ok)
		if !ok {
			esito = 1
		}
	}
	k := bytes.Repeat([]byte{7}, 32)
	enc, err := dpapi(protect, k)
	nota("protezione chiave", err == nil && !bytes.Contains(enc, k))
	dec, err := dpapi(unprotect, enc)
	nota("rilettura chiave", err == nil && bytes.Equal(dec, k))
	_, err = qr.Encode(testoAbbinamento([]string{"192.168.100.200", "10.200.200.200"}, porta, k), qr.M)
	nota("codice QR", err == nil)
	v, m, f := pcWindows{}.Stato()
	fmt.Fprintf(&r, "volume %d muto %v finestra %q\n", v, m, f)
	nota("mouse preciso", provaMouse(&r))
	os.WriteFile("prova.txt", []byte(r.String()), 0o600)
	return esito
}

// provaMouse sposta il puntatore e controlla che arrivi al pixel chiesto, anche di 1 e con salti grandi.
func provaMouse(r *strings.Builder) bool {
	posizione := func() (p struct{ x, y int32 }) {
		getCursorPos.Call(uintptr(unsafe.Pointer(&p)))
		return
	}
	pc := pcWindows{}
	pc.Mouse(-2000, -2000)
	pc.Mouse(-2000, -2000) // in un angolo
	ok := true
	for _, m := range [][2]int{{100, 80}, {1, 0}, {0, 1}, {-1, -1}, {300, 200}, {-57, 33}} {
		time.Sleep(50 * time.Millisecond)
		a := posizione()
		pc.Mouse(m[0], m[1])
		time.Sleep(50 * time.Millisecond)
		b := posizione()
		fmt.Fprintf(r, "mouse %v: spostato di %d %d\n", m, b.x-a.x, b.y-a.y)
		ok = ok && int(b.x-a.x) == m[0] && int(b.y-a.y) == m[1]
	}
	return ok
}
