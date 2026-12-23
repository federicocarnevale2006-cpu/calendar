package app.trofeo.calendario;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Promemoria «sessione da salvare» (azione REMIND) e pulsante «Non serve» (azione IGNORE). */
public class DiscordReminder extends BroadcastReceiver {
    static final String REMIND = "app.trofeo.calendario.SESSIONE_PROMEMORIA", IGNORE = "app.trofeo.calendario.SESSIONE_IGNORA";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        int id = intent.getIntExtra("id", -1);
        if (id < 0) return;
        if (IGNORE.equals(intent.getAction())) DiscordSessions.done(ctx, id);
        else if (REMIND.equals(intent.getAction())) DiscordSessions.remind(ctx, id);
    }
}
