package app.trofeo.scorciatoie;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class Avvio extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) Motore.manda(c, new Regole.Evento("AVVIO"));
        else if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) Motore.avvia(c, null);
    }
}
