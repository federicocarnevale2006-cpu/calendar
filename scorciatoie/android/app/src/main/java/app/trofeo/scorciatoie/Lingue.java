package app.trofeo.scorciatoie;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * I file di lingua che servono a trascrivere. Si scaricano una volta sola, quando lo chiede l'utente, e si usano
 * solo se l'impronta SHA-256 coincide con quella scritta qui. Dal telefono non esce niente.
 */
final class Lingue {
    static final class Modello {
        final String file, sha256, url;
        final long grandezza;
        Modello(String file, long grandezza, String sha256) {
            this.file = file; this.grandezza = grandezza; this.sha256 = sha256;
            this.url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + file;
        }
        String mega() { return (grandezza + 500_000) / 1_000_000 + " MB"; }
    }

    static final Modello VELOCE = new Modello("ggml-base-q5_1.bin", 59707625L, "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898");
    static final Modello PRECISO = new Modello("ggml-small-q5_1.bin", 190085487L, "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb");

    static Modello di(String scelta) { return scelta.startsWith("precisa") ? PRECISO : VELOCE; }

    static File posto(Context c, Modello m) { return new File(new File(c.getFilesDir(), "modelli"), m.file); }

    static boolean presente(Context c, Modello m) { return posto(c, m).length() == m.grandezza; }

    private static final java.util.Set<String> inCorso = new java.util.HashSet<>();

    /** Scarica e controlla. Va chiamato fuori dal filo dello schermo. */
    static void scarica(Context c, Modello m) throws Exception {
        synchronized (inCorso) { if (!inCorso.add(m.file)) throw new IOException("lo sto già scaricando"); }
        File finale_ = posto(c, m), parte = new File(finale_.getPath() + ".parte");
        try {
            finale_.getParentFile().mkdirs();
            HttpURLConnection h = (HttpURLConnection) new URL(m.url).openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            try (InputStream in = h.getInputStream()) {
                if (h.getResponseCode() != 200 || !"https".equals(h.getURL().getProtocol())) throw new IOException("scaricamento rifiutato");
                Verifica.salva(in, parte, m.grandezza, m.sha256);
            } finally { h.disconnect(); }
            if (!parte.renameTo(finale_)) throw new IOException("non riesco a salvarlo");
        } finally {
            parte.delete();   // solo il pezzo scaricato a metà: è un file nostro e temporaneo
            synchronized (inCorso) { inCorso.remove(m.file); }
        }
    }
}
