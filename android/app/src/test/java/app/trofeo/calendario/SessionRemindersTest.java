package app.trofeo.calendario;

import static org.junit.Assert.*;

import java.util.Calendar;
import org.junit.Test;

public class SessionRemindersTest {
    private static long at(int d, int h, int m) { Calendar c = Calendar.getInstance(); c.clear(); c.set(2026, 11, d, h, m, 0); return c.getTimeInMillis(); }
    private static int hour(long t) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(t); return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }

    @Test public void primoPromemoriaDopoUnOraEMezza() { assertEquals(at(23, 12, 0), SessionReminders.next(at(23, 10, 30), 0)); }
    @Test public void seguentiDopoDueOre() { assertEquals(at(23, 16, 0), SessionReminders.next(at(23, 14, 0), 1)); }
    @Test public void diNotteSlittaAlleOtto() {
        assertEquals(at(24, 8, 0), SessionReminders.next(at(23, 22, 0), 0));   // 23:30 -> 8 del giorno dopo
        assertEquals(at(24, 8, 0), SessionReminders.next(at(24, 1, 0), 1));    // 03:00 -> 8 dello stesso giorno
        assertEquals(at(24, 8, 0), SessionReminders.next(at(24, 5, 0), 0));    // 06:30 -> 8
    }
    @Test public void mattinaPresentaNonSlitta() { assertEquals(at(24, 7, 30) + 0, SessionReminders.next(at(24, 6, 0), 0)); }
    @Test public void maiNellaFasciaDellaNotte() {
        for (int h = 0; h < 24; h++) for (int m = 0; m < 60; m += 15)
            for (int c = 0; c < 3; c++) { int x = hour(SessionReminders.next(at(23, h, m), c)); assertTrue(x >= 7 * 60 + 30 && x < 23 * 60); }
    }
    @Test public void siSmetteDopoTreOVentiquattroOreOSessioneIniziata() {
        long now = at(23, 12, 0);
        assertFalse(SessionReminders.expired(now - 1000, 0, now, -1));
        assertTrue(SessionReminders.expired(now - 1000, 3, now, -1));
        assertTrue(SessionReminders.expired(now - 25 * 3600000L, 1, now, -1));
        assertTrue(SessionReminders.expired(now - 1000, 1, now, now - 1));
        assertFalse(SessionReminders.expired(now - 1000, 1, now, now + 86400000L));
    }
}
