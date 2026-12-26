package app.trofeo.note;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Window;
import android.webkit.JavascriptInterface;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.OutputStream;

/** Quello che le pagine (solo quelle dentro l'APK) possono chiedere al telefono. */
public final class Telefono {
    static final int SCEGLI = 8;
    private static final int MAX_NOTE = 8 * 1024 * 1024, MAX_COPIA_B64 = 56 * 1024 * 1024, MAX_FOTO_B64 = 3 * 1024 * 1024;
    private static final String CALENDARIO = "app.trofeo.calendario";
    private static final long CALENDARIO_MINIMO = 63;             // la prima versione che capisce le Note
    private final MainActivity app;
    Telefono(MainActivity app) { this.app = app; }

    @JavascriptInterface
    public String leggi() { return Archivio.leggiNote(app); }

    @JavascriptInterface
    public boolean scrivi(String json) { return json != null && json.length() <= MAX_NOTE && Archivio.scriviNote(app, json); }

    @JavascriptInterface
    public void scegliFoto() { app.runOnUiThread(() -> app.scegli("foto")); }

    @JavascriptInterface
    public void scattaFoto() { app.runOnUiThread(() -> app.scegli("scatto")); }

    @JavascriptInterface
    public void togliFoto(String id) { Archivio.togliFoto(app, id); }

    @JavascriptInterface
    public String fotoB64(String id) {
        try { return Base64.encodeToString(Archivio.leggiFoto(app, id), Base64.NO_WRAP); } catch (Exception e) { return ""; }
    }

    /** Solo per il ripristino di una copia: deve essere un JPEG e non sovrascrive una foto che c'e' gia'. */
    @JavascriptInterface
    public boolean mettiFoto(String id, String b64) {
        if (!Regole.idValido(id) || b64 == null || b64.length() > MAX_FOTO_B64) return false;
        try {
            byte[] d = Base64.decode(b64, Base64.DEFAULT);
            if (d.length < 4 || (d[0] & 255) != 0xFF || (d[1] & 255) != 0xD8) return false;
            try { Archivio.leggiFoto(app, id); return true; } catch (Exception manca) { Archivio.scriviFoto(app, id, d); return true; }
        } catch (Exception e) { return false; }
    }

    /** La copia (gia' cifrata con la tua password) va in Download. */
    @JavascriptInterface
    public void salvaCopia(String nome, String b64) {
        boolean ok = false;
        try {
            if (Regole.nomeCopia(nome) && b64 != null && b64.length() <= MAX_COPIA_B64) {
                byte[] d = Base64.decode(b64, Base64.DEFAULT);
                ContentResolver cr = app.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri u = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (u != null) try (OutputStream out = cr.openOutputStream(u)) { out.write(d); ok = true; }
            }
        } catch (Exception | OutOfMemoryError e) { ok = false; }
        app.pagina("window.__salvato&&window.__salvato(" + ok + ")");
    }

    @JavascriptInterface
    public void scegliCopia() { app.runOnUiThread(() -> app.scegli("copia")); }

    /** Apre il nuovo evento nel Calendario, gia' compilato: lo salvi tu di la'. */
    @JavascriptInterface
    public boolean calendario(String titolo, String giorno, String ora) {
        String link = Regole.linkCalendario(titolo, giorno, ora);
        if (link == null) return false;
        try {
            if (app.getPackageManager().getPackageInfo(CALENDARIO, 0).getLongVersionCode() < CALENDARIO_MINIMO) return false;
        } catch (PackageManager.NameNotFoundException e) { return false; }
        app.runOnUiThread(() -> {
            try {
                app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)).setClassName(CALENDARIO, CALENDARIO + ".MainActivity"));
            } catch (Exception e) { android.widget.Toast.makeText(app, "Non riesco ad aprire il Calendario: aggiornalo", android.widget.Toast.LENGTH_LONG).show(); }
        });
        return true;
    }

    /** Apre un link della nota nel browser del telefono: solo quando lo tocchi. */
    @JavascriptInterface
    public void apri(String url) {
        if (!Regole.linkValido(url)) return;
        app.runOnUiThread(() -> {
            try { app.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)); }
            catch (Exception e) { android.widget.Toast.makeText(app, "Non trovo un'app per aprire il link", android.widget.Toast.LENGTH_LONG).show(); }
        });
    }

    /** Menu «Condividi» di Android: scegli tu a chi mandarlo. */
    @JavascriptInterface
    public void condividi(String testo) {
        if (testo == null || testo.isEmpty() || testo.length() > 200_000) return;
        app.runOnUiThread(() -> app.startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo), "Condividi la nota")));
    }

    @JavascriptInterface
    public void detta(boolean si) { app.runOnUiThread(() -> app.detta(si)); }

    @JavascriptInterface
    public void promemoria(String json) { Promemoria.imposta(app.getApplicationContext(), json); }

    @JavascriptInterface
    public String daAprire() { return app.daAprire(); }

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
            int sfondo = scuro ? 0xFF18191E : 0xFFFFFFFF;
            w.setBackgroundDrawable(new ColorDrawable(sfondo));
            w.setStatusBarColor(sfondo);
            w.setNavigationBarColor(sfondo);
            WindowInsetsControllerCompat barre = WindowCompat.getInsetsController(w, w.getDecorView());
            barre.setAppearanceLightStatusBars(!scuro);
            barre.setAppearanceLightNavigationBars(!scuro);
        });
    }
}
