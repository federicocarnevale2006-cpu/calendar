package app.trofeo.calendario;

import java.text.Normalizer;
import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Legge (in locale, con regole semplici) l'annuncio di una sessione, per esempio
 * «Giocatori Selezionati Sessione Khazar'Dum di Lunedì 21 ore 20 - 00 "Il Concilio delle Barbe":»
 * e ne ricava titolo proposto, inizio e fine. Logica PURA (senza Android) per poterla provare in automatico.
 * Se qualcosa non si capisce lascia il campo vuoto: sara' l'utente a completarlo nell'editor.
 */
final class SessionParser {
    private SessionParser() { }

    static final class Result {
        String title = "";          // titolo proposto (modificabile)
        long start = -1, end = -1;  // millisecondi; -1 = non trovato
        boolean hasDate() { return start >= 0; }
    }

    private static final String[] DAYS = {"domenica", "lunedi", "martedi", "mercoledi", "giovedi", "venerdi", "sabato"};   // Calendar.SUNDAY = 1
    private static final String[] MONTHS = {"gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"};

    static String norm(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replace('\u2019', '\'').replace('\u2018', '\'');
    }

    /** Solo lettere e numeri (niente emoji, trattini o spazi): per confrontare i nomi dei canali anche se Discord cambia i simboli. */
    static String key(String s) { return norm(s).replaceAll("[^a-z0-9]", ""); }

    private static final Pattern DAY_NUM = Pattern.compile("\\b(domenica|lunedi|martedi|mercoledi|giovedi|venerdi|sabato)\\s+(\\d{1,2})(?:\\s+(gennaio|febbraio|marzo|aprile|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)|/(\\d{1,2}))?");
    private static final Pattern DATE_ONLY = Pattern.compile("\\b(\\d{1,2})\\s+(gennaio|febbraio|marzo|aprile|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)\\b");
    private static final Pattern TIME_RANGE = Pattern.compile("\\b(?:ore|alle|dalle|h)\\s*(\\d{1,2})(?:[:.](\\d{2}))?\\s*(?:-|\u2013|\u2014|alle|a|fino alle)\\s*(\\d{1,2})(?:[:.](\\d{2}))?");
    private static final Pattern TIME_ONE = Pattern.compile("\\b(?:ore|alle|dalle|h)\\s*(\\d{1,2})(?:[:.](\\d{2}))?");

