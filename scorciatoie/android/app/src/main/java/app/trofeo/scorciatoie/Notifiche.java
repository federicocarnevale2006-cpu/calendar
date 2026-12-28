package app.trofeo.scorciatoie;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Guarda le notifiche solo per le automazioni che lo chiedono. Il testo non viene salvato. */
public final class Notifiche extends NotificationListenerService {
    private static volatile Notifiche viva;
    @Override public void onListenerConnected() { viva = this; }
    @Override public void onListenerDisconnected() { viva = null; }

    /** «sì» / «no» se l'app ha una notifica; "" se l'accesso non è attivo. */
    static String ce(String app) {
        Notifiche n = viva;
        if (n == null || app.isEmpty()) return "";
        for (StatusBarNotification x : n.getActiveNotifications())
            if (x.getPackageName().equals(app) && !x.isOngoing()) return "sì";
        return "no";
    }

    private static StatusBarNotification ultima(String app) throws Exception {
        Notifiche n = viva;
        if (n == null) throw new Exception("manca il permesso: Accesso alle notifiche");
        StatusBarNotification scelta = null;
        for (StatusBarNotification x : n.getActiveNotifications())
            if (x.getPackageName().equals(app) && (x.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) == 0
                    && (scelta == null || x.getPostTime() > scelta.getPostTime())) scelta = x;
        if (scelta == null) throw new Exception("non c'è nessuna notifica di quell'app");
        return scelta;
    }

    /** «App: titolo» di ogni notifica non fissa, al massimo 500 caratteri. */
    static String elenco() throws Exception {
        Notifiche n = viva;
        if (n == null) throw new Exception("manca il permesso: Accesso alle notifiche");
        StringBuilder b = new StringBuilder();
        for (StatusBarNotification x : n.getActiveNotifications()) {
            if (x.getPackageName().equals(n.getPackageName()) || x.isOngoing() || (x.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
            CharSequence titolo = x.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE);
            String app = x.getPackageName();
            try { app = n.getPackageManager().getApplicationLabel(n.getPackageManager().getApplicationInfo(app, 0)).toString(); }
            catch (android.content.pm.PackageManager.NameNotFoundException ignorato) { }
            b.append(app).append(titolo == null ? "" : ": " + titolo).append('\n');
        }
        String s = b.toString().trim();
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    static void posticipa(String app, int minuti) throws Exception {
        Notifiche n = viva;
        if (n == null) throw new Exception("manca il permesso: Accesso alle notifiche");
        if (app.isEmpty()) throw new Exception("scegli l'app");
        for (StatusBarNotification x : n.getActiveNotifications())
            if (x.getPackageName().equals(app) && x.isClearable()) n.snoozeNotification(x.getKey(), minuti * 60_000L);
    }

    static void apri(String app) throws Exception {
        android.app.PendingIntent p = ultima(app).getNotification().contentIntent;
        if (p == null) throw new Exception("quella notifica non si apre");
        p.send();
    }

    static void premi(String app, String pulsante) throws Exception {
        Notification.Action[] a = ultima(app).getNotification().actions;
        if (a != null) for (Notification.Action x : a)
            if (x.title != null && x.title.toString().equalsIgnoreCase(pulsante.trim()) && x.actionIntent != null) { x.actionIntent.send(); return; }
        throw new Exception("la notifica non ha il pulsante «" + pulsante + "»");
    }

    static void rispondi(android.content.Context c, String app, String testo) throws Exception {
        Notification.Action[] a = ultima(app).getNotification().actions;
        if (a != null) for (Notification.Action x : a) {
            android.app.RemoteInput[] campi = x.getRemoteInputs();
            if (campi == null || campi.length == 0 || x.actionIntent == null) continue;
            android.content.Intent i = new android.content.Intent();
            android.os.Bundle b = new android.os.Bundle();
            for (android.app.RemoteInput r : campi) b.putCharSequence(r.getResultKey(), testo);
            android.app.RemoteInput.addResultsToIntent(campi, i, b);
            x.actionIntent.send(c, 0, i);
            return;
        }
        throw new Exception("a quella notifica non si può rispondere");
    }

    @Override public void onNotificationRemoved(StatusBarNotification n) {
        if (n.getPackageName().equals(getPackageName()) || n.isOngoing()) return;
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.quando)
            if (b.tipo.equals("NOTIFICA_TOLTA")) { Motore.manda(this, new Regole.Evento("NOTIFICA_TOLTA", "app", n.getPackageName())); return; }
    }

    /** Toglie le notifiche di un'app (non quelle fisse). False se l'accesso non e' attivo. */
    static boolean togli(String app) {
        Notifiche n = viva;
        if (n == null) return false;
        for (StatusBarNotification x : n.getActiveNotifications())
            if (x.getPackageName().equals(app) && x.isClearable()) n.cancelNotification(x.getKey());
        return true;
    }

    @Override public void onNotificationPosted(StatusBarNotification n) {
        if (n.getPackageName().equals(getPackageName()) || n.isOngoing()
                || (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        boolean serve = false;
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.quando) serve |= b.tipo.equals("NOTIFICA");
        if (!serve) return;
        CharSequence titolo = n.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence testo = n.getNotification().extras.getCharSequence(Notification.EXTRA_TEXT);
        String tutto = (titolo == null ? "" : titolo) + " " + (testo == null ? "" : testo);
        Motore.manda(this, new Regole.Evento("NOTIFICA", "app", n.getPackageName(),
                "testo", tutto.length() > 500 ? tutto.substring(0, 500) : tutto));
    }
}
