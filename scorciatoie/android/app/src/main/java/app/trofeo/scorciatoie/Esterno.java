package app.trofeo.scorciatoie;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Riceve un comando da un'altra app del telefono. Esposto per forza: senza il codice giusto (a caso,
 * diverso per ogni automazione) non succede niente.
 */
public final class Esterno extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String codice, testo;
        try { codice = i.getStringExtra("codice"); testo = i.getStringExtra("testo"); }
        catch (RuntimeException e) { return; }      // extra costruiti male
        if (codice == null || !codice.matches("[0-9a-f]{24}")) return;
        if (testo == null) testo = "";
        for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando)
            if (b.tipo.equals("INTENT_RICEVUTO") && b.s("codice").equals(codice)) {
                Motore.manda(c, new Regole.Evento("INTENT_RICEVUTO", "codice", codice, "testo", testo.length() > 500 ? testo.substring(0, 500) : testo));
                return;
            }
    }
}
