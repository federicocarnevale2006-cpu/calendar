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

    @Test public void simboloChiaroEScuroRestanoVisibili() {
        for (int c : new int[]{0xFFFFFFFF, 0xFF000000}) {
            int[] px = {c};
            Tinta.simbolo(px, TINTA);
            assertEquals(TINTA, px[0]);
        }
    }

    @Test public void simboloTieneLaTrasparenza() {
        int[] px = {0, 0x80FFFFFF};
        Tinta.simbolo(px, TINTA);
        assertEquals(0, px[0]);
        assertEquals(0x80, px[1] >>> 24);
    }

    @Test public void dueToniInverteLeIconeChiare() {
        // fondo bianco con poco nero: il bianco diventa il fondo scuro, il nero la tinta
        int[] px = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000};
        Tinta.dueToni(px, FONDO, TINTA);
        assertEquals(FONDO, px[0]);
        assertEquals(TINTA, px[3]);
    }

    @Test public void dueToniIconaScura() {
        int[] px = {0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF};
        Tinta.dueToni(px, FONDO, TINTA);
        assertEquals(FONDO, px[0]);
        assertEquals(TINTA, px[3]);
    }

    @Test public void dueToniAllargaIlContrasto() {
        int[] px = {0xFF404040, 0xFF404040, 0xFF909090};
        Tinta.dueToni(px, FONDO, TINTA);
        assertEquals(FONDO, px[0]);
        assertEquals(TINTA, px[2]);
    }
}
