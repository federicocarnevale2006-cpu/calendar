package app.trofeo.calendario;

import android.app.Notification;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Legge SOLO le notifiche di Discord (com.discord). Ogni altra notifica viene scartata alla prima riga, senza guardarne il contenuto.
 * Il permesso lo da' (e lo toglie) l'utente in Android: Impostazioni > Accesso alle notifiche.
 */
public class DiscordListener extends NotificationListenerService {
    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !"com.discord".equals(sbn.getPackageName())) return;
        try {
            Notification n = sbn.getNotification();
            if (n == null || n.extras == null) return;
            Bundle x = n.extras;
            StringBuilder sb = new StringBuilder();
            add(sb, x.getCharSequence(Notification.EXTRA_TITLE));
            add(sb, x.getCharSequence(Notification.EXTRA_SUB_TEXT));
            add(sb, x.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
            add(sb, x.getCharSequence(Notification.EXTRA_TEXT));
            add(sb, x.getCharSequence(Notification.EXTRA_BIG_TEXT));
            CharSequence[] lines = x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null) for (CharSequence l : lines) add(sb, l);
            Parcelable[] msgs = x.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (msgs != null) for (Parcelable m : msgs) if (m instanceof Bundle) add(sb, ((Bundle) m).getCharSequence("text"));
            DiscordSessions.handle(getApplicationContext(), sb.toString(), sbn.getPostTime(), false);
        } catch (Exception ignored) { /* una notifica strana non deve mai rompere nulla */ }
    }

    private static void add(StringBuilder sb, CharSequence c) {
        if (c != null && c.length() > 0) sb.append(c).append('\n');
    }
}
