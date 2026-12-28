package app.trofeo.icone;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class SfocaturaTest {
    @Test public void coloreUnicoRestaUguale() {
        int[] px = new int[20];
        Arrays.fill(px, 0xFF336699);
        Sfocatura.sfoca(px, 5, 4, 3);
        for (int c : px) assertEquals(0xFF336699, c);
    }

    @Test public void mescolaIVicini() {
        int[] px = {0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFF000000, 0xFF000000};
        Sfocatura.sfoca(px, 5, 1, 1);
        assertTrue((px[2] & 255) < 255);
        assertTrue((px[1] & 255) > 0);
    }

    @Test public void raggioZeroNonCambiaNiente() {
        int[] px = {1, 2};
        Sfocatura.sfoca(px, 2, 1, 0);
        assertArrayEquals(new int[]{1, 2}, px);
    }
}
