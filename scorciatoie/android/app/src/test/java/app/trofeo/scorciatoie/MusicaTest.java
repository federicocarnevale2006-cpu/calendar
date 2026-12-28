package app.trofeo.scorciatoie;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MusicaTest {
    /** Suona solo un video: la condizione sulla musica di SimpMusic non deve essere vera. */
    @Test public void musicaDiUnaSolaApp() {
        Regole.Stato video = new Regole.Stato() {
            public int batteria() { return 50; } public boolean inCarica() { return false; } public boolean bluetooth(String i) { return false; }
            public boolean wifi() { return false; } public boolean schermo() { return true; } public int volumeMusica() { return 0; }
            public boolean musica() { return true; } public boolean pausataDaNoi() { return false; } public int minuti() { return 0; }
            public int giorno() { return 0; } public String info(String c) { return ""; }
            @Override public boolean musicaDi(String app) { return app.equals("video"); }
        };
        assertTrue(Regole.vale(blocco("in riproduzione", ""), video));
        assertFalse(Regole.vale(blocco("in riproduzione", "com.maxrave.simpmusic"), video));
        assertTrue(Regole.vale(blocco("ferma", "com.maxrave.simpmusic"), video));
        assertTrue(Regole.vale(blocco("in riproduzione", "video"), video));
    }

    @Test public void appDaComandare() {
        Automazione a = new Automazione();
        org.junit.Assert.assertEquals("", Regole.appMusica(a));
        a.se.add(blocco("in riproduzione", "com.maxrave.simpmusic"));
        org.junit.Assert.assertEquals("com.maxrave.simpmusic", Regole.appMusica(a));
        a.se.get(0).p.put("non", "1");
        org.junit.Assert.assertEquals("", Regole.appMusica(a));
        a.se.set(0, blocco("ferma", "com.maxrave.simpmusic"));
        org.junit.Assert.assertEquals("", Regole.appMusica(a));
    }

    private static Blocco blocco(String stato, String app) {
        Blocco b = new Blocco("S_MUSICA");
        b.p.put("stato", stato);
        b.p.put("app", app);
        return b;
    }
}