    /** now = momento in cui e' arrivato l'annuncio (la data si cerca da li' in avanti). */
    static Result parse(String text, long now) {
        Result r = new Result();
        if (text == null) return r;
        String flat = text.replace('\n', ' ').replaceAll("\\s+", " ").trim();
        String n = norm(flat);

        // ---- titolo: «Sessione <nome> di <giorno>» + eventuale testo fra virgolette ----
        String name = "";
        Matcher mn = Pattern.compile("\\bsessione\\s+(.+?)\\s+di\\s+(?:domenica|lunedi|martedi|mercoledi|giovedi|venerdi|sabato)\\b").matcher(n);
        if (mn.find()) {
            // stesse posizioni nel testo originale (la normalizzazione toglie solo gli accenti, che sono 1 carattere composto)
            name = cutOriginal(flat, n, mn.start(1), mn.end(1)).trim();
        }
        String quoted = "";
        Matcher mq = Pattern.compile("[\"\u201c\u00ab\u201e]([^\"\u201d\u00bb\u201c]{2,80})[\"\u201d\u00bb]").matcher(flat);
        if (mq.find()) quoted = mq.group(1).trim();
        String base = name.isEmpty() ? "Sessione D&D" : "Sessione " + name;
        r.title = quoted.isEmpty() ? base : base + " \u2013 " + quoted;

        // ---- data ----
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int y0 = c.get(Calendar.YEAR);
        Matcher md = DAY_NUM.matcher(n);
        int dayNum = -1, month = -1, wd = -1;
        if (md.find()) {
            for (int i = 0; i < DAYS.length; i++) if (DAYS[i].equals(md.group(1))) wd = i + 1;
            dayNum = Integer.parseInt(md.group(2));
            if (md.group(3) != null) for (int i = 0; i < 12; i++) if (MONTHS[i].equals(md.group(3))) month = i;
            if (md.group(4) != null) month = Integer.parseInt(md.group(4)) - 1;
        } else {
            Matcher d2 = DATE_ONLY.matcher(n);
            if (d2.find()) { dayNum = Integer.parseInt(d2.group(1)); for (int i = 0; i < 12; i++) if (MONTHS[i].equals(d2.group(2))) month = i; }
        }
        if (dayNum < 1 || dayNum > 31 || month > 11) return r;

        Calendar t = Calendar.getInstance();
        t.setLenient(false);
        boolean found = false;
        Calendar from = Calendar.getInstance();
        from.setTimeInMillis(now);
        from.set(Calendar.HOUR_OF_DAY, 0); from.set(Calendar.MINUTE, 0); from.set(Calendar.SECOND, 0); from.set(Calendar.MILLISECOND, 0);
        from.add(Calendar.DAY_OF_MONTH, -1);                                      // l'annuncio puo' parlare di «oggi» o di ieri sera
        for (int k = 0; k < 800 && !found; k++) {
            Calendar x = (Calendar) from.clone();
            x.add(Calendar.DAY_OF_MONTH, k);
            if (x.get(Calendar.DAY_OF_MONTH) != dayNum) continue;
            if (month >= 0 && x.get(Calendar.MONTH) != month) continue;
            if (wd > 0 && x.get(Calendar.DAY_OF_WEEK) != wd) continue;
            t = x; found = true;
        }
        if (!found) return r;

        // ---- orario ----
        int sh = -1, sm = 0, eh = -1, em = 0;
        Matcher tr = TIME_RANGE.matcher(n);
        if (tr.find()) {
            sh = Integer.parseInt(tr.group(1)); sm = tr.group(2) != null ? Integer.parseInt(tr.group(2)) : 0;
            eh = Integer.parseInt(tr.group(3)); em = tr.group(4) != null ? Integer.parseInt(tr.group(4)) : 0;
        } else {
            Matcher t1 = TIME_ONE.matcher(n);
            if (t1.find()) { sh = Integer.parseInt(t1.group(1)); sm = t1.group(2) != null ? Integer.parseInt(t1.group(2)) : 0; }
        }
        if (sh < 0 || sh > 23 || sm > 59 || eh > 24 || em > 59) { sh = -1; eh = -1; }
        if (sh < 0) {                                                             // niente orario: si propone una serata
            sh = 21; sm = 0; eh = -1;
        }
        Calendar s = (Calendar) t.clone();
        s.set(Calendar.HOUR_OF_DAY, sh); s.set(Calendar.MINUTE, sm); s.set(Calendar.SECOND, 0); s.set(Calendar.MILLISECOND, 0);
        r.start = s.getTimeInMillis();
        Calendar e = (Calendar) s.clone();
        if (eh >= 0) {
            e.set(Calendar.HOUR_OF_DAY, 0); e.set(Calendar.MINUTE, 0);
            e.add(Calendar.HOUR_OF_DAY, eh); e.add(Calendar.MINUTE, em);          // «00» o «24» = mezzanotte del giorno dopo se fine <= inizio
            if (e.getTimeInMillis() <= r.start) e.add(Calendar.DAY_OF_MONTH, 1);
        } else {
            e.add(Calendar.HOUR_OF_DAY, 3);
        }
        r.end = e.getTimeInMillis();
        if (y0 < 2000) return new Result();
        return r;
    }

    /** Porta un intervallo trovato nel testo normalizzato sul testo originale (stessa lunghezza dopo togli-accenti: se cambia, si ripiega). */
    private static String cutOriginal(String orig, String norm, int a, int b) {
        String o = norm(orig);
        if (o.length() == orig.length()) return orig.substring(a, b);
        return norm.substring(a, b);
    }
}
