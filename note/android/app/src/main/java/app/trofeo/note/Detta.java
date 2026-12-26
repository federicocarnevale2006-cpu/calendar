package app.trofeo.note;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.function.Consumer;

/**
 * Dettatura delle note. Usa SOLO il riconoscimento «sul dispositivo» di Android (da Android 12): se non c'e' non ascolta,
 * cosi' la voce non esce mai dal telefono. Nessuna registrazione viene salvata. Tutto sul thread principale.
 */
final class Detta implements RecognitionListener {
    static final int RICHIESTA = 9;
    private final Activity app;
    private final Consumer<String> stato, sentito;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable avvia = this::avvia;
    private final Runnable chiudiDopo = this::chiudi;
    private SpeechRecognizer r;
    private boolean voluto, finendo;
    private int errori;

    Detta(Activity app, Consumer<String> stato, Consumer<String> sentito) { this.app = app; this.stato = stato; this.sentito = sentito; }

    void ascolta(boolean si) {
        errori = 0;
        if (!si) {                                    // «Fine»: si aspettano le ultime parole, poi si chiude
            if (!voluto) return;
            voluto = false;
            h.removeCallbacks(avvia);
            if (r == null) return;
            finendo = true;
            r.stopListening();
            h.postDelayed(chiudiDopo, 2500);
            return;
        }
        chiudi();
        voluto = true;
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(app)) { voluto = false; stato.accept("manca"); return; }
        if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            app.requestPermissions(new String[] { Manifest.permission.RECORD_AUDIO }, RICHIESTA);
            return;
        }
        stato.accept("ascolto");
        fra(100);
    }

    /** App in secondo piano: microfono chiuso. */
    void ferma() {
        boolean era = voluto;
        voluto = false;
        chiudi();
        if (era) stato.accept("");
    }

    void permesso(boolean ok) {
        if (!voluto) return;
        if (ok) ascolta(true); else stato.accept("permesso");
    }

    void chiudi() {
        h.removeCallbacks(avvia);
        h.removeCallbacks(chiudiDopo);
        finendo = false;
        if (r != null) { r.destroy(); r = null; }
    }

    private void fra(long ms) {
        h.removeCallbacks(avvia);
        h.postDelayed(avvia, ms);
    }

    private void avvia() {
        if (!voluto || Build.VERSION.SDK_INT < 31
                || app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        try {
            if (r == null) {
                r = SpeechRecognizer.createOnDeviceSpeechRecognizer(app);
                r.setRecognitionListener(this);
            }
            r.startListening(richiesta());
        } catch (RuntimeException e) { voluto = false; chiudi(); stato.accept("errore"); }
    }

    private static Intent richiesta() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
    }

    @Override
    public void onResults(Bundle b) {
        errori = 0;
        ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if ((voluto || finendo) && l != null && !l.isEmpty()) sentito.accept(l.get(0));
        if (finendo) chiudi(); else fra(300);
    }

    @Override
    public void onError(int errore) {
        if (finendo) { chiudi(); return; }
        if (!voluto) return;
        if (errore == SpeechRecognizer.ERROR_NO_MATCH || errore == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) { fra(200); return; }
        if (errore == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { voluto = false; stato.accept("permesso"); return; }
        if (errore == 12 || errore == 13) {          // lingua non pronta sul dispositivo: si chiede ad Android di scaricarla
            voluto = false;
            if (Build.VERSION.SDK_INT >= 33 && r != null) r.triggerModelDownload(richiesta());
            stato.accept("lingua");
            return;
        }
        if (++errori > 5) { voluto = false; chiudi(); stato.accept("errore"); return; }
        chiudi();
        fra(1000);
    }

    @Override public void onReadyForSpeech(Bundle b) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float v) {}
    @Override public void onBufferReceived(byte[] b) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle b) {}
    @Override public void onEvent(int tipo, Bundle b) {}
}
