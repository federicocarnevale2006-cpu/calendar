//go:build windows

package main

import (
	"bytes"
	"fmt"
	"os"
	"strings"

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
	os.WriteFile("prova.txt", []byte(r.String()), 0o600)
	return esito
}
