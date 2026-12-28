package app.trofeo.icone;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class ImportaTest {
    private static final String TESTA = Importa.INTESTAZIONE + "\n";
    private final List<String[]> app = Arrays.asList(
            new String[]{"com.finta.note/.A#0", "Note"}, new String[]{"app.mia.note/.A#0", "Note"},
            new String[]{"x.uno/.A#0", "Uno"}, new String[]{"x.due/.A#0", "Due"}, new String[]{"x.tre/.A#0", "Tre"});

    @Test public void appCartelleEBarraAlPostoGiusto() {
        Importa.Esito e = Importa.leggi(TESTA + "a|1|2|3|uno\nc|0|0|0|Mie|Due|Tre\na|-1|0|0|Note@mia\n", app, new Casa());
        assertEquals(4, e.messe);
        assertEquals(1, e.casa.trova("x.uno/.A#0").pagina);
        assertEquals("Mie", e.casa.trova("x.due/.A#0").nome);
        assertEquals(Casa.BARRA, e.casa.trova("app.mia.note/.A#0").pagina);
        // quella non nominata va in fondo
        assertEquals(2, e.casa.trova("com.finta.note/.A#0").pagina);
    }

    @Test public void iWidgetRestanoELeAssentiSiDicono() {
        Casa prima = Casa.leggi("v2\nw|0|0|0|5|2|7\n");
        Importa.Esito e = Importa.leggi(TESTA + "a|0|0|5|Uno\nc|0|1|5|X|Boh|Due\n", app, prima);
        assertEquals(Arrays.asList("Boh"), e.mancanti);
        assertEquals(Casa.APP, e.casa.trova("x.due/.A#0").tipo);   // cartella con una sola app
        assertEquals(Casa.WIDGET, e.casa.in(0, 0, 0).tipo);
    }

    @Test public void fileSbagliatoNonCambiaNiente() {
        assertNull(Importa.leggi("ciao\na|0|0|0|Uno", app, new Casa()));
        assertNull(Importa.leggi(TESTA + "a|0|0|0|Sconosciuta", app, new Casa()));
    }

    @Test(expected = IOException.class) public void fileEnormeRifiutato() throws IOException {
        Importa.testo(new ByteArrayInputStream(new byte[70 * 1024]));
    }
}
