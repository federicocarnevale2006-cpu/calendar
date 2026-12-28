package app.trofeo.icone;

import java.util.ArrayList;
import java.util.List;

/**
 * Come e' sistemata la home: posti per app e cartelle (due righe piu' la barra in basso) e widget.
 * Resta solo nel telefono. Senza parti di Android, cosi' si prova in automatico.
 */
final class Casa {
    static final int COLONNE = 5, GRIGLIA = 10, POSTI = GRIGLIA + COLONNE;

    static final class Posto {
        final String nome;              // null = app singola, altrimenti nome della cartella
        final List<String> app = new ArrayList<>();
        Posto(String nome) { this.nome = nome == null ? null : pulito(nome); }
        boolean cartella() { return nome != null; }
    }

    static final class Riquadro {
        final int id;
        int alto;                       // in dp
        boolean meta;                   // meta' larghezza: due stanno affiancati
        Riquadro(int id, int alto, boolean meta) { this.id = id; this.alto = altezza(alto); this.meta = meta; }
    }

    final Posto[] posti = new Posto[POSTI];
    final List<Riquadro> riquadri = new ArrayList<>();

    static int altezza(int dp) { return Math.max(60, Math.min(520, dp)); }

    static String pulito(String s) {
        String p = s.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        return p.length() > 30 ? p.substring(0, 30) : p;
    }

    static Posto singola(String app) {
        Posto p = new Posto(null);
        p.app.add(app);
        return p;
    }

    void scambia(int a, int b) {
        Posto x = posti[a];
        posti[a] = posti[b];
        posti[b] = x;
    }

    int primoLibero() {
        for (int i = 0; i < GRIGLIA; i++) if (posti[i] == null) return i;
        return -1;
    }

    String scrivi() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < POSTI; i++) {
            Posto p = posti[i];
            if (p == null) continue;
            s.append(p.cartella() ? "c|" + i + "|" + p.nome : "a|" + i);
            for (String a : p.app) s.append('|').append(a);
            s.append('\n');
        }
        for (Riquadro r : riquadri) s.append("w|").append(r.id).append('|').append(r.alto).append('|').append(r.meta ? 1 : 0).append('\n');
        return s.toString();
    }

    /** Le righe che non si capiscono si saltano: una riga rotta non deve far perdere tutta la home. */
    static Casa leggi(String testo) {
        Casa c = new Casa();
        if (testo == null) return c;
        for (String riga : testo.split("\n")) {
            String[] v = riga.split("\\|", -1);
            try {
                if (v[0].equals("a") && v.length == 3) {
                    c.posti[Integer.parseInt(v[1])] = singola(v[2]);
                } else if (v[0].equals("c") && v.length >= 3) {
                    Posto p = new Posto(v[2]);
                    for (int i = 3; i < v.length; i++) p.app.add(v[i]);
                    c.posti[Integer.parseInt(v[1])] = p;
                } else if (v[0].equals("w") && v.length == 4) {
                    c.riquadri.add(new Riquadro(Integer.parseInt(v[1]), Integer.parseInt(v[2]), v[3].equals("1")));
                }
            } catch (RuntimeException e) {
                // riga rotta
            }
        }
        return c;
    }
}
