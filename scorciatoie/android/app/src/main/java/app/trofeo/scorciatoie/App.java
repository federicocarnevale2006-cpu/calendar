package app.trofeo.scorciatoie;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Le automazioni salvate (nella memoria privata dell'app) e il diario di cosa e' successo. */
public final class App extends Application {
    static final String CANALE_MOTORE = "motore", CANALE_AVVISI = "avvisi";
    private static List<Automazione> cose;
    private static final List<String> diario = new ArrayList<>();
    static volatile Runnable schermata;

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANALE_MOTORE, "Scorciatoie attive", NotificationManager.IMPORTANCE_MIN));
        nm.createNotificationChannel(new NotificationChannel(CANALE_AVVISI, "Avvisi delle automazioni", NotificationManager.IMPORTANCE_DEFAULT));
    }

    private static File file(Context c) { return new File(c.getFilesDir(), "automazioni.json"); }

    static synchronized List<Automazione> tutte(Context c) {
        if (cose == null) {
            File f = file(c);
            cose = new ArrayList<>();
            if (f.exists()) {
                try (FileInputStream in = new FileInputStream(f)) {
                    cose.addAll(Automazione.leggiTutte(new String(leggi(in, 1_000_000), StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    // il file rovinato si mette da parte, non si cancella
                    f.renameTo(new File(c.getFilesDir(), "automazioni.rovinato." + System.currentTimeMillis()));
                    nota("Non riesco a leggere le automazioni salvate: file messo da parte");
                }
            }
        }
        return new ArrayList<>(cose);
    }

    static byte[] leggi(java.io.InputStream in, int max) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[65536]; int n;
        while ((n = in.read(buf)) > 0) {
            if (out.size() + n > max) throw new java.io.IOException("troppo grande");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    /** Aggiunge o sostituisce (stesso id). */
    static synchronized void salva(Context c, Automazione a) {
        tutte(c);
        if (a.id.isEmpty()) a.id = "a" + Long.toString(System.nanoTime(), 36);
        for (int i = 0; i < cose.size(); i++) if (cose.get(i).id.equals(a.id)) { cose.set(i, a); scrivi(c); return; }
        cose.add(a);
        scrivi(c);
    }

    /** Per id; se non c'e' (es. dopo un'importazione) per nome. */
    static synchronized Automazione trova(Context c, String id, String nome) {
        List<Automazione> l = tutte(c);
        for (Automazione a : l) if (a.id.equals(id)) return a;
        for (Automazione a : l) if (a.nome.equals(nome)) return a;
        return null;
    }

    static synchronized void togli(Context c, String id) {
        tutte(c);
        cose.removeIf(a -> a.id.equals(id));
        scrivi(c);
    }

    private static void scrivi(Context c) {
        File nuovo = new File(c.getFilesDir(), "automazioni.tmp");
        try (FileOutputStream out = new FileOutputStream(nuovo)) {
            out.write(Automazione.scriviTutte(cose).getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (Exception e) { nota("Non riesco a salvare"); return; }
        if (!nuovo.renameTo(file(c))) nota("Non riesco a salvare");
    }

    /** Il diario sta solo in memoria: niente testi di notifiche o appunti. */
    static void nota(String riga) {
        synchronized (diario) {
            diario.add(0, new SimpleDateFormat("HH:mm:ss", Locale.ITALY).format(new Date()) + "  " + riga);
            while (diario.size() > 100) diario.remove(diario.size() - 1);
        }
    }

    static List<String> diario() { synchronized (diario) { return new ArrayList<>(diario); } }
}
