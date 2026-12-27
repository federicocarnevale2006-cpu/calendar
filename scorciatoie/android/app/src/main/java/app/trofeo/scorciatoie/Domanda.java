package app.trofeo.scorciatoie;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** La finestra di domanda di un'automazione. Non richiamabile da altre app. */
public final class Domanda extends Activity {
    private static final class Attesa { final SynchronousQueue<String> risposta = new SynchronousQueue<>(); }
    private static final Map<String, Attesa> aperte = new ConcurrentHashMap<>();
    private static final String NIENTE = "\u0000";
    private Attesa attesa;
    private boolean risposto;

    /**
     * Mostra la domanda e aspetta (al massimo 2 minuti). scelte: null = scrivi un testo.
     * Restituisce null se annulli, chiudi o non rispondi.
     */
    static String chiedi(Context c, String testo, String[] scelte) throws InterruptedException {
        String chiave = UUID.randomUUID().toString();
        Attesa a = new Attesa();
        aperte.put(chiave, a);
        try {
            c.startActivity(new Intent(c, Domanda.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    .putExtra("chiave", chiave).putExtra("testo", testo).putExtra("scelte", scelte));
            String r = a.risposta.poll(2, TimeUnit.MINUTES);
            return r == null || r.equals(NIENTE) ? null : r;
        } finally { aperte.remove(chiave); }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        attesa = aperte.get(String.valueOf(getIntent().getStringExtra("chiave")));
        if (attesa == null) { finish(); return; }
        Stile s = new Stile(this);
        String testo = getIntent().getStringExtra("testo");
        String[] scelte = getIntent().getStringArrayExtra("scelte");
        Foglio f = new Foglio(s, testo == null || testo.isEmpty() ? "Domanda" : testo).alCentro().allaChiusura(() -> rispondi(NIENTE));
        if (scelte == null) {
            EditText e = s.campo("", "", InputType.TYPE_CLASS_TEXT);
            f.aggiungi(e).pulsante("Ok", true, 0, () -> rispondi(e.getText().toString()));
        } else for (String x : scelte) f.voce(null, x, null, false, () -> { rispondi(x); f.chiudi(); });
        f.pulsante("Annulla", false, Stile.TESTO, null).mostra();
    }

    private void rispondi(String r) {
        if (risposto) return;
        risposto = true;
        if (r.length() > 500) r = r.substring(0, 500);
        attesa.risposta.offer(r);
        finish();
    }
}
