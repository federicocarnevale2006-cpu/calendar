package app.trofeo.icone;

import org.junit.Test;

import static org.junit.Assert.*;

public class TintaTest {
    private static final int L = 40, BLU = 0xFF1A73E8;

    /** Un quadrato di un colore con un quadrato al centro. */
    private static int[] icona(int fondo, int centro) {
        int[] px = new int[L * L];
        for (int y = 0; y < L; y++)
            for (int x = 0; x < L; x++) px[y * L + x] = x >= 14 && x < 26 && y >= 14 && y < 26 ? centro : fondo;
        return px;
    }

    private static final int CENTRO = 20 * L + 20, ANGOLO = 5 * L + 5;

    @Test public void luce() {
        assertEquals(0f, Tinta.luce(0xFF000000), 0.001f);
        assertEquals(1f, Tinta.luce(0xFFFFFFFF), 0.001f);
    }

    @Test public void mescolaAiLimiti() {
        assertEquals(BLU, Tinta.mescola(BLU, 0xFFFFFFFF, -1));
        assertEquals(0xFFFFFFFF, Tinta.mescola(BLU, 0xFFFFFFFF, 2));
    }

    @Test public void ilFondoSparisceEIlDisegnoResta() {
        Tinta.Strati s = Tinta.separa(icona(BLU, 0xFFFFFFFF), null, L);
        assertEquals(0f, s.copre[ANGOLO], 0.001f);
        assertEquals(1f, s.copre[CENTRO], 0.001f);
    }

    @Test public void bianchoSuColorePrendeIlColoreDelFondoNelleScure() {
        Tinta.Strati s = Tinta.separa(icona(BLU, 0xFFFFFFFF), null, L);
        int c = Tinta.scura(s)[CENTRO];
        assertTrue((c & 255) > ((c >> 16) & 255) + 40);   // e' diventato blu
    }

    @Test public void ilNeroDentroIlDisegnoRestaNero() {
        for (int fondo : new int[]{0xFFFFFFFF, BLU}) {
            int[] px = icona(fondo, 0xFFC8C8C8);
            for (int y = 17; y < 23; y++)
                for (int x = 17; x < 23; x++) px[y * L + x] = 0xFF050505;
            int[] esito = Tinta.colorata(Tinta.separa(px, null, L), 0xFFFF9040);
            assertTrue("nero", Tinta.luce(esito[CENTRO]) < 0.05f);
            assertTrue("chiaro", Tinta.luce(esito[20 * L + 15]) > 0.3f);
        }
    }

    @Test public void colorateSonoBianchePienoEIlFondoSiScurisce() {
        int[] esito = Tinta.colorata(Tinta.separa(icona(BLU, 0xFFFFFFFF), null, L), 0xFFFF9040);
        assertTrue(Tinta.luce(esito[CENTRO]) > 0.9f);
        assertTrue(Tinta.luce(Tinta.fondoColorato(0xFFF5F7FF)) <= 0.51f);
        assertEquals(BLU, Tinta.fondoColorato(BLU));
    }

    @Test public void neroSuBiancoSiInverte() {
        Tinta.Strati s = Tinta.separa(icona(0xFFFFFFFF, 0xFF000000), null, L);
        assertTrue(Tinta.luce(Tinta.scura(s)[CENTRO]) > 0.8f);
        assertTrue(Tinta.luce(Tinta.colorata(s, 0xFFA9BCFF)[CENTRO]) > 0.5f);
    }

    @Test public void iColoriRestanoNelleScure() {
        Tinta.Strati s = Tinta.separa(icona(0xFFFFFFFF, 0xFFE53935), null, L);
        assertEquals(0xFFE53935, Tinta.scura(s)[CENTRO]);
    }

    @Test public void leSfumatureRestanoNelleColorate() {
        int[] px = icona(0xFFFFFFFF, 0xFF2040C0);
        for (int y = 14; y < 26; y++)
            for (int x = 20; x < 26; x++) px[y * L + x] = 0xFF60B0F0;
        int[] esito = Tinta.colorata(Tinta.separa(px, null, L), 0xFFFF9040);
        float a = Tinta.luce(esito[20 * L + 16]), b = Tinta.luce(esito[20 * L + 23]);
        assertTrue(b > a + 0.08f);
    }

    @Test public void loStratoSeparatoDaLaForma() {
        int[] disegno = icona(0, 0xFFFFFFFF);
        Tinta.Strati s = Tinta.separa(icona(BLU, 0xFFFFFFFF), disegno, L);
        assertEquals(0f, s.copre[ANGOLO], 0f);
        assertEquals(1f, s.copre[CENTRO], 0f);
    }

    @Test public void unaImmaginePienaRestaIntera() {
        int[] px = new int[L * L];
        for (int i = 0; i < px.length; i++) px[i] = (i * 7) % 3 == 0 ? 0xFF000000 : (i % 2 == 0 ? 0xFFFF0000 : 0xFF00FF00);
        Tinta.Strati s = Tinta.separa(px, null, L);
        assertEquals(1f, s.copre[ANGOLO], 0f);
        assertEquals(1f, s.copre[CENTRO], 0f);
    }

    private static int[] quadrato(int lato, int da, int a) {
        int[] px = new int[lato * lato];
        for (int y = da; y < a; y++) for (int x = da; x < a; x++) px[y * lato + x] = 0xFF000000;
        return px;
    }

    @org.junit.Test public void ilBordoVuotoSiTrovaSoloSePiccolo() {
        org.junit.Assert.assertEquals(5, Tinta.margine(quadrato(100, 5, 95), 100));
        org.junit.Assert.assertEquals(0, Tinta.margine(quadrato(100, 30, 70), 100));
        org.junit.Assert.assertEquals(0, Tinta.margine(new int[100], 10));
        int[] tonda = new int[100 * 100];
        for (int y = 0; y < 100; y++)
            for (int x = 0; x < 100; x++)
                if (Math.hypot(x - 49.5, y - 49.5) <= 45) tonda[y * 100 + x] = 0xFFFFFFFF;
        org.junit.Assert.assertEquals(0, Tinta.margine(tonda, 100));
    }
}
