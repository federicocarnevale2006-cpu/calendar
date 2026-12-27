package main

// Regole dell'aggiornamento del PC: stessa firma Ed25519 di Calendario.exe (chiave privata solo nei Secrets di GitHub).

import (
	"crypto/ed25519"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"net/url"
	"strings"
)

const (
	chiavePubblica = "qJLTxlNBTzCTWwJ2kl5Zl1J9xc3e6UpwkwiTW2GoGhE="
	baseRelease    = "https://github.com/federicocarnevale2006-cpu/calendar/releases/download/"
)

type versione struct {
	Build int    `json:"build"`
	Sha   string `json:"exe_sha256"`
	Firma string `json:"exe_firma"`
}

func leggiVersione(b []byte) (versione, error) {
	var v versione
	if len(b) > 2000 || json.Unmarshal(b, &v) != nil || v.Build < 1 || v.Build > 999999999 || len(v.Sha) != 64 {
		return versione{}, errors.New("versione non leggibile")
	}
	return v, nil
}

// controllaExe accetta il file solo se impronta e firma corrispondono a QUEL numero di versione.
func controllaExe(pubblica string, v versione, exe []byte) error {
	h := sha256.Sum256(exe)
	esa := hex.EncodeToString(h[:])
	if esa != v.Sha {
		return errors.New("impronta diversa")
	}
	pk, err1 := base64.StdEncoding.DecodeString(pubblica)
	sg, err2 := base64.StdEncoding.DecodeString(v.Firma)
	if err1 != nil || err2 != nil || len(pk) != ed25519.PublicKeySize ||
		!ed25519.Verify(pk, []byte(fmt.Sprintf("TelecomandoPC|%d|%s", v.Build, esa)), sg) {
		return errors.New("firma non valida")
	}
	return nil
}

func indirizzoConsentito(u *url.URL) bool {
	h := strings.ToLower(u.Hostname())
	return u.Scheme == "https" && u.User == nil && (h == "github.com" || strings.HasSuffix(h, ".githubusercontent.com"))
}
