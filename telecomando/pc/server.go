package main

import (
	"fmt"
	"net"
	"strings"
	"sync"
	"time"

	"telecomando/protocollo"
)

// Computer e' cio' che il telefono puo' far fare al PC. In prova se ne usa uno finto.
type Computer interface {
	Tasto(nome string)
	Volume(percento int)
	Stato() (volume int, muto bool, finestra string)
	Mouse(dx, dy int)
	Clic(destro bool)
	Scorri(n int)
	Testo(s string)
	Spegni()
	Riavvia()
	Sospendi()
	Blocca()
}

const (
	maxInsieme   = 4
	maxErrori    = 10
	pausaBlocco  = 10 * time.Minute
	attesaSaluto = 5 * time.Second
	attesaMax    = 5 * time.Minute
)

type Server struct {
	pc     Computer
	chiave func() []byte

	mu     sync.Mutex
	aperti map[net.Conn]bool
	errori map[string]int
	fino   map[string]time.Time
	timer  *time.Timer
	quando time.Time
	giro   int
}

func NuovoServer(pc Computer, chiave func() []byte) *Server {
	return &Server{pc: pc, chiave: chiave, aperti: map[net.Conn]bool{}, errori: map[string]int{}, fino: map[string]time.Time{}}
}

// indirizzoDiCasa: solo lo stesso computer o indirizzi di una rete privata collegata direttamente a questo PC.
func indirizzoDiCasa(ip net.IP, reti []*net.IPNet) bool {
	if ip.IsLoopback() {
		return true
	}
	if !ip.IsPrivate() && !ip.IsLinkLocalUnicast() {
		return false
	}
	for _, r := range reti {
		if r.Contains(ip) {
			return true
		}
	}
	return false
}

func retiLocali() []*net.IPNet {
	var out []*net.IPNet
	indirizzi, _ := net.InterfaceAddrs()
	for _, a := range indirizzi {
		if n, ok := a.(*net.IPNet); ok && n.IP.To4() != nil {
			out = append(out, n)
		}
	}
	return out
}

func (s *Server) Servi(l net.Listener) error {
	for {
		c, err := l.Accept()
		if err != nil {
			return err
		}
		host, _, _ := net.SplitHostPort(c.RemoteAddr().String())
		s.mu.Lock()
		ok := indirizzoDiCasa(net.ParseIP(host), retiLocali()) && len(s.aperti) < maxInsieme && time.Now().After(s.fino[host])
		if ok {
			s.aperti[c] = true
		}
		s.mu.Unlock()
		if !ok {
			c.Close()
			continue
		}
		go s.parla(c, host)
	}
}

// ScollegaTutti chiude i collegamenti aperti (si usa quando si crea un codice nuovo).
func (s *Server) ScollegaTutti() {
	s.mu.Lock()
	defer s.mu.Unlock()
	for c := range s.aperti {
		c.Close()
	}
}

func (s *Server) parla(c net.Conn, host string) {
	defer func() {
		c.Close()
		s.mu.Lock()
		delete(s.aperti, c)
		s.mu.Unlock()
	}()
	c.SetDeadline(time.Now().Add(attesaSaluto))
	can, err := protocollo.Accetta(c, s.chiave())
	if err != nil {
		return
	}
	primo, err := can.Leggi()
	if err != nil || primo != "ciao" { // senza la chiave giusta non si arriva oltre
		s.mu.Lock()
		if s.errori[host]++; s.errori[host] >= maxErrori {
			s.fino[host] = time.Now().Add(pausaBlocco)
			s.errori[host] = 0
		}
		s.mu.Unlock()
		return
	}
	s.mu.Lock()
	delete(s.errori, host)
	s.mu.Unlock()
	if can.Scrivi(s.risposta()) != nil {
		return
	}
	for {
		c.SetDeadline(time.Now().Add(attesaMax))
		riga, err := can.Leggi()
		if err != nil {
			return
		}
		cmd, err := protocollo.Analizza(riga)
		if err != nil {
			if can.Scrivi("no\tcomando non valido") != nil {
				return
			}
			continue
		}
		s.esegui(cmd)
		// il movimento del mouse non aspetta risposta: e' continuo
		if cmd.Nome == "mouse" || cmd.Nome == "scorri" {
			continue
		}
		if can.Scrivi(s.risposta()) != nil {
			return
		}
		switch cmd.Nome { // prima si risponde, poi si spegne
		case "spegni":
			s.pc.Spegni()
		case "riavvia":
			s.pc.Riavvia()
		case "sospendi":
			s.pc.Sospendi()
		}
	}
}

func (s *Server) esegui(c protocollo.Comando) {
	switch c.Nome {
	case "tasto":
		s.pc.Tasto(c.Parola)
	case "vol":
		s.pc.Volume(c.A)
	case "mouse":
		s.pc.Mouse(c.A, c.B)
	case "clic":
		s.pc.Clic(c.Parola == "dx")
	case "scorri":
		s.pc.Scorri(c.A)
	case "testo":
		s.pc.Testo(c.Parola)
	case "blocca":
		s.pc.Blocca()
	case "timer":
		s.impostaTimer(c.A)
	}
}

func (s *Server) impostaTimer(minuti int) {
	s.mu.Lock()
	defer s.mu.Unlock()
	if s.timer != nil {
		s.timer.Stop()
		s.timer = nil
	}
	s.giro++
	if minuti == 0 {
		return
	}
	giro := s.giro
	d := time.Duration(minuti) * time.Minute
	s.quando = time.Now().Add(d)
	s.timer = time.AfterFunc(d, func() {
		s.mu.Lock()
		valido := giro == s.giro
		if valido {
			s.timer = nil
		}
		s.mu.Unlock()
		if valido {
			s.pc.Spegni()
		}
	})
}

func (s *Server) risposta() string {
	vol, muto, finestra := s.pc.Stato()
	s.mu.Lock()
	resta := -1
	if s.timer != nil {
		resta = int(time.Until(s.quando).Seconds())
	}
	s.mu.Unlock()
	finestra = strings.Map(func(r rune) rune {
		if r < 32 {
			return ' '
		}
		return r
	}, finestra)
	if r := []rune(finestra); len(r) > 80 {
		finestra = string(r[:80])
	}
	m := 0
	if muto {
		m = 1
	}
	return fmt.Sprintf("ok\t%d\t%d\t%d\t%s", vol, m, resta, finestra)
}
