package app.trofeo.calendario;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.junit.Test;

public class NextSessionTest {
    private static long at(int mo, int d, int h, int mi) { Calendar c = Calendar.getInstance(); c.clear(); c.set(2026, mo, d, h, mi, 0); return c.getTimeInMillis(); }
    private static CalData.Event ev(String title, long startLocal, long endLocal) {
        CalData.Event e = new CalData.Event();
        e.title = title; e.id = title;
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(startLocal);
        e.startUtc = startLocal - c.getTimeZone().getOffset(startLocal); e.endUtc = endLocal - c.getTimeZone().getOffset(endLocal);
        return e;
    }

    @Test public void trovaLaPiuVicinaConLaParola() {
        List<CalData.Event> l = new ArrayList<>();
        l.add(ev("Cena con Marco", at(11, 24, 20, 0), at(11, 24, 23, 0)));
        l.add(ev("Sessione Khazar'Dum \u2013 Il Concilio", at(11, 28, 20, 0), at(11, 29, 0, 0)));
        l.add(ev("Sessione Y", at(0, 10, 20, 0), at(0, 10, 23, 0)));
        CalData.Occ o = NextSession.find(l, at(11, 23, 12, 0), "sessione");
        assertNotNull(o);
        assertTrue(o.ev.title.startsWith("Sessione Khazar"));
    }
    @Test public void nessunaSessione() {
        List<CalData.Event> l = new ArrayList<>();
        l.add(ev("Dentista", at(11, 24, 10, 0), at(11, 24, 11, 0)));
        assertNull(NextSession.find(l, at(11, 23, 12, 0), "sessione"));
        assertNull(NextSession.find(new ArrayList<CalData.Event>(), at(11, 23, 12, 0), null));
    }
    @Test public void saltaQuelleFinite() {
        List<CalData.Event> l = new ArrayList<>();
        l.add(ev("Sessione A", at(11, 22, 20, 0), at(11, 23, 0, 0)));
        l.add(ev("Sessione B", at(11, 30, 20, 0), at(11, 31, 0, 0)));
        assertEquals("Sessione B", NextSession.find(l, at(11, 23, 12, 0), "sessione").ev.title);
    }
    @Test public void inCorsoConta() {
        List<CalData.Event> l = new ArrayList<>();
        l.add(ev("Sessione A", at(11, 23, 20, 0), at(11, 24, 0, 0)));
        assertNotNull(NextSession.find(l, at(11, 23, 21, 30), "sessione"));
    }
    @Test public void paroleDiverseEMaiuscole() {
        List<CalData.Event> l = new ArrayList<>();
        l.add(ev("D&D \u2013 Campagna", at(11, 28, 20, 0), at(11, 29, 0, 0)));
        assertNull(NextSession.find(l, at(11, 23, 12, 0), "sessione"));
        assertNotNull(NextSession.find(l, at(11, 23, 12, 0), "CAMPAGNA"));
    }
    @Test public void conto() {
        long now = at(11, 23, 12, 0);
        assertEquals("Adesso", NextSession.countdown(at(11, 23, 21, 0), at(11, 23, 20, 0), at(11, 24, 0, 0)));
        assertEquals("Oggi", NextSession.countdown(now, at(11, 23, 20, 0), at(11, 24, 0, 0)));
        assertEquals("Domani", NextSession.countdown(at(11, 23, 23, 30), at(11, 24, 0, 30), at(11, 24, 3, 0)));
        assertEquals("Fra 3 giorni", NextSession.countdown(now, at(11, 26, 8, 0), at(11, 26, 9, 0)));
        assertEquals("Fra 5 giorni", NextSession.countdown(at(11, 23, 23, 59), at(11, 28, 0, 5), at(11, 28, 2, 0)));
    }
}
