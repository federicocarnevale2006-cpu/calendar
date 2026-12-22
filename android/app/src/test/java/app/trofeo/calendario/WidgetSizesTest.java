package app.trofeo.calendario;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

/** Prova automatica del widget: qualunque sia il riquadro vero, la misura scelta deve avere le proporzioni del widget (verticale). */
public class WidgetSizesTest {
    // (larghezza, altezza) verticale e orizzontale dichiarati da telefoni tipici
    private static final float[][] DECL = {
        {368, 202, 460, 115}, {320, 330, 460, 160}, {366, 200, 460, 115}, {170, 170, 340, 170},
        {220, 220, 400, 110}, {300, 400, 460, 200}, {360, 520, 460, 260}, {250, 250, 412, 150},
    };

    @Test public void scalaSempreConProporzioniGiuste() {
        for (float[] d : DECL) {
            List<float[]> keys = WidgetSizes.ladder(d[0], d[1], d[2], d[3]);
            assertTrue(keys.size() >= 4);
            float want = d[1] / d[0];
            // il riquadro vero puo' essere piu' piccolo o un poco piu' grande/stretto della misura dichiarata
            for (float fw = 0.80f; fw <= 1.15f; fw += 0.01f)
                for (float fh = 0.80f; fh <= 1.15f; fh += 0.01f) {
                    float w = d[0] * fw, h = d[1] * fh;
                    float[] k = WidgetSizes.pick(keys, w, h);
                    float got = k[1] / k[0];
                    // se il riquadro si e' ristretto tanto da non far entrare nemmeno 60%, si accetta la scala piu' piccola
                    assertEquals("riquadro " + w + "x" + h + " su " + d[0] + "x" + d[1] + " scelta " + k[0] + "x" + k[1], want, got, want * 0.08f);
                }
        }
    }

    @Test public void riquadroIdenticoOLievementePiuPiccolo() {
        for (float[] d : DECL)
            for (float delta = 0; delta <= 12; delta++) {
                float[] k = WidgetSizes.pick(WidgetSizes.ladder(d[0], d[1], d[2], d[3]), d[0] - delta, d[1] - delta);
                assertTrue("non deve prendere l'orizzontale: " + k[0] + "x" + k[1], k[1] / k[0] > (d[1] / d[0]) * 0.85f);
            }
    }

    @Test public void misureSempreValide() {
        for (float[] d : DECL)
            for (float[] k : WidgetSizes.ladder(d[0], d[1], d[2], d[3])) { assertTrue(k[0] >= 40 && k[1] >= 40); }
        assertTrue(WidgetSizes.ladder(40, 40, 0, 0).size() >= 1);
    }

    @Test public void senzaQuestaScalaIlBugCapitava() {
        // dimostra che la prova serve: con le sole misure esatte e un riquadro di 2 dp piu' piccolo, si sceglieva l'orizzontale
        List<float[]> esatte = new java.util.ArrayList<>();
        esatte.add(new float[]{368, 202}); esatte.add(new float[]{460, 115});
        float[] k = WidgetSizes.pick(esatte, 366, 200);
        assertEquals(460f, k[0], 0.1f);
    }
}
