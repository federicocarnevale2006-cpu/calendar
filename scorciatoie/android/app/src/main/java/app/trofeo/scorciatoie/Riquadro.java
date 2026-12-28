package app.trofeo.scorciatoie;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/** Il widget sulla schermata home: un pulsante con il nome dell'automazione. */
public final class Riquadro extends AppWidgetProvider {
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("widget", Context.MODE_PRIVATE); }

    /** Chiede al telefono di aggiungere il widget; quando è aggiunto lo collega all'automazione. */
    static boolean aggiungi(Context c, Automazione a) {
        AppWidgetManager m = c.getSystemService(AppWidgetManager.class);
        if (!m.isRequestPinAppWidgetSupported()) return false;
        Intent i = new Intent(c, Fissato.class).putExtra("id", a.id);
        // mutabile perché il sistema ci scrive il numero del widget; l'intento è esplicito e la classe non è esposta
        PendingIntent fatto = PendingIntent.getBroadcast(c, a.id.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
        return m.requestPinAppWidget(new ComponentName(c, Riquadro.class), null, fatto);
    }

    public static final class Fissato extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int w = i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
            String id = i.getStringExtra("id");
            if (w == 0 || id == null) return;
            p(c).edit().putString("w" + w, id).apply();
            disegna(c, AppWidgetManager.getInstance(c), w);
        }
    }

    /** Scritta scelta da un'automazione per i widget di un'altra. */
    static void scritta(Context c, String automazione, String testo) throws Exception {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        p(c).edit().putString("t" + automazione, testo.length() > 40 ? testo.substring(0, 40) : testo).apply();
        boolean trovato = false;
        for (int w : m.getAppWidgetIds(new android.content.ComponentName(c, Riquadro.class)))
            if (automazione.equals(p(c).getString("w" + w, ""))) { disegna(c, m, w); trovato = true; }
        if (!trovato) throw new Exception("quell'automazione non ha un widget sulla home");
    }

    private static void disegna(Context c, AppWidgetManager m, int w) {
        String id = p(c).getString("w" + w, "");
        Automazione a = id.isEmpty() ? null : App.trova(c, id, null);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.riquadro);
        String scritta = p(c).getString("t" + id, "");
        v.setTextViewText(R.id.nome, !scritta.isEmpty() ? scritta : a == null ? "Scorciatoie" : a.nome.isEmpty() ? "Scorciatoia" : a.nome);
        PendingIntent tocco = a == null
                ? PendingIntent.getActivity(c, w, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)
                : PendingIntent.getForegroundService(c, w, new Intent(c, Motore.class).setAction(Motore.EVENTO)
                        .putExtra("tipo", "WIDGET").putExtra("d_id", a.id), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.riquadro, tocco);
        m.updateAppWidget(w, v);
    }

    static void aggiorna(Context c) {
        AppWidgetManager m = c.getSystemService(AppWidgetManager.class);
        for (int w : m.getAppWidgetIds(new ComponentName(c, Riquadro.class))) disegna(c, m, w);
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] quali) { for (int w : quali) disegna(c, m, w); }

    @Override public void onDeleted(Context c, int[] quali) {
        SharedPreferences.Editor e = p(c).edit();
        for (int w : quali) e.remove("w" + w);
        e.apply();
    }
}
