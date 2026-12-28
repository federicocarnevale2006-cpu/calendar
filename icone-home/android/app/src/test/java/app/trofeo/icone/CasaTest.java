package app.trofeo.icone;

import org.junit.Test;

import static org.junit.Assert.*;

public class CasaTest {
    @Test public void scriveERilegge() {
        Casa c = new Casa();
        c.posti[0] = Casa.singola("p/.A#0");
        Casa.Posto cartella = new Casa.Posto("Si|cu\nrezza");
        cartella.app.add("p/.B#0");
        cartella.app.add("p/.C#10");
        c.posti[12] = cartella;
        c.riquadri.add(new Casa.Riquadro(7, 200, true));

        Casa d = Casa.leggi(c.scrivi());
        assertEquals("p/.A#0", d.posti[0].app.get(0));
        assertFalse(d.posti[0].cartella());
        assertEquals("Si cu rezza", d.posti[12].nome);
        assertEquals(2, d.posti[12].app.size());
        assertEquals(7, d.riquadri.get(0).id);
        assertEquals(200, d.riquadri.get(0).alto);
        assertTrue(d.riquadri.get(0).meta);
    }

    @Test public void cartellaVuota() {
        Casa c = new Casa();
        c.posti[3] = new Casa.Posto("Vuota");
        assertTrue(Casa.leggi(c.scrivi()).posti[3].cartella());
    }

    @Test public void righeRotteSiSaltano() {
        Casa c = Casa.leggi("a|99|x\nboh\nw|x|1|0\na|1|p/.A#0\n\n");
        assertEquals("p/.A#0", c.posti[1].app.get(0));
        assertTrue(c.riquadri.isEmpty());
        assertNull(Casa.leggi(null).posti[0]);
    }

    @Test public void scambiaEPrimoLibero() {
        Casa c = new Casa();
        c.posti[0] = Casa.singola("a");
        assertEquals(1, c.primoLibero());
        c.scambia(0, 11);
        assertNull(c.posti[0]);
        assertEquals("a", c.posti[11].app.get(0));
    }

    @Test public void altezzaNeiLimiti() {
        assertEquals(60, new Casa.Riquadro(1, 1, false).alto);
        assertEquals(520, new Casa.Riquadro(1, 9999, false).alto);
    }
}
