package app.trofeo.scorciatoie;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class PostaTest {
    private static String invia(String risposte, String a, String oggetto) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        Posta.invia(new ByteArrayInputStream(risposte.getBytes(StandardCharsets.US_ASCII)), o, "io@gmail.com", "abcd", a, oggetto, ".\nciao è");
        return o.toString("US-ASCII");
    }

    @Test public void conversazione() throws Exception {
        String s = invia("220 x\r\n250-a\r\n250 b\r\n235 ok\r\n250 ok\r\n250 ok\r\n354 vai\r\n250 ok\r\n", "tu@esempio.it", "Ciao\r\nBcc: altro@x.it");
        assertTrue(s.contains("RCPT TO:<tu@esempio.it>\r\n"));
        assertTrue(!s.contains("Bcc:"));
        assertTrue(s.endsWith("\r\n.\r\nQUIT\r\n"));
    }

    @Test public void errori() {
        Exception e = assertThrows(Exception.class, () -> invia("220 x\r\n250 a\r\n535 no\r\n", "tu@esempio.it", "x"));
        assertEquals("indirizzo o password per app sbagliati", e.getMessage());
        for (String cattivo : new String[]{"a@b.it>\r\nRCPT TO:<c@d.it", "a@b.it,c@d.it", "niente"})
            assertThrows(Exception.class, () -> Posta.indirizzo(cattivo));
    }
}
