package app.trofeo.scorciatoie;

import android.app.Activity;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;

/** Solo per le prove sul telefono finto: un lettore che «suona» e scrive nel diario i comandi che riceve. */
public final class LettoreFinto extends Activity {
    private static MediaSession sessione;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sessione = new MediaSession(getApplicationContext(), "prova");
        sessione.setCallback(new MediaSession.Callback() {
            @Override public void onPause() { App.nota("lettore-pausa"); stato(PlaybackState.STATE_PAUSED); }
            @Override public void onPlay() { App.nota("lettore-play"); stato(PlaybackState.STATE_PLAYING); }
        });
        stato(PlaybackState.STATE_PLAYING);
        sessione.setActive(true);
        finish();
    }

    private static void stato(int s) {
        sessione.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE)
                .setState(s, 0, 1f).build());
    }
}
