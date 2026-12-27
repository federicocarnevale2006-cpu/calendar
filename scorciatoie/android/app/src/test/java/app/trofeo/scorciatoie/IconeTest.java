package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class IconeTest {
    @Test public void ogniVoceHaIlSuoSimboloEInUnaCategoriaNonSiRipete() {
        Map<String, String> usati = new HashMap<>();
        for (Catalogo.Tipo t : Catalogo.TUTTI) {
            String s = Icone.simbolo(t.id);
            assertNotNull(t.id, s);
            assertNotNull(t.gruppo, Icone.simbolo(t.gruppo));
            String altro = usati.put(t.genere + t.gruppo + s, t.id);
            assertNull(t.id + " ha lo stesso simbolo di " + altro, altro);
        }
    }
}
