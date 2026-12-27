package app.trofeo.scorciatoie;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/** I tre tasti accanto a quello del Wi-Fi. */
public abstract class Tasti extends TileService {
    abstract String num();

    public static final class Uno extends Tasti { String num() { return "1"; } }
    public static final class Due extends Tasti { String num() { return "2"; } }
    public static final class Tre extends Tasti { String num() { return "3"; } }

    /** I riquadri visibili adesso: Android da solo non li ridisegna mentre il pannello e' aperto. */
    private static final Set<Tasti> visibili = new CopyOnWriteArraySet<>();

    static void aggiorna(Context c) {
        new Handler(Looper.getMainLooper()).post(() -> { for (Tasti t : visibili) t.disegna(t.acceso()); });
        for (Class<?> k : new Class<?>[]{Uno.class, Due.class, Tre.class}) requestListeningState(c, new ComponentName(c, k));
    }

    private Blocco mio(String tipo) {
        for (Automazione a : App.tutte(this))
            if (a.attiva) for (Blocco b : a.quando) if (b.tipo.equals(tipo) && b.s("num").equals(num())) return b;
        return null;
    }

    /** Se il tasto comanda il DNS, mostra lo stato vero della VPN. */
    private boolean diDns() {
        for (Automazione a : App.tutte(this))
            for (Blocco q : a.quando)
                if (q.tipo.startsWith("TASTO_") && q.s("num").equals(num()))
                    for (Blocco f : a.fai) if (f.tipo.equals("DNS")) return true;
        return false;
    }

    private boolean acceso() {
        return diDns() ? DnsVpn.acceso() : getSharedPreferences("tasti", MODE_PRIVATE).getBoolean(num(), false);
    }

    private void disegna(boolean on) {
        Tile t = getQsTile();
        if (t == null) return;
        Blocco b = mio("TASTO_ON");
        t.setLabel(b != null && !b.s("nome").isEmpty() ? b.s("nome") : "Tasto " + num());
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.updateTile();
    }

    @Override public void onStartListening() { visibili.add(this); disegna(acceso()); }
    @Override public void onStopListening() { visibili.remove(this); }
    @Override public void onDestroy() { visibili.remove(this); super.onDestroy(); }

    @Override public void onClick() {
        boolean on = !acceso();
        getSharedPreferences("tasti", MODE_PRIVATE).edit().putBoolean(num(), on).apply();
        disegna(on);
        boolean vpn = diDns();
        // spegnere deve funzionare sempre, anche se le automazioni del tasto sono state disattivate
        if (vpn && !on) startService(new Intent(this, DnsVpn.class).setAction(DnsVpn.SPEGNI));
        // dopo un attimo il riquadro mostra lo stato vero, qualunque cosa sia successa
        if (vpn) new Handler(Looper.getMainLooper()).postDelayed(() -> disegna(DnsVpn.acceso()), 1500);
        Motore.manda(this, new Regole.Evento(on ? "TASTO_ON" : "TASTO_OFF", "num", num()));
    }
}
