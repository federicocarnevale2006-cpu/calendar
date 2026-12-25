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
    public void istantiDelleNotifiche() {
        assertArrayEquals(new long[] { 1772553600000L, 1772640000000L }, Regole.istanti("1772553600000,1772640000000"));
        assertEquals(0, Regole.istanti("").length);
        assertEquals(0, Regole.istanti(null).length);
        assertEquals(0, Regole.istanti("ciao,1772553600000").length);
        assertEquals(1772640000000L, Regole.prossimo(new long[] { 1772640000000L, 1772553600000L }, 1772553600000L));
        assertEquals(0L, Regole.prossimo(new long[0], 1L));
    }
}
