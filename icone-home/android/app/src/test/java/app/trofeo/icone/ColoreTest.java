package app.trofeo.icone;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColoreTest {
    @Test public void hsv() {
        assertEquals(0xFFFF0000, Colore.hsv(0, 1, 1));
        assertEquals(0xFF00FF00, Colore.hsv(120, 1, 1));
        assertEquals(0xFF0000FF, Colore.hsv(240, 1, 1));
    }

    @Test public void ogniColoreSiLeggeSulNero() {
        for (int t = 0; t <= 100; t++)
            for (int i = 0; i <= 100; i += 5) assertTrue(Tinta.luce(Colore.dalleBarre(t, i)) >= 0.37f);
    }

    @Test public void automaticheSeguonoIlTema() {
        Colore c = new Colore(Colore.AUTOMATICHE, 0, 0);
        assertEquals(Colore.SCURE, c.effettivo(true));
        assertEquals(Colore.CHIARE, c.effettivo(false));
        assertEquals(Colore.COLORATE, new Colore(Colore.COLORATE, 0, 0).effettivo(false));
    }

    @Test public void valoriFuoriMisuraRientrano() {
        Colore c = new Colore(9, -4, 500);
        assertEquals(Colore.COLORATE, c.modo);
        assertEquals(0, c.tono);
        assertEquals(100, c.intensita);
    }

    @Test public void ilContagocceRitrovaIlColore() {
        assertEquals(0, Colore.tonoDi(0xFFFF0000));
        assertEquals(33, Colore.tonoDi(0xFF00FF00));
        assertEquals(Colore.TONO_DI_PARTENZA, Colore.tonoDi(0xFF808080));
    }
}
