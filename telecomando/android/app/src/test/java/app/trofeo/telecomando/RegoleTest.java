package app.trofeo.telecomando;

import static org.junit.Assert.*;
import org.junit.Test;

public class RegoleTest {
    private static final String K = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE";

    @Test public void codiceDelPc() {
        Abbinamento a = Abbinamento.leggi("tpc1|192.168.1.20,10.0.0.2|47821|" + K);
        assertEquals(2, a.indirizzi.size());
        assertEquals(47821, a.porta);
        assertNull(Abbinamento.leggi("tpc1|8.8.8.8|47821|" + K));
        assertNull(Abbinamento.leggi("tpc1|male.example.com|47821|" + K));
        assertNull(Abbinamento.leggi("tpc1|192.168.1.20|99999|" + K));
        assertNull(Abbinamento.leggi("tpc1|192.168.1.20|47821|corta"));
        assertNull(Abbinamento.leggi("https://example.com"));
    }

    @Test public void aggiornamento() {
        String sha = "0123456789012345678901234567890123456789012345678901234567890123";
        Controlli.Versione v = Controlli.leggi("{\"build\":7,\"apk_sha256\":\"" + sha + "\",\"exe_sha256\":\"" + sha + "\",\"exe_firma\":\"x\"}");
        assertEquals(7, v.build);
        assertEquals(sha, v.sha);
        assertNull(Controlli.leggi("{\"build\":7}"));
        assertTrue(Controlli.consentito(Controlli.apkUrl(7)));
        assertFalse(Controlli.consentito("http://github.com/x"));
        assertFalse(Controlli.consentito("https://github.com.male.it/x"));
    }
}
