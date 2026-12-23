package app.trofeo.calendario;

import java.util.Calendar;

/** Quando ripetere la notifica «sessione da salvare» (logica pura, provata in automatico). */
final class SessionReminders {
    private SessionReminders() { }

    static final long FIRST_MS = 90L * 60000, NEXT_MS = 120L * 60000, MAX_AGE_MS = 24L * 3600000;
    static final int MAX_REMINDERS = 3;

    /** Quando mostrare il prossimo promemoria (count = quanti ne sono gia' stati mostrati). Di notte (23:00-07:30) slitta alle 8. */
    static long next(long from, int count) {
        long t = from + (count == 0 ? FIRST_MS : NEXT_MS);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int mins = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (mins >= 23 * 60) c.add(Calendar.DAY_OF_MONTH, 1);
        if (mins >= 23 * 60 || mins < 7 * 60 + 30) {
            c.set(Calendar.HOUR_OF_DAY, 8); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        }
        return c.getTimeInMillis();
    }

    /** Si smette: gia' 3 promemoria, passate 24 ore dall'annuncio, o la sessione e' gia' iniziata (se la data e' nota). */
    static boolean expired(long created, int count, long now, long sessionStart) {
        return count >= MAX_REMINDERS || now - created > MAX_AGE_MS || (sessionStart > 0 && now > sessionStart);
    }
}
