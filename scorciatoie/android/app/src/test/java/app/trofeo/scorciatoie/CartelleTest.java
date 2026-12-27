package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CartelleTest {
    private static Map<String, String> m(String... c) {
        Map<String, String> r = new HashMap<>();
        for (int i = 0; i + 1 < c.length; i += 2) r.put(c[i], c[i + 1]);
        return r;
    }

    @Test public void unFileNuovoContaSoloQuandoSiFerma() {
        Cartelle c = new Cartelle();
        assertTrue(c.controlla(m("vecchio", "1")).isEmpty());
        assertTrue(c.controlla(m("vecchio", "1", "nuovo", "10")).isEmpty());   // appena comparso
        assertTrue(c.controlla(m("vecchio", "1", "nuovo", "20")).isEmpty());   // cresce ancora
        assertEquals(Collections.singletonList("nuovo"), c.controlla(m("vecchio", "1", "nuovo", "20")));
        assertTrue(c.controlla(m("vecchio", "1", "nuovo", "20")).isEmpty());   // una volta sola
    }
}
