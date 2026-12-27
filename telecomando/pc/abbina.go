package main

import (
	"encoding/base64"
	"net"
	"sort"
	"strconv"
	"strings"
)

const porta = 47821

// testoAbbinamento e' il contenuto del codice QR: indirizzi del PC, porta e chiave.
func testoAbbinamento(indirizzi []string, p int, chiave []byte) string {
	return "tpc1|" + strings.Join(indirizzi, ",") + "|" + strconv.Itoa(p) + "|" + base64.RawURLEncoding.EncodeToString(chiave)
}

// indirizziDiCasa: gli indirizzi privati di questo PC, con quelli delle reti domestiche per primi.
func indirizziDiCasa() []string {
	var out []string
	for _, r := range retiLocali() {
		if ip := r.IP.To4(); ip != nil && ip.IsPrivate() && !ip.Equal(net.IPv4zero) {
			out = append(out, ip.String())
		}
	}
	sort.SliceStable(out, func(i, j int) bool {
		return strings.HasPrefix(out[i], "192.168.") && !strings.HasPrefix(out[j], "192.168.")
	})
	if len(out) > 4 {
		out = out[:4]
	}
	return out
}
