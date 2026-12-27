package app.trofeo.scorciatoie;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

/** «Condividi» o selezione di un testo: passa il testo alle automazioni e si chiude. */
public final class TestoCondiviso extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (t == null) t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        boolean c = false;
        boolean link = t != null && t.length() <= 4000 && t.toString().matches("(?s).*https?://\\S+.*");
        boolean usaLink = false;
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco q : a.quando) usaLink |= q.tipo.equals("LINK_CONDIVISO");
        if (link && usaLink) Motore.manda(this, new Regole.Evento("LINK_CONDIVISO", "testo", t.toString()));
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco q : a.quando) c |= q.tipo.equals("TESTO");
        if (link && usaLink && !c) { finish(); return; }
        if (!c) Toast.makeText(this, "Nessuna automazione usa il testo: aggiungi «Salva testo»", Toast.LENGTH_LONG).show();
        else if (t != null && t.length() <= 100_000) Motore.manda(this, new Regole.Evento("TESTO", "testo", t.toString()));
        else Toast.makeText(this, "Testo troppo lungo", Toast.LENGTH_LONG).show();
        finish();
    }
}
