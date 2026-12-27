package app.trofeo.scorciatoie;

import org.junit.Test;

import java.net.InetAddress;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class CodiciTest {
    @Test public void qrAndataERitorno() throws Exception {
        assertEquals("https://example.com/à", Qr.leggi(Qr.disegna("https://example.com/à", 400), 400, 400));
        assertNull(Qr.leggi(new int[100 * 100], 100, 100));
    }

    @Test public void richiestaDiRete() throws Exception {
        String k = Catalogo.codice();
        assertTrue(k.matches("[0-9a-f]{24}"));
        assertArrayEquals(new String[]{k, "ciao mondo"}, ServerLocale.leggi("GET /" + k + "?v=ciao+mondo HTTP/1.1"));
        assertArrayEquals(new String[]{k, ""}, ServerLocale.leggi("POST /" + k + " HTTP/1.1"));
        assertNull(ServerLocale.leggi("GET /abc HTTP/1.1"));
        assertNull(ServerLocale.leggi("GET /" + k + "?v=%zz HTTP/1.1"));
        assertNull(ServerLocale.leggi("DELETE /" + k + " HTTP/1.1"));
        assertTrue(ServerLocale.locale(InetAddress.getByName("192.168.1.5")));
        assertFalse(ServerLocale.locale(InetAddress.getByName("8.8.8.8")));
    }
}
