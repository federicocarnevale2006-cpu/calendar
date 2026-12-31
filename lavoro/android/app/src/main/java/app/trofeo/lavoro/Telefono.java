package app.trofeo.lavoro;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.pm.ActivityInfo;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Quello che le pagine (solo quelle dentro l'APK) possono chiedere al telefono. */
public final class Telefono {
    static final int SCEGLI = 8;
    private static final int MAX_B64 = 6 * 1024 * 1024;
    private final MainActivity app;
    private volatile Uri ultimo;                    // l'ultimo PDF salvato, per «Apri»
    Telefono(MainActivity app) { this.app = app; }

    /** Apre la scelta di un file: l'app legge solo il PDF che tocchi. */
    @JavascriptInterface
    public void scegliPdf(String tipo) {
        if (!Regole.tipoValido(tipo)) return;
        app.runOnUiThread(() -> app.scegli(tipo));
    }

    private static byte[] dati(String nome, String b64) {
        if (!Regole.nomeValido(nome) || b64 == null || b64.length() > MAX_B64) throw new IllegalArgumentException();
        return Base64.decode(b64, Base64.DEFAULT);
    }

    private static String tipoFile(String nome) { return nome.endsWith(".pdf") ? "application/pdf" : "application/octet-stream"; }

    /** Salva in Download. */
    @JavascriptInterface
    public void salva(String nome, String b64) {
        boolean ok = false;
        try {
            byte[] d = dati(nome, b64);
            ContentResolver cr = app.getContentResolver();
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
            v.put(MediaStore.MediaColumns.MIME_TYPE, tipoFile(nome));
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri u = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (u != null) try (OutputStream out = cr.openOutputStream(u)) { out.write(d); ok = true; if (nome.endsWith(".pdf")) ultimo = u; }
        } catch (Exception e) { ok = false; }
        app.pagina("window.__salvato&&window.__salvato(" + ok + ")");
    }

    /** Apre l'ultimo PDF salvato con il lettore del telefono (solo quello, in sola lettura). */
    @JavascriptInterface
    public void apri() {
        Uri u = ultimo;
        if (u == null) return;
        app.runOnUiThread(() -> {
            try {
                app.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(app, "Nessuna app per aprire i PDF: lo trovi in Download", Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Menu «Condividi» di Android: scegli tu a chi mandarlo. */
    @JavascriptInterface
    public void condividi(String nome, String b64) {
        try {
            byte[] d = dati(nome, b64);
            File dir = new File(app.getCacheDir(), "pdf");
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            File[] vecchi = dir.listFiles();                                  // resta solo l'ultimo
            if (vecchi != null) for (File f : vecchi) f.delete();
            File f = new File(dir, nome);
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(d); }
            Uri u = FileProvider.getUriForFile(app, app.getPackageName() + ".aggiornamento", f);
            Intent i = new Intent(Intent.ACTION_SEND).setType(tipoFile(nome)).putExtra(Intent.EXTRA_STREAM, u)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            app.runOnUiThread(() -> app.startActivity(Intent.createChooser(i, nome.endsWith(".pdf") ? "Manda il rapportino" : "Manda la copia")));
        } catch (Exception e) { app.pagina("window.__salvato&&window.__salvato(false)"); }
    }

    @JavascriptInterface
    public void promemoria(boolean si) { Promemoria.imposta(app.getApplicationContext(), si); }

    /** Quando chiedere l'orario del giorno: arrivano solo numeri. */
    @JavascriptInterface
    public void avvisi(String voci, boolean mostraOre) { Promemoria.giornate(app.getApplicationContext(), voci, mostraOre); }

    /** Le conferme date dal tasto della notifica (e le dimentica). */
    @JavascriptInterface
    public String confermati() { return Promemoria.presi(app.getApplicationContext()); }

    /** La notifica di prova, tra un minuto, con la sveglia vera. */
    @JavascriptInterface
    public void prova() {
        Promemoria.prova(app.getApplicationContext());
    }

    @JavascriptInterface
    public String statoAvvisi() { return Promemoria.stato(app.getApplicationContext()); }

    /** La pagina di Android di questa sola app, per batteria e notifiche: decide l'utente. */
    @JavascriptInterface
    public void impostazioniApp() {
        app.runOnUiThread(() -> app.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.getPackageName(), null))));
    }

    /** Schermo di lato mentre si firma, poi torna libero. L'app non riparte (configChanges nel manifest). */
    @JavascriptInterface
    public void orizzontale(boolean si) {
        app.runOnUiThread(() -> app.setRequestedOrientation(si ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED));
    }

    @JavascriptInterface
    public boolean notificheOk() { return NotificationManagerCompat.from(app).areNotificationsEnabled(); }

    @JavascriptInterface
    public void chiediNotifiche() {
        if (Build.VERSION.SDK_INT >= 33) app.runOnUiThread(() -> app.requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 7));
    }

    /** Le barre di Android dello stesso colore dell'app. */
    @JavascriptInterface
    public void tema(boolean scuro) {
        app.runOnUiThread(() -> {
            Window w = app.getWindow();
            int sfondo = scuro ? 0xFF0B0D1A : 0xFFF2F5FB;
            w.setBackgroundDrawable(new ColorDrawable(sfondo));
            w.setStatusBarColor(scuro ? 0xFF2B3150 : sfondo);
            w.setNavigationBarColor(sfondo);
            WindowInsetsControllerCompat barre = WindowCompat.getInsetsController(w, w.getDecorView());
            barre.setAppearanceLightStatusBars(!scuro);
            barre.setAppearanceLightNavigationBars(!scuro);
        });
    }
}
