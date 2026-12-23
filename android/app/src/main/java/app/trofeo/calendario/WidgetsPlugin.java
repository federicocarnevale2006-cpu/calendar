package app.trofeo.calendario;

import android.content.Context;
import android.content.SharedPreferences;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import org.json.JSONArray;
import org.json.JSONObject;

/** Dall'app ai widget: eventi, festivita', chiave di lettura e primo giorno della settimana. */
@CapacitorPlugin(name = "CalWidgets")
public class WidgetsPlugin extends Plugin {
    @PluginMethod
    public void setData(PluginCall call) {
        final Context ctx = getContext().getApplicationContext();
        SharedPreferences.Editor e = CalWidgets.prefs(ctx).edit();
        if (call.hasOption("events")) {
            e.putString("events", call.getString("events", "[]"));
            e.putLong("fetched", System.currentTimeMillis());
        }
        if (call.hasOption("holidays")) e.putString("holidays", call.getString("holidays", "{}"));
        if (call.hasOption("key")) e.putString("key", call.getString("key", ""));
        if (call.hasOption("url")) e.putString("url", call.getString("url", ""));
        if (call.hasOption("anon")) e.putString("anon", call.getString("anon", ""));
        if (call.hasOption("multi")) e.putString("multi", call.getString("multi", "badge"));
        if (call.hasOption("weekStart")) {
            Integer ws = call.getInt("weekStart", 1);
            e.putInt("weekStart", ws == null ? 1 : ws);
        }
        e.apply();
        CalWidgets.refreshAsync(ctx, null, false);
        call.resolve();
    }

    /** Aggiornamento dell'app: scarica l'APK, controlla l'impronta SHA-256 e apre l'installazione di Android. */
    @PluginMethod
    public void installApk(final PluginCall call) {
        final Context ctx = getContext().getApplicationContext();
        final String url = call.getString("url", ""), sha = call.getString("sha256", "");
        new Thread(() -> {
            try {
                java.io.File f = ApkUpdater.download(ctx, url, sha);
                boolean opened = ApkUpdater.install(ctx, f);
                JSObject o = new JSObject();
                o.put("opened", opened);
                call.resolve(o);
            } catch (Exception e) {
                call.reject(e.getMessage() == null ? "non riuscito" : e.getMessage());
            }
        }, "apk-update").start();
    }

    /** Sessioni da Discord: stato (permesso dato? canale?), scelta del canale, apertura del permesso, prova con un testo. */
    @PluginMethod
    public void discordStatus(PluginCall call) {
        Context ctx = getContext().getApplicationContext();
        JSObject o = new JSObject();
        o.put("access", androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.getPackageName()));
        o.put("channel", DiscordSessions.channelName(ctx));
        o.put("keyword", DiscordSessions.keyword(ctx));
        o.put("enabled", DiscordSessions.enabled(ctx));
        call.resolve(o);
    }

    @PluginMethod
    public void discordConfig(PluginCall call) {
        Context ctx = getContext().getApplicationContext();
        SharedPreferences.Editor e = DiscordSessions.prefs(ctx).edit();
        if (call.hasOption("channel")) {
            String c = call.getString("channel", "");
            e.putString("canale", c == null ? "" : c.trim().substring(0, Math.min(60, c.trim().length())));
        }
        if (call.hasOption("keyword")) {
            String k = call.getString("keyword", "");
            e.putString("parola", k == null || k.trim().isEmpty() ? "sessione" : k.trim().substring(0, Math.min(40, k.trim().length())));
        }
        if (call.hasOption("enabled")) e.putBoolean("attivo", Boolean.TRUE.equals(call.getBoolean("enabled", true)));
        e.apply();
        CalWidgets.refreshAsync(ctx, null, false);                       // il widget «Prossima sessione» usa la parola scelta
        call.resolve();
    }

    @PluginMethod
    public void discordDone(PluginCall call) {
        Integer id = call.getInt("id", -1);
        if (id != null && id >= 0) DiscordSessions.done(getContext().getApplicationContext(), id);
        call.resolve();
    }

    @PluginMethod
    public void discordOpenAccess(PluginCall call) {
        android.content.Intent i = new android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
        i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }

    @PluginMethod
    public void discordTest(PluginCall call) {
        Context ctx = getContext().getApplicationContext();
        boolean shown = DiscordSessions.handle(ctx, call.getString("text", ""), System.currentTimeMillis(), true);
        JSObject o = new JSObject();
        o.put("shown", shown);
        call.resolve(o);
    }

    /** Copia delle modifiche in attesa: le invia Android anche ad app chiusa (vedi CalPush). */
    @PluginMethod
    public void setPending(PluginCall call) {
        final Context ctx = getContext().getApplicationContext();
        JSONArray ops = call.getArray("ops");
        if (ops == null) ops = new JSONArray();
        CalPush.setPending(ctx, ops, call.getString("url", ""), call.getString("anon", ""));
        call.resolve();
    }

    /** Stato dell'invio ad app chiusa (per le Impostazioni). */
    @PluginMethod
    public void pushStatus(PluginCall call) {
        try {
            call.resolve(JSObject.fromJSONObject(CalPush.status(getContext().getApplicationContext())));
        } catch (Exception e) {
            call.resolve(new JSObject());
        }
    }

    /** Cosa e' gia' partito da Android ad app chiusa (l'app lo toglie dalla sua coda). */
    @PluginMethod
    public void takeSent(PluginCall call) {
        final Context ctx = getContext().getApplicationContext();
        JSONObject r = CalPush.takeSent(ctx);
        JSObject out = new JSObject();
        try {
            out.put("sent", r.optJSONObject("sent") != null ? JSObject.fromJSONObject(r.getJSONObject("sent")) : new JSObject());
            out.put("keyBad", r.optBoolean("keyBad", false));
        } catch (Exception ignored) { }
        call.resolve(out);
    }
}
