package protocollo

import (
	"bytes"
	"io"
	"net"
	"strings"
	"testing"
)

func TestComandi(t *testing.T) {
	for _, s := range []string{"ciao", "stato", "spegni", "tasto playpausa", "vol 0", "vol 100", "mouse -5 7", "scorri -3", "timer 60", "timer 0", "testo ciao come va? è tutto ok", "clic dx"} {
		if _, err := Analizza(s); err != nil {
			t.Errorf("rifiutato %q", s)
		}
	}
	for _, s := range []string{"", "spegni ora", "tasto f4", "vol 101", "vol -1", "vol x", "mouse 1", "mouse 9999 0", "timer 1441", "testo ", "testo a\nb", "testo a\tb", "testo a\u202eb", "testo " + strings.Repeat("a", 501), "cmd del", "clic"} {
		if _, err := Analizza(s); err == nil {
			t.Errorf("accettato %q", s)
		}
	}
}

// telefono finto: apre il canale con la chiave data
func telefono(t *testing.T, c net.Conn, k []byte) *Canale {
	b := make([]byte, 20)
	if _, err := io.ReadFull(c, b); err != nil || string(b[:4]) != Saluto {
		t.Fatal("saluto")
	}
	nc := bytes.Repeat([]byte{9}, 16)
	c.Write(nc)
	in, _ := deriva(k, "s2c", b[4:], nc)
	out, _ := deriva(k, "c2s", b[4:], nc)
	return &Canale{rw: c, invio: out, rice: in}
}

func TestChiaveGiustaESbagliata(t *testing.T) {
	k := bytes.Repeat([]byte{1}, 32)
	for _, caso := range []struct {
		chiave []byte
		ok     bool
	}{{k, true}, {bytes.Repeat([]byte{2}, 32), false}} {
		a, b := net.Pipe()
		esito := make(chan bool)
		go func() {
			can, err := Accetta(a, k)
			if err == nil {
				var s string
				s, err = can.Leggi()
				err2 := s != "ciao"
				esito <- err == nil && !err2
				return
			}
			esito <- false
		}()
		go telefono(t, b, caso.chiave).Scrivi("ciao")
		if <-esito != caso.ok {
			t.Errorf("atteso %v", caso.ok)
		}
		a.Close()
		b.Close()
	}
}

type memoria struct {
	in  *bytes.Reader
	out bytes.Buffer
}

func (m *memoria) Read(p []byte) (int, error)  { return m.in.Read(p) }
func (m *memoria) Write(p []byte) (int, error) { return m.out.Write(p) }

func TestRipetizioneRifiutata(t *testing.T) {
	k := bytes.Repeat([]byte{1}, 32)
	nc := make([]byte, 16)
	ns := make([]byte, 16)
	out, _ := deriva(k, "c2s", ns, nc)
	m := &memoria{}
	m.in = bytes.NewReader(nil)
	(&Canale{rw: m, invio: out}).Scrivi("spegni")
	busta := m.out.Bytes()
	doppia := append(append([]byte{}, busta...), busta...)
	in, _ := deriva(k, "c2s", ns, nc)
	c := &Canale{rw: &memoria{in: bytes.NewReader(doppia)}, rice: in}
	if s, err := c.Leggi(); err != nil || s != "spegni" {
		t.Fatal("la prima deve passare")
	}
	if _, err := c.Leggi(); err == nil {
		t.Fatal("la copia non deve passare")
	}
}
