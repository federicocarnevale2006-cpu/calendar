package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class UltimeTest {
    @Test public void sonno() {
        assertEquals(0, Sonno.mancano(23 * 60, 45, 45, 22 * 60, 8 * 60));
        assertEquals(15, Sonno.mancano(23 * 60, 30, 45, 22 * 60, 8 * 60));
        assertEquals(0, Sonno.mancano(2 * 60, 100, 45, 22 * 60, 8 * 60));
        assertEquals(7 * 60, Sonno.mancano(15 * 60, 90, 45, 22 * 60, 8 * 60));   // di giorno: si aspetta la sera
    }

    @Test public void attivita() {
        Attivita a = new Attivita();
        String s = null;
        for (int i = 0; i < 20; i++) s = a.passo(i * 1000);
        assertEquals("a piedi", s);
        assertNull(a.tic(100_000));
        assertEquals("fermo", a.tic(300_000));
        assertEquals("in auto", a.velocita(400_000, 12));
        assertNull(a.velocita(500_000, 0));              // semaforo
        assertNull(a.passo(501_000));
        assertEquals("fermo", a.velocita(701_000, 0));
    }

    @Test public void pacco() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "ciao \"x\""); m.put("n", 7); m.put("l", 5L); m.put("b", true);
        assertEquals(m, Pacco.apri(Pacco.chiudi(m)));
        m.put("x", new int[0]);
        assertThrows(IllegalArgumentException.class, () -> Pacco.chiudi(m));
    }
}
