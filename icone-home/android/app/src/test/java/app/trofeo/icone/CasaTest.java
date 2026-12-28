package app.trofeo.icone;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class CasaTest {
    private static List<String> app(int n) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add("p/.A" + i + "#0");
        return l;
    }

    @Test public void tutteLeAppSullaHomeSuPiuPagine() {
        Casa c = new Casa();
        assertTrue(c.completa(app(80)));
        assertEquals(80, c.cose.size());
        assertEquals(3, c.pagine());
        assertFalse(c.completa(app(80)));
    }

    @Test public void leTolteNonTornano() {
        Casa c = new Casa();
        c.completa(app(3));
        c.togliDallaHome("p/.A1#0");
        Casa d = Casa.leggi(c.scrivi());
        assertFalse(d.completa(app(3)));
        assertNull(d.trova("p/.A1#0"));
    }

    @Test public void unAppSuUnAltraFaUnaCartella() {
        Casa c = new Casa();
        c.completa(app(3));
        assertTrue(c.lascia(c.trova("p/.A0#0"), 0, 1, 0, true));
        Casa.Cosa cartella = c.in(0, 1, 0);
        assertEquals(Casa.CARTELLA, cartella.tipo);
        assertEquals(2, cartella.app.size());
        assertTrue(c.lascia(c.trova("p/.A2#0"), 0, 1, 0, true));
        assertEquals(3, cartella.app.size());
        assertEquals(1, c.cose.size());
    }

    @Test public void sulBordoSiScambiano() {
        Casa c = new Casa();
        c.completa(app(2));
        Casa.Cosa a = c.trova("p/.A0#0"), b = c.trova("p/.A1#0");
        assertTrue(c.lascia(a, 0, 1, 0, false));
        assertEquals(1, a.x);
        assertEquals(0, b.x);
    }

    @Test public void daFuoriSopraUnIconaChiCeraSiSposta() {
        Casa c = new Casa();
        c.completa(app(1));
        assertTrue(c.lascia(Casa.Cosa.app("n/.N#0"), 0, 0, 0, false));
        assertEquals("n/.N#0", c.in(0, 0, 0).app.get(0));
        assertNotNull(c.trova("p/.A0#0"));
        assertEquals(1, c.trova("p/.A0#0").x);
    }

    @Test public void cartellaConUnaSolaTornaApp() {
        Casa c = new Casa();
        c.completa(app(2));
        c.lascia(c.trova("p/.A0#0"), 0, 1, 0, true);
        c.stacca("p/.A0#0");
        assertEquals(Casa.APP, c.in(0, 1, 0).tipo);
    }

    @Test public void sciogliRimetteLeApp() {
        Casa c = new Casa();
        c.completa(app(2));
        c.lascia(c.trova("p/.A0#0"), 0, 1, 0, true);
        c.sciogli(c.in(0, 1, 0));
        assertEquals(2, c.cose.size());
    }

    @Test public void widgetSoloDoveCePosto() {
        Casa c = new Casa();
        c.completa(app(1));
        Casa.Cosa w = Casa.Cosa.widget(9, 5, 3);
        assertFalse(c.lascia(w, 0, 0, 0, false));
        assertFalse(c.lascia(w, Casa.BARRA, 0, 0, false));
        assertFalse(c.lascia(w, 0, 1, 1, false));
        assertTrue(c.lascia(w, 0, 0, 1, false));
        assertFalse(c.lascia(c.trova("p/.A0#0"), 0, 2, 2, true));
    }

    @Test public void barraInBasso() {
        Casa c = new Casa();
        c.completa(app(1));
        assertTrue(c.lascia(c.trova("p/.A0#0"), Casa.BARRA, 4, 0, false));
        assertEquals(Casa.BARRA, c.trova("p/.A0#0").pagina);
        assertFalse(c.completa(app(1)));
    }

    @Test public void compattaLePagineVuote() {
        Casa c = new Casa();
        c.completa(app(1));
        c.lascia(c.trova("p/.A0#0"), 3, 0, 0, false);
        c.compatta();
        assertEquals(1, c.pagine());
        assertEquals(0, c.trova("p/.A0#0").pagina);
    }

    @Test public void scriveERilegge() {
        Casa c = new Casa();
        c.completa(app(4));
        c.lascia(c.trova("p/.A0#0"), 0, 1, 0, true);
        c.in(0, 1, 0).nome = "Si|cu\nrezza";
        c.lascia(Casa.Cosa.widget(7, 2, 3), 1, 3, 2, false);
        Casa d = Casa.leggi(c.scrivi());
        assertEquals(c.scrivi(), d.scrivi());
        assertEquals("Si cu rezza", d.in(0, 1, 0).nome);
        assertEquals(7, d.in(1, 4, 4).widget);
    }

    @Test public void righeRotteSiSaltano() {
        Casa c = Casa.leggi("v2\na|0|0|0|p/.A0#0\nboh\nw|x\na|999|0|0|z\na|0|0|0|p/.A1#0\n");
        assertEquals(Arrays.asList("p/.A0#0"), c.in(0, 0, 0).app);
        assertEquals(1, c.trova("p/.A1#0").x);
        assertEquals(2, c.cose.size());
        assertTrue(Casa.leggi(null).cose.isEmpty());
    }

    @Test public void conservaLaDisposizioneDiPrima() {
        Casa c = Casa.leggi("a|0|p/.A0#0\nc|8|Shopping|p/.B#0|p/.C#0\na|12|p/.D#0\nw|5|180|1\nw|6|180|1\nw|7|180|0\n");
        assertEquals(Casa.RIGHE - 2, c.trova("p/.A0#0").y);
        assertEquals(Casa.CARTELLA, c.in(0, 3, Casa.RIGHE - 1).tipo);
        assertEquals(Casa.BARRA, c.trova("p/.D#0").pagina);
        assertEquals(2, c.trova("p/.D#0").x);
        assertEquals(5, c.in(0, 0, 0).widget);
        assertEquals(6, c.in(0, 2, 0).widget);
        assertEquals(7, c.in(0, 0, 2).widget);
    }

    @Test public void leDuePagineSiScambianoELaPrincipaleLeSegue() {
        Casa casa = Casa.leggi("v2\na|0|0|0|uno\na|1|0|0|due\np|1\n");
        assertEquals(1, casa.principale);
        casa.scambiaPagine(1, 0);
        assertEquals(0, casa.principale);
        assertEquals(0, casa.trova("due").pagina);
        assertEquals(1, casa.trova("uno").pagina);
    }

    @Test public void togliendoUnaPaginaVuotaLaPrincipaleRestaLaStessa() {
        Casa casa = Casa.leggi("v2\na|2|0|0|uno\np|2\n");
        casa.compatta();
        assertEquals(0, casa.principale);
        assertEquals(0, casa.trova("uno").pagina);
        assertEquals(0, Casa.leggi(casa.scrivi()).principale);
    }

    private static String fila(Casa casa) {
        StringBuilder s = new StringBuilder();
        for (Casa.Cosa c : casa.barra()) s.append(c.x).append(':').append(c.app.get(0)).append(' ');
        return s.toString().trim();
    }

    @Test public void laBarraNonHaBuchi() {
        Casa casa = Casa.leggi("v2\na|-1|0|0|a\na|-1|3|0|b\n");
        casa.compatta();
        assertEquals("0:a 1:b", fila(casa));
    }

    @Test public void nellaBarraSiInfilaEsiSposta() {
        Casa casa = Casa.leggi("v2\na|-1|0|0|a\na|-1|1|0|b\na|0|0|0|c\n");
        assertTrue(casa.nellaBarra(casa.trova("c"), 1.05f));
        assertEquals("0:a 1:c 2:b", fila(casa));
        assertTrue(casa.nellaBarra(casa.trova("a"), 2.9f));
        assertEquals("0:c 1:b 2:a", fila(casa));
    }

    @Test public void nellaBarraAlCentroFaCartellaEpienaRifiuta() {
        Casa casa = Casa.leggi("v2\na|-1|0|0|a\na|-1|1|0|b\na|-1|2|0|c\na|-1|3|0|d\na|-1|4|0|e\na|0|0|0|f\n");
        assertFalse(casa.nellaBarra(casa.trova("f"), 5f));
        assertTrue(casa.nellaBarra(casa.trova("f"), 0.5f));
        assertEquals(Casa.CARTELLA, casa.trova("f").tipo);
        assertEquals(5, casa.barra().size());
    }

    @Test public void ilWidgetSiAllargaELeIconeSiFannoDaParte() {
        Casa casa = Casa.leggi("v2\nw|0|0|0|2|2|7\na|0|2|0|a\n");
        Casa.Cosa w = casa.cose.get(0);
        assertTrue(casa.ridimensiona(w, 0, 0, 5, 3));
        assertEquals(5, w.l);
        assertEquals(3, casa.trova("a").y);
    }

    @Test public void ilWidgetNonPassaSopraUnAltroWidget() {
        Casa casa = Casa.leggi("v2\nw|0|0|0|5|2|7\nw|0|0|2|5|2|8\n");
        assertFalse(casa.ridimensiona(casa.cose.get(0), 0, 0, 5, 3));
        assertEquals(2, casa.cose.get(0).a);
    }
}
