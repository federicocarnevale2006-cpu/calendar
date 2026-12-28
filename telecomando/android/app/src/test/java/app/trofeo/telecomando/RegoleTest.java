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

    @Test public void tastieraInTempoReale() {
        assertEquals("[testo a]", Gesti.differenza("", "a").toString());
        assertEquals("[testo o]", Gesti.differenza("cia", "ciao").toString());
        assertEquals("[tasto cancella]", Gesti.differenza("ciao", "cia").toString());
        // il correttore cambia una parola
        assertEquals("[tasto cancella, tasto cancella, testo \u00e8 ]", Gesti.differenza("che e'", "che \u00e8 ").toString());
        // emoji: una sola cancellazione, mai mezzo carattere
        assertEquals("[tasto cancella]", Gesti.differenza("a\uD83D\uDE00", "a").toString());
        assertEquals("[tasto cancella, testo \uD83D\uDE01]", Gesti.differenza("\uD83D\uDE00", "\uD83D\uDE01").toString());
        assertEquals("[testo a, tasto invio, testo b]", Gesti.differenza("", "a\nb").toString());
        assertEquals("[testo a b]", Gesti.differenza("", "a\tb\u202E").toString());
        assertEquals("[]", Gesti.differenza("x", "x").toString());
        assertEquals(2, Gesti.differenza("", new String(new char[501]).replace('\0', 'z')).size());
    }

    @Test public void velocitaDelMouse() {
        assertTrue(Gesti.guadagno(1, 16) < 1.5f);
        assertTrue(Gesti.guadagno(30, 16) > 4f);
        assertEquals(4.5f, Gesti.guadagno(10000, 1), 0.001f);
    }
}
