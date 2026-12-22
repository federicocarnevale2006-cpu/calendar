package app.trofeo.calendario;

import java.util.ArrayList;
import java.util.List;

/**
 * Logica PURA (senza Android) con cui si scelgono le misure del widget. Sta a parte per poterla provare in automatico
 * prima di ogni versione (vedi WidgetSizesTest).
 */
final class WidgetSizes {
    private WidgetSizes() { }

    /** Scala di misure (dp) da dare al launcher: verticale x {0.97, 0.9, 0.8, 0.6} + una orizzontale, se e' davvero un'altra forma. */
    static List<float[]> ladder(float pw, float ph, float lw, float lh) {
        List<float[]> out = new ArrayList<>();
        for (float f : new float[]{0.97f, 0.9f, 0.8f, 0.6f}) add(out, pw * f, ph * f);
        if (lw > 0 && Math.abs(lh / lw - ph / pw) > 0.08f) add(out, lw * 0.97f, lh * 0.97f);
        return out;
    }

    private static void add(List<float[]> out, float w, float h) {
        float fw = Math.max(40f, (float) Math.floor(w)), fh = Math.max(40f, (float) Math.floor(h));
        for (float[] x : out) if (Math.abs(x[0] - fw) < 1 && Math.abs(x[1] - fh) < 1) return;
        out.add(new float[]{fw, fh});
    }

    /**
     * Simula la scelta del launcher (Android 12+), come la intendiamo: fra le misure che ENTRANO nel riquadro vero
     * (larghezza e altezza non maggiori) vince quella di area maggiore; se nessuna entra vince quella di area MINORE.
     * E' un'ipotesi prudente: la prova verifica che anche cosi' la scelta abbia le proporzioni giuste.
     */
    static float[] pick(List<float[]> keys, float w, float h) {
        float[] best = null;
        for (float[] k : keys) if (k[0] <= w && k[1] <= h && (best == null || k[0] * k[1] > best[0] * best[1])) best = k;
        if (best != null) return best;
        for (float[] k : keys) if (best == null || k[0] * k[1] < best[0] * best[1]) best = k;
        return best;
    }
}
