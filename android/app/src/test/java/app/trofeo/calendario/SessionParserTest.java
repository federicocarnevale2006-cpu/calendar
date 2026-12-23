package app.trofeo.calendario;

import static org.junit.Assert.*;

import java.util.Calendar;
import org.junit.Test;

public class SessionParserTest {
    private static long at(int y, int mo, int d, int h, int mi) {
        Calendar c = Calendar.getInstance(); c.clear(); c.set(y, mo, d, h, mi, 0); return c.getTimeInMillis();
    }
    private static final String ESEMPIO = "Giocatori Selezionati\nSessione Khazar'Dum di Lunedì 21 ore 20 - 00 \"Il Concilio delle Barbe\":\n@Rascan -> Permesso Diplomatico\nSi notifica a Master @GesooB che nel gruppo solo 3 persone su 7 hanno il mandato diplomatico";

    @Test public void esempioReale() {
        SessionParser.Result r = SessionParser.parse(ESEMPIO, at(2026, 11, 20, 15, 22));
        assertTrue(r.hasDate());
        assertEquals(at(2026, 11, 21, 20, 0), r.start);
        assertEquals(at(2026, 11, 22, 0, 0), r.end);
        assertEquals("Sessione Khazar'Dum \u2013 Il Concilio delle Barbe", r.title);
    }
    @Test public void senzaVirgolette() {
        SessionParser.Result r = SessionParser.parse("Sessione Khazar'Dum di Venerdì 8 ore 21", at(2027, 0, 3, 12, 0));
        assertEquals(at(2027, 0, 8, 21, 0), r.start);
        assertEquals(at(2027, 0, 9, 0, 0), r.end);
        assertEquals("Sessione Khazar'Dum", r.title);
    }
    @Test public void conMeseEOreConMinuti() {
        SessionParser.Result r = SessionParser.parse("Sessione di domenica 17 gennaio alle 20:30 - 23:30", at(2026, 11, 28, 10, 0));
        assertEquals(at(2027, 0, 17, 20, 30), r.start);
        assertEquals(at(2027, 0, 17, 23, 30), r.end);
        assertEquals("Sessione D&D", r.title);
    }
    @Test public void giornoDellaSettimanaNonCoincideSaltaAlMeseGiusto() {
        // il 21 e' lunedi solo a dicembre 2026: da novembre si deve arrivare a dicembre
        SessionParser.Result r = SessionParser.parse("Sessione X di Lunedì 21 ore 20", at(2026, 10, 25, 10, 0));
        assertEquals(at(2026, 11, 21, 20, 0), r.start);
    }
    @Test public void senzaDataNonInventaNulla() {
        assertFalse(SessionParser.parse("ciao a tutti, domani si gioca", at(2026, 11, 20, 10, 0)).hasDate());
        assertFalse(SessionParser.parse("", 0).hasDate());
        assertFalse(SessionParser.parse(null, 0).hasDate());
    }
    @Test public void orarioMancanteProponeLaSera() {
        SessionParser.Result r = SessionParser.parse("Sessione Y di domenica 27", at(2026, 11, 22, 10, 0));
        assertEquals(at(2026, 11, 27, 21, 0), r.start);
    }
    @Test public void numeriStrani() {
        assertFalse(SessionParser.parse("Sessione di lunedì 45 ore 20", at(2026, 11, 20, 10, 0)).hasDate());
        SessionParser.Result r = SessionParser.parse("Sessione di lunedì 21 ore 99", at(2026, 11, 20, 10, 0));
        assertEquals(at(2026, 11, 21, 21, 0), r.start);   // orario non valido: si ripiega sulla sera
    }

    @Test public void nomeCanaleConEmojiESimboli() {
        String canale = SessionParser.key("annunci-sessione");
        assertTrue(SessionParser.key("Volstgalph (#\uD83D\uDCE3annunci-sessione\uD83D\uDCE3, Server D&D)").contains(canale));
        assertTrue(SessionParser.key("# \uD83D\uDCE3 annunci\u2011sessione \uD83D\uDCE3").contains(canale));
        assertFalse(SessionParser.key("#chiacchiere (Server D&D)").contains(canale));
    }

    @Test public void dataInFondoDopoTantiNumeri() {
        String t = "Ciao a tutti! Visto che solo 3 persone su 7 hanno il mandato, iscrizioni entro ore 18 di venerdì 1 gennaio. "
            + "Chi non ha 2 o 3 permessi resta in lista. Si gioca giovedì 7 gennaio dalle 21 alle 24, portate i dadi.";
        SessionParser.Result r = SessionParser.parse(t, at(2026, 11, 30, 10, 0));
        assertEquals(at(2027, 0, 7, 21, 0), r.start);
        assertEquals(at(2027, 0, 8, 0, 0), r.end);
    }
    @Test public void orarioVicinoAllaDataNonQuelloDelleRegole() {
        SessionParser.Result r = SessionParser.parse("Regole: chiusura iscrizioni ore 18. Sessione Z di sabato 9 gennaio ore 15 - 19", at(2026, 11, 30, 10, 0));
        assertEquals(at(2027, 0, 9, 15, 0), r.start);
        assertEquals(at(2027, 0, 9, 19, 0), r.end);
    }
    @Test public void giornoDellaSettimanaSbagliatoComandaLaData() {
        SessionParser.Result r = SessionParser.parse("Sessione di sabato 10 gennaio ore 20", at(2026, 11, 30, 10, 0));
        assertEquals(at(2027, 0, 10, 20, 0), r.start);
    }
    @Test public void dataNumericaEAbbreviazioni() {
        SessionParser.Result r = SessionParser.parse("Sessione prossima: sab 9/01 ore 20.30", at(2026, 11, 30, 10, 0));
        assertEquals(at(2027, 0, 9, 20, 30), r.start);
        SessionParser.Result q = SessionParser.parse("Ci vediamo il 15/01/2027 alle 21:15", at(2026, 11, 30, 10, 0));
        assertEquals(at(2027, 0, 15, 21, 15), q.start);
    }
    @Test public void orarioConPuntiEDueMomenti() {
        SessionParser.Result r = SessionParser.parse("Sessione di martedì 12 gennaio dalle 20.30 alle 23.30", at(2026, 11, 30, 10, 0));
        assertEquals(at(2027, 0, 12, 20, 30), r.start);
        assertEquals(at(2027, 0, 12, 23, 30), r.end);
    }
}
