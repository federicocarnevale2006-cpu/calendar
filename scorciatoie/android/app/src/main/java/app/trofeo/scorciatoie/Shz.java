package app.trofeo.scorciatoie;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/** Il collegamento con l'app Shizuku. Si usa solo per i blocchi che l'utente mette lui. */
final class Shz {
    private Shz() { }

    static boolean acceso() {
        try { return Shizuku.pingBinder(); } catch (RuntimeException e) { return false; }
    }

    static boolean permesso() {
        try { return acceso() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
        catch (RuntimeException e) { return false; }
    }

    static void chiedi() {
        try { Shizuku.requestPermission(1); } catch (RuntimeException ignorato) { }
    }

    private static IComandi servizio;
    private static CountDownLatch attesa;

    private static final ServiceConnection LEGAME = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            servizio = IComandi.Stub.asInterface(b);
            if (attesa != null) attesa.countDown();
        }
        @Override public void onServiceDisconnected(ComponentName n) { servizio = null; }
    };

    /** Da un thread di lavoro, mai dal principale. Restituisce quello che il comando ha scritto. */
    static synchronized String esegui(Context c, String comando, String[] ambiente) throws Exception {
        if (!acceso()) throw new Exception("Shizuku non è acceso: aprilo e avvialo");
        if (!permesso()) throw new Exception("manca il permesso: Shizuku");
        if (servizio == null || !servizio.asBinder().pingBinder()) {
            attesa = new CountDownLatch(1);
            int versione = (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
            Shizuku.bindUserService(new Shizuku.UserServiceArgs(new ComponentName(c.getPackageName(), ComandiService.class.getName()))
                    .daemon(false).processNameSuffix("comandi").version(versione), LEGAME);
            if (!attesa.await(15, TimeUnit.SECONDS) || servizio == null) throw new Exception("Shizuku non risponde");
        }
        String r = servizio.esegui(comando, ambiente);
        int k = r.indexOf('\n');
        String uscita = r.substring(k + 1).trim();
        if (!r.substring(0, k).equals("0")) throw new Exception(uscita.isEmpty() ? "comando fallito" : uscita.substring(0, Math.min(120, uscita.length())));
        return uscita;
    }
}
