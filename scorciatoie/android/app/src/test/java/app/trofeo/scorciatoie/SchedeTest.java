package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class SchedeTest {
    private static List<Automazione> modelli() {
        List<Automazione> l = new ArrayList<>();
        int n = 0;
        for (Modelli.Modello m : Modelli.tutti()) for (Automazione a : m.cose) { a.id = "a" + n++; l.add(a); }
        return l;
    }

    @Test public void unaSchedaPerArgomento() {
        List<String> titoli = new ArrayList<>();
        for (Schede.Scheda s : Schede.raggruppa(modelli())) titoli.add(s.titolo);
        assertEquals("[Cuffie, Musica col volume, VPN senza pubblicità, Silenzioso al lavoro, Salva il testo, Batteria scarica, Notte]", titoli.toString());
    }

    @Test public void nienteVaPerso() {
        int n = 0;
        for (Schede.Scheda s : Schede.raggruppa(modelli())) n += s.casi.size();
        assertEquals(modelli().size(), n);
    }

    @Test public void cuffieDiverseStannoSeparate() {
        Automazione a = new Automazione(), b = new Automazione();
        a.id = "a"; b.id = "b";
        a.quando.add(new Blocco("BT_ON", "disp", "AA"));
        b.quando.add(new Blocco("BT_ON", "disp", "BB"));
        assertEquals(2, Schede.raggruppa(java.util.Arrays.asList(a, b)).size());
    }

    @Test public void eventiMescolatiStannoDaSoli() {
        Automazione a = new Automazione();
        a.id = "x";
        a.quando.add(new Blocco("WIFI_ON"));
        a.quando.add(new Blocco("CARICA_ON"));
        assertEquals("a:x", Schede.chiave(a));
    }

    @Test public void poche_parole() {
        Automazione a = modelli().get(0);
        assertEquals("Collegato", Schede.quando(a));
        assertEquals("Volume 100% · Scegli l'app", Schede.fai(a));
    }

    @Test public void ilGruppoSiSalvaESiRilegge() {
        Automazione a = modelli().get(0);
        a.gruppo = "Auto";
        Automazione b = Automazione.leggiTutte(Automazione.scriviTutte(java.util.Collections.singletonList(a))).get(0);
        assertEquals("Auto", b.gruppo);
    }

    @Test public void ogniVoceHaUnDisegnoEsistente() {
        for (Catalogo.Tipo t : Catalogo.TUTTI) {
            String i = Schede.icona(t);
            assertNotNull(i);
            org.junit.Assert.assertTrue(i, new java.io.File("src/main/res/drawable/ic_l_" + i + ".xml").exists());
        }
    }
}
