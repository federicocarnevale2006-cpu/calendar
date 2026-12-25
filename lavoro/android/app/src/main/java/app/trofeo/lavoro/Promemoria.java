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

/** Promemoria di fine mese e domanda giornaliera sull'orario: una sveglia non esatta sul telefono, nessun servizio esterno e nessun dato nel testo. */
public final class Promemoria extends BroadcastReceiver {
    private static final String AVVISA = "app.trofeo.lavoro.AVVISA";
    private static final String GIORNO = "app.trofeo.lavoro.GIORNO";
    private static final String CANALE = "promemoria";

    static void giornate(Context c, String istanti) {
        c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).edit().putString("giorni", istanti).apply();
        programmaGiorno(c);
    }

    private static void programmaGiorno(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 1, new Intent(c, Promemoria.class).setAction(GIORNO),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        long t = Regole.prossimo(Regole.istanti(c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).getString("giorni", "")), System.currentTimeMillis());
        if (t > 0) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p);
    }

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
        if (GIORNO.equals(azione)) {
            programmaGiorno(c);
            domanda(c);
            return;
        }
        if (!avvisa && !Intent.ACTION_BOOT_COMPLETED.equals(azione) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(azione)) return;
        programma(c);
        if (!avvisa) { programmaGiorno(c); return; }      // dopo un riavvio o un aggiornamento
        avviso(c, 1, "Fine mese", "Controlla le ore e manda il rapportino.",
                PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
    }

    static void domanda(Context c) {
        Intent apri = new Intent(c, MainActivity.class).putExtra("oggi", true);
        avviso(c, 2, "Che orario hai fatto?", "Tocca per confermare o correggere.",
                PendingIntent.getActivity(c, 2, apri, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    private static void avviso(Context c, int id, String titolo, String testo, PendingIntent tocco) {
        if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANALE, "Promemoria", NotificationManager.IMPORTANCE_DEFAULT));
        Notification n = new NotificationCompat.Builder(c, CANALE)
                .setSmallIcon(R.drawable.ic_notifica)
                .setContentTitle(titolo)
                .setContentText(testo)
                .setContentIntent(tocco)
                .setAutoCancel(true)
                .build();
        try { nm.notify(id, n); } catch (SecurityException ignored) { /* permesso tolto */ }
    }
}
