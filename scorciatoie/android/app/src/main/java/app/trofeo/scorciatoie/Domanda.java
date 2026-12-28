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
    static String chiedi(Context c, String testo, String[] scelte, String modo) throws InterruptedException {
        String chiave = UUID.randomUUID().toString();
        Attesa a = new Attesa();
        aperte.put(chiave, a);
        try {
            c.startActivity(new Intent(c, Domanda.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    .putExtra("chiave", chiave).putExtra("testo", testo).putExtra("scelte", scelte).putExtra("modo", modo));
            String r = a.risposta.poll(2, TimeUnit.MINUTES);
            return r == null || r.equals(NIENTE) ? null : r;
        } finally { aperte.remove(chiave); }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        attesa = aperte.get(String.valueOf(getIntent().getStringExtra("chiave")));
        if (attesa == null) { finish(); return; }
        String modo = String.valueOf(getIntent().getStringExtra("modo"));
        if (modo.equals("impronta")) { impronta(); return; }
        if (modo.equals("voce")) { if (b == null) voce(); return; }
        if (modo.equals("appunti")) return;      // si legge quando la finestra ha il fuoco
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

    /** Android lascia leggere gli appunti solo a chi ha la finestra davanti: un attimo, poi si chiude. */
    @Override public void onWindowFocusChanged(boolean fuoco) {
        super.onWindowFocusChanged(fuoco);
        if (!fuoco || attesa == null || !"appunti".equals(getIntent().getStringExtra("modo"))) return;
        android.content.ClipData d = getSystemService(android.content.ClipboardManager.class).getPrimaryClip();
        CharSequence t = d == null || d.getItemCount() == 0 ? null : d.getItemAt(0).getText();
        rispondi(t == null || t.length() == 0 ? NIENTE : t.toString());
    }

    private void impronta() {
        String t = getIntent().getStringExtra("testo");
        new android.hardware.biometrics.BiometricPrompt.Builder(this)
                .setTitle(t == null || t.isEmpty() ? "Confermi?" : t)
                .setNegativeButton("Annulla", getMainExecutor(), (d, w) -> rispondi(NIENTE))
                .build().authenticate(new android.os.CancellationSignal(), getMainExecutor(),
                        new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                            @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r) { rispondi("sì"); }
                            @Override public void onAuthenticationError(int e, CharSequence m) { rispondi(NIENTE); }
                        });
    }

    private void voce() {
        try {
            startActivityForResult(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                    .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true), 1);
        } catch (android.content.ActivityNotFoundException x) { rispondi(NIENTE); }
    }

    @Override protected void onActivityResult(int che, int esito, Intent dati) {
        java.util.ArrayList<String> l = dati == null ? null : dati.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
        rispondi(esito == RESULT_OK && l != null && !l.isEmpty() ? l.get(0) : NIENTE);
    }

    private void rispondi(String r) {
        if (risposto) return;
        risposto = true;
        if (r.length() > 500) r = r.substring(0, 500);
        attesa.risposta.offer(r);
        finish();
    }
}
