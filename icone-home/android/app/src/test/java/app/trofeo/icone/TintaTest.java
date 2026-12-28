package app.trofeo.icone;

import org.junit.Test;

import static org.junit.Assert.*;

public class TintaTest {
    private static final int FONDO = 0xFF1C2240, TINTA = 0xFFA9BCFF;

    @Test public void luce() {
        assertEquals(0f, Tinta.luce(0xFF000000), 0.001f);
        assertEquals(1f, Tinta.luce(0xFFFFFFFF), 0.001f);
    }

    @Test public void copertura() {
        assertEquals(0.5f, Tinta.copertura(new int[]{0xFF000000, 0}), 0.001f);
        assertEquals(0f, Tinta.copertura(new int[0]), 0f);
    }

    @Test public void mescolaAiLimiti() {
        assertEquals(FONDO, Tinta.mescola(FONDO, TINTA, -1));
        assertEquals(TINTA, Tinta.mescola(FONDO, TINTA, 2));
    }

    @Test public void unSimboloATintaUnitaDiventaPieno() {
        for (int c : new int[]{0xFFFFFFFF, 0xFF000000, 0xFF3366CC}) {
            int[] px = {c, c, 0};
            Tinta.maschera(px, true);
            assertEquals(0xFFFFFFFF, px[0]);
            assertEquals(0, px[2]);
        }
    }

    @Test public void leOmbreRestanoELoScuroSiInverte() {
        int[] chiaro = {0xFFFFFFFF, 0xFFFFFFFF, 0xFF888888};
        Tinta.maschera(chiaro, true);
        assertEquals(255, chiaro[0] >>> 24);
        assertTrue((chiaro[2] >>> 24) < 150);
        int[] scuro = {0xFF000000, 0xFF000000, 0xFF666666};
        Tinta.maschera(scuro, true);
        assertEquals(255, scuro[0] >>> 24);
        assertTrue((scuro[2] >>> 24) < 150);
    }

    /** Un quadrato 20x20 di un colore con un quadratino al centro. */
    private static int[] icona(int fondo, int centro) {
        int[] px = new int[400];
        for (int y = 0; y < 20; y++)
            for (int x = 0; x < 20; x++) px[y * 20 + x] = x >= 7 && x < 13 && y >= 7 && y < 13 ? centro : fondo;
        return px;
    }

    @Test public void scontornaToglieIlFondo() {
        int[] px = icona(0xFF1A73E8, 0xFFFFFFFF);
        assertTrue(Tinta.scontorna(px, 20));
        assertEquals(0, px[0]);
        assertEquals(0, px[3 * 20 + 3] >>> 24);
        assertEquals(255, px[10 * 20 + 10] >>> 24);
    }

    @Test public void unDisegnoPienoNonSiScontorna() {
        int[] px = new int[400];
        for (int i = 0; i < 400; i++) px[i] = (i * 7) % 3 == 0 ? 0xFF000000 : (i % 2 == 0 ? 0xFFFF0000 : 0xFF00FF00);
        int[] prima = px.clone();
        assertFalse(Tinta.scontorna(px, 20));
        assertArrayEquals(prima, px);
    }
}
