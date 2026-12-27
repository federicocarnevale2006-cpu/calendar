package app.trofeo.scorciatoie;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/**
 * Gira dentro Shizuku, con i permessi della «shell» (quelli di un PC collegato). Lo può chiamare solo Scorciatoie.
 * Esegue un comando, aspetta al massimo 20 secondi e restituisce «codice di uscita» + a capo + quello che ha scritto.
 */
public final class ComandiService extends IComandi.Stub {
    @Override public String esegui(String comando, String[] ambiente) {
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", comando).redirectErrorStream(true);
            for (String v : ambiente) { int k = v.indexOf('='); pb.environment().put(v.substring(0, k), v.substring(k + 1)); }
            Process p = pb.start();
            ByteArrayOutputStream fuori = new ByteArrayOutputStream();
            Thread lettore = new Thread(() -> {
                byte[] b = new byte[4096];
                try (InputStream in = p.getInputStream()) {
                    for (int n; (n = in.read(b)) > 0; ) synchronized (fuori) { if (fuori.size() < 8192) fuori.write(b, 0, n); }
                } catch (java.io.IOException ignorato) { }
            });
            lettore.setDaemon(true);
            lettore.start();
            if (!p.waitFor(20, TimeUnit.SECONDS)) { p.destroyForcibly(); return "124\nil comando non finisce"; }
            lettore.join(1000);
            synchronized (fuori) { return p.exitValue() + "\n" + fuori.toString("UTF-8"); }
        } catch (Exception e) { return "127\n" + e.getMessage(); }
    }

    @Override public void destroy() { System.exit(0); }
}
