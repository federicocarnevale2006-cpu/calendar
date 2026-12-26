package app.trofeo.scorciatoie;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Il servizio sempre acceso: ascolta il telefono e fa partire le automazioni. */
public final class Motore extends Service implements Regole.Stato {
    static final String EVENTO = "evento", ESEGUI = "esegui";
    private static final Set<String> btCollegati = new HashSet<>();
    static volatile boolean pausataDaNoi;

    private final Handler io = new Handler(Looper.getMainLooper());
    private final ExecutorService coda = Executors.newFixedThreadPool(4);
    private final Regole.Freno freno = new Regole.Freno();
    private AudioManager audio;
    private int volume, batteria = -1;
    private boolean musica;
    private final Set<Network> reti = new HashSet<>();

    /** Chiede al motore di gestire un evento (lo avvia se serve). */
    static void manda(Context c, Regole.Evento e) {
        Intent i = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", e.tipo);
        for (String k : e.dati.keySet()) i.putExtra("d_" + k, e.dati.get(k));
        avvia(c, i);
    }

    static void avvia(Context c, Intent i) {
        try { c.startForegroundService(i == null ? new Intent(c, Motore.class) : i); }
        catch (RuntimeException e) { App.nota("Android non ha fatto partire il motore: apri l'app"); }
    }

