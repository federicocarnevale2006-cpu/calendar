package app.trofeo.scorciatoie;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class SoglieTest {
    @Test public void unaVoltaSolaQuandoPassa() {
        Soglie s = new Soglie();
        assertFalse(s.appenaSuperata("a", 50, 10));    // già sopra: non è «appena»
        assertFalse(s.appenaSuperata("a", 5, 10));
        assertTrue(s.appenaSuperata("a", 10, 10));
        assertFalse(s.appenaSuperata("a", 30, 10));
    }

    @Test public void leImpostazioniDiSicurezzaNonSiToccano() throws Exception {
        assertEquals("settings put system screen_off_timeout '60000'", Comandi.impostazione("system", "screen_off_timeout", "60000"));
        for (String k : new String[]{"adb_enabled", "enabled_accessibility_services", "install_non_market_apps",
                "package_verifier_user_consent", "lock_screen_lock_after_timeout", "adb_wifi_enabled"})
            assertThrows(k, Exception.class, () -> Comandi.impostazione("secure", k, "1"));
        assertThrows(Exception.class, () -> Comandi.impostazione("system", "a b", "1"));
        assertThrows(Exception.class, () -> Comandi.impostazione("system", "x", "1'; reboot '"));
        assertThrows(Exception.class, () -> Comandi.impostazione("altro", "x", "1"));
    }
}
