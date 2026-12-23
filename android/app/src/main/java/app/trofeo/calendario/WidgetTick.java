package app.trofeo.calendario;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Sveglia di mezzanotte (e riavvio del telefono): i widget passano al giorno nuovo. */
public class WidgetTick extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && "android.intent.action.BOOT_COMPLETED".equals(intent.getAction())) DiscordSessions.rescheduleAll(context);
        CalWidgets.refreshAsync(context, goAsync(), true);
    }
}
