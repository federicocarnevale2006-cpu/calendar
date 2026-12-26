package app.trofeo.lavoro;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;
import org.junit.Test;

public class RegoleTest {
    private static final TimeZone Z = TimeZone.getTimeZone("Europe/Rome");

    private static long quando(int a, int m, int g, int h) {
        Calendar c = new GregorianCalendar(Z); c.clear(); c.set(a, m - 1, g, h, 0); return c.getTimeInMillis();
    }

    @Test public void penultimoGiorno() {
        assertEquals(quando(2026, 12, 30, 18), Regole.prossimoPromemoria(quando(2026, 12, 24, 23), Z));
        assertEquals(quando(2027, 1, 30, 18), Regole.prossimoPromemoria(quando(2026, 12, 30, 18), Z));
        assertEquals(quando(2027, 2, 27, 18), Regole.prossimoPromemoria(quando(2027, 1, 31, 9), Z));
    }

    @Test public void nomiDeiFile() {
        assertTrue(Regole.nomeValido("Rapportino novembre 2026.pdf"));
        assertFalse(Regole.nomeValido("../x.pdf"));
        assertFalse(Regole.nomeValido(".pdf"));
        assertFalse(Regole.nomeValido("x.apk"));
        assertFalse(Regole.nomeValido(null));
        assertTrue(Regole.tipoValido("busta"));
        assertFalse(Regole.tipoValido("x');alert(1)//"));
    }

    @Test
    public void vociDelleNotifiche() {
        String a = "1772553600000:20260303:lavoro:0800-1200+1230-1630", b = "1772640000000:20260304:riposo:";
        assertArrayEquals(new String[] { a, b }, Regole.voci(a + "," + b));
        assertEquals(0, Regole.voci("").length);
        assertEquals(0, Regole.voci(null).length);
        assertEquals(0, Regole.voci(a + ",ciao").length);
        assertEquals(b, Regole.prossima(new String[] { b, a }, 1772553600000L));
        assertTrue(Regole.prossima(new String[0], 1L) == null);
        long ta = Regole.istante(a), tb = Regole.istante(b);
        assertEquals(a, Regole.persa(new String[] { a }, ta + 60_000, 0));
        assertEquals(b, Regole.persa(new String[] { b, a }, tb, 0));
        assertTrue(Regole.persa(new String[] { a }, ta - 1, 0) == null);
        assertTrue(Regole.persa(new String[] { a }, ta + 60_000, ta) == null);
        assertTrue(Regole.persa(new String[] { a }, ta + 13 * 3600_000L, 0) == null);
        assertEquals("8:00–12:00 · 12:30–16:30", Regole.orari("20260303:lavoro:0800-1200+1230-1630"));
        assertEquals("20:00–0:00", Regole.orari("20260303:lavoro:2000-2400"));
        assertTrue(Regole.giornataValida("20260304:riposo:"));
        assertFalse(Regole.giornataValida("20260304:riposo:x"));
        assertFalse(Regole.giornataValida(""));
    }

    @Test
    public void nomiDelleCopie() {
        assertTrue(Regole.nomeValido("Lavoro copia 2026-12-25.lavoro"));
        assertFalse(Regole.nomeValido("../x.lavoro"));
        assertFalse(Regole.nomeValido("x.apk"));
        assertTrue(Regole.tipoValido("copia"));
    }
}
