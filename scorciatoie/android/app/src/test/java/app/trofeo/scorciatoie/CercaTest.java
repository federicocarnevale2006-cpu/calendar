package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class CercaTest {
    @Test public void trovaDoveSta() {
        int[] g = new int[20 * 10];
        for (int j = 0; j < 3; j++) for (int i = 0; i < 4; i++) g[(5 + j) * 20 + 11 + i] = 200 + i + j;
        int[] p = new int[12];
        for (int j = 0; j < 3; j++) for (int i = 0; i < 4; i++) p[j * 4 + i] = 200 + i + j;
        assertArrayEquals(new int[]{13, 6}, Cerca.trova(g, 20, 10, p, 4, 3, 10));
        for (int i = 0; i < 12; i++) p[i] = 90;
        assertNull(Cerca.trova(g, 20, 10, p, 4, 3, 10));
    }

    @Test public void numeriEComandi() throws Exception {
        assertArrayEquals(new double[]{3, 5.5, -2}, Cerca.numeri("3, 5.5; ciao\n-2"), 0.001);
        assertEquals("ime set 'com.a.tastiera/.Servizio'", Comandi.tastiera("com.a.tastiera/.Servizio"));
        assertThrows(Exception.class, () -> Comandi.tastiera("a/b'; reboot"));
        assertEquals("pm clear com.esempio.app", Comandi.cancellaDati("com.esempio.app", "x.y"));
        assertThrows(Exception.class, () -> Comandi.cancellaDati("x.y", "x.y"));
        assertThrows(Exception.class, () -> Comandi.cancellaDati("com.android.systemui", "x.y"));
    }

    @Test public void vaiA() throws Exception {
        List<Blocco> l = new ArrayList<>();
        for (String t : new String[]{"X", "RIPETI", "VAI_A", "Y", "FINE_RIPETI", "Z", "ETICHETTA", "W"}) l.add(new Blocco(t));
        l.get(1).p.put("volte", "3");
        l.get(2).p.put("nome", "fine");
        l.get(6).p.put("nome", "Fine");
        List<String> fatto = new ArrayList<>();
        Flusso.esegui(l, b -> true, b -> fatto.add(b.tipo));
        assertEquals("[X, W]", fatto.toString());
    }
}
