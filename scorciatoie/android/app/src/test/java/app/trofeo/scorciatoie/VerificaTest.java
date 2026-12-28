package app.trofeo.scorciatoie;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class VerificaTest {
    private static final String ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test public void soloIlFileGiusto() throws Exception {
        File f = File.createTempFile("verifica", ".bin");
        f.deleteOnExit();
        Verifica.salva(new ByteArrayInputStream("abc".getBytes()), f, 3, ABC);
        assertEquals(3, f.length());
        assertThrows(IOException.class, () -> Verifica.salva(new ByteArrayInputStream("abd".getBytes()), f, 3, ABC));
        assertThrows(IOException.class, () -> Verifica.salva(new ByteArrayInputStream("ab".getBytes()), f, 3, ABC));
        assertThrows(IOException.class, () -> Verifica.salva(new ByteArrayInputStream("abcd".getBytes()), f, 3, ABC));
    }
}
