package app.trofeo.scorciatoie;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.provider.Settings;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.function.BiConsumer;

/**
 * Scarica l'ultima versione da GitHub, controlla impronta SHA-256, nome e numero, poi la passa all'installazione
 * di Android, che rifiuta un APK firmato con un'altra chiave.
 */
final class Aggiornamento {
    private static final long MAX = 40L * 1024 * 1024;
    private final Activity app;
    Aggiornamento(Activity app) { this.app = app; }

    private long miaVersione() throws Exception { return app.getPackageManager().getPackageInfo(app.getPackageName(), 0).getLongVersionCode(); }

    /** esito: "nuova", "aggiornata", "permesso", "errore", "scaricata". */
    void controlla(boolean installa, BiConsumer<String, Integer> esito) {
        new Thread(() -> {
            try {
                Controlli.Versione v = ultima();
                if (v.build <= miaVersione()) { dici(esito, "aggiornata", v.build); return; }
                if (!installa) { dici(esito, "nuova", v.build); return; }
                if (!app.getPackageManager().canRequestPackageInstalls()) {
                    dici(esito, "permesso", v.build);
                    app.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.getPackageName())));
                    return;
                }
                scaricaEInstalla(v);
                dici(esito, "scaricata", v.build);
            } catch (Exception e) { dici(esito, "errore", 0); }
        }).start();
    }

    /** Controllo in sottofondo: se c'è una versione nuova mette un avviso (una volta sola per versione). Non installa nulla. */
    static void avvisa(Context c) {
        new Thread(() -> {
            try {
                Controlli.Versione v = ultima();
                if (v.build <= c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode()) return;
                SharedPreferences p = c.getSharedPreferences("aggiornamenti", Context.MODE_PRIVATE);
                if (p.getInt("avvisata", 0) >= v.build) return;
                p.edit().putInt("avvisata", v.build).apply();
                PendingIntent apri = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                c.getSystemService(NotificationManager.class).notify(77, new Notification.Builder(c, App.CANALE_AVVISI)
                        .setSmallIcon(R.drawable.ic_tasto).setContentTitle("Scorciatoie: nuova versione 1.0." + v.build)
                        .setContentText("Tocca per installarla").setContentIntent(apri).setAutoCancel(true).build());
            } catch (Exception e) { /* senza rete si riprova più tardi */ }
        }).start();
    }

    private void dici(BiConsumer<String, Integer> e, String s, int b) { app.runOnUiThread(() -> e.accept(s, b)); }

    private static HttpURLConnection apri(String url) throws Exception {
        if (!Controlli.consentito(url)) throw new SecurityException("indirizzo");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000); c.setUseCaches(false);
        if (c.getResponseCode() != 200) { c.disconnect(); throw new Exception("risposta"); }
        if (!Controlli.consentito(c.getURL().toString())) { c.disconnect(); throw new SecurityException("indirizzo"); }
        return c;
    }

    private static byte[] tutto(String url, long max) throws Exception {
        HttpURLConnection c = apri(url);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) {
                if (out.size() + n > max) throw new SecurityException("troppo grande");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally { c.disconnect(); }
    }

    private static Controlli.Versione ultima() throws Exception {
        Controlli.Versione v = Controlli.leggi(new String(tutto(Controlli.VERSIONE_URL, 1000), "UTF-8"));
        if (v == null) throw new Exception("versione non leggibile");
        return v;
    }

    private void scaricaEInstalla(Controlli.Versione v) throws Exception {
        byte[] apk = tutto(Controlli.apkUrl(v.build), MAX);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(apk);
        if (!Controlli.hex(md).equals(v.sha)) throw new SecurityException("il file non corrisponde");
        java.io.File f = new java.io.File(app.getCacheDir(), "Scorciatoie.apk");
        try (OutputStream out = new java.io.FileOutputStream(f)) { out.write(apk); }
        PackageInfo p = app.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        if (p == null || !app.getPackageName().equals(p.packageName) || p.getLongVersionCode() <= miaVersione())
            throw new SecurityException("il file non corrisponde");
        PackageInstaller pi = app.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(app.getPackageName());
        int id = pi.createSession(sp);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (OutputStream out = s.openWrite("base", 0, apk.length)) { out.write(apk); s.fsync(out); }
            // il sistema completa l'intent: deve essere modificabile, ma punta solo a un nostro componente
            s.commit(PendingIntent.getBroadcast(app, id, new Intent(app, Installato.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
        }
    }
}
