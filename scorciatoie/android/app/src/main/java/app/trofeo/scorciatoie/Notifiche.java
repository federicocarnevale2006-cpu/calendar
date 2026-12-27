package app.trofeo.scorciatoie;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Guarda le notifiche solo per le automazioni che lo chiedono. Il testo non viene salvato. */
public final class Notifiche extends NotificationListenerService {
    private static volatile Notifiche viva;
    @Override public void onListenerConnected() { viva = this; }
    @Override public void onListenerDisconnected() { viva = null; }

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
