package app.trofeo.pasti;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.WindowManager;
import android.view.Window;
import android.webkit.JavascriptInterface;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/** Quello che le pagine (solo quelle dentro l'APK) possono chiedere al telefono. */
public final class Telefono {
    static final int RICHIESTA = 7;
    private final Activity app;

    private final Voce voce;
    private final Ascolto ascolto;

    Telefono(Activity app, Voce voce, Ascolto ascolto) { this.app = app; this.voce = voce; this.ascolto = ascolto; }

    /** Comandi a voce in cucina: nell'edizione «Ricette» non esistono. */
    @JavascriptInterface
    public void ascolta(boolean si) {
        if (!app.getResources().getBoolean(R.bool.solo_ricette)) app.runOnUiThread(() -> ascolto.ascolta(si));
    }

    /** Le barre di Android dello stesso colore dell'app (chiaro o nero). */
    @JavascriptInterface
    public void tema(boolean scuro) {
        app.runOnUiThread(() -> {
            Window w = app.getWindow();
            int sfondo = scuro ? 0xFF000000 : 0xFFF3F8F2;
            w.setBackgroundDrawable(new ColorDrawable(sfondo));
            w.setStatusBarColor(sfondo);
            w.setNavigationBarColor(sfondo);
            WindowInsetsControllerCompat barre = WindowCompat.getInsetsController(w, w.getDecorView());
            barre.setAppearanceLightStatusBars(!scuro);
            barre.setAppearanceLightNavigationBars(!scuro);
        });
    }

    @JavascriptInterface
    public void timer(int id, double fine, String nome) { TimerCucina.programma(app.getApplicationContext(), id, (long) fine, nome); }

    @JavascriptInterface
    public void annullaTimer(int id) { if (id > 0) TimerCucina.annulla(app.getApplicationContext(), id); }

    @JavascriptInterface
    public void leggi(String testo) {
        if (testo == null || testo.isEmpty() || testo.length() > 3000) return;
        app.runOnUiThread(() -> voce.leggi(testo));
    }

    @JavascriptInterface
    public void taci() { app.runOnUiThread(voce::taci); }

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
