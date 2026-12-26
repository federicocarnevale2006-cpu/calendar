package app.trofeo.note;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.regex.Pattern;

/** Regole senza parti di Android, cosi' si possono provare. */
final class Regole {
    private Regole() { }

    /** Il nome di una foto o di una nota: niente percorsi. */
    static boolean idValido(String s) { return s != null && s.matches("[a-z0-9]{8,40}"); }

    static boolean nomeCopia(String n) { return n != null && !n.startsWith(".") && Pattern.matches("[\\p{L}\\p{N} _-]{1,80}\\.copianote", n); }

    /** Solo pagine web, senza nomi utente nell'indirizzo: nient'altro si apre. */
    static boolean linkValido(String u) {
        return u != null && u.length() <= 4000 && u.matches("https?://[^\\s/?#@\\\\]+([/?#]\\S*)?");
    }

    /** L'indirizzo che apre il nuovo evento nel Calendario; null se i dati non sono in ordine. Il Calendario non salva da solo. */
    static String linkCalendario(String titolo, String giorno, String ora) {
        if (titolo == null || giorno == null || ora == null || !giorno.matches("20[0-9]{2}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])")
                || !ora.matches("(([01][0-9]|2[0-3]):[0-5][0-9])?")) return null;
        try {
            String t = titolo.length() > 100 ? titolo.substring(0, 100) : titolo;
            return "calendario://nuovo?t=" + URLEncoder.encode(t, "UTF-8").replace("+", "%20") + "&g=" + giorno + (ora.isEmpty() ? "" : "&h=" + ora);
        } catch (UnsupportedEncodingException e) { return null; }
    }

    /** Il primo promemoria dopo «adesso» (0 se non ce ne sono). */
    static long prossimo(long[] quando, long adesso) {
        long meglio = 0;
        for (long q : quando) if (q > adesso && (meglio == 0 || q < meglio)) meglio = q;
        return meglio;
    }

    /** Da avvisare ora: scaduto, non ancora avvisato e non piu' vecchio di due giorni. */
    static boolean daAvvisare(long quando, long ultimoAvviso, long adesso) {
        return quando <= adesso && quando > ultimoAvviso && adesso - quando < 2L * 86_400_000;
    }
}
