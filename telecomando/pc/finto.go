//go:build !windows

package main

// Fuori da Windows il programma serve solo per le prove: scrive cio' che farebbe e non tocca il computer.

import (
	"encoding/hex"
	"fmt"
	"net"
	"os"
)

type finto struct{ vol int }

func (f *finto) Tasto(n string)             { fmt.Println("tasto", n) }
func (f *finto) Volume(p int)               { f.vol = p; fmt.Println("vol", p) }
func (f *finto) Stato() (int, bool, string) { return f.vol, false, "Finestra di prova" }
func (f *finto) Mouse(x, y int)             { fmt.Println("mouse", x, y) }
func (f *finto) Clic(d bool)                { fmt.Println("clic", d) }
func (f *finto) Scorri(n int)               { fmt.Println("scorri", n) }
func (f *finto) Testo(s string)             { fmt.Println("testo", s) }
func (f *finto) Spegni()                    { fmt.Println("SPEGNI") }
func (f *finto) Riavvia()                   { fmt.Println("RIAVVIA") }
func (f *finto) Sospendi()                  { fmt.Println("SOSPENDI") }
func (f *finto) Blocca()                    { fmt.Println("BLOCCA") }

func main() {
	if len(os.Args) != 2 {
		fmt.Println("solo per prove: telecomando <chiave-esadecimale>")
		os.Exit(2)
	}
	k, err := hex.DecodeString(os.Args[1])
	if err != nil || len(k) != 32 {
		os.Exit(2)
	}
	l, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		panic(err)
	}
	fmt.Println("porta", l.Addr().(*net.TCPAddr).Port)
	NuovoServer(&finto{vol: 40}, func() []byte { return k }).Servi(l)
}
