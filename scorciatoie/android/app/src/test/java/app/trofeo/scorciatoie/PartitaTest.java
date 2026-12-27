package app.trofeo.scorciatoie;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class PartitaTest {
    private static Blocco b(String tipo, String... p) {
        Blocco x = new Blocco(tipo);
        for (int i = 0; i + 1 < p.length; i += 2) x.p.put(p[i], p[i + 1]);
        return x;
    }

    @Test public void qualeQuandoHaFattoPartire() {
        Automazione a = new Automazione();
        a.quando.add(b("WIFI_ON"));
        a.quando.add(b("WIFI_OFF"));
        Regole.Evento e = new Regole.Evento("WIFI_OFF");
        assertTrue(Regole.vale(a, b("S_EVENTO", "n", "2"), null, e));
        assertFalse(Regole.vale(a, b("S_EVENTO", "n", "1"), null, e));
        assertFalse(Regole.vale(a, b("S_EVENTO", "n", "9"), null, e));
        assertTrue(Regole.vale(a, b("S_EVENTO", "n", "1", "non", "1"), null, e));
    }

    @Test public void hotspotSenzaTrucchiNelNome() throws Exception {
        assertTrue(Comandi.hotspot(true, "Casa mia", "password1").startsWith("cmd wifi start-softap 'Casa mia' wpa2 'password1'"));
        assertThrows(Exception.class, () -> Comandi.hotspot(true, "a'; reboot; '", "password1"));
        assertThrows(Exception.class, () -> Comandi.hotspot(true, "Casa", "corta"));
        assertThrows(Exception.class, () -> Comandi.hotspot(true, "Casa", "a b'c d e f g"));
        assertTrue(Comandi.hotspot(false, "", "").equals("cmd wifi stop-softap"));
    }
}
