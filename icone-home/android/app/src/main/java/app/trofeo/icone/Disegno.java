package app.trofeo.icone;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Ridisegna l'icona di un'app nel colore scelto. L'app vera non viene toccata. */
final class Disegno {
    private Disegno() {}

    static Bitmap icona(Drawable originale, Colore colore, int lato) {
        Bitmap esito = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888);
        Canvas tela = new Canvas(esito);
        Path forma = new Path();
        forma.addRoundRect(0, 0, lato, lato, lato * 0.26f, lato * 0.26f, Path.Direction.CW);
        tela.clipPath(forma);

        AdaptiveIconDrawable a = originale instanceof AdaptiveIconDrawable ? (AdaptiveIconDrawable) originale : null;
        if (colore.tinta == 0) {
            if (a != null) {
                strato(tela, a.getBackground(), lato);
                strato(tela, a.getForeground(), lato);
            } else {
                piena(tela, originale, lato);
            }
            return esito;
        }
        tela.drawColor(colore.fondo);

        // 1) l'app ha gia' il suo simbolo a un colore (Android 13+): il risultato migliore
        if (a != null && Build.VERSION.SDK_INT >= 33 && a.getMonochrome() != null) {
            Drawable m = a.getMonochrome().mutate();
            m.setTintMode(PorterDuff.Mode.SRC_IN);
            m.setTint(colore.tinta);
            strato(tela, m, lato);
            return esito;
        }
        // 2) simbolo separato dal fondo: si colora solo il simbolo
        if (a != null && a.getForeground() != null) {
            Bitmap fg = vuota(lato);
            strato(new Canvas(fg), a.getForeground(), lato);
            int[] px = pixel(fg);
            float quanto = Tinta.copertura(px);
            if (quanto > 0.02f && quanto < 0.85f) {
                Tinta.simbolo(px, colore.tinta);
                stendi(tela, px, lato);
                return esito;
            }
        }
        // 3) icona tutta d'un pezzo: due toni
        Bitmap intera = vuota(lato);
        Canvas c = new Canvas(intera);
        if (a != null) {
            strato(c, a.getBackground(), lato);
            strato(c, a.getForeground(), lato);
        } else {
            piena(c, originale, lato);
        }
        int[] px = pixel(intera);
        Tinta.dueToni(px, colore.fondo, colore.tinta);
        stendi(tela, px, lato);
        return esito;
    }

    private static Bitmap vuota(int lato) {
        return Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888);
    }

    private static int[] pixel(Bitmap b) {
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        return px;
    }

    private static void stendi(Canvas tela, int[] px, int lato) {
        Bitmap b = Bitmap.createBitmap(px, lato, lato, Bitmap.Config.ARGB_8888);
        tela.drawBitmap(b, 0, 0, new Paint());
    }

    /** Gli strati delle icone moderne sono piu' grandi del riquadro visibile (108 contro 72). */
    private static void strato(Canvas tela, Drawable d, int lato) {
        if (d == null) return;
        int oltre = lato / 4;
        d.setBounds(-oltre, -oltre, lato + oltre, lato + oltre);
        d.draw(tela);
    }

    private static void piena(Canvas tela, Drawable d, int lato) {
        d.setBounds(0, 0, lato, lato);
        d.draw(tela);
    }
}
