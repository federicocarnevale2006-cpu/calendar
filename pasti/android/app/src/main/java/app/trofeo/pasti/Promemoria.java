package app.trofeo.pasti;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.List;

/**
 * Promemoria sul telefono: sveglie non esatte, nessun servizio esterno. Non e' esportato: lo chiamano solo le sveglie
 * dell'app e Android (dopo un riavvio o un aggiornamento, che cancellano le sveglie).
 */
public final class Promemoria extends BroadcastReceiver {
    private static final String AVVISA = "app.trofeo.pasti.AVVISA";
    private static final String CANALE = "promemoria";

    static void salva(Context c, String elenco) {
        String pulito = elenco == null || elenco.length() > 6000 ? "" : elenco;
        c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).edit().putString("elenco", pulito).apply();
        programma(c, pulito);
    }

    private static PendingIntent sveglia(Context c, int n, String testo) {
        Intent i = new Intent(c, Promemoria.class).setAction(AVVISA);
        if (testo != null) i.putExtra("testo", testo);
        return PendingIntent.getBroadcast(c, n, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void programma(Context c, String elenco) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (int n = 0; n < Elenco.MAX; n++) am.cancel(sveglia(c, n, null));
        List<Elenco.Voce> voci = Elenco.leggi(elenco, System.currentTimeMillis());
        for (int n = 0; n < voci.size(); n++) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, voci.get(n).quando, sveglia(c, n, voci.get(n).testo));
        }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String azione = i.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(azione) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(azione)) {
            programma(c, c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).getString("elenco", ""));
            return;
        }
        String testo = i.getStringExtra("testo");
        if (!AVVISA.equals(azione) || testo == null || !NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        c.getSystemService(NotificationManager.class)
                .createNotificationChannel(new NotificationChannel(CANALE, "Promemoria pasti", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent apri = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(c, CANALE)
                .setSmallIcon(R.drawable.ic_notifica)
                .setContentTitle("Pasti")
                .setContentText(testo)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(testo))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(apri)
                .setAutoCancel(true)
                .build();
        try { c.getSystemService(NotificationManager.class).notify(testo.hashCode(), n); } catch (SecurityException ignored) { /* permesso tolto */ }
    }
}
