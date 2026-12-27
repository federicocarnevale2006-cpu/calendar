package app.trofeo.scorciatoie;

import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** La posizione di adesso, una volta sola. Da chiamare fuori dal filo principale. */
final class Posto {
    private Posto() { }

    static String adesso(Context c) throws Exception {
        LocationManager lm = c.getSystemService(LocationManager.class);
        String quale = Build.VERSION.SDK_INT >= 31 && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)
                ? LocationManager.FUSED_PROVIDER : LocationManager.NETWORK_PROVIDER;
        if (!lm.isProviderEnabled(quale)) quale = LocationManager.GPS_PROVIDER;
        SynchronousQueue<Location> arrivata = new SynchronousQueue<>();
        try { lm.getCurrentLocation(quale, null, c.getMainExecutor(), l -> { if (l != null) arrivata.offer(l); }); }
        catch (SecurityException e) { throw new Exception("manca il permesso: posizione"); }
        Location l = arrivata.poll(20, TimeUnit.SECONDS);
        if (l == null) throw new Exception("posizione non trovata: accendi la localizzazione");
        return String.format(java.util.Locale.ROOT, "%.5f,%.5f", l.getLatitude(), l.getLongitude());
    }
}
