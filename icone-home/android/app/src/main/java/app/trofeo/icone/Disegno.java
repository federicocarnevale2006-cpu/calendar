package app.trofeo.icone;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Ridisegna l'icona di un'app nel colore scelto. L'app vera non viene toccata. */
final class Disegno {
    private Disegno() {}

    /** «trasparenza» (da 0 a 100) rende di vetro il riquadro dietro al simbolo. */
    static Bitmap icona(Drawable originale, Colore colore, int lato, int trasparenza) {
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
        Paint sfumatura = new Paint(Paint.DITHER_FLAG);
        sfumatura.setShader(new LinearGradient(0, 0, 0, lato, Tinta.mescola(colore.fondo, 0xFFFFFFFF, 0.07f),
                colore.sfondo, Shader.TileMode.CLAMP));
        sfumatura.setAlpha(255 - trasparenza * 200 / 100);
        tela.drawRect(0, 0, lato, lato, sfumatura);
        if (trasparenza > 0) {
            Paint filo = new Paint(Paint.ANTI_ALIAS_FLAG);
            filo.setStyle(Paint.Style.STROKE);
            filo.setStrokeWidth(3);
            filo.setColor((trasparenza * 140 / 100) << 24 | 0xFFFFFF);
            tela.drawPath(forma, filo);
        }

        // il simbolo: bianco su trasparente, poi si accende col colore scelto
        Bitmap simbolo = vuota(lato);
        Canvas su = new Canvas(simbolo);
        // 1) l'app ha gia' il suo simbolo a un colore (Android 13+): il risultato migliore
        if (a != null && Build.VERSION.SDK_INT >= 33 && a.getMonochrome() != null) {
            Drawable m = a.getMonochrome().mutate();
            m.setTintMode(PorterDuff.Mode.SRC_IN);
            m.setTint(0xFFFFFFFF);
            strato(su, m, lato);
        } else {
            int[] px = null;
            // 2) simbolo separato dal fondo nell'icona stessa
            if (a != null && a.getForeground() != null) {
                Bitmap fg = vuota(lato);
                strato(new Canvas(fg), a.getForeground(), lato);
                int[] p = pixel(fg);
                float quanto = Tinta.copertura(p);
                if (quanto > 0.04f && quanto < 0.7f) {
                    px = p;
                    Tinta.maschera(px, true);
                }
            }
            // 3) icona tutta d'un pezzo: si toglie il fondo guardando il bordo
            if (px == null) {
                Bitmap intera = vuota(lato);
                Canvas c = new Canvas(intera);
                if (a != null) {
                    strato(c, a.getBackground(), lato);
                    strato(c, a.getForeground(), lato);
                } else {
                    piena(c, originale, lato);
                }
                px = pixel(intera);
                if (Tinta.copertura(px) < 0.7f) Tinta.maschera(px, true);        // gia' una sagoma
                else Tinta.maschera(px, Tinta.scontorna(px, lato));
            }
            su.drawBitmap(Bitmap.createBitmap(px, lato, lato, Bitmap.Config.ARGB_8888), 0, 0, null);
        }
        Paint accendi = new Paint(Paint.DITHER_FLAG);
        int luminosa = colore.luminosa();
        accendi.setShader(new LinearGradient(0, 0, 0, lato, Tinta.mescola(luminosa, 0xFFFFFFFF, 0.3f), luminosa,
                Shader.TileMode.CLAMP));
        accendi.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        su.drawRect(0, 0, lato, lato, accendi);
        tela.drawBitmap(simbolo, 0, 0, null);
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
