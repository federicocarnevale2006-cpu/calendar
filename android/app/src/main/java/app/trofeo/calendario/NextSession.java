package app.trofeo.calendario;

import java.util.Calendar;
import java.util.List;

/** Prossima sessione di D&D per il widget: il prossimo evento il cui titolo contiene la parola scelta (di base «sessione»). Logica pura. */
final class NextSession {
    private NextSession() { }

    static final int DAYS_AHEAD = 200;

    static CalData.Occ find(List<CalData.Event> events, long now, String keyword) {
        String k = SessionParser.key(keyword == null || keyword.trim().isEmpty() ? "sessione" : keyword);
        if (k.isEmpty()) k = "sessione";
        long to = now + DAYS_AHEAD * 86400000L;
        CalData.Occ best = null;
        for (CalData.Occ o : CalData.occurrences(events, now - 12L * 3600000L, to)) {
            if (o.end <= now) continue;                                              // gia' finita
            if (!SessionParser.key(o.ev.title).contains(k)) continue;
            if (best == null || o.start < best.start) best = o;
        }
        return best;
    }

    /** «Adesso», «Oggi», «Domani», «Fra 3 giorni» (giorni di calendario, non blocchi di 24 ore). */
    static String countdown(long now, long start, long end) {
        if (start <= now && end > now) return "Adesso";
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(now); b.setTimeInMillis(start);
        a.set(Calendar.HOUR_OF_DAY, 12); b.set(Calendar.HOUR_OF_DAY, 12);
        long days = Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000.0);
        if (days <= 0) return "Oggi";
        if (days == 1) return "Domani";
        return "Fra " + days + " giorni";
    }
}
