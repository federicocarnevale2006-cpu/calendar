package main

// Il puntatore si sposta a una posizione precisa e non «di quanto»: con i movimenti relativi Windows
// applica la «precisione puntatore» e, quando dalla rete arrivano a gruppi, il mouse scappa.

// Area e' il rettangolo che contiene tutti gli schermi.
type Area struct{ X, Y, W, H int }

func dentro(v, min, lung int) int {
	if v < min {
		return min
	}
	if v > min+lung-1 {
		return min + lung - 1
	}
	return v
}

// assoluto trasforma il punto di arrivo nella scala 0..65535 di Windows. Arrotonda per eccesso:
// cosi' Windows torna esattamente allo stesso pixel e anche lo spostamento di 1 funziona.
func assoluto(a Area, x, y, dx, dy int) (int32, int32) {
	x, y = dentro(x+dx, a.X, a.W), dentro(y+dy, a.Y, a.H)
	return int32(((x-a.X)*65536 + a.W - 1) / a.W), int32(((y-a.Y)*65536 + a.H - 1) / a.H)
}
