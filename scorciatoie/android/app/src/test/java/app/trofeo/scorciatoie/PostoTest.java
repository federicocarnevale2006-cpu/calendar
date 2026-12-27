package app.trofeo.scorciatoie;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PostoTest {
    // coordinate di esempio (Piazza Duomo, Milano): nessun posto personale
    @Test public void dentroEFuoriConMargine() {
        String z = "45.46420,9.18995";
        assertTrue(Regole.inZona(45.4642, 9.18995, z, 200, null));
        assertFalse(Regole.inZona(45.4742, 9.18995, z, 200, null));          // circa 1100 m
        assertFalse(Regole.inZona(45.4662, 9.18995, z, 200, false));         // circa 220 m: ancora fuori
        assertTrue(Regole.inZona(45.4662, 9.18995, z, 200, true));           // già dentro: non esce per così poco
        assertNull(Regole.inZona(45, 9, "", 200, null));
        assertNull(Regole.zona("200,9"));
    }

    @Test public void numeri() {
        assertTrue(Regole.stessoNumero("333 1234567", "+393331234567"));
        assertFalse(Regole.stessoNumero("3331234567", "3331234568"));
        assertTrue(Regole.stessoNumero("", "chiunque"));
        assertFalse(Regole.stessoNumero("119", "+39119000119"));
    }

    @Test public void eventiNuovi() {
        Automazione a = new Automazione();
        assertTrue(Regole.scatta(a, new Blocco("WIFI_NOME_ON", "nome", "Casa"), new Regole.Evento("WIFI_NOME_ON", "nome", "casa")));
        assertFalse(Regole.scatta(a, new Blocco("WIFI_NOME_ON", "nome", ""), new Regole.Evento("WIFI_NOME_ON", "nome", "casa")));
        assertTrue(Regole.scatta(a, new Blocco("CAL_INIZIO", "contiene", "riunione"), new Regole.Evento("CAL_INIZIO", "titolo", "Riunione turni")));
        assertFalse(Regole.scatta(a, new Blocco("SMS_ARRIVA", "da", "3331234567", "contiene", ""), new Regole.Evento("SMS_ARRIVA", "da", "3330000000")));
    }
}
