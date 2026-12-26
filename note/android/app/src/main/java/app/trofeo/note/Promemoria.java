package app.trofeo.note;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Base64;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/** I promemoria: una sveglia sul telefono per il prossimo. L'elenco e' cifrato; a schermo bloccato non si legge il titolo. */
public final class Promemoria extends BroadcastReceiver {
    private static final String AVVISA = "app.trofeo.note.AVVISA", CANALE = "promemoria";

    static synchronized void imposta(Context c, String json) {
        if (json == null || json.length() > 200_000) return;
        controlla(c);                                  // prima quelli gia' scaduti dell'elenco vecchio
        try {
            prefs(c).edit().putString("elenco", Base64.encodeToString(Archivio.cifra(json.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP)).apply();
        } catch (Exception e) { return; }
        programma(c);
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(CANALE, Context.MODE_PRIVATE); }

    private static JSONArray elenco(Context c) {
        try {
            String s = prefs(c).getString("elenco", "");
            return s.isEmpty() ? new JSONArray() : new JSONArray(new String(Archivio.decifra(Base64.decode(s, Base64.NO_WRAP)), StandardCharsets.UTF_8));
        } catch (Exception e) { return new JSONArray(); }
    }

    private static void controlla(Context c) {
        JSONArray l = elenco(c);
        long adesso = System.currentTimeMillis(), ultimo = prefs(c).getLong("ultimo", 0);
        for (int i = 0; i < l.length(); i++) {
            JSONObject o = l.optJSONObject(i);
            if (o != null && Regole.idValido(o.optString("id")) && Regole.daAvvisare(o.optLong("quando"), ultimo, adesso))
                mostra(c, o.optString("id"), o.optString("titolo", "Nota"));
        }
        prefs(c).edit().putLong("ultimo", adesso).apply();
    }

    private static void programma(Context c) {
        JSONArray l = elenco(c);
        long[] q = new long[l.length()];
        for (int i = 0; i < q.length; i++) { JSONObject o = l.optJSONObject(i); q[i] = o == null ? 0 : o.optLong("quando"); }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Promemoria.class).setAction(AVVISA),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        long prossimo = Regole.prossimo(q, System.currentTimeMillis());
        if (prossimo == 0) return;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, prossimo, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, prossimo, p);
    }

    private static void mostra(Context c, String id, String titolo) {
        if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CANALE, "Promemoria", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent tocco = PendingIntent.getActivity(c, id.hashCode(), new Intent(c, MainActivity.class).putExtra("nota", id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder nascosta = new NotificationCompat.Builder(c, CANALE).setSmallIcon(R.drawable.ic_notifica).setContentTitle("Promemoria");
        try {
            NotificationManagerCompat.from(c).notify(id.hashCode(), new NotificationCompat.Builder(c, CANALE)
                    .setSmallIcon(R.drawable.ic_notifica).setContentTitle(titolo).setContentText("Promemoria").setContentIntent(tocco)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(nascosta.build()).setAutoCancel(true).build());
        } catch (SecurityException ignored) { /* permesso tolto */ }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (!AVVISA.equals(a) && !Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        controlla(c);
        programma(c);
    }
}
