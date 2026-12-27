package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class LogicaTest {
    @Test public void testiElenchiCalcoli() throws Exception {
        assertEquals("CIAO", Testi.modifica("MAIUSCOLO", "ciao", "", ""));
        assertEquals("123", Testi.modifica("solo i numeri", "a1 b2-3", "", ""));
        assertEquals("456", Testi.modifica("quello che viene dopo", "codice: 456", ": ", ""));
        assertEquals("", Testi.modifica("quello che viene prima", "senza", ":", ""));
        assertEquals("a;b;c", Testi.elenco("aggiungi", "a;b", "c", 0));
        assertEquals("a;c", Testi.elenco("togli", "a;b;c", "B", 0));
        assertEquals("b", Testi.elenco("prendi il numero", "a;b", "2", 0));
        assertEquals("", Testi.elenco("prendi il numero", "a;b", "3", 0));
        assertEquals("b", Testi.elenco("uno a caso", "a;b", "", -3));
        assertEquals("7.5", Testi.calcola("15", "diviso", "2"));
        assertEquals("6", Testi.calcola("2", "per", "3"));
        assertThrows(Exception.class, () -> Testi.calcola("1", "diviso", "0"));
        assertThrows(Exception.class, () -> Testi.calcola("x", "più", "1"));
        assertEquals("393331234567", Testi.internazionale("333 123 4567"));
        assertEquals("393331234567", Testi.internazionale("+39 333-1234567"));
        assertThrows(Exception.class, () -> Testi.internazionale("abc"));
    }

    @Test public void continuaEInterrompi() throws Exception {
        List<String> fatti = new ArrayList<>();
        List<Blocco> l = new ArrayList<>();
        l.add(new Blocco("RIPETI", "volte", "3"));
        l.add(new Blocco("A"));
        l.add(new Blocco("CONTINUA"));
        l.add(new Blocco("MAI"));
        l.add(new Blocco("FINE_RIPETI"));
        l.add(new Blocco("RIPETI", "volte", "3"));
        l.add(new Blocco("B"));
        l.add(new Blocco("INTERROMPI"));
        l.add(new Blocco("FINE_RIPETI"));
        l.add(new Blocco("DOPO"));
        Flusso.esegui(l, x -> true, b -> fatti.add(b.tipo));
        assertEquals("[A, A, A, B, DOPO]", fatti.toString());
    }

    @Test public void alContrarioEUnaBasta() {
        Regole.Stato s = new StatoFinto();
        Blocco no = new Blocco("S_WIFI", "stato", "collegato");
        boolean dritta = Regole.vale(no, s);
        no.p.put("non", "1");
        assertEquals(!dritta, Regole.vale(no, s));
        Automazione a = new Automazione();
        a.se.add(new Blocco("S_WIFI", "stato", "collegato"));
        a.se.add(new Blocco("S_WIFI", "stato", "non collegato"));
        assertFalse(Regole.condizioni(a, s));
        a.unaBasta = true;
        assertTrue(Regole.condizioni(a, s));
        assertTrue(Automazione.leggiTutte(Automazione.scriviTutte(java.util.Collections.singletonList(conId(a)))).get(0).unaBasta);
    }

    @Test public void cifraEDecifra() throws Exception {
        String c = Cripta.cifra("ciao perché", "segreta");
        assertEquals("ciao perché", Cripta.decifra(c, "segreta"));
        assertFalse(c.equals(Cripta.cifra("ciao perché", "segreta")));
        assertThrows(Exception.class, () -> Cripta.decifra(c, "altra"));
        assertThrows(Exception.class, () -> Cripta.decifra("non è base64", "segreta"));
    }

    @Test public void finitaNonSuSeStessa() {
        Automazione a = new Automazione();
        a.id = "uno";
        Blocco b = new Blocco("AUTOMAZIONE_FINITA", "quale", "", "quale_nome", "");
        assertFalse(Regole.scatta(a, b, new Regole.Evento("AUTOMAZIONE_FINITA", "id", "uno", "nome", "x")));
        assertTrue(Regole.scatta(a, b, new Regole.Evento("AUTOMAZIONE_FINITA", "id", "due", "nome", "y")));
    }

    private static Automazione conId(Automazione a) { a.id = "x1"; a.nome = "x"; return a; }

    private static final class StatoFinto implements Regole.Stato {
        public int batteria() { return 50; } public boolean inCarica() { return false; } public boolean bluetooth(String i) { return false; }
        public boolean wifi() { return true; } public boolean schermo() { return true; } public int volumeMusica() { return 0; }
        public boolean musica() { return false; } public boolean pausataDaNoi() { return false; } public int minuti() { return 600; }
        public int giorno() { return 0; } public String info(String c) { return ""; }
    }

    // Milano (Duomo), orari pubblici di alba e tramonto in UTC, tolleranza 6 minuti
    @Test public void albaETramonto() {
        double lat = 45.4642, lon = 9.19;
        long estate = java.time.LocalDate.of(2026, 6, 21).toEpochDay(), inverno = java.time.LocalDate.of(2026, 12, 21).toEpochDay();
        vicino(estate, 3, 35, Sole.quando(estate, lat, lon, true));
        vicino(estate, 19, 16, Sole.quando(estate, lat, lon, false));
        vicino(inverno, 7, 0, Sole.quando(inverno, lat, lon, true));
        vicino(inverno, 15, 43, Sole.quando(inverno, lat, lon, false));
        assertTrue(Sole.giorno((inverno * 86400 + 12 * 3600) * 1000, lat, lon));
        assertFalse(Sole.giorno((inverno * 86400 + 22 * 3600) * 1000, lat, lon));
        assertEquals(-1, Sole.quando(inverno, 80, 0, true));
    }

    private static void vicino(long giorno, int ore, int min, long vero) {
        long atteso = (giorno * 86400 + ore * 3600 + min * 60) * 1000;
        assertTrue("scarto di " + (vero - atteso) / 60000 + " minuti", Math.abs(vero - atteso) <= 6 * 60_000);
    }
}
