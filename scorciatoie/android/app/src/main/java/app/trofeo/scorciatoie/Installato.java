package app.trofeo.scorciatoie;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Risposta dell'installazione: Android chiede conferma con la sua finestra. */
public final class Installato extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -99) != PackageInstaller.STATUS_PENDING_USER_ACTION) return;
        Intent chiedi = i.getParcelableExtra(Intent.EXTRA_INTENT);
        if (chiedi != null) c.startActivity(chiedi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
