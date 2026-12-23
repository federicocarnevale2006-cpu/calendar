package app.trofeo.pasti;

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
 * Comandi a voce in cucina. Usa SOLO il riconoscimento «sul dispositivo» di Android (da Android 12): se non c'e' non
 * ascolta, cosi' la voce non esce mai dal telefono. Ascolta solo mentre la pagina lo chiede e l'app e' davanti; tace
 * mentre il telefono sta leggendo. Tutto sul thread principale.
 */
final class Ascolto implements RecognitionListener {
    static final int RICHIESTA = 8;
    private final Activity app;
    private final Consumer<String> stato, sentito;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable avvia = this::avvia;
    private SpeechRecognizer r;
    private boolean voluto, sospeso, fermo;
    private int errori;

    Ascolto(Activity app, Consumer<String> stato, Consumer<String> sentito) { this.app = app; this.stato = stato; this.sentito = sentito; }

    void ascolta(boolean si) {
        voluto = si;
        errori = 0;
        if (!si) { chiudi(); return; }
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(app)) { stato.accept("manca"); return; }
        if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            app.requestPermissions(new String[] { Manifest.permission.RECORD_AUDIO }, RICHIESTA);
            return;
        }
        stato.accept("ascolto");
        fra(100);
    }

    void permesso(boolean ok) {
        if (!voluto) return;
        if (ok) ascolta(true); else stato.accept("permesso");
    }

    /** Mentre si legge ad alta voce non si ascolta, altrimenti il telefono obbedirebbe a se stesso. */
    void sospendi(boolean si) {
        sospeso = si;
        if (si) { h.removeCallbacks(avvia); if (r != null) r.cancel(); } else if (voluto) fra(400);
    }

    /** App in secondo piano: microfono chiuso; al ritorno riprende se la pagina lo voleva. */
    void pausa(boolean si) {
        fermo = si;
        if (si) chiudi(); else if (voluto) fra(400);
    }

    void chiudi() {
        h.removeCallbacks(avvia);
        if (r != null) { r.destroy(); r = null; }
    }

    private void fra(long ms) {
        h.removeCallbacks(avvia);
        h.postDelayed(avvia, ms);
    }

    private void avvia() {
        if (!voluto || sospeso || fermo || Build.VERSION.SDK_INT < 31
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
        if (voluto && !sospeso && l != null && !l.isEmpty()) sentito.accept(String.join("\n", l));
        fra(300);
    }

    @Override
    public void onError(int errore) {
        if (!voluto || sospeso || fermo) return;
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
