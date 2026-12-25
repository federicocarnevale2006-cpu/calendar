package app.trofeo.lavoro;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.core.content.FileProvider;
import androidx.core.content.pm.PackageInfoCompat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * L'app si aggiorna da sola: legge il numero dell'ultima versione, scarica l'APK, ne controlla l'impronta SHA-256, il nome
 * dell'app e il numero, poi apre l'installazione di Android (che rifiuta un APK firmato con un'altra chiave).
 * Le pagine possono solo dire «controlla» e «installa»: nessun indirizzo passa da li'.
 */
public final class Aggiornamento {
    private static final long MAX_BYTES = 40L * 1024 * 1024;
    private static final long MAX_ATTESA = 3L * 60 * 1000;              // oltre, si smette e si puo' riprovare
    private final Activity app;
    private final WebView web;
    private final ExecutorService coda = Executors.newSingleThreadExecutor();

    Aggiornamento(Activity app, WebView web) { this.app = app; this.web = web; }

    void chiudi() { coda.shutdown(); }

    /** Dice alle pagine a che punto siamo. `stato` e' sempre una parola scritta qui. */
    private void avvisa(String stato, int build) {
        app.runOnUiThread(() -> web.evaluateJavascript("window.__aggiorna&&window.__aggiorna('" + stato + "'," + build + ")", null));
    }

    private void avanzamento(int percento) {
        app.runOnUiThread(() -> web.evaluateJavascript("window.__scaricato&&window.__scaricato(" + percento + ")", null));
    }

    private long miaVersione() throws Exception {
        return PackageInfoCompat.getLongVersionCode(app.getPackageManager().getPackageInfo(app.getPackageName(), 0));
    }

    @JavascriptInterface
    public void controlla() {
        coda.execute(() -> {
            try {
                Controlli.Versione v = ultima();
                avvisa(v.build > miaVersione() ? "nuova" : "aggiornata", v.build);
            } catch (Exception e) { avvisa("senzarete", 0); }
        });
    }

    @JavascriptInterface
    public void installa() {
        coda.execute(() -> {
            try {
                Controlli.Versione v = ultima();
                if (v.build <= miaVersione()) { avvisa("aggiornata", v.build); return; }
                if (!app.getPackageManager().canRequestPackageInstalls()) {
                    avvisa("permesso", v.build);
                    app.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.getPackageName())));
                    return;
                }
                avvisa("scarico", v.build);
                File apk = scarica(v);
                Uri uri = FileProvider.getUriForFile(app, app.getPackageName() + ".aggiornamento", apk);
                app.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                avvisa("aperto", v.build);
            } catch (SecurityException e) { avvisa("rifiutato", 0); }
            catch (Exception e) { avvisa("errore", 0); }
        });
    }

    private static HttpURLConnection apri(String url) throws Exception {
        if (!Controlli.consentito(url)) throw new SecurityException("indirizzo");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000); c.setUseCaches(false);
        if (c.getResponseCode() != 200) { c.disconnect(); throw new Exception("risposta"); }
        if (!Controlli.consentito(c.getURL().toString())) { c.disconnect(); throw new SecurityException("indirizzo"); }
        return c;
    }

    private static void copia(InputStream in, OutputStream out, MessageDigest md, long max) throws Exception {
        byte[] buf = new byte[65536]; int n; long tot = 0;
        while ((n = in.read(buf)) > 0) {
            if ((tot += n) > max) throw new SecurityException("troppo grande");
            if (md != null) md.update(buf, 0, n);
            out.write(buf, 0, n);
        }
    }

    private static Controlli.Versione ultima() throws Exception {
        HttpURLConnection c = apri(Controlli.VERSIONE_URL);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            copia(in, out, null, 1000);
            Controlli.Versione v = Controlli.leggi(out.toString("UTF-8"));
            if (v == null) throw new Exception("versione non leggibile");
            return v;
        } finally { c.disconnect(); }
    }

    private File scarica(Controlli.Versione v) throws Exception {
        File dir = new File(app.getCacheDir(), "aggiornamento");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new Exception("cartella");
        File apk = new File(dir, "Lavoro.apk");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        HttpURLConnection c = apri(Controlli.apkUrl(v.build));
        try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(apk)) {
            long totale = c.getContentLengthLong(), fatti = 0, inizio = SystemClock.elapsedRealtime();
            byte[] buf = new byte[65536]; int n, detto = -1;
            while ((n = in.read(buf)) > 0) {
                if ((fatti += n) > MAX_BYTES) throw new SecurityException("troppo grande");
                if (SystemClock.elapsedRealtime() - inizio > MAX_ATTESA) throw new Exception("troppo lento");
                md.update(buf, 0, n);
                out.write(buf, 0, n);
                int percento = totale > 0 ? (int) Math.min(100, fatti * 100 / totale) : -1;
                if (percento >= detto + 5 || (percento == 100 && detto < 100)) { detto = percento; avanzamento(percento); }
            }
        } finally { c.disconnect(); }
        PackageInfo p = app.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        if (!Controlli.hex(md).equals(v.sha) || p == null || !app.getPackageName().equals(p.packageName)
                || PackageInfoCompat.getLongVersionCode(p) <= miaVersione()) {
            apk.delete();
            throw new SecurityException("il file non corrisponde");
        }
        return apk;
    }
}
