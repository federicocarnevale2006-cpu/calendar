package app.trofeo.calendario;

import static org.junit.Assert.*;

import org.junit.Test;

/** Prova automatica dell'aggiornamento dentro l'app: si scarica solo da GitHub e solo con un'impronta valida. */
public class ApkUpdaterTest {
    @Test public void indirizziConsentiti() {
        assertTrue(ApkUpdater.allowedUrl("https://raw.githubusercontent.com/x/calendar/gh-pages/download/Calendario.apk"));
        assertTrue(ApkUpdater.allowedUrl("https://objects.githubusercontent.com/abc"));
        assertTrue(ApkUpdater.allowedUrl("https://github.com/x/calendar/releases/latest/download/Calendario.apk"));
    }

    @Test public void indirizziRifiutati() {
        assertFalse(ApkUpdater.allowedUrl("http://raw.githubusercontent.com/x"));
        assertFalse(ApkUpdater.allowedUrl("https://evil.com/githubusercontent.com"));
        assertFalse(ApkUpdater.allowedUrl("https://githubusercontent.com.evil.com/a.apk"));
        assertFalse(ApkUpdater.allowedUrl("https://github.com@evil.com/a.apk"));
        assertFalse(ApkUpdater.allowedUrl("file:///sdcard/a.apk"));
        assertFalse(ApkUpdater.allowedUrl(""));
    }

    @Test public void improntaValida() {
        assertTrue(ApkUpdater.validSha("a".repeat(64)));
        assertFalse(ApkUpdater.validSha("a".repeat(63)));
        assertFalse(ApkUpdater.validSha("g".repeat(64)));
        assertFalse(ApkUpdater.validSha(null));
        assertFalse(ApkUpdater.validSha(""));
    }

    @Test public void esadecimale() {
        assertEquals("00ff10", ApkUpdater.hex(new byte[]{0, (byte) 255, 16}));
    }
}
