package app.trofeo.lavoro;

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

import java.util.TimeZone;

/** Promemoria di fine mese: una sveglia non esatta sul telefono, nessun servizio esterno e nessun dato nel testo. */
public final class Promemoria extends BroadcastReceiver {
    private static final String AVVISA = "app.trofeo.lavoro.AVVISA";
    private static final String CANALE = "promemoria";

    static void imposta(Context c, boolean si) {
        c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).edit().putBoolean("si", si).apply();
        programma(c);
    }

    private static void programma(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Promemoria.class).setAction(AVVISA),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        if (c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).getBoolean("si", false))
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Regole.prossimoPromemoria(System.currentTimeMillis(), TimeZone.getDefault()), p);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String azione = i.getAction();
        boolean avvisa = AVVISA.equals(azione);
        if (!avvisa && !Intent.ACTION_BOOT_COMPLETED.equals(azione) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(azione)) return;
        programma(c);
        if (!avvisa || !NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANALE, "Promemoria", NotificationManager.IMPORTANCE_DEFAULT));
        Notification n = new NotificationCompat.Builder(c, CANALE)
                .setSmallIcon(R.drawable.ic_notifica)
                .setContentTitle("Fine mese")
                .setContentText("Controlla le ore e manda il rapportino.")
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build();
        try { nm.notify(1, n); } catch (SecurityException ignored) { /* permesso tolto */ }
    }
}
