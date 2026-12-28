package app.trofeo.scorciatoie;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class GettoniTest {
    private static void pezzo(ByteArrayOutputStream o, String t, float p) {
        byte[] s = t.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        o.write(0x0A); o.write(s.length + 7);
        o.write(0x0A); o.write(s.length); o.write(s, 0, s.length);
        o.write(0x15); o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(p).array(), 0, 4);
    }

    @Test public void scegliLaDivisioneMigliore() {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        pezzo(o, "\u2581ciao", -2);
        pezzo(o, "\u2581", -3);
        pezzo(o, "c", -4);
        pezzo(o, "a", -4);
        pezzo(o, "\u2581ci", -1);
        o.write(0x12); o.write(2); o.write(8); o.write(1);   // un altro campo, da saltare
        Gettoni g = new Gettoni(o.toByteArray());
        assertEquals(Arrays.asList("\u2581ciao", "\u2581ci", "a", "§§"), g.taglia("  ciao   cia§§ "));
    }

    @Test public void unaFraseAllaVolta() {
        assertEquals(Arrays.asList("Ciao.", "Come va?", "Bene", "Sono le 3.5 circa"), Gettoni.frasi("Ciao. Come va?  Bene\n\nSono le 3.5 circa"));
    }
}
