package app.trofeo.calendario;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Aggiornamento dell'app dentro l'app: scarica l'APK, ne controlla l'impronta SHA-256 (pubblicata dalla compilazione) e solo
 * se coincide apre l'installazione di Android. Android rifiuta comunque un APK non firmato con la stessa chiave dell'app.
 */
final class ApkUpdater {
    private ApkUpdater() { }

    static final long MAX_BYTES = 80L * 1024 * 1024;

    /** Solo indirizzi https di GitHub (il file vero e' sempre quello pubblicato dal progetto). */
    static boolean allowedUrl(String u) {
        try {
            URL x = new URL(u);
            String h = x.getHost().toLowerCase(Locale.ROOT);
            return x.getProtocol().equals("https") && x.getUserInfo() == null
                && (h.equals("raw.githubusercontent.com") || h.equals("github.com") || h.endsWith(".githubusercontent.com"));
        } catch (Exception e) { return false; }
    }

    static boolean validSha(String s) { return s != null && s.matches("[0-9a-fA-F]{64}"); }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    /** Scarica in cache e verifica. Restituisce il file, oppure lancia un errore con un messaggio semplice. */
    static File download(Context ctx, String url, String sha) throws Exception {
        if (!allowedUrl(url)) throw new Exception("indirizzo non consentito");
        if (!validSha(sha)) throw new Exception("manca l'impronta di controllo");
        File dir = new File(ctx.getCacheDir(), "update");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("cartella non creata");
        File tmp = new File(dir, "Calendario.apk.tmp"), out = new File(dir, "Calendario.apk");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000); c.setInstanceFollowRedirects(true);
        try {
            if (c.getResponseCode() != 200) throw new Exception("scaricamento non riuscito (" + c.getResponseCode() + ")");
            if (!allowedUrl(c.getURL().toString())) throw new Exception("reindirizzamento non consentito");
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream in = c.getInputStream(); FileOutputStream fo = new FileOutputStream(tmp)) {
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_BYTES) throw new Exception("file troppo grande");
                    md.update(buf, 0, n); fo.write(buf, 0, n);
                }
            }
            if (!hex(md.digest()).equalsIgnoreCase(sha)) { tmp.delete(); throw new Exception("il file scaricato non corrisponde: NON installato"); }
        } finally { c.disconnect(); }
        if (out.exists()) out.delete();
        if (!tmp.renameTo(out)) throw new Exception("file non salvato");
        return out;
    }

    /** true = installazione aperta; false = serve prima il permesso «installa app sconosciute» (si apre la schermata giusta). */
    static boolean install(Context ctx, File apk) {
        if (android.os.Build.VERSION.SDK_INT >= 26 && !ctx.getPackageManager().canRequestPackageInstalls()) {
            Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.getPackageName()));
            s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(s);
            return false;
        }
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", apk);
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
        return true;
    }
}
