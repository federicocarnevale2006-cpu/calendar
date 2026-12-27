package app.trofeo.scorciatoie;

import android.app.Activity;
import android.os.Bundle;

/** L'icona messa sulla schermata home: avvisa il motore e si chiude. Non è richiamabile da altre app. */
public final class Scorciatoia extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String id = getIntent().getStringExtra("id");
        if (id != null) Motore.manda(this, new Regole.Evento(getIntent().getBooleanExtra("lunga", false) ? "ICONA_LUNGA" : "ICONA", "id", id));
        finish();
    }
}
