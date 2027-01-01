package app.trofeo.icone;

import org.junit.Test;

import static org.junit.Assert.*;

public class ColorateTest {
    private static final int L = 80, ARANCIO = 0xFFE0663C, BIANCO = 0xFFFFFFFF, NERO = 0xFF050505;

    private static int[] tinta(int colore) {
        int[] px = new int[L * L];
        java.util.Arrays.fill(px, colore);
        return px;
    }

    private static void quadrato(int[] px, int da, int a, int colore) {
        for (int y = da; y < a; y++)
            for (int x = da; x < a; x++) px[y * L + x] = colore;
    }

    private static int punto(int[] px, int x, int y) {
        return px[y * L + x];
    }

    private static int copre(int[] esito, int x, int y) {
        return punto(esito, x, y) >>> 24;
    }

    /** Qualunque siano fondo e logo, il fondo lascia vedere il colore e il logo e' bianco. */
    @Test public void ogniFondoSparisceEIlLogoDiventaBianco() {
        int[][] coppie = {{BIANCO, NERO}, {NERO, BIANCO}, {BIANCO, 0xFF5522AA}, {0xFFC62828, BIANCO}};
        for (int[] c : coppie) {
            int[] px = tinta(c[0]);
            quadrato(px, 24, 56, c[1]);
            int[] esito = Colorate.disegna(px, null, L, ARANCIO);
            assertEquals(0, copre(esito, 10, 40));
            assertTrue(copre(esito, 40, 40) > 240);
            assertEquals(0xFFFFFF, punto(esito, 40, 40) & 0xFFFFFF);
        }
    }

    @Test public void unLogoCheArrivaAiLatiNonDiventaUnaFoto() {
        int[] px = tinta(BIANCO);
        for (int i = 0; i < L; i++)
            for (int k = 36; k < 44; k++) {
                px[i * L + k] = NERO;
                px[k * L + i] = NERO;
            }
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        assertEquals(0, copre(esito, 15, 15));
        assertTrue(copre(esito, 40, 20) > 240);
    }

    @Test public void laScrittaNeraDentroUnaTesseraBiancaSiLegge() {
        int[] px = tinta(0xFF7030C0);
        quadrato(px, 20, 60, BIANCO);
        quadrato(px, 36, 44, NERO);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        assertTrue(copre(esito, 25, 25) > 240);
        assertEquals(0, copre(esito, 40, 40));
    }

    @Test public void ancheUnaFotoPrendeIlColoreScelto() {
        java.util.Random caso = new java.util.Random(7);
        int[] px = new int[L * L];
        for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | caso.nextInt(0x1000000);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        float minimo = 1, massimo = 0;
        for (int p : esito) {
            assertEquals(255, p >>> 24);
            assertTrue(((p >> 16) & 255) >= (p & 255));       // tutto nei toni dell'arancio
            minimo = Math.min(minimo, Tinta.luce(p));
            massimo = Math.max(massimo, Tinta.luce(p));
        }
        assertTrue(minimo > 0.05f && massimo - minimo > 0.5f);
    }

    @Test public void ancheUnFondoSfumatoInDiagonaleSparisce() {
        int[] px = new int[L * L];
        for (int y = 0; y < L; y++)
            for (int x = 0; x < L; x++) px[y * L + x] = Tinta.mescola(0xFFE0309A, 0xFF4020C0, (x + y) / (2f * L));
        quadrato(px, 24, 56, BIANCO);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        assertTrue(copre(esito, 14, 14) < 20 && copre(esito, 66, 40) < 20);
        assertTrue(copre(esito, 40, 40) > 240);
    }

    @Test public void leSfumatureDentroIlLogoRestano() {
        for (int[] c : new int[][]{{BIANCO, 0xFF101040, 0xFF4060E0}, {NERO, 0xFFF0F0F0, 0xFF808080}}) {
            int[] px = tinta(c[0]);
            quadrato(px, 20, 60, c[1]);
            quadrato(px, 32, 48, c[2]);
            int[] esito = Colorate.disegna(px, null, L, ARANCIO);
            assertTrue(Tinta.luce(punto(esito, 25, 25)) > Tinta.luce(punto(esito, 40, 40)) + 0.1f);
            assertTrue(Tinta.luce(punto(esito, 25, 25)) > 0.9f);
        }
    }

