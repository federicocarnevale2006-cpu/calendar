package app.trofeo.scorciatoie;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MusicaTest {
    @Test public void soloLeAppDiMusica() {
        for (String a : new String[]{"com.spotify.music", "com.google.android.apps.youtube.music", "com.apple.android.music", "com.hihonor.music", "com.amazon.mp3"})
            assertTrue(a, Musica.diMusica(a, false));
        assertTrue(Musica.diMusica("app.sconosciuta", true));
        for (String a : new String[]{"com.google.android.youtube", "app.revanced.android.youtube", "com.android.chrome", "com.brave.browser",
                "org.mozilla.firefox", "com.netflix.mediaclient", "com.instagram.android", "com.zhiliaoapp.musically", "com.whatsapp"})
            assertFalse(a, Musica.diMusica(a, false));
    }
}
