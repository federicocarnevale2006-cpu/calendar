package app.trofeo.scorciatoie;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Taglia una frase nei pezzi che il traduttore conosce (il metodo «unigram» di SentencePiece: la divisione con il
 * punteggio più alto). Legge il file .spm ufficiale. Nessuna parte di Android: si prova sul computer.
 */
final class Gettoni {
    private final Map<String, Float> punti = new HashMap<>();
    private int lungo = 1;
    private float peggiore = 0;

    Gettoni(byte[] spm) {
        ByteBuffer b = ByteBuffer.wrap(spm).order(ByteOrder.LITTLE_ENDIAN);
        while (b.hasRemaining()) {
            int etichetta = (int) numero(b);
            if (etichetta != 0x0A) { salta(b, etichetta); continue; }     // solo l'elenco dei pezzi
            int fine = (int) numero(b) + b.position();
            String pezzo = null;
            float p = 0;
            int tipo = 1;
            while (b.position() < fine) {
                int e = (int) numero(b);
                if (e == 0x0A) {
                    byte[] t = new byte[(int) numero(b)];
                    b.get(t);
                    pezzo = new String(t, StandardCharsets.UTF_8);
                } else if (e == 0x15) p = b.getFloat();
                else if (e == 0x18) tipo = (int) numero(b);
                else salta(b, e);
            }
            if (pezzo != null && (tipo == 1 || tipo == 4)) {
                punti.put(pezzo, p);
                lungo = Math.max(lungo, pezzo.length());
                peggiore = Math.min(peggiore, p);
            }
        }
        if (punti.isEmpty()) throw new IllegalArgumentException("file dei pezzi non valido");
    }

    private static long numero(ByteBuffer b) {
        long v = 0;
        for (int s = 0; s < 64; s += 7) {
            byte x = b.get();
            v |= (long) (x & 0x7f) << s;
            if (x >= 0) return v;
        }
        throw new IllegalArgumentException("file dei pezzi non valido");
    }

    private static void salta(ByteBuffer b, int etichetta) {
        switch (etichetta & 7) {
            case 0: numero(b); break;
            case 1: b.position(b.position() + 8); break;
            case 2: { int n = (int) numero(b); b.position(b.position() + n); break; }
            case 5: b.position(b.position() + 4); break;
            default: throw new IllegalArgumentException("file dei pezzi non valido");
        }
    }

    List<String> taglia(String frase) {
        String t = Normalizer.normalize(frase, Normalizer.Form.NFKC).trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) return new ArrayList<>();
        t = "\u2581" + t.replace(' ', '\u2581');
        int n = t.length();
        double[] meglio = new double[n + 1];
        int[] da = new int[n + 1];
        boolean[] ignoto = new boolean[n + 1];
        java.util.Arrays.fill(meglio, Double.NEGATIVE_INFINITY);
        meglio[0] = 0;
        for (int i = 0; i < n; i += Character.charCount(t.codePointAt(i))) {
            if (meglio[i] == Double.NEGATIVE_INFINITY) continue;
            int uno = i + Character.charCount(t.codePointAt(i));
            boolean coperto = false;
            for (int j = uno; j <= Math.min(n, i + lungo); j++) {
                Float p = punti.get(t.substring(i, j));
                if (p == null) continue;
                if (j == uno) coperto = true;
                if (meglio[i] + p > meglio[j]) { meglio[j] = meglio[i] + p; da[j] = i; ignoto[j] = false; }
            }
            if (!coperto && meglio[i] + peggiore - 10 > meglio[uno]) { meglio[uno] = meglio[i] + peggiore - 10; da[uno] = i; ignoto[uno] = true; }
        }
        List<String> r = new ArrayList<>();
        boolean dopoIgnoto = false;
        for (int j = n; j > 0; j = da[j]) {
            // più segni sconosciuti di fila diventano un pezzo solo
            if (ignoto[j] && dopoIgnoto) r.set(r.size() - 1, t.substring(da[j], j) + r.get(r.size() - 1));
            else r.add(t.substring(da[j], j));
            dopoIgnoto = ignoto[j];
        }
        Collections.reverse(r);
        return r;
    }

    /** Il traduttore lavora una frase alla volta: si va a capo dopo . ! ? … e dove c'è già un a capo. */
    static List<String> frasi(String testo) {
        List<String> r = new ArrayList<>();
        for (String f : testo.split("(?<=[.!?…])\\s+|\\n+"))
            for (String s = f.trim(); !s.isEmpty(); ) {
                int fin = s.length() <= 400 ? s.length() : Math.max(s.lastIndexOf(' ', 400), 200);
                r.add(s.substring(0, fin).trim());
                s = s.substring(fin).trim();
            }
        return r;
    }
}
