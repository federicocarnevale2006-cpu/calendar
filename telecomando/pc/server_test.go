//go:build !windows

package main

import (
	"crypto/ed25519"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"fmt"
	"net"
	"net/url"
	"testing"
	"time"
)

func TestIndirizziDiCasa(t *testing.T) {
	_, rete, _ := net.ParseCIDR("192.168.1.10/24")
	reti := []*net.IPNet{rete}
	for ip, atteso := range map[string]bool{"127.0.0.1": true, "192.168.1.50": true, "192.168.2.50": false, "8.8.8.8": false, "10.0.0.1": false} {
		if indirizzoDiCasa(net.ParseIP(ip), reti) != atteso {
			t.Error(ip)
		}
	}
}

func TestTimer(t *testing.T) {
	s := NuovoServer(&finto{}, nil)
	s.impostaTimer(60)
	if s.timer == nil || time.Until(s.quando) < 59*time.Minute {
		t.Fatal("timer non partito")
	}
	s.impostaTimer(0)
	if s.timer != nil {
		t.Fatal("timer non annullato")
	}
}

func TestBloccoDopoTentativi(t *testing.T) {
	l, _ := net.Listen("tcp", "127.0.0.1:0")
	defer l.Close()
	s := NuovoServer(&finto{}, func() []byte { return make([]byte, 32) })
	go s.Servi(l)
	for i := 0; i < maxErrori; i++ {
		c, err := net.Dial("tcp", l.Addr().String())
		if err != nil {
			t.Fatal(err)
		}
		c.Read(make([]byte, 20))
		c.Write(make([]byte, 16+2+32)) // busta a caso
		c.SetReadDeadline(time.Now().Add(2 * time.Second))
		c.Read(make([]byte, 1))
		c.Close()
		time.Sleep(20 * time.Millisecond)
	}
	c, err := net.Dial("tcp", l.Addr().String())
	if err != nil {
		t.Fatal(err)
	}
	c.SetReadDeadline(time.Now().Add(2 * time.Second))
	if n, _ := c.Read(make([]byte, 20)); n != 0 {
		t.Fatal("dopo troppi tentativi non deve rispondere")
	}
}

func TestAggiornamentoFirmato(t *testing.T) {
	pub, priv, _ := ed25519.GenerateKey(nil)
	p := base64.StdEncoding.EncodeToString(pub)
	exe := []byte("MZ prova")
	h := sha256.Sum256(exe)
	esa := hex.EncodeToString(h[:])
	v := versione{Build: 5, Sha: esa, Firma: base64.StdEncoding.EncodeToString(ed25519.Sign(priv, []byte(fmt.Sprintf("TelecomandoPC|5|%s", esa))))}
	if controllaExe(p, v, exe) != nil {
		t.Fatal("il file giusto deve passare")
	}
	if controllaExe(p, v, []byte("MZ altro")) == nil || controllaExe(chiavePubblica, v, exe) == nil {
		t.Fatal("file o firma sbagliati accettati")
	}
	v.Build = 6
	if controllaExe(p, v, exe) == nil {
		t.Fatal("la firma vale per un solo numero")
	}
	for s, ok := range map[string]bool{"https://github.com/a": true, "https://objects.githubusercontent.com/a": true, "http://github.com/a": false, "https://github.com.male.it/a": false, "https://x@github.com/a": false} {
		u, _ := url.Parse(s)
		if indirizzoConsentito(u) != ok {
			t.Error(s)
		}
	}
}
