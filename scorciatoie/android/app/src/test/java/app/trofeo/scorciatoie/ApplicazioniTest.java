package app.trofeo.scorciatoie;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ApplicazioniTest {
    private static boolean scatta(String tipo, String filtro, String valore, Regole.Evento e) {
        Blocco b = new Blocco(tipo);
        b.p.put("app", "");
        b.p.put(filtro, valore);
        return Regole.scatta(new Automazione(), b, e);
    }

    @Test public void iFiltriDegliEventi() {
        assertTrue(scatta("CLIC", "contiene", "rete", new Regole.Evento("CLIC", "app", "x", "testo", "Rete e internet")));
        assertFalse(scatta("CLIC", "contiene", "audio", new Regole.Evento("CLIC", "app", "x", "testo", "Rete")));
        assertTrue(scatta("ATTIVITA_APERTA", "contiene", "settings", new Regole.Evento("ATTIVITA_APERTA", "app", "x", "schermata", "a.Settings")));
        assertFalse(scatta("TESTO_COMPARE", "contiene", "uno", new Regole.Evento("TESTO_COMPARE", "app", "x", "cercato", "due")));
        assertTrue(scatta("SPOTIFY_BRANO", "contiene", "", new Regole.Evento("SPOTIFY_BRANO", "testo", "a - b")));
    }
}
