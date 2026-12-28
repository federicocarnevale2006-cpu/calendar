package app.trofeo.scorciatoie;

import java.util.Arrays;
import java.util.List;

/** Quali app sono «di musica»: la pausa di Scorciatoie non deve fermare video e siti. Senza Android: si prova sul computer. */
final class Musica {
    private Musica() { }
    private static final List<String> NOTE = Arrays.asList("com.spotify.music", "com.amazon.mp3", "deezer.android.app",
            "com.soundcloud.android", "com.aspiro.tidal", "com.pandora.android", "com.android.mediacenter", "com.hihonor.cloudmusic",
            "au.com.shiftyjelly.pocketcasts", "de.danoeh.antennapod", "com.audible.application", "it.rainet.playerrai");

    /** «categoriaAudio»: l'app si dichiara di musica al telefono. */
    static boolean diMusica(String app, boolean categoriaAudio) {
        return categoriaAudio || NOTE.contains(app) || app.endsWith(".music") || app.endsWith(".musicplayer");
    }
}