    private final BroadcastReceiver ascolta = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = String.valueOf(i.getAction());
            switch (a) {
                case BluetoothDevice.ACTION_ACL_CONNECTED:
                case BluetoothDevice.ACTION_ACL_DISCONNECTED: {
                    BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                    if (d == null) return;
                    boolean su = a.equals(BluetoothDevice.ACTION_ACL_CONNECTED);
                    synchronized (btCollegati) { if (su) btCollegati.add(d.getAddress()); else btCollegati.remove(d.getAddress()); }
                    arriva(new Regole.Evento(su ? "BT_ON" : "BT_OFF", "disp", d.getAddress()));
                    break;
                }
                case Intent.ACTION_HEADSET_PLUG:
                    if (!isInitialStickyBroadcast()) arriva(new Regole.Evento(i.getIntExtra("state", 0) == 1 ? "CUFFIE_ON" : "CUFFIE_OFF"));
                    break;
                case Intent.ACTION_POWER_CONNECTED: arriva(new Regole.Evento("CARICA_ON")); break;
                case Intent.ACTION_POWER_DISCONNECTED: arriva(new Regole.Evento("CARICA_OFF")); break;
                case Intent.ACTION_SCREEN_ON: arriva(new Regole.Evento("SCHERMO_ON")); break;
                case Intent.ACTION_SCREEN_OFF: arriva(new Regole.Evento("SCHERMO_OFF")); break;
                case Intent.ACTION_USER_PRESENT: arriva(new Regole.Evento("SBLOCCO")); break;
                case Intent.ACTION_BATTERY_CHANGED: {
                    int livello = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                    if (batteria >= 0 && livello != batteria) {
                        String prima = String.valueOf(batteria), ora = String.valueOf(livello);
                        arriva(new Regole.Evento("BATT_SOTTO", "prima", prima, "ora", ora));
                        arriva(new Regole.Evento("BATT_SOPRA", "prima", prima, "ora", ora));
                    }
                    batteria = livello;
                    break;
                }
                default:
            }
        }
    };

    private ContentObserver volumi;
    private final AudioManager.AudioPlaybackCallback suoni = new AudioManager.AudioPlaybackCallback() {
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> l) {
            io.removeCallbacks(controllaMusica);
            io.postDelayed(controllaMusica, 700);
        }
    };
    private final Runnable controllaMusica = () -> {
        boolean ora = audio.isMusicActive();
        if (ora == musica) return;
        musica = ora;
        arriva(new Regole.Evento(ora ? "MUSICA_ON" : "MUSICA_OFF"));
    };

    private final ConnectivityManager.NetworkCallback rete = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) { boolean primo = reti.isEmpty(); reti.add(n); if (primo && pronto) arriva(new Regole.Evento("WIFI_ON")); }
        @Override public void onLost(Network n) { reti.remove(n); if (reti.isEmpty()) arriva(new Regole.Evento("WIFI_OFF")); }
    };
    private volatile boolean pronto;

    @Override public void onCreate() {
        super.onCreate();
        PendingIntent apri = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, App.CANALE_MOTORE).setSmallIcon(R.drawable.ic_tasto)
                .setContentTitle("Scorciatoie attive").setContentIntent(apri).setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);

        audio = getSystemService(AudioManager.class);
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        musica = audio.isMusicActive();

        IntentFilter f = new IntentFilter();
        for (String a : new String[]{BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED,
                Intent.ACTION_HEADSET_PLUG, Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED,
                Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT, Intent.ACTION_BATTERY_CHANGED}) f.addAction(a);
        registerReceiver(ascolta, f);   // solo messaggi del sistema

        volumi = new ContentObserver(io) {
            @Override public void onChange(boolean io, Uri uri) {
                int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC), prima = volume;
                volume = v;
                if (prima > 0 && v == 0) arriva(new Regole.Evento("VOL_ZERO"));
                else if (prima == 0 && v > 0) arriva(new Regole.Evento("VOL_SU"));
            }
        };
        getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, volumi);
        audio.registerAudioPlaybackCallback(suoni, io);
        getSystemService(ConnectivityManager.class).registerNetworkCallback(
                new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), rete);
        io.postDelayed(() -> pronto = true, 3000);
        programma(this);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && EVENTO.equals(i.getAction()) && i.getExtras() != null) {
            Regole.Evento e = new Regole.Evento(i.getStringExtra("tipo"));
            for (String k : i.getExtras().keySet()) if (k.startsWith("d_")) e.dati.put(k.substring(2), i.getStringExtra(k));
            arriva(e);
            if ("ORA".equals(e.tipo)) programma(this);
        } else if (i != null && ESEGUI.equals(i.getAction())) {
            for (Automazione a : App.tutte(this)) if (a.id.equals(i.getStringExtra("id"))) esegui(a, new Regole.Evento("MANUALE"));
        }
        return START_STICKY;
    }

    private void arriva(Regole.Evento e) {
        for (Automazione a : Regole.daEseguire(App.tutte(this), e, this)) {
            if (freno.passa(a.id, android.os.SystemClock.elapsedRealtime())) esegui(a, e);
            else App.nota("Fermata (partiva troppe volte): " + a.nome);
        }
    }

    private void esegui(Automazione a, Regole.Evento e) {
        App.nota("▶ " + a.nome);
        coda.execute(() -> {
            for (Blocco b : a.fai) {
                try { new Esecutore(this).fai(b, e); }
                catch (InterruptedException x) { return; }
                catch (Exception x) { App.nota("✖ " + a.nome + ": " + Catalogo.frase(Catalogo.FAI, b) + " (" + x.getMessage() + ")"); }
            }
        });
    }

    /** Mette la sveglia per il prossimo scatto di ogni orario. */
    static void programma(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (int k = 1; k <= 200; k++) {
            PendingIntent vecchia = PendingIntent.getForegroundService(c, k, new Intent(c, Motore.class).setAction(EVENTO),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
            if (vecchia != null) { am.cancel(vecchia); vecchia.cancel(); }
        }
        Calendar ora = Calendar.getInstance();
        int giorno = (ora.get(Calendar.DAY_OF_WEEK) + 5) % 7, minuti = ora.get(Calendar.HOUR_OF_DAY) * 60 + ora.get(Calendar.MINUTE);
        int n = 0;
        for (Automazione a : App.tutte(c)) {
            if (!a.attiva) continue;
            for (Blocco b : a.quando) {
                if (!b.tipo.equals("ORA")) continue;
                int tra = Regole.traQuanto(b.s("ora"), b.s("giorni"), giorno, minuti);
                if (tra < 0 || n >= 200) continue;
                Calendar q = (Calendar) ora.clone();
                q.set(Calendar.SECOND, 0); q.set(Calendar.MILLISECOND, 0);
                q.add(Calendar.MINUTE, tra);
                Intent i = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", "ORA")
                        .putExtra("d_id", a.id).putExtra("d_ora", b.s("ora"));
                PendingIntent p = PendingIntent.getForegroundService(c, ++n, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, q.getTimeInMillis(), p);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, q.getTimeInMillis(), p);
            }
        }
    }

    @Override public int batteria() { return getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); }
    @Override public boolean inCarica() { return getSystemService(BatteryManager.class).isCharging(); }
    @Override public boolean bluetooth(String ind) {
        synchronized (btCollegati) { return ind.isEmpty() ? !btCollegati.isEmpty() : btCollegati.contains(ind); }
    }
    @Override public boolean wifi() { return !reti.isEmpty(); }
    @Override public boolean schermo() { return getSystemService(PowerManager.class).isInteractive(); }
    @Override public int volumeMusica() { return audio.getStreamVolume(AudioManager.STREAM_MUSIC); }
    @Override public boolean musica() { return audio.isMusicActive(); }
    @Override public boolean pausataDaNoi() { return pausataDaNoi; }
    @Override public int minuti() { Calendar c = Calendar.getInstance(); return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
    @Override public int giorno() { return (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7; }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onDestroy() {
        unregisterReceiver(ascolta);
        getContentResolver().unregisterContentObserver(volumi);
        audio.unregisterAudioPlaybackCallback(suoni);
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(rete);
        coda.shutdownNow();
        super.onDestroy();
    }
}
