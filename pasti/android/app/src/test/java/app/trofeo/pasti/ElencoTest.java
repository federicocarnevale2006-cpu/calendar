package app.trofeo.pasti;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ElencoTest {
    private static final long ORA = 1_800_000_000_000L;

    @Test public void leggeIPromemoria() {
        java.util.List<Elenco.Voce> v = Elenco.leggi((ORA + 1000) + "\tDomani: pasta\n" + (ORA + 2000) + "\tDomani: riso", ORA);
        assertEquals(2, v.size());
        assertEquals("Domani: pasta", v.get(0).testo);
    }

    @Test public void scartaQuelloCheNonTorna() {
        assertEquals(0, Elenco.leggi(null, ORA).size());
        assertEquals(0, Elenco.leggi("", ORA).size());
        assertEquals(0, Elenco.leggi("abc\tx", ORA).size());
        assertEquals(0, Elenco.leggi((ORA - 1) + "\tpassato", ORA).size());
        assertEquals(0, Elenco.leggi((ORA + 40L * 24 * 3600 * 1000) + "\ttroppo lontano", ORA).size());
        assertEquals(0, Elenco.leggi((ORA + 1000) + "\t", ORA).size());
        StringBuilder tante = new StringBuilder();
        for (int n = 1; n <= 30; n++) tante.append(ORA + n).append("\tx\n");
        assertEquals(Elenco.MAX, Elenco.leggi(tante.toString(), ORA).size());
    }
}
