package app.trofeo.pasti;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Legge il passo ad alta voce con la sintesi del telefono. Usa SOLO voci italiane installate che non richiedono la rete:
 * se non ce n'e' nessuna non legge, cosi' il testo non esce mai dal telefono.
 */
final class Voce {
    private final Context c;
    private final Consumer<Boolean> esito;
    private TextToSpeech tts;
    private boolean pronta;
    private String inAttesa;

    Voce(Context c, Consumer<Boolean> esito) { this.c = c.getApplicationContext(); this.esito = esito; }

    /** Solo dal thread principale. */
    void leggi(String testo) {
        inAttesa = testo;
        if (tts == null) {
            tts = new TextToSpeech(c, stato -> {
                pronta = stato == TextToSpeech.SUCCESS;
                if (pronta) parla(); else { esito.accept(false); chiudi(); }
            });
        } else if (pronta) parla();
    }

    private void parla() {
        if (tts == null || inAttesa == null) return;
        Voice scelta = null;
        try {
            if (tts.getVoices() != null) for (Voice v : tts.getVoices()) {
                if (!Locale.ITALIAN.getLanguage().equals(v.getLocale().getLanguage()) || v.isNetworkConnectionRequired()
                        || v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                if (scelta == null || v.getQuality() > scelta.getQuality()) scelta = v;
            }
        } catch (RuntimeException ignored) { /* motore vocale difettoso: niente lettura */ }
        boolean ok = scelta != null && tts.setVoice(scelta) == TextToSpeech.SUCCESS;
        esito.accept(ok);
        if (ok) tts.speak(inAttesa, TextToSpeech.QUEUE_FLUSH, null, "passo");
        inAttesa = null;
    }

    void taci() {
        inAttesa = null;
        if (tts != null) tts.stop();
    }

    void chiudi() {
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        pronta = false;
    }
}
