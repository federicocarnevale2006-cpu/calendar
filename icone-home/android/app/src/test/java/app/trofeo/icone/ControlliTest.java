package app.trofeo.icone;

import org.junit.Test;

import java.security.MessageDigest;

import static org.junit.Assert.*;

public class ControlliTest {
    private static final String SHA = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    @Test public void leggeSoloIlFormatoGiusto() {
        Controlli.Versione v = Controlli.leggi("{\"build\":7,\"apk_sha256\":\"" + SHA + "\"}\n");
        assertEquals(7, v.build);
        assertEquals(SHA, v.sha);
        assertNull(Controlli.leggi(null));
        assertNull(Controlli.leggi("{\"build\":0,\"apk_sha256\":\"" + SHA + "\"}"));
        assertNull(Controlli.leggi("{\"build\":7,\"apk_sha256\":\"abc\"}"));
        assertNull(Controlli.leggi("{\"build\":7,\"apk_sha256\":\"" + SHA + "\",\"url\":\"https://x\"}"));
    }

    @Test public void soloHttpsVersoGitHub() {
        assertTrue(Controlli.consentito(Controlli.VERSIONE_URL));
        assertTrue(Controlli.consentito("https://release-assets.githubusercontent.com/a"));
        assertFalse(Controlli.consentito("http://github.com/a"));
        assertFalse(Controlli.consentito("https://github.com.esempio.it/a"));
        assertFalse(Controlli.consentito("https://utente@github.com/a"));
        assertFalse(Controlli.consentito("non un indirizzo"));
    }

    @Test public void indirizzoDellApk() {
        assertEquals(Controlli.BASE + "icone-home-0.1.5/IconeHome.apk", Controlli.apkUrl(5));
    }

    @Test public void impronta() throws Exception {
        assertEquals(SHA, Controlli.hex(MessageDigest.getInstance("SHA-256")));
    }
}
