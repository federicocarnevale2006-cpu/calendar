package app.trofeo.icone;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.View;
import android.view.ViewTreeObserver;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * L'effetto vetro smerigliato. Se l'utente ha scelto qui la foto di sfondo, le lastre mostrano il pezzo sfocato che
 * sta loro dietro; con lo sfondo del telefono (che un'app non puo' leggere) restano velate, senza sfocatura.
 * La foto resta nella memoria privata dell'app.
 */
final class Vetro {
    int sfoca, chiaro;              // da 0 a 100, scelti dall'utente
    Bitmap foto;                    // lo sfondo scelto, tagliato sulla misura dello schermo
    private Bitmap sfocata;

    static File file(Context c) { return new File(c.getFilesDir(), "sfondo.jpg"); }

    /** Copia nell'app la foto scelta, rimpicciolita alla misura dello schermo. */
    static void salva(Context c, Uri da, int lato) throws IOException {
        Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), da), (d, info, s) -> {
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int grande = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
            if (grande > lato) d.setTargetSampleSize(Math.max(1, grande / lato));
        });
        try (OutputStream out = new FileOutputStream(file(c))) {
            b.compress(Bitmap.CompressFormat.JPEG, 92, out);
        }
    }

    void carica(Context c, int larghezza, int altezza) {
        foto = null;
        sfocata = null;
        if (!file(c).isFile()) return;
        try {
            Bitmap intera = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file(c)),
                    (d, info, s) -> d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE));
            Bitmap b = Bitmap.createBitmap(larghezza, altezza, Bitmap.Config.ARGB_8888);
            float scala = Math.max(larghezza / (float) intera.getWidth(), altezza / (float) intera.getHeight());
            Matrix m = new Matrix();
            m.postScale(scala, scala);
            m.postTranslate((larghezza - intera.getWidth() * scala) / 2, (altezza - intera.getHeight() * scala) / 2);
            new Canvas(b).drawBitmap(intera, m, new Paint(Paint.FILTER_BITMAP_FLAG));
            foto = b;
            rifai();
        } catch (IOException | RuntimeException e) {
            foto = null;   // foto illeggibile: resta lo sfondo del telefono
        }
    }

    /** Da chiamare quando cambia la sfocatura. */
    void rifai() {
        if (foto == null) return;
        int l = Math.max(1, foto.getWidth() / 4), a = Math.max(1, foto.getHeight() / 4);
        Bitmap piccola = Bitmap.createScaledBitmap(foto, l, a, true);
        int[] px = new int[l * a];
        piccola.getPixels(px, 0, l, 0, 0, l, a);
        Sfocatura.sfoca(px, l, a, sfoca * 24 / 100);
        sfocata = Bitmap.createBitmap(px, l, a, Bitmap.Config.ARGB_8888);
    }

    private static final ColorFilter VIVO = vivo();

    private static ColorFilter vivo() {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(1.45f);
        return new ColorMatrixColorFilter(m);
    }

    /**
     * Android tiene in memoria il disegno di una vista: se poi la vista si sposta (pagina che scorre, cartella che
     * si chiude) il vetro mostrerebbe il pezzo di sfondo del posto di prima. Qui, prima di ogni fotogramma, se si e'
     * spostata si ridisegna.
     */
    private static void segui(View v, int[] disegnato) {
        final int[] ora = new int[2];
        final ViewTreeObserver.OnPreDrawListener prima = () -> {
            v.getLocationInWindow(ora);
            if (disegnato[0] != Integer.MIN_VALUE && (ora[0] != disegnato[0] || ora[1] != disegnato[1])) {
                disegnato[0] = Integer.MIN_VALUE;
                v.invalidate();
            }
            return true;
        };
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View x) { x.getViewTreeObserver().addOnPreDrawListener(prima); }
            @Override public void onViewDetachedFromWindow(View x) { x.getViewTreeObserver().removeOnPreDrawListener(prima); }
        });
        if (v.isAttachedToWindow()) v.getViewTreeObserver().addOnPreDrawListener(prima);
    }

    /** Tutto lo sfondo sfocato (serve alla cartella aperta); null se non c'e' una foto scelta. */
    Bitmap sfocata() { return sfocata; }

    /** Lo sfondo di un pannello. «dietro» e' la vista di cui si vede il posto sullo schermo. */
    Drawable lastra(View dietro, float raggio) {
        final int[] disegnato = {Integer.MIN_VALUE, Integer.MIN_VALUE};   // dov'era la lastra quando e' stata disegnata
        segui(dietro, disegnato);
        return new Drawable() {
            private final Paint pennello = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            private final int[] dove = new int[2];
            private final Path forma = new Path();

            @Override public void draw(Canvas tela) {
                forma.reset();
                forma.addRoundRect(getBounds().left, getBounds().top, getBounds().right, getBounds().bottom, raggio, raggio,
                        Path.Direction.CW);
                tela.save();
                tela.clipPath(forma);
                if (sfocata != null) {
                    dietro.getLocationInWindow(dove);
                    disegnato[0] = dove[0];
                    disegnato[1] = dove[1];
                    // piu' colore dietro il vetro, come sui telefoni di fascia alta
                    pennello.setColorFilter(VIVO);
                    Matrix m = new Matrix();
                    m.postScale(foto.getWidth() / (float) sfocata.getWidth(), foto.getHeight() / (float) sfocata.getHeight());
                    m.postTranslate(-dove[0], -dove[1]);
                    pennello.setColor(0xFF000000);
                    tela.drawBitmap(sfocata, m, pennello);
                    pennello.setColorFilter(null);
                }
                pennello.setStyle(Paint.Style.FILL);
                pennello.setColor(((6 + chiaro * 110 / 100 + (sfocata == null ? 24 : 0)) << 24) | 0xFFFFFF);
                tela.drawPaint(pennello);
                tela.restore();
                // il filo di luce sul bordo: acceso in due angoli opposti, quasi spento in mezzo
                Rect b = getBounds();
                pennello.setStyle(Paint.Style.STROKE);
                pennello.setStrokeWidth(2.5f);
                pennello.setColor(0xFFFFFFFF);
                pennello.setShader(new LinearGradient(b.left, b.top, b.exactCenterX(), b.exactCenterY(), 0x99FFFFFF, 0x14FFFFFF,
                        Shader.TileMode.MIRROR));
                tela.drawPath(forma, pennello);
                pennello.setShader(null);
                pennello.setStyle(Paint.Style.FILL);
            }

            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter f) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}
