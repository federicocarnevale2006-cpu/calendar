package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class FlussoTest {
    private static Blocco b(String t, String... p) { return new Blocco(t, p); }
    private static Blocco az(String n) { return b("AZ", "n", n); }
    private static Blocco se(String v) { return b("SE", "v", v); }

    private static String giro(Blocco... l) {
        StringBuilder s = new StringBuilder();
        try { Flusso.esegui(Arrays.asList(l), x -> x.s("v").equals("si"), x -> s.append(x.s("n"))); }
        catch (InterruptedException e) { throw new AssertionError(e); }
        return s.toString();
    }

    @Test public void seEAltrimenti() {
        assertEquals("ac", giro(se("si"), az("a"), b("ALTRIMENTI"), az("b"), b("FINE_SE"), az("c")));
        assertEquals("bc", giro(se("no"), az("a"), b("ALTRIMENTI"), az("b"), b("FINE_SE"), az("c")));
    }

    @Test public void seAnnidati() {
        assertEquals("d", giro(se("no"), se("si"), az("a"), b("ALTRIMENTI"), az("b"), b("FINE_SE"), az("c"), b("FINE_SE"), az("d")));
    }

    @Test public void ripetiAncheAnnidato() {
        assertEquals("abbabbf", giro(b("RIPETI", "volte", "2"), az("a"), b("RIPETI", "volte", "2"), az("b"), b("FINE_RIPETI"), b("FINE_RIPETI"), az("f")));
        assertEquals("f", giro(b("RIPETI", "volte", "0"), az("a"), b("FINE_RIPETI"), az("f")));
    }

    @Test public void esciFerma() { assertEquals("a", giro(az("a"), b("ESCI"), az("b"))); }

    @Test public void blocchiSpaiatiNonRompono() {
        assertEquals("", giro(se("no"), az("a")));
        assertEquals("a", giro(b("FINE_SE"), b("FINE_RIPETI"), az("a")));
    }

    @Test public void nonGiraAllInfinito() {
        List<Blocco> l = new ArrayList<>();
        for (int i = 0; i < 5; i++) l.add(b("RIPETI", "volte", "100"));
        l.add(az("x"));
        for (int i = 0; i < 5; i++) l.add(b("FINE_RIPETI"));
        assertTrue(giro(l.toArray(new Blocco[0])).length() <= Flusso.MAX_PASSI);
    }

    @Test public void rientri() {
        assertArrayEquals(new int[]{0, 1, 0, 1, 0}, Flusso.rientri(Arrays.asList(se("si"), az("a"), b("ALTRIMENTI"), az("b"), b("FINE_SE"))));
    }

    @Test public void variabili() {
        assertTrue(Regole.confronta("10", "maggiore di", "9"));
        assertTrue(Regole.confronta("2,0", "uguale a", "2"));
        assertTrue(Regole.confronta("Casa", "uguale a", "casa"));
        assertFalse(Regole.confronta("abc", "maggiore di", "1"));
        assertEquals("3", Regole.somma("2", "1"));
        assertEquals("-1", Regole.somma("", "-1"));
        assertEquals("2.5", Regole.somma("2", "0,5"));
    }

    @Test public void segnapostoVariabile() {
        assertEquals("Sono 3 e {boh}", Regole.riempi("Sono {v:giri} e {boh}", "", "", 0, "", n -> n.equals("giri") ? "3" : "?"));
        assertEquals("{v:x}", Regole.riempi("{testo}", "", "", 0, "{v:x}", n -> "segreto"));
    }

    @Test public void condizioneDentroIlSe() {
        Blocco c = Regole.condizione(b("SE", "c_tipo", "S_VAR", "c_nome", "n", "c_confronto", "uguale a"));
        assertEquals("S_VAR", c.tipo);
        assertEquals("n", c.s("nome"));
    }

    @Test public void soloHttps() throws Exception {
        assertEquals("esempio.it", Web.indirizzo("https://esempio.it/a").getHost());
        for (String no : new String[]{"http://esempio.it", "file:///etc/passwd", "https://a:b@esempio.it", "esempio.it"}) {
            try { Web.indirizzo(no); throw new AssertionError(no); }
            catch (Exception atteso) { /* giusto così */ }
        }
    }

    @Test public void ogniCategoriaInElenco() {
        for (Catalogo.Tipo t : Catalogo.TUTTI)
            assertTrue(t.id + " " + t.gruppo, Arrays.asList(Catalogo.CATEGORIE[t.genere]).contains(t.gruppo));
        assertNull(Catalogo.tipo(Catalogo.FAI, "NON_ESISTE"));
    }
}
