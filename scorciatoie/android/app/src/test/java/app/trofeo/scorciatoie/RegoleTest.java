package app.trofeo.scorciatoie;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class RegoleTest {
    static class S implements Regole.Stato {
        int batt = 50, vol = 5, min = 600, g = 0; boolean carica, wifi, schermo = true, musica, pausata; String bt = ""; final java.util.Map<String, String> altro = new java.util.HashMap<>();
        public String info(String c) { String v = altro.get(c); return v == null ? "" : v; }
        public int batteria() { return batt; } public boolean inCarica() { return carica; }
        public boolean bluetooth(String i) { return !bt.isEmpty() && (i.isEmpty() || i.equals(bt)); }
        public boolean wifi() { return wifi; } public boolean schermo() { return schermo; }
        public int volumeMusica() { return vol; } public boolean musica() { return musica; }
        public boolean pausataDaNoi() { return pausata; } public int minuti() { return min; } public int giorno() { return g; }
    }

    @Test public void tuttiIModelliSiSalvanoESiRileggono() {
        int n = 0;
        for (Modelli.Modello m : Modelli.tutti()) for (Automazione a : m.cose) {
            a.id = "a" + n++;
            List<Automazione> r = Automazione.leggiTutte(Automazione.scriviTutte(Arrays.asList(a)));
            assertEquals(a.nome, r.get(0).nome);
            assertEquals(a.fai.size(), r.get(0).fai.size());
            for (Blocco b : a.quando) assertNotNull(b.tipo, Catalogo.tipo(Catalogo.QUANDO, b.tipo));
            for (Blocco b : a.se) assertNotNull(b.tipo, Catalogo.tipo(Catalogo.SE, b.tipo));
            for (Blocco b : a.fai) assertNotNull(b.tipo, Catalogo.tipo(Catalogo.FAI, b.tipo));
        }
        assertTrue(n >= 10);
    }

    @Test public void iFileSbagliatiSonoRifiutati() {
        for (String t : new String[]{"", "{}", "[1]", "{\"automazioni\":[{}]}",
                "{\"automazioni\":[{\"id\":\"a\",\"nome\":\"x\",\"quando\":[{\"tipo\":\"SHELL\",\"p\":{}}],\"se\":[],\"fai\":[]}]}"}) {
            try { Automazione.leggiTutte(t); fail(t); } catch (RuntimeException atteso) { }
        }
    }

    @Test public void jsonTesti() {
        String t = "a\"b\\c\n€🎧\u0001";
        assertEquals(t, Json.leggi(Json.scrivi(t)));
    }

    @Test public void bluetoothSoloIlDispositivoScelto() {
        Blocco b = new Blocco("BT_ON", "disp", "AA:BB");
        assertTrue(Regole.scatta(new Automazione(), b, new Regole.Evento("BT_ON", "disp", "aa:bb")));
        assertFalse(Regole.scatta(new Automazione(), b, new Regole.Evento("BT_ON", "disp", "CC:DD")));
        assertFalse(Regole.scatta(new Automazione(), b, new Regole.Evento("BT_OFF", "disp", "AA:BB")));
    }

    @Test public void batteriaScattaSoloAllaSoglia() {
        Blocco b = new Blocco("BATT_SOTTO", "livello", "20");
        assertTrue(Regole.scatta(null, b, new Regole.Evento("BATT_SOTTO", "prima", "21", "ora", "20")));
        assertFalse(Regole.scatta(null, b, new Regole.Evento("BATT_SOTTO", "prima", "20", "ora", "19")));
    }

    @Test public void orariACavalloDiMezzanotte() {
        S s = new S(); Blocco b = new Blocco("S_ORE", "da", "22:00", "a", "07:00");
        s.min = 23 * 60; assertTrue(Regole.vale(b, s));
        s.min = 3 * 60; assertTrue(Regole.vale(b, s));
        s.min = 12 * 60; assertFalse(Regole.vale(b, s));
        assertFalse(Regole.vale(new Blocco("S_ORE", "da", "x", "a", "07:00"), s));
        assertFalse(Regole.vale(new Blocco("BOH"), s));
    }

    @Test public void prossimoOrario() {
        assertEquals(60, Regole.traQuanto("09:00", "1111100", 0, 480));
        assertEquals(1440, Regole.traQuanto("09:00", "1111111", 0, 540));
        assertEquals(3 * 1440, Regole.traQuanto("09:00", "1111100", 4, 540));   // venerdi' -> lunedi'
        assertEquals(-1, Regole.traQuanto("09:00", "0000000", 0, 0));
    }

    @Test public void spenteECondizioni() {
        Automazione a = Modelli.tutti().get(1).cose.get(0); a.id = "p";
        S s = new S();
        assertTrue(Regole.daEseguire(Arrays.asList(a), new Regole.Evento("VOL_ZERO"), s).isEmpty());
        s.musica = true;
        assertEquals(1, Regole.daEseguire(Arrays.asList(a), new Regole.Evento("VOL_ZERO"), s).size());
        a.attiva = false;
        assertTrue(Regole.daEseguire(Arrays.asList(a), new Regole.Evento("VOL_ZERO"), s).isEmpty());
    }

    @Test public void nuoveCondizioni() {
        S s = new S();
        for (Catalogo.Tipo t : Catalogo.TUTTI) if (t.genere == Catalogo.SE) Regole.vale(t.nuovo(), s);   // nessuna si rompe senza dati
        Blocco b = new Blocco("S_RISPARMIO", "stato", "spento");
        assertFalse(Regole.vale(b, s));   // non si sa = non fare niente
        s.altro.put("risparmio", "spento"); assertTrue(Regole.vale(b, s));
        s.altro.put("gradi", "41");
        assertTrue(Regole.vale(new Blocco("S_TEMP", "verso", "sopra", "gradi", "40"), s));
        assertFalse(Regole.vale(new Blocco("S_TEMP", "verso", "sotto", "gradi", "40"), s));
        s.altro.put("giornoMese", "2");
        assertTrue(Regole.vale(new Blocco("S_GIORNO_MESE", "da", "28", "a", "3"), s));
        assertFalse(Regole.vale(new Blocco("S_GIORNO_MESE", "da", "3", "a", "28"), s));
    }

    @Test public void ogniCoppiaDiBlocchiHaUnaFrase() {
        java.util.Set<String> visti = new java.util.HashSet<>();
        for (Catalogo.Tipo t : Catalogo.TUTTI) {
            assertTrue("doppio " + t.id, visti.add(t.genere + t.id));
            assertFalse(Catalogo.frase(t.genere, t.nuovo()).isEmpty());
        }
        assertFalse(Catalogo.cerca(Catalogo.QUANDO, "SCUOTI").isEmpty());
        assertTrue(Catalogo.cerca(Catalogo.FAI, "zzzz").isEmpty());
    }

    @Test public void testiConSegnaposto() {
        assertEquals("Sono le 10:00, 40%", Regole.riempi("Sono le {ora}, {batteria}", "10:00", "1 maggio", 40, ""));
        assertEquals("{ora} $1 \\", Regole.riempi("{testo}", "10:00", "x", 1, "{ora} $1 \\"));
        assertEquals("{boh}", Regole.riempi("{boh}", "", "", 1, ""));
    }

    @Test public void ogniTotMinuti() {
        assertEquals(3_600_000L, Regole.prossimoOgni(1, 60));
        assertEquals(7_200_000L, Regole.prossimoOgni(3_600_000L, 60));
        assertEquals(900_000L, Regole.prossimoOgni(0, 1));   // mai piu' spesso di 15 minuti
    }

    @Test public void scossaECapovolto() {
        Regole.Movimento m = new Regole.Movimento();
        assertNull(m.leggi(0, 0, 9.8f, 0));
        assertNull(m.leggi(30, 0, 0, 100));
        assertNull(m.leggi(-30, 0, 0, 300));
        assertEquals("SCUOTI", m.leggi(30, 0, 0, 500));
        assertNull(m.leggi(0, 0, -9.8f, 3000));
        assertEquals("CAPOVOLTO", m.leggi(0, 0, -9.8f, 3900));
        assertNull(m.leggi(0, 0, -9.8f, 5000));
        assertEquals("DRITTO", m.leggi(0, 0, 9.8f, 6000));
    }

    @Test public void iVecchiNomiDnsDiventanoVpn() {
        Automazione a = new Automazione(); a.id = "x"; a.nome = "DNS acceso";
        a.quando.add(new Blocco("TASTO_ON", "num", "1", "nome", "DNS"));
        Automazione r = Automazione.leggiTutte(Automazione.scriviTutte(Arrays.asList(a))).get(0);
        assertEquals("VPN accesa", r.nome);
        assertEquals("VPN", r.quando.get(0).s("nome"));
    }

    @Test public void freno() {
        Regole.Freno f = new Regole.Freno();
        for (int i = 0; i < 8; i++) assertTrue(f.passa("x", 1000 + i));
        assertFalse(f.passa("x", 1100));
        assertTrue(f.passa("y", 1100));
        assertTrue(f.passa("x", 20_000));
    }

    @Test public void pacchettiDns() {
        byte[] p = new byte[28 + 17];
        p[0] = 0x45; p[9] = 17; p[12] = 10; p[15] = 1; p[16] = 10; p[19] = 2;
        p[20] = 0x30; p[21] = 0x39; p[23] = 53; p[25] = 25; p[28] = 0x12; p[29] = 0x34;
        byte[] d = Dns.domanda(p, p.length);
        assertEquals(17, d.length);
        byte[] r = Dns.risposta(p, Dns.errore(d));
        assertEquals(2, r[15]); assertEquals(1, r[19]);
        assertEquals(53, Dns.u16(r, 20)); assertEquals(0x3039, Dns.u16(r, 22));
        assertEquals(0, Dns.somma(r, 20));
        assertEquals(0x12, r[28]); assertTrue((r[30] & 0x80) != 0);
        assertNull(Dns.domanda(p, 20));
        p[25] = 127; assertNull(Dns.domanda(p, p.length));
    }

    @Test public void nomiDns() {
        assertTrue(Dns.nomeValido("dns.adguard-dns.com"));
        assertFalse(Dns.nomeValido("http://x.com"));
        assertFalse(Dns.nomeValido("1.2.3.4"));
        assertFalse(Dns.nomeValido(""));
    }

    @Test public void aggiornamentoSoloDaGitHub() {
        assertNotNull(Controlli.leggi("{\"build\":3,\"apk_sha256\":\"" + "a".repeat(64) + "\"}"));
        assertNull(Controlli.leggi("{\"build\":3,\"url\":\"http://x\"}"));
        assertTrue(Controlli.consentito(Controlli.apkUrl(3)));
        assertFalse(Controlli.consentito("http://github.com/x"));
        assertFalse(Controlli.consentito("https://github.com.male.it/x"));
    }
}
