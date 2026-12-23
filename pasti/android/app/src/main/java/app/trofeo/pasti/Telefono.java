package app.trofeo.pasti;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;

import androidx.core.app.NotificationManagerCompat;

/** Quello che le pagine (solo quelle dentro l'APK) possono chiedere al telefono. */
public final class Telefono {
    static final int RICHIESTA = 7;
    private final Activity app;

    Telefono(Activity app) { this.app = app; }

    /** Apre il menu «Condividi» di Android: scegli tu a chi mandare il testo, l'app non manda niente da sola. */
    @JavascriptInterface
    public void condividi(String testo) {
        if (testo == null || testo.isEmpty() || testo.length() > 8000) return;
        app.runOnUiThread(() -> app.startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo), "Condividi la spesa")));
    }

    /** Modalita' cucina: lo schermo resta acceso finche' non si esce. */
    @JavascriptInterface
    public void schermoAcceso(boolean si) {
        app.runOnUiThread(() -> {
            if (si) app.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
    }

    @JavascriptInterface
    public void promemoria(String elenco) { Promemoria.salva(app.getApplicationContext(), elenco); }

    @JavascriptInterface
    public boolean notificheOk() { return NotificationManagerCompat.from(app).areNotificationsEnabled(); }

    @JavascriptInterface
    public void chiediNotifiche() {
        if (Build.VERSION.SDK_INT >= 33) app.runOnUiThread(() -> app.requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, RICHIESTA));
    }
}
