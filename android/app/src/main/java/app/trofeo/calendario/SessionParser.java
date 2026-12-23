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

    private static final Pattern DAY_NUM = Pattern.compile("\\b(domenica|lunedi|martedi|mercoledi|giovedi|venerdi|sabato|dom|lun|mar|mer|gio|ven|sab)\\.?\\s+(?:il\\s+)?(\\d{1,2})(?:\\s+(gennaio|febbraio|marzo|aprile|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)|/(\\d{1,2})(?:/\\d{2,4})?)?\\b");
    private static final Pattern NUM_DATE = Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?\\b");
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

        // ---- data: si raccolgono TUTTE le date possibili e si sceglie quella piu' vicina alle parole «sessione / si gioca» ----
        Calendar from = Calendar.getInstance();
        from.setTimeInMillis(now);
        from.set(Calendar.HOUR_OF_DAY, 0); from.set(Calendar.MINUTE, 0); from.set(Calendar.SECOND, 0); from.set(Calendar.MILLISECOND, 0);
        from.add(Calendar.DAY_OF_MONTH, -1);                                      // l'annuncio puo' parlare di «oggi» o di ieri sera
        Calendar t = null;
        int dateStart = 0, dateEnd = 0, bestScore = Integer.MIN_VALUE;
        Matcher md = DAY_NUM.matcher(n);
        while (md.find()) {
            int wd = -1, month = -1, dayNum = Integer.parseInt(md.group(2));
            for (int i = 0; i < DAYS.length; i++) if (DAYS[i].equals(md.group(1)) || (md.group(1).length() == 3 && DAYS[i].startsWith(md.group(1)))) wd = i + 1;
            if (md.group(3) != null) for (int i = 0; i < 12; i++) if (MONTHS[i].equals(md.group(3))) month = i;
            if (md.group(4) != null) month = Integer.parseInt(md.group(4)) - 1;
            Calendar c = resolve(from, dayNum, month, wd);
            if (c == null && month >= 0) c = resolve(from, dayNum, month, -1);   // giorno della settimana sbagliato nell'annuncio: comanda la data
            if (c == null) continue;
            int sc = score(n, md.start(), md.end());
            if (sc > bestScore) { bestScore = sc; t = c; dateStart = md.start(); dateEnd = md.end(); }
        }
        if (t == null) {
            Matcher d2 = DATE_ONLY.matcher(n);
            while (d2.find()) {
                int mo = -1;
                for (int i = 0; i < 12; i++) if (MONTHS[i].equals(d2.group(2))) mo = i;
                Calendar c = resolve(from, Integer.parseInt(d2.group(1)), mo, -1);
                int sc = c == null ? Integer.MIN_VALUE : score(n, d2.start(), d2.end());
                if (c != null && sc > bestScore) { bestScore = sc; t = c; dateStart = d2.start(); dateEnd = d2.end(); }
            }
        }
        if (t == null) {
            Matcher d3 = NUM_DATE.matcher(n);
            while (d3.find()) {
                int mo = Integer.parseInt(d3.group(2)) - 1;
                if (mo < 0 || mo > 11) continue;
                Calendar c = resolve(from, Integer.parseInt(d3.group(1)), mo, -1);
                int sc = c == null ? Integer.MIN_VALUE : score(n, d3.start(), d3.end());
                if (c != null && sc > bestScore) { bestScore = sc; t = c; dateStart = d3.start(); dateEnd = d3.end(); }
            }
        }
        if (t == null) return r;

        // ---- orario ----
        int sh = -1, sm = 0, eh = -1, em = 0;
        // l'orario si cerca prima VICINO alla data (dopo, poi prima), solo dopo in tutto il testo: cosi' un «ore 18» di altre regole non lo confonde
        int[][] zones = {{dateEnd, Math.min(n.length(), dateEnd + 80)}, {Math.max(0, dateStart - 60), dateStart}, {0, n.length()}};
        Matcher tr = null;
        for (int[] z : zones) { Matcher m = TIME_RANGE.matcher(n); m.region(z[0], z[1]); if (m.find()) { tr = m; break; } }
        Matcher t1 = null;
        if (tr == null) for (int[] z : zones) { Matcher m = TIME_ONE.matcher(n); m.region(z[0], z[1]); if (m.find()) { t1 = m; break; } }
        if (tr != null) {
            sh = Integer.parseInt(tr.group(1)); sm = tr.group(2) != null ? Integer.parseInt(tr.group(2)) : 0;
            eh = Integer.parseInt(tr.group(3)); em = tr.group(4) != null ? Integer.parseInt(tr.group(4)) : 0;
        } else {
            if (t1 != null) { sh = Integer.parseInt(t1.group(1)); sm = t1.group(2) != null ? Integer.parseInt(t1.group(2)) : 0; }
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
        return r;
    }

    /** Prima data da «from» in avanti col giorno del mese (e mese / giorno della settimana, se noti). null se non esiste entro ~2 anni. */
    private static Calendar resolve(Calendar from, int dayNum, int month, int wd) {
        if (dayNum < 1 || dayNum > 31 || month > 11) return null;
        for (int k = 0; k < 800; k++) {
            Calendar x = (Calendar) from.clone();
            x.add(Calendar.DAY_OF_MONTH, k);
            if (x.get(Calendar.DAY_OF_MONTH) != dayNum) continue;
            if (month >= 0 && x.get(Calendar.MONTH) != month) continue;
            if (wd > 0 && x.get(Calendar.DAY_OF_WEEK) != wd) continue;
            return x;
        }
        return null;
    }

    /** Quanto una data sembra «quella della sessione»: parole giuste poco prima, orario (con intervallo) poco dopo. */
    private static int score(String n, int a, int b) {
        int sc = 0;
        String before = n.substring(Math.max(0, a - 70), a);
        if (Pattern.compile("\\b(sessione|si gioca|giochiamo|giocheremo|appuntamento|ci vediamo|data)\\b").matcher(before).find()) sc += 2;
        if (Pattern.compile("\\b(iscrizion|entro|scadenz|chiusura|prenotazion)").matcher(before).find()) sc -= 3;
        Matcher m = TIME_RANGE.matcher(n);
        m.region(b, Math.min(n.length(), b + 80));
        if (m.find()) sc += 1;
        return sc;
    }

    /** Porta un intervallo trovato nel testo normalizzato sul testo originale (stessa lunghezza dopo togli-accenti: se cambia, si ripiega). */
    private static String cutOriginal(String orig, String norm, int a, int b) {
        String o = norm(orig);
        if (o.length() == orig.length()) return orig.substring(a, b);
        return norm.substring(a, b);
    }
}
