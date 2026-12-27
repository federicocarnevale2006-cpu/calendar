package app.trofeo.scorciatoie;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class ComandiTest {
    @Test public void interruttori() throws Exception {
        assertEquals("svc wifi disable", Comandi.interruttore("Wi-Fi", false));
        assertEquals("cmd power set-mode 1", Comandi.interruttore("risparmio batteria", true));
        for (Catalogo.Campo c : Catalogo.tipo(Catalogo.FAI, "INTERRUTTORE_SHIZUKU").campi) if (c.chiave.equals("cosa")) return;
        throw new AssertionError();
    }

    @Test public void ilTestoDaFuoriRestaUnaVariabile() {
        assertArrayEquals(new String[]{"TESTO=a; rm -rf /", "V_il_mio=$(id)"},
                Comandi.ambiente("a; rm -rf /", Collections.singletonMap("il mio", "$(id)")));
    }
}
