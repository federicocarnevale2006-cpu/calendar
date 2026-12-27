package app.trofeo.scorciatoie;

import android.content.Context;
import android.graphics.Bitmap;

import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Legge il testo di un'immagine con Tesseract, tutto sul telefono: non va fuori niente. */
final class Tess {
    private Tess() { }

    static synchronized String leggi(Context c, Bitmap immagine, String lingua) throws Exception {
        File cartella = new File(c.getFilesDir(), "tessdata");
        File dati = new File(cartella, lingua + ".traineddata");
        try (InputStream in = c.getAssets().open("tessdata/" + lingua + ".traineddata")) {
            if (dati.length() != in.available()) {
                if (!cartella.isDirectory() && !cartella.mkdirs()) throw new Exception("memoria piena?");
                File mezzo = new File(cartella, "mezzo");
                try (OutputStream out = new FileOutputStream(mezzo)) {
                    byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                }
                if (!mezzo.renameTo(dati)) throw new Exception("memoria piena?");
            }
        }
        TessBaseAPI t = new TessBaseAPI();
        try {
            if (!t.init(c.getFilesDir().getAbsolutePath(), lingua)) throw new Exception("non riesco ad avviare la lettura");
            t.setImage(immagine);
            String s = t.getUTF8Text();
            return s == null ? "" : s.trim();
        } finally { t.recycle(); }
    }
}
