package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ElencoTest {
    private static List<String> prova(String... tipi) throws Exception {
        List<Blocco> l = new ArrayList<>();
        for (String t : tipi) l.add(new Blocco(t));
        List<String> fatto = new ArrayList<>();
        String[] voce = {""};
        Flusso.esegui(l, b -> "c".equals(voce[0]) == false, b -> fatto.add(b.tipo + ":" + voce[0]), new Flusso.Elenco() {
            @Override public List<String> voci(Blocco b) { return Arrays.asList("a", "b", "c"); }
            @Override public void metti(Blocco b, String v) { voce[0] = v; }
        });
        return fatto;
    }

    @Test public void unGiroPerVoce() throws Exception {
        assertEquals(Arrays.asList("X:a", "X:b", "X:c", "Y:c"), prova("PER_OGNI", "X", "FINE_PER", "Y"));
        assertEquals(Arrays.asList("X:a", "X:b"), prova("PER_OGNI", "SE", "X", "FINE_SE", "FINE_PER"));
        assertEquals(Arrays.asList("X:a", "Y:a"), prova("PER_OGNI", "X", "INTERROMPI", "FINE_PER", "Y"));
    }

    @Test public void iComandiNonAccettanoTrucchi() throws Exception {
        assertEquals("pm disable-user --user 0 com.esempio.app", Comandi.app("com.esempio.app", false, "app.trofeo.scorciatoie"));
        assertThrows(Exception.class, () -> Comandi.app("a.b; reboot", false, "x.y"));
        assertThrows(Exception.class, () -> Comandi.app("com.android.systemui", false, "x.y"));
        assertThrows(Exception.class, () -> Comandi.app("app.trofeo.scorciatoie", false, "app.trofeo.scorciatoie"));
        assertEquals("wm density reset", Comandi.densita("torna normale", 400));
        assertEquals("settings put system font_scale 1.15", Comandi.carattere("grande"));
    }
}
