package app.trofeo.calendario;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.core.app.NotificationCompat;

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
    static boolean enabled(Context c) { return prefs(c).getBoolean("attivo", true); }

    /** true se e' stata mostrata una proposta. test = prova dall'app: ignora il filtro del canale e non conta come «gia' visto». */
    static boolean handle(Context ctx, String text, long when, boolean test) {
        if (text == null || text.trim().isEmpty()) return false;
        if (!test) {
            if (!enabled(ctx)) return false;
            String ch = SessionParser.norm(channelName(ctx)).replace("#", "").trim();
            if (!ch.isEmpty() && !SessionParser.norm(text).contains(ch)) return false;      // un'altra notifica di Discord: non si guarda oltre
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
        Uri.Builder b = new Uri.Builder().scheme("calendario").authority("sessione").appendQueryParameter("t", r.title);
        String line;
        if (r.hasDate()) {
            b.appendQueryParameter("s", String.valueOf(r.start)).appendQueryParameter("e", String.valueOf(r.end));
            line = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.ITALY).format(new Date(r.start)) + " \u00b7 " + r.title;
        } else {
            line = "Non ho capito la data: tocca per scriverla a mano";
        }
        notifyUser(ctx, test ? "Prova: sessione trovata" : "Sessione trovata", line, b.build(), (int) (Math.abs((long) text.hashCode()) % 100000));
        return true;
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
            .setContentIntent(pi).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH);
        try { nm.notify(4000 + id, b.build()); } catch (SecurityException ignored) { /* permesso notifiche negato */ }
    }
}
