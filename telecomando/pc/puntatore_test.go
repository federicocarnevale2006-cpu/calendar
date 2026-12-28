package main

import "testing"

func TestPuntatoreEsatto(t *testing.T) {
	for _, a := range []Area{{0, 0, 1920, 1080}, {-2560, -200, 4480, 1640}, {0, 0, 7680, 2160}} {
		for x := a.X; x < a.X+a.W; x++ {
			nx, _ := assoluto(a, x, a.Y, 0, 0)
			if got := a.X + int(nx)*a.W/65536; got != x || nx < 0 || nx > 65535 {
				t.Fatalf("schermo %v: chiesto %d, ottenuto %d", a, x, got)
			}
		}
	}
	// ai bordi si ferma
	nx, ny := assoluto(Area{0, 0, 1920, 1080}, 1900, 5, 2000, -2000)
	if int(nx)*1920/65536 != 1919 || ny != 0 {
		t.Fatal("bordo", nx, ny)
	}
}
