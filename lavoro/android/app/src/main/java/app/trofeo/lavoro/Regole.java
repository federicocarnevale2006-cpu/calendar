package app.trofeo.lavoro;

import java.util.Calendar;
import java.util.TimeZone;
import java.util.regex.Pattern;

/** Regole senza parti di Android, cosi' si possono provare. */
final class Regole {
    private Regole() { }

    /** Il prossimo promemoria: il penultimo giorno del mese alle 18. */
    static long prossimoPromemoria(long adesso, TimeZone zona) {
        Calendar c = Calendar.getInstance(zona);
        for (int mese = 0; ; mese++) {
            c.setTimeInMillis(adesso);
            c.set(Calendar.DAY_OF_MONTH, 1);
            c.add(Calendar.MONTH, mese);
            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH) - 1);
            c.set(Calendar.HOUR_OF_DAY, 18); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            if (c.getTimeInMillis() > adesso) return c.getTimeInMillis();
        }
    }

    /** Nome di un PDF da salvare: niente percorsi o caratteri strani. */
    static boolean nomeValido(String n) {
        return n != null && !n.startsWith(".") && Pattern.matches("[\\p{L}\\p{N} _-]{1,80}\\.pdf", n);
    }

    /** Gli istanti delle notifiche giornaliere («1,2,3»): al massimo 90 numeri, altrimenti niente. */
    static long[] istanti(String s) {
        if (s == null || s.length() > 2000 || !s.matches("([1-9][0-9]{9,13}(,|$))*")) return new long[0];
        String[] v = s.isEmpty() ? new String[0] : s.split(",");
        if (v.length > 90) return new long[0];
        long[] t = new long[v.length];
        for (int i = 0; i < v.length; i++) t[i] = Long.parseLong(v[i]);
        return t;
    }

    /** Il primo istante dopo «adesso», 0 se non ce ne sono. */
    static long prossimo(long[] istanti, long adesso) {
        long meglio = 0;
        for (long t : istanti) if (t > adesso && (meglio == 0 || t < meglio)) meglio = t;
        return meglio;
    }

    static boolean tipoValido(String t) { return "busta".equals(t) || "modulo".equals(t); }
}
