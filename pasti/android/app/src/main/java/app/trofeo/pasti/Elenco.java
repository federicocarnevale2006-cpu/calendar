package app.trofeo.pasti;

import java.util.ArrayList;
import java.util.List;

/** Legge l'elenco dei promemoria («millisecondi TAB testo», uno per riga) e scarta tutto quello che non torna. */
final class Elenco {
    static final int MAX = 14;
    private static final long FINESTRA = 15L * 24 * 3600 * 1000;

    static final class Voce {
        final long quando; final String testo;
        Voce(long quando, String testo) { this.quando = quando; this.testo = testo; }
    }

    static List<Voce> leggi(String elenco, long adesso) {
        List<Voce> out = new ArrayList<>();
        if (elenco == null || elenco.length() > 6000) return out;
        for (String riga : elenco.split("\n")) {
            int tab = riga.indexOf('\t');
            if (tab < 1 || tab > 15 || out.size() >= MAX) continue;
            String numero = riga.substring(0, tab), testo = riga.substring(tab + 1);
            if (!numero.matches("[0-9]{1,15}") || testo.isEmpty() || testo.length() > 200 || testo.matches(".*\\p{Cntrl}.*")) continue;
            long quando = Long.parseLong(numero);
            if (quando > adesso && quando - adesso < FINESTRA) out.add(new Voce(quando, testo));
        }
        return out;
    }

    /** Un timer della cucina: fino a 4 ore, etichetta corta e senza caratteri strani. */
    static boolean timerOk(int id, long fine, long adesso, String nome) {
        return id > 0 && fine > adesso && fine - adesso <= 4L * 3600 * 1000 + 60_000
                && nome != null && !nome.isEmpty() && nome.length() <= 120 && !nome.matches(".*\\p{Cntrl}.*");
    }

    private Elenco() {}
}
