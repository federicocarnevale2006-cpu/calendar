package app.trofeo.calendario;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.core.app.NotificationCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Annunci di sessione da Discord, TUTTO sul telefono: si guarda solo la notifica di Discord del canale scelto, se ne ricava
 * data e titolo (SessionParser) e si propone una notifica «Aggiungi al calendario». Niente esce dal telefono e il testo letto
 * non si salva (resta solo un'impronta per non proporre due volte lo stesso annuncio).
 */
final class DiscordSessions {
    private DiscordSessions() { }

    static final String PREFS = "discord_sessioni", CHANNEL = "sessioni";
    static final String DEFAULT_CHANNEL = "annunci-sessione";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    static String channelName(Context c) { return prefs(c).getString("canale", DEFAULT_CHANNEL); }
    /** Parola che identifica le sessioni nel titolo (per il widget «Prossima sessione»). */
    static String keyword(Context c) { return prefs(c).getString("parola", "sessione"); }
    static boolean enabled(Context c) { return prefs(c).getBoolean("attivo", true); }

    /** true se e' stata mostrata una proposta. test = prova dall'app: ignora il filtro del canale e non conta come «gia' visto». */
    static boolean handle(Context ctx, String text, long when, boolean test) {
        if (text == null || text.trim().isEmpty()) return false;
        if (!test) {
            if (!enabled(ctx)) return false;
            String ch = SessionParser.key(channelName(ctx));
            if (!ch.isEmpty() && !SessionParser.key(text).contains(ch)) return false;      // un'altra notifica di Discord: non si guarda oltre
            String key = Integer.toHexString(text.hashCode()) + "-" + text.length();
            SharedPreferences p = prefs(ctx);
            String seen = p.getString("visti", "");
            if (("," + seen + ",").contains("," + key + ",")) return false;
            String[] parts = (seen.isEmpty() ? key : seen + "," + key).split(",");
            StringBuilder sb = new StringBuilder();
            for (int i = Math.max(0, parts.length - 30); i < parts.length; i++) sb.append(sb.length() > 0 ? "," : "").append(parts[i]);
            p.edit().putString("visti", sb.toString()).apply();
        }
        SessionParser.Result r = SessionParser.parse(text, when);
        int id = (int) (Math.abs((long) text.hashCode()) % 100000);
        Uri.Builder b = new Uri.Builder().scheme("calendario").authority("sessione").appendQueryParameter("t", r.title).appendQueryParameter("p", String.valueOf(id));
        String line;
        if (r.hasDate()) {
            b.appendQueryParameter("s", String.valueOf(r.start)).appendQueryParameter("e", String.valueOf(r.end));
            line = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.ITALY).format(new Date(r.start)) + " \u00b7 " + r.title;
        } else {
            line = "Non ho capito la data: tocca per scriverla a mano";
        }
        Uri uri = b.build();
        notifyUser(ctx, test ? "Prova: sessione trovata" : "Sessione trovata", line, uri, id);
        addPending(ctx, id, uri.toString(), line, r.hasDate() ? r.start : -1, test ? System.currentTimeMillis() + 60000 : SessionReminders.next(System.currentTimeMillis(), 0));
        return true;
    }

    // ---- «da confermare»: se non salvi la sessione, la notifica si ripete (max 3 volte, mai di notte) ----------------------------
    private static JSONArray pending(Context c) {
        try { return new JSONArray(prefs(c).getString("pending", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static void savePending(Context c, JSONArray a) { prefs(c).edit().putString("pending", a.toString()).apply(); }

    private static void addPending(Context ctx, int id, String uri, String line, long start, long first) {
        try {
            JSONArray a = pending(ctx), out = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optInt("id", -1) != id) out.put(a.getJSONObject(i));
            out.put(new JSONObject().put("id", id).put("uri", uri).put("line", line).put("start", start).put("t0", System.currentTimeMillis()).put("n", 0));
            savePending(ctx, out);
            schedule(ctx, id, first);
        } catch (Exception ignored) { /* senza promemoria si resta con la prima notifica */ }
    }

    private static void schedule(Context ctx, int id, long at) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, DiscordReminder.class).setAction(DiscordReminder.REMIND).putExtra("id", id);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 5000 + id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi); } catch (Exception ignored) { /* niente sveglia: nessun promemoria */ }
    }

    /** Sessione salvata (o «Non serve»): niente piu' promemoria e notifica tolta. */
    static void done(Context ctx, int id) {
        try {
            JSONArray a = pending(ctx), out = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optInt("id", -1) != id) out.put(a.getJSONObject(i));
            savePending(ctx, out);
        } catch (Exception ignored) { /* niente */ }
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            Intent i = new Intent(ctx, DiscordReminder.class).setAction(DiscordReminder.REMIND).putExtra("id", id);
            am.cancel(PendingIntent.getBroadcast(ctx, 5000 + id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(4000 + id);
    }

    static void remind(Context ctx, int id) {
        try {
            JSONArray a = pending(ctx);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optInt("id", -1) != id) continue;
                int n = o.optInt("n", 0);
                long now = System.currentTimeMillis();
                if (SessionReminders.expired(o.optLong("t0", now), n, now, o.optLong("start", -1))) { done(ctx, id); return; }
                o.put("n", n + 1);
                savePending(ctx, a);
                notifyUser(ctx, "Da salvare: sessione di Discord", o.optString("line", ""), Uri.parse(o.optString("uri", "calendario://sessione")), id);
                schedule(ctx, id, SessionReminders.next(now, n + 1));
                return;
            }
        } catch (Exception ignored) { /* niente */ }
    }

    /** Dopo un riavvio le sveglie vanno riprogrammate. */
    static void rescheduleAll(Context ctx) {
        try {
            JSONArray a = pending(ctx);
            long now = System.currentTimeMillis();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                schedule(ctx, o.getInt("id"), Math.max(now + 60000, SessionReminders.next(now - SessionReminders.NEXT_MS, 1)));
            }
        } catch (Exception ignored) { /* niente */ }
    }

    private static void notifyUser(Context ctx, String title, String text, Uri uri, int id) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Sessioni da Discord", NotificationManager.IMPORTANCE_HIGH));
        }
        PendingIntent pi = CalWidgets.openApp(ctx, uri.toString(), 3000 + id);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cal).setContentTitle(title).setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text + "\nTocca per scegliere il titolo e salvare nel calendario."))
            .setContentIntent(pi).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "Non serve", PendingIntent.getBroadcast(ctx, 6000 + id,
                new Intent(ctx, DiscordReminder.class).setAction(DiscordReminder.IGNORE).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        try { nm.notify(4000 + id, b.build()); } catch (SecurityException ignored) { /* permesso notifiche negato */ }
    }
}
