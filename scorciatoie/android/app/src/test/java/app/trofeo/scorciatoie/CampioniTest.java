package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class CampioniTest {
    private static List<Float> passa(int hz, int quanti, int pezzo) throws Exception {
        List<Float> fuori = new ArrayList<>();
        Campioni c = new Campioni(pezzo, (a, n) -> { for (int i = 0; i < n; i++) fuori.add(a[i]); });
        for (int i = 0; i < quanti; i++) c.dai(0.5f, hz);
        c.fine();
        return fuori;
    }

    @Test public void unSecondoRestaUnSecondo() throws Exception {
        for (int hz : new int[]{8000, 16000, 44100, 48000}) {
            List<Float> f = passa(hz, hz, 1000);
            assertEquals(String.valueOf(hz), 16000, f.size(), 1);
            for (float v : f) assertEquals(0.5f, v, 0.001f);
        }
    }
}
