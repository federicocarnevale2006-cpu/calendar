package app.trofeo.scorciatoie;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;

/** Serve solo a sapere quando uno sblocco è sbagliato. Non può cancellare, bloccare o cambiare niente. */
public final class Guardia extends DeviceAdminReceiver {
    @Override public void onPasswordFailed(Context c, Intent i, UserHandle chi) {
        for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando)
            if (b.tipo.equals("ACCESSO_FALLITO")) { Motore.manda(c, new Regole.Evento("ACCESSO_FALLITO")); return; }
    }
}
