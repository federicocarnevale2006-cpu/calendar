package app.trofeo.lavoro;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.security.MessageDigest;
import org.junit.Test;

public class ControlliTest {
    private static final String SHA = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test public void leggeLaVersione() {
        Controlli.Versione v = Controlli.leggi("{\"build\":7,\"apk_sha256\":\"" + SHA + "\"}\n");
        assertEquals(7, v.build);
        assertEquals(SHA, v.sha);
    }

    @Test public void rifiutaFileStrani() {
        assertNull(Controlli.leggi(null));
        assertNull(Controlli.leggi("<html>"));
        assertNull(Controlli.leggi("{\"build\":7}"));
        assertNull(Controlli.leggi("{\"build\":0,\"apk_sha256\":\"" + SHA + "\"}"));
        assertNull(Controlli.leggi("{\"build\":7,\"apk_sha256\":\"abc\"}"));
        assertNull(Controlli.leggi("{\"build\":7,\"apk_sha256\":\"" + SHA + "\",\"url\":\"https://altro.it\"}"));
    }

    @Test public void soloGitHubInHttps() {
        assertTrue(Controlli.consentito(Controlli.VERSIONE_URL));
        assertTrue(Controlli.consentito(Controlli.apkUrl(3)));
        assertTrue(Controlli.consentito("https://release-assets.githubusercontent.com/x"));
        assertFalse(Controlli.consentito("http://github.com/x"));
        assertFalse(Controlli.consentito("https://github.com.altro.it/x"));
        assertFalse(Controlli.consentito("https://a@github.com/x"));
        assertFalse(Controlli.consentito("file:///sdcard/x.apk"));
    }

    @Test public void impronta() throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update("abc".getBytes("UTF-8"));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Controlli.hex(md));
    }
}
