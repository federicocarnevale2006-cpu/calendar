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
        float ingrandita = ingrandimento(originale, lato);
        Bitmap intera = vuota(lato);
        Canvas c = new Canvas(intera);
        c.scale(ingrandita, ingrandita, lato / 2f, lato / 2f);
        intero(c, originale, lato);
        int[] disegno = null;
        if (originale instanceof AdaptiveIconDrawable) {
            Drawable davanti = ((AdaptiveIconDrawable) originale).getForeground();
            if (davanti != null) {
                Bitmap primo = vuota(lato);
                Canvas solo = new Canvas(primo);
                solo.scale(ingrandita, ingrandita, lato / 2f, lato / 2f);
                strato(solo, davanti, lato);
                disegno = pixel(primo);
            }
        }
        return Tinta.separa(pixel(intera), disegno, lato);
    }

    private static void intero(Canvas tela, Drawable originale, int lato) {
        if (originale instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) originale;
            strato(tela, a.getBackground(), lato);
            strato(tela, a.getForeground(), lato);
        } else {
            piena(tela, originale, lato);
        }
    }

    /**
     * Certi telefoni consegnano l'icona rimpicciolita dentro il suo riquadro, con un bordo vuoto intorno (qualunque
     * sia il tipo di disegno): di quanto va ingrandita perche' lo riempia.
     */
    private static float ingrandimento(Drawable originale, int lato) {
        Bitmap prova = vuota(lato);
        intero(new Canvas(prova), originale, lato);
        int margine = Tinta.margine(pixel(prova), lato);
        return lato / (float) (lato - 2 * margine);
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
            float ingrandita = ingrandimento(originale, lato);
            tela.scale(ingrandita, ingrandita, lato / 2f, lato / 2f);
            intero(tela, originale, lato);
            return esito;
        }
        Paint fondo = new Paint(Paint.DITHER_FLAG);
        int alto = 0xFF313131, basso = 0xFF141414;
        if (modo == Colore.COLORATE) {
            alto = Tinta.fondoColorato(tinta);
            basso = Tinta.mescola(alto, 0xFF000000, 0.22f);
        }
        fondo.setShader(new LinearGradient(0, 0, 0, lato, alto, basso, Shader.TileMode.CLAMP));
        fondo.setAlpha(255 - trasparenza * 200 / 100);
        tela.drawRect(0, 0, lato, lato, fondo);
        if (trasparenza > 0) {
            Paint filo = new Paint(Paint.ANTI_ALIAS_FLAG);
            filo.setStyle(Paint.Style.STROKE);
            filo.setStrokeWidth(3);
            filo.setColor((trasparenza * 140 / 100) << 24 | 0xFFFFFF);
            tela.drawPath(forma, filo);
        }
        int[] px = modo == Colore.SCURE ? Tinta.scura(strati)
                : Colorate.disegna(strati.intera, strati.disegno, strati.lato, tinta);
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

    private static void piena(Canvas tela, Drawable d, int lato) {
        d.setBounds(0, 0, lato, lato);
        d.draw(tela);
    }
}
