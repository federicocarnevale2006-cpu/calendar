package app.trofeo.icone;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColoreTest {
    @Test public void hsv() {
        assertEquals(0xFFFF0000, Colore.hsv(0, 1, 1));
        assertEquals(0xFF00FF00, Colore.hsv(120, 1, 1));
        assertEquals(0xFF0000FF, Colore.hsv(240, 1, 1));
        assertEquals(0xFFFFFFFF, Colore.hsv(200, 0, 1));
    }

    @Test public void centroBianco() {
        assertEquals(0xFFFFFFFF, Colore.dallaRuota(0, 0));
    }

    @Test public void ogniPuntoSiVedeSulFondoScuro() {
        for (float x = -1; x <= 1; x += 0.1f)
            for (float y = -1; y <= 1; y += 0.1f) {
                int c = Colore.dallaRuota(x, y);
                assertTrue(Tinta.luce(c) >= 0.49f);
                assertTrue(Tinta.luce(Colore.da(c).fondo) < 0.25f);
            }
    }

    @Test public void originali() {
        assertEquals(0, Colore.da(0).tinta);
    }

    @Test public void puntiDiversiColoriDiversi() {
        assertNotEquals(Colore.dallaRuota(1, 0), Colore.dallaRuota(-1, 0));
        assertNotEquals(Colore.dallaRuota(0, 1), Colore.dallaRuota(0, -1));
    }
}
