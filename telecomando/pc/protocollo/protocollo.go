// Package protocollo: il collegamento cifrato tra telefono e PC e la lettura dei comandi.
// Niente parti di Windows: si prova ovunque.
package protocollo

import (
	"crypto/aes"
	"crypto/cipher"
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"encoding/binary"
	"errors"
	"io"
	"strconv"
	"strings"
	"unicode"
	"unicode/utf8"
)

const (
	Saluto     = "TPC1"
	MaxBusta   = 4096
	LungChiave = 32
)

// Canale cifra e decifra le buste (AES-256-GCM, chiavi diverse per direzione e per ogni collegamento).
type Canale struct {
	rw          io.ReadWriter
	invio, rice cipher.AEAD
	nInvio      uint64
	nRice       uint64
}

func deriva(chiave []byte, verso string, ns, nc []byte) (cipher.AEAD, error) {
	m := hmac.New(sha256.New, chiave)
	m.Write([]byte(verso))
	m.Write(ns)
	m.Write(nc)
	b, err := aes.NewCipher(m.Sum(nil))
	if err != nil {
		return nil, err
	}
	return cipher.NewGCM(b)
}

// Accetta apre il canale dal lato del PC. Chi non ha la chiave non riesce a mandare nessuna busta valida.
func Accetta(rw io.ReadWriter, chiave []byte) (*Canale, error) {
	if len(chiave) != LungChiave {
		return nil, errors.New("chiave non valida")
	}
	ns := make([]byte, 16)
	if _, err := rand.Read(ns); err != nil {
		return nil, err
	}
	if _, err := rw.Write(append([]byte(Saluto), ns...)); err != nil {
		return nil, err
	}
	nc := make([]byte, 16)
	if _, err := io.ReadFull(rw, nc); err != nil {
		return nil, err
	}
	in, err := deriva(chiave, "c2s", ns, nc)
	if err != nil {
		return nil, err
	}
	out, err := deriva(chiave, "s2c", ns, nc)
	if err != nil {
		return nil, err
	}
	return &Canale{rw: rw, invio: out, rice: in}, nil
}

func contatore(n uint64) []byte {
	b := make([]byte, 12)
	binary.BigEndian.PutUint64(b[4:], n)
	return b
}

func (c *Canale) Leggi() (string, error) {
	var l [2]byte
	if _, err := io.ReadFull(c.rw, l[:]); err != nil {
		return "", err
	}
	n := int(binary.BigEndian.Uint16(l[:]))
	if n < 16 || n > MaxBusta {
		return "", errors.New("busta non valida")
	}
	b := make([]byte, n)
	if _, err := io.ReadFull(c.rw, b); err != nil {
		return "", err
	}
	p, err := c.rice.Open(nil, contatore(c.nRice), b, nil)
	if err != nil {
		return "", errors.New("busta rifiutata")
	}
	c.nRice++
	if !utf8.Valid(p) {
		return "", errors.New("testo non valido")
	}
	return string(p), nil
}

func (c *Canale) Scrivi(s string) error {
	if len(s) > MaxBusta-16 {
		return errors.New("busta troppo grande")
	}
	b := c.invio.Seal(make([]byte, 2), contatore(c.nInvio), []byte(s), nil)
	c.nInvio++
	binary.BigEndian.PutUint16(b, uint16(len(b)-2))
	_, err := c.rw.Write(b)
	return err
}

// Comando gia' controllato: solo questi nomi e numeri dentro i limiti arrivano al PC.
type Comando struct {
	Nome   string
	A, B   int
	Parola string
}

var tasti = map[string]bool{"playpausa": true, "indietro": true, "avanti": true, "muto": true, "schermo": true,
	"chiudi": true, "invio": true, "cancella": true, "esc": true}

func numero(s string, min, max int) (int, error) {
	n, err := strconv.Atoi(s)
	if err != nil || n < min || n > max {
		return 0, errors.New("numero non valido")
	}
	return n, nil
}

// Analizza trasforma una riga in un comando, o la rifiuta.
func Analizza(riga string) (Comando, error) {
	no := func() (Comando, error) { return Comando{}, errors.New("comando non valido") }
	nome, resto, _ := strings.Cut(riga, " ")
	c := Comando{Nome: nome}
	var err error
	switch nome {
	case "ciao", "stato", "spegni", "sospendi", "riavvia", "blocca":
		if riga != nome {
			return no()
		}
	case "tasto":
		if !tasti[resto] {
			return no()
		}
		c.Parola = resto
	case "clic":
		if resto != "sx" && resto != "dx" {
			return no()
		}
		c.Parola = resto
	case "vol":
		c.A, err = numero(resto, 0, 100)
	case "scorri":
		c.A, err = numero(resto, -20, 20)
	case "timer":
		c.A, err = numero(resto, 0, 1440)
	case "mouse":
		x, y, _ := strings.Cut(resto, " ")
		if c.A, err = numero(x, -2000, 2000); err == nil {
			c.B, err = numero(y, -2000, 2000)
		}
	case "testo":
		if resto == "" || utf8.RuneCountInString(resto) > 500 {
			return no()
		}
		for _, r := range resto {
			// niente a capo, tabulazioni o caratteri invisibili di controllo: il testo non puo' "premere tasti"
			if unicode.IsControl(r) || unicode.Is(unicode.Cf, r) && r != '\u200d' || r == '\u2028' || r == '\u2029' {
				return no()
			}
		}
		c.Parola = resto
	default:
		return no()
	}
	if err != nil {
		return Comando{}, err
	}
	return c, nil
}
