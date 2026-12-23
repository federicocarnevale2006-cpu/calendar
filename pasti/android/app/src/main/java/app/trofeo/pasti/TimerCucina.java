package app.trofeo.pasti;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Timer della cucina quando Pasti e' chiusa o in secondo piano: una sveglia del telefono, nessun servizio esterno.
 * Non e' esportato. Con Pasti davanti suona la pagina, quindi qui non si fa niente.
 */
public final class TimerCucina extends BroadcastReceiver {
    private static final String CANALE = "timer";

    private static PendingIntent sveglia(Context c, int id, String nome) {
        Intent i = new Intent(c, TimerCucina.class).setAction("app.trofeo.pasti.TIMER").putExtra("id", id);
        if (nome != null) i.putExtra("nome", nome);
        return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void programma(Context c, int id, long fine, String nome) {
        if (!Elenco.timerOk(id, fine, System.currentTimeMillis(), nome)) return;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = sveglia(c, id, nome);
        // esatta se Android lo permette, altrimenti puo' slittare di qualche minuto
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fine, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fine, p);
    }

    static void annulla(Context c, int id) {
        c.getSystemService(AlarmManager.class).cancel(sveglia(c, id, null));
        c.getSystemService(NotificationManager.class).cancel(CANALE, id);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String nome = i.getStringExtra("nome");
        int id = i.getIntExtra("id", 0);
        if (nome == null || id < 1 || MainActivity.davanti || !NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        NotificationChannel canale = new NotificationChannel(CANALE, "Timer cucina", NotificationManager.IMPORTANCE_HIGH);
        canale.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        canale.enableVibration(true);
        canale.setVibrationPattern(new long[] { 0, 500, 300, 500 });
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(canale);
        PendingIntent apri = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new NotificationCompat.Builder(c, CANALE)
                .setSmallIcon(R.drawable.ic_notifica)
                .setContentTitle("Tempo!")
                .setContentText(nome)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(apri)
                .setAutoCancel(true)
                .setTimeoutAfter(120_000)
                .build();
        n.flags |= Notification.FLAG_INSISTENT;          // continua a suonare finche' non la tocchi (al massimo 2 minuti)
        try { nm.notify(CANALE, id, n); } catch (SecurityException ignored) { /* permesso tolto */ }
    }
}
