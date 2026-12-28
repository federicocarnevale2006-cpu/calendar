package app.trofeo.scorciatoie;

import android.app.Activity;
import android.os.Bundle;

/** Se scegli Scorciatoie come assistente, il gesto dell'assistente fa partire le automazioni. */
public final class Assistente extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Motore.manda(this, new Regole.Evento("ASSISTENTE"));
        finish();
    }
}
