package app.trofeo.icone;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;

/** Ridisegna l'icona di un'app nell'aspetto scelto. L'app vera non viene toccata. */
final class Disegno {
    private Disegno() {}

    /** La parte lenta (staccare il disegno dal fondo): si fa una volta sola per icona. */
    static Tinta.Strati strati(Drawable originale, int lato) {
        Bitmap intera = vuota(lato);
        Canvas c = new Canvas(intera);
        int[] disegno = null;
        if (originale instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) originale;
            strato(c, a.getBackground(), lato);
            strato(c, a.getForeground(), lato);
            if (a.getForeground() != null) {
                Bitmap primo = vuota(lato);
                strato(new Canvas(primo), a.getForeground(), lato);
                disegno = pixel(primo);
            }
        } else {
            piena(c, originale, lato);
        }
        return Tinta.separa(pixel(intera), disegno, lato);
    }

    /**
     * «modo» e' CHIARE, SCURE o COLORATE; «strati» serve solo per le ultime due. «trasparenza» (da 0 a 100) rende di
     * vetro il riquadro scuro dietro al disegno.
     */
    static Bitmap icona(Drawable originale, Tinta.Strati strati, int modo, int tinta, int lato, int trasparenza) {
        Bitmap esito = vuota(lato);
        Canvas tela = new Canvas(esito);
        Path forma = new Path();
        forma.addRoundRect(0, 0, lato, lato, lato * 0.26f, lato * 0.26f, Path.Direction.CW);
        tela.clipPath(forma);

        if (modo == Colore.CHIARE || strati == null) {
            if (originale instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable a = (AdaptiveIconDrawable) originale;
                strato(tela, a.getBackground(), lato);
                strato(tela, a.getForeground(), lato);
            } else {
                piena(tela, originale, lato);
            }
            return esito;
        }
        Paint fondo = new Paint(Paint.DITHER_FLAG);
        fondo.setShader(new LinearGradient(0, 0, 0, lato, 0xFF313131, 0xFF141414, Shader.TileMode.CLAMP));
        fondo.setAlpha(255 - trasparenza * 200 / 100);
        tela.drawRect(0, 0, lato, lato, fondo);
        if (trasparenza > 0) {
            Paint filo = new Paint(Paint.ANTI_ALIAS_FLAG);
            filo.setStyle(Paint.Style.STROKE);
            filo.setStrokeWidth(3);
            filo.setColor((trasparenza * 140 / 100) << 24 | 0xFFFFFF);
            tela.drawPath(forma, filo);
        }
        int[] px = modo == Colore.SCURE ? Tinta.scura(strati) : Tinta.colorata(strati, tinta);
        Bitmap sopra = Bitmap.createBitmap(px, strati.lato, strati.lato, Bitmap.Config.ARGB_8888);
        tela.drawBitmap(sopra, null, new android.graphics.Rect(0, 0, lato, lato), new Paint(Paint.FILTER_BITMAP_FLAG));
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

    /** Un'icona gia' pronta riempie tutto il riquadro, senza il bordo vuoto che certi telefoni le mettono intorno. */
    private static void piena(Canvas tela, Drawable d, int lato) {
        Bitmap prova = vuota(lato);
        d.setBounds(0, 0, lato, lato);
        d.draw(new Canvas(prova));
        int margine = Tinta.margine(pixel(prova), lato);
        int oltre = Math.round(margine * lato / (float) (lato - 2 * margine));
        d.setBounds(-oltre, -oltre, lato + oltre, lato + oltre);
        d.draw(tela);
    }
}
