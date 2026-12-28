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
            this(file, "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/" + file, grandezza, sha256);
        }
        Modello(String file, String url, long grandezza, String sha256) {
            this.file = file; this.url = url; this.grandezza = grandezza; this.sha256 = sha256;
        }
        String mega() { return (grandezza + 500_000) / 1_000_000 + " MB"; }
    }

    static final Modello VELOCE = new Modello("ggml-base-q5_1.bin", 59707625L, "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898");
    static final Modello PRECISO = new Modello("ggml-small-q5_1.bin", 190085487L, "ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb");

    // traduzione (OPUS-MT, fermi a una revisione precisa): chi legge, chi scrive, i pezzi, il vocabolario
    static final Modello[] IT_EN = {
            new Modello("it-en-legge.onnx", "https://huggingface.co/Xenova/opus-mt-it-en/resolve/fd0b89b9c052adc1f2f64152f555aa17353728be/onnx/encoder_model_quantized.onnx", 60773278L, "a025d2d85c90da23880116b67175e43e71921d8d2bf446b9f1eacdc86015aa4c"),
            new Modello("it-en-scrive.onnx", "https://huggingface.co/Xenova/opus-mt-it-en/resolve/fd0b89b9c052adc1f2f64152f555aa17353728be/onnx/decoder_model_quantized.onnx", 67777150L, "203bac7b98e438e65e1ddfcbec254ffb6811e6a8f4f71e93517ca9550323bf6e"),
            new Modello("it-en.spm", "https://huggingface.co/Xenova/opus-mt-it-en/resolve/fd0b89b9c052adc1f2f64152f555aa17353728be/source.spm", 813709L, "1bd307e2756991d470e4b40172147f7889b46a323b1a9a2150e66274825b1f21"),
            new Modello("it-en.json", "https://huggingface.co/Xenova/opus-mt-it-en/resolve/fd0b89b9c052adc1f2f64152f555aa17353728be/vocab.json", 2530593L, "08e5b03ab20b2b9b85d41aed1b36dce2650afcb6e96274a06b7869b2e06884d5")};
    static final Modello[] EN_IT = {
            new Modello("en-it-legge.onnx", "https://huggingface.co/Xenova/opus-mt-en-it/resolve/075406e3c8c2c30634d4a1bd8f00c21d9e162011/onnx/encoder_model_quantized.onnx", 60597150L, "b51c5110c7ba356ef01ee400d427afe162e657de1d7a2e9a40deedd811b49e6f"),
            new Modello("en-it-scrive.onnx", "https://huggingface.co/Xenova/opus-mt-en-it/resolve/075406e3c8c2c30634d4a1bd8f00c21d9e162011/onnx/decoder_model_quantized.onnx", 67599646L, "d5c77fd7f60eebdf81d3f6f6fecd8e6804529cbcbecc2bb742fd60f225e2cf3e"),
            new Modello("en-it.spm", "https://huggingface.co/Xenova/opus-mt-en-it/resolve/075406e3c8c2c30634d4a1bd8f00c21d9e162011/source.spm", 789468L, "2efff2c37e51842c2817a6770280979b5dd803cebbe2928e576d42a888f89537"),
            new Modello("en-it.json", "https://huggingface.co/Xenova/opus-mt-en-it/resolve/075406e3c8c2c30634d4a1bd8f00c21d9e162011/vocab.json", 2511647L, "40c98ffc0013f2f09ed9127418131738ad9c2de4d8f7f52d52532332bb2bf78c")};

    static boolean presenti(Context c, Modello... m) {
        for (Modello x : m) if (!presente(c, x)) return false;
        return true;
    }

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