    /** La fotocamera: riquadro argento e obiettivo scuro. Il riquadro prende il colore, l'obiettivo e' chiaro. */
    @Test public void colFondoChiaroSiFaIlContrario() {
        int[] px = tinta(0xFFE8E8EC);
        quadrato(px, 14, 66, 0xFF404048);
        quadrato(px, 28, 52, 0xFF101014);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        float fondo = luceSulRiquadro(esito, 4, 40), obiettivo = luceSulRiquadro(esito, 40, 40);
        assertTrue(fondo < 0.55f);
        assertTrue(obiettivo > fondo + 0.3f);
    }

    /** Un disegno colorato su fondo chiaro: cambia il fondo, le ombre del soggetto non si rovesciano. */
    @Test public void unDisegnoColoratoSuFondoChiaroNonSiRovescia() {
        java.util.Random caso = new java.util.Random(5);
        int[] px = tinta(0xFFFFE9A0);
        for (int y = 10; y < 70; y++)
            for (int x = 10; x < 70; x++)                      // soggetto colorato e pieno di dettagli
                px[y * L + x] = 0xFF000000 | (60 + caso.nextInt(120)) << 16 | caso.nextInt(60) << 8 | caso.nextInt(90);
        quadrato(px, 30, 40, 0xFF200000);
        quadrato(px, 44, 54, 0xFFFFD0D0);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        assertTrue(luceSulRiquadro(esito, 4, 40) < 0.6f);
        assertTrue(luceSulRiquadro(esito, 49, 49) > luceSulRiquadro(esito, 35, 35) + 0.3f);
    }

    @Test public void nessunBordoBianco() {
        java.util.Random caso = new java.util.Random(3);
        int[] px = new int[L * L];
        for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | caso.nextInt(0x1000000);
        for (int i = 0; i < L; i++)
            for (int k = 0; k < 6; k++)
                px[k * L + i] = px[(L - 1 - k) * L + i] = px[i * L + k] = px[i * L + L - 1 - k] = BIANCO;
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        for (int i = 4; i < L - 4; i++)
            for (int[] p : new int[][]{{i, 2}, {i, L - 3}, {2, i}, {L - 3, i}})
                assertTrue(luceSulRiquadro(esito, p[0], p[1]) < 0.55f);
    }

    @Test public void unOrloLucidoAttornoSparisceMaIlLogoResta() {
        int[] px = tinta(0xFF3050C0);
        for (int i = 0; i < L; i++)
            for (int k = 2; k < 7; k++)
                if (i >= 2 && i < L - 2)
                    px[k * L + i] = px[(L - 1 - k) * L + i] = px[i * L + k] = px[i * L + L - 1 - k] = BIANCO;
        quadrato(px, 28, 52, BIANCO);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        assertEquals(0, copre(esito, 40, 4));
        assertEquals(0, copre(esito, 4, 40));
        assertTrue(copre(esito, 40, 40) > 240);
    }

    /** La luce di un punto come si vede, posato sul riquadro colorato. */
    private static float luceSulRiquadro(int[] esito, int x, int y) {
        int p = punto(esito, x, y);
        return Tinta.luce(Tinta.mescola(Tinta.fondoColorato(ARANCIO), p | 0xFF000000, (p >>> 24) / 255f));
    }

    @Test public void unaSagomaDiventaBianca() {
        int[] px = tinta(0);
        quadrato(px, 20, 60, 0xFF2244AA);
        int[] esito = Colorate.disegna(px, null, L, ARANCIO);
        assertTrue(copre(esito, 40, 40) == 255 && copre(esito, 5, 5) == 0);
    }

    @Test public void ilColoreChiarissimoSiScurisceQuantoBasta() {
        assertTrue(Tinta.luce(Tinta.fondoColorato(0xFFF5F7FF)) <= 0.51f);
        assertEquals(0xFF1A73E8, Tinta.fondoColorato(0xFF1A73E8));
    }
}
