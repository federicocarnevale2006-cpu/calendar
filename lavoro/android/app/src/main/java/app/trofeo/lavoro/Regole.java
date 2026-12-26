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

    /** Un PDF o una copia di Lavoro: niente percorsi o caratteri strani. */
    static boolean nomeValido(String n) {
        return n != null && !n.startsWith(".") && Pattern.matches("[\\p{L}\\p{N} _-]{1,80}\\.(pdf|lavoro)", n);
    }

    private static final String GIORNATA = "[0-9]{8}:[a-z]{4,10}:([0-9]{4}-[0-9]{4}(\\+[0-9]{4}-[0-9]{4}){0,5})?";

    /** «AAAAMMGG:tipo:orari», cioe' quello che si conferma di un giorno. */
    static boolean giornataValida(String s) { return s != null && s.matches(GIORNATA); }

    /** Le notifiche giornaliere («istante:giornata,…»): al massimo 90 voci ben fatte, altrimenti niente. */
    static String[] voci(String s) {
        if (s == null || s.isEmpty() || s.length() > 8000) return new String[0];
        String[] v = s.split(",", -1);
        if (v.length > 90) return new String[0];
        for (String x : v) if (!x.matches("[1-9][0-9]{9,13}:" + GIORNATA)) return new String[0];
        return v;
    }

    /** La prima voce dopo «adesso», null se non ce ne sono. */
    static String prossima(String[] voci, long adesso) {
        String meglio = null;
        for (String v : voci) if (istante(v) > adesso && (meglio == null || istante(v) < istante(meglio))) meglio = v;
        return meglio;
    }

    /** La domanda che doveva gia' arrivare: la piu' recente dopo l'ultima mostrata, passata da meno di 12 ore. */
    static String persa(String[] voci, long adesso, long ultima) {
        String meglio = null;
        for (String v : voci) {
            long t = istante(v);
            if (t > ultima && t <= adesso && adesso - t < 12 * 3600_000L && (meglio == null || t > istante(meglio))) meglio = v;
        }
        return meglio;
    }

    static long istante(String voce) { return Long.parseLong(voce.substring(0, voce.indexOf(':'))); }

    /** Gli orari da leggere: «0800-1200+1230-1630» diventa «8:00–12:00 · 12:30–16:30». */
    static String orari(String giornata) {
        String[] p = giornata.split(":", -1);
        if (p.length < 3 || p[2].isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String f : p[2].split("\\+")) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(ora(f.substring(0, 4))).append('–').append(ora(f.substring(5, 9)));
        }
        return sb.toString();
    }

    private static String ora(String h) { return (Integer.parseInt(h.substring(0, 2)) % 24) + ":" + h.substring(2); }

    static boolean tipoValido(String t) { return "busta".equals(t) || "modulo".equals(t) || "copia".equals(t); }
}
