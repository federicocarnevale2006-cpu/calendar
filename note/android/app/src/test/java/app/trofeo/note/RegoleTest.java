package app.trofeo.note;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RegoleTest {
    @Test public void nomi() {
        assertTrue(Regole.idValido("abcdef123456"));
        assertFalse(Regole.idValido("../../segreto"));
        assertFalse(Regole.idValido(null));
        assertTrue(Regole.nomeCopia("Note 2026-12-26 ab12.copianote"));
        assertFalse(Regole.nomeCopia("../x.copianote"));
        assertFalse(Regole.nomeCopia("x.apk"));
    }

    @Test public void link() {
        assertTrue(Regole.linkValido("https://forms.cloud.microsoft/pages?id=1&x=a@b"));
        assertTrue(Regole.linkValido("http://esempio.it/"));
        assertFalse(Regole.linkValido("file:///sdcard/x"));
        assertFalse(Regole.linkValido("intent://x#Intent;end"));
        assertFalse(Regole.linkValido("https://banca.it@cattivo.it/"));
        assertFalse(Regole.linkValido("https://a.it/ x"));
        assertFalse(Regole.linkValido(null));
    }

    @Test public void calendario() {
        assertEquals("calendario://nuovo?t=Cena%20%26%20co&g=2027-01-02&h=20:30", Regole.linkCalendario("Cena & co", "2027-01-02", "20:30"));
        assertEquals("calendario://nuovo?t=x&g=2027-01-02", Regole.linkCalendario("x", "2027-01-02", ""));
        assertNull(Regole.linkCalendario("x", "domani", ""));
        assertNull(Regole.linkCalendario("x", "2027-01-02", "25:00"));
    }

    @Test public void promemoria() {
        assertEquals(20, Regole.prossimo(new long[] { 5, 30, 20 }, 10));
        assertEquals(0, Regole.prossimo(new long[] { 5 }, 10));
        assertTrue(Regole.daAvvisare(100, 50, 200));
        assertFalse(Regole.daAvvisare(100, 100, 200));
        assertFalse(Regole.daAvvisare(300, 50, 200));
        assertFalse(Regole.daAvvisare(100, 50, 100 + 3L * 86_400_000));
    }
}
