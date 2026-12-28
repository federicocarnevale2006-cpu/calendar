package app.trofeo.scorciatoie;

import java.util.ArrayDeque;

/** Fermo, a piedi o in auto, da passi e velocità. Tempi in millisecondi. Senza Android: si prova sul computer. */
final class Attivita {
    static final String FERMO = "fermo", PIEDI = "a piedi", AUTO = "in auto";
    private final ArrayDeque<Long> passi = new ArrayDeque<>();
    private String stato = FERMO;
    private long ultimoPasso, ultimaCorsa;

    String stato() { return stato; }

    /** Ogni metodo restituisce il nuovo stato se è cambiato, altrimenti null. */
    String passo(long t) {
        ultimoPasso = t;
        passi.add(t);
        while (!passi.isEmpty() && t - passi.peek() > 60_000) passi.poll();
        return passi.size() >= 20 && !stato.equals(AUTO) ? passa(PIEDI) : null;
    }

    /** metri al secondo: sopra 7 (25 km/h) si è su un mezzo. */
    String velocita(long t, float v) {
        if (v >= 7) { ultimaCorsa = t; passi.clear(); return passa(AUTO); }
        return tic(t);
    }

    String tic(long t) {
        if (stato.equals(PIEDI) && t - ultimoPasso > 180_000) return passa(FERMO);
        // ai semafori e nelle code non si «scende»: servono cinque minuti lenti
        if (stato.equals(AUTO) && t - ultimaCorsa > 300_000) return passa(FERMO);
        return null;
    }

    private String passa(String nuovo) {
        if (nuovo.equals(stato)) return null;
        stato = nuovo;
        return nuovo;
    }
}
