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
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.database.ContentObserver;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.res.Configuration;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.LocationManager;
import android.hardware.camera2.CameraManager;
import android.media.AudioDeviceInfo;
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
    /** L'app precisa che abbiamo messo in pausa («» = col tasto, chiunque fosse). */
    static volatile String pausataApp = "";

    private static final java.util.Map<String, Integer> inCorso = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, Boolean> accese = new java.util.HashMap<>();
    private final java.util.Set<String> torce = new java.util.HashSet<>();
    private float asseZ;
    private int verso;
    private Object sincronia;

    private final Handler io = new Handler(Looper.getMainLooper());
    // senza un numero fisso: chi aspetta non deve bloccare gli altri (le partenze sono già frenate)
    private final ExecutorService coda = Executors.newCachedThreadPool();
    private final java.util.Map<String, java.util.Set<Thread>> fili = new java.util.HashMap<>();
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
                case Intent.ACTION_SCREEN_ON: aggiornaSensori(); arriva(new Regole.Evento("SCHERMO_ON")); break;
                case Intent.ACTION_SCREEN_OFF: aggiornaSensori(); arriva(new Regole.Evento("SCHERMO_OFF")); break;
                case PowerManager.ACTION_POWER_SAVE_MODE_CHANGED:
                    arriva(new Regole.Evento(getSystemService(PowerManager.class).isPowerSaveMode() ? "RISPARMIO_ON" : "RISPARMIO_OFF")); break;
                case Intent.ACTION_AIRPLANE_MODE_CHANGED:
                    arriva(new Regole.Evento(i.getBooleanExtra("state", false) ? "AEREO_ON" : "AEREO_OFF")); break;
                case NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED:
                    arriva(new Regole.Evento(nonDisturbare() ? "DND_ON" : "DND_OFF")); break;
                case AudioManager.RINGER_MODE_CHANGED_ACTION: {
                    int m = audio.getRingerMode();
                    if (m != modoSuono) { modoSuono = m; arriva(new Regole.Evento("MODO_SUONO", "modo", nomeModo(m))); }
                    break;
                }
                case LocationManager.MODE_CHANGED_ACTION:
                    cambia("GPS", getSystemService(LocationManager.class).isLocationEnabled()); break;
                case NFC: {
                    int st = i.getIntExtra("android.nfc.extra.ADAPTER_STATE", 0);
                    if (st == 3 || st == 1) cambia("NFC", st == 3);
                    break;
                }
                case HOTSPOT: {
                    int st = i.getIntExtra("wifi_state", 0);
                    if (st == 13 || st == 11) cambia("HOTSPOT", st == 13);
                    break;
                }
                case android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED: {
                    int st = i.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, 0);
                    if (st == android.bluetooth.BluetoothAdapter.STATE_ON || st == android.bluetooth.BluetoothAdapter.STATE_OFF)
                        cambia("BLUETOOTH", st == android.bluetooth.BluetoothAdapter.STATE_ON);
                    break;
                }
                case android.net.wifi.WifiManager.WIFI_STATE_CHANGED_ACTION: {
                    int st = i.getIntExtra(android.net.wifi.WifiManager.EXTRA_WIFI_STATE, 4);
                    if (st == android.net.wifi.WifiManager.WIFI_STATE_ENABLED || st == android.net.wifi.WifiManager.WIFI_STATE_DISABLED)
                        cambia("WIFIRADIO", st == android.net.wifi.WifiManager.WIFI_STATE_ENABLED);
                    break;
                }
                case SIM: cambia("SIM", simPresente()); break;
                case Intent.ACTION_DOCK_EVENT: cambia("DOCK", i.getIntExtra(Intent.EXTRA_DOCK_STATE, 0) != Intent.EXTRA_DOCK_STATE_UNDOCKED); break;
                case Intent.ACTION_DREAMING_STARTED: arriva(new Regole.Evento("SALVASCHERMO_ON")); break;
                case Intent.ACTION_DREAMING_STOPPED: arriva(new Regole.Evento("SALVASCHERMO_OFF")); break;
                case USB: cambia("USB", i.getBooleanExtra("connected", false)); break;
                case Intent.ACTION_TIME_CHANGED: case Intent.ACTION_TIMEZONE_CHANGED: arriva(new Regole.Evento("ORA_CAMBIATA")); break;
                case android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED: case android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED: {
                    android.hardware.usb.UsbDevice d = i.getParcelableExtra(android.hardware.usb.UsbManager.EXTRA_DEVICE);
                    arriva(new Regole.Evento(i.getAction().endsWith("ATTACHED") ? "USB_DISPOSITIVO_ON" : "USB_DISPOSITIVO_OFF",
                            "testo", d == null ? "" : String.valueOf(d.getProductName())));
                    break;
                }
                case Intent.ACTION_MANAGED_PROFILE_AVAILABLE: arriva(new Regole.Evento("LAVORO_ON")); break;
                case Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE: arriva(new Regole.Evento("LAVORO_OFF")); break;
                case Intent.ACTION_USER_PRESENT: arriva(new Regole.Evento("SBLOCCO")); break;
                case Intent.ACTION_BATTERY_CHANGED: {
                    int livello = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                    if (batteria >= 0 && livello != batteria) {
                        String prima = String.valueOf(batteria), ora = String.valueOf(livello);
                        arriva(new Regole.Evento("BATT_SOTTO", "prima", prima, "ora", ora));
                        arriva(new Regole.Evento("BATT_SOPRA", "prima", prima, "ora", ora));
                    }
                    batteria = livello;
                    int gradi = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) / 10;
                    if (temperatura >= 0 && gradi > temperatura)
                        arriva(new Regole.Evento("BATT_CALDA", "prima", String.valueOf(temperatura), "ora", String.valueOf(gradi)));
                    temperatura = gradi;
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

    private int modoSuono, temperatura = -1;
    private boolean scuro, datiMobili, sensoreAcceso;
    private final Regole.Movimento movimento = new Regole.Movimento();
    private final SensorEventListener sensore = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent s) {
            asseZ = s.values[2];
            String tipo = movimento.leggi(s.values[0], s.values[1], s.values[2], s.timestamp / 1_000_000);
            if (tipo != null) arriva(new Regole.Evento(tipo));
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    private Boolean vicino;
    private int lux = -1, modoAudio;
    private boolean prossimitaAccesa, luceAccesa;
    private Extra extra;
    private static final String NFC = "android.nfc.action.ADAPTER_STATE_CHANGED", HOTSPOT = "android.net.wifi.WIFI_AP_STATE_CHANGED",
            USB = "android.hardware.usb.action.USB_STATE", SIM = "android.intent.action.SIM_STATE_CHANGED";
    private final java.util.Map<String, Boolean> acceso = new java.util.HashMap<>();
    private final java.util.Set<android.net.Network> vpn = new java.util.HashSet<>();

    /** Manda «COSA_ON/OFF» solo quando cambia davvero (molti di questi avvisi si ripetono). */
    private void cambia(String cosa, boolean ora) {
        Boolean prima = acceso.put(cosa, ora);
        boolean nuovo = prima == null ? ora && pronto : prima != ora;
        if (nuovo) arriva(new Regole.Evento(cosa + (ora ? "_ON" : "_OFF")));
    }

    private final java.util.Set<String> fotocamere = new java.util.HashSet<>();
    private boolean microfono;
    private final CameraManager.AvailabilityCallback usoCamera = new CameraManager.AvailabilityCallback() {
        @Override public void onCameraAvailable(String id) { if (fotocamere.remove(id) && fotocamere.isEmpty()) cambia("CAMERA", false); }
        @Override public void onCameraUnavailable(String id) { fotocamere.add(id); cambia("CAMERA", true); }
    };
    private final AudioManager.AudioRecordingCallback usoMicrofono = new AudioManager.AudioRecordingCallback() {
        @Override public void onRecordingConfigChanged(java.util.List<android.media.AudioRecordingConfiguration> l) {
            microfono = !l.isEmpty();
            cambia("MIC", microfono);
        }
    };

    private final ConnectivityManager.NetworkCallback reteVpn = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(android.net.Network n) { vpn.add(n); cambia("VPN", true); }
        @Override public void onLost(android.net.Network n) { vpn.remove(n); if (vpn.isEmpty()) cambia("VPN", false); }
    };
    private Object ascoltaChiamate;   // AudioManager.OnModeChangedListener, esiste da Android 12

    private static boolean inChiamata(int modo) { return modo == AudioManager.MODE_IN_CALL || modo == AudioManager.MODE_IN_COMMUNICATION; }

    /** Chiamate senza permessi e senza numeri: si guarda solo come il telefono usa l'audio. */
    private void chiamata(int modo) {
        int prima = modoAudio;
        modoAudio = modo;
        if (modo == AudioManager.MODE_RINGTONE && prima != modo) arriva(new Regole.Evento("CHIAMATA_ARRIVA"));
        else if (inChiamata(modo) && !inChiamata(prima)) arriva(new Regole.Evento("CHIAMATA_INIZIO"));
        else if (!inChiamata(modo) && inChiamata(prima)) arriva(new Regole.Evento("CHIAMATA_FINE"));
        // squillava ed è tornato tranquillo: nessuno ha risposto
        if (modo == AudioManager.MODE_NORMAL && prima == AudioManager.MODE_RINGTONE) arriva(new Regole.Evento("CHIAMATA_PERSA"));
        if (inChiamata(modo) && prima == AudioManager.MODE_NORMAL) arriva(new Regole.Evento("CHIAMATA_USCITA"));
    }

    private final SensorEventListener prossimita = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent s) {
            boolean ora = s.values[0] < Math.min(5f, s.sensor.getMaximumRange());
            Boolean prima = vicino;
            vicino = ora;
            if (prima != null && prima != ora) arriva(new Regole.Evento(ora ? "VICINO" : "LONTANO"));
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    private final SensorEventListener luminosita = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent s) {
            int ora = Math.round(s.values[0]), prima = lux;
            lux = ora;
            if (prima < 0 || prima == ora) return;
            arriva(new Regole.Evento("BUIO", "prima", String.valueOf(prima), "ora", String.valueOf(ora)));
            arriva(new Regole.Evento("CHIARO", "prima", String.valueOf(prima), "ora", String.valueOf(ora)));
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    /** Accende un sensore solo se qualche automazione accesa lo usa (e a schermo acceso). */
    private boolean sensore(SensorEventListener l, boolean acceso, boolean serve, int tipo) {
        if (serve == acceso) return acceso;
        SensorManager sm = getSystemService(SensorManager.class);
        if (!serve) { sm.unregisterListener(l); return false; }
        Sensor x = sm.getDefaultSensor(tipo);
        return x != null && sm.registerListener(l, x, SensorManager.SENSOR_DELAY_NORMAL, io);
    }

    private boolean usa(String... tipi) {
        for (Automazione a : App.tutte(this)) {
            if (!a.attiva) continue;
            for (String t : tipi) {
                for (Blocco b : a.quando) if (b.tipo.equals(t)) return true;
                for (Blocco b : a.se) if (b.tipo.equals(t)) return true;
                for (Blocco b : a.fai) if (b.s("c_tipo").equals(t)) return true;
            }
        }
        return false;
    }

    /** L'accelerometro resta acceso solo se serve e solo a schermo acceso: la batteria ringrazia. */
    private void aggiornaSensori() {
        Riquadro.aggiorna(this);
        if (extra != null) extra.aggiorna();
        boolean acceso = schermo();
        prossimitaAccesa = sensore(prossimita, prossimitaAccesa, acceso && usa("VICINO", "LONTANO", "S_VICINO"), Sensor.TYPE_PROXIMITY);
        if (!prossimitaAccesa) vicino = null;
        luceAccesa = sensore(luminosita, luceAccesa, acceso && usa("BUIO", "CHIARO", "S_LUCE"), Sensor.TYPE_LIGHT);
        if (!luceAccesa) lux = -1;
        boolean serve = false;
        if (schermo()) for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.quando)
            serve |= b.tipo.equals("SCUOTI") || b.tipo.equals("CAPOVOLTO") || b.tipo.equals("DRITTO");
        if (schermo()) serve |= usa("S_FACCIA");
        if (serve == sensoreAcceso) return;
        SensorManager sm = getSystemService(SensorManager.class);
        if (serve) {
            Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (acc == null) return;
            sm.registerListener(sensore, acc, SensorManager.SENSOR_DELAY_UI, io);
        } else { sm.unregisterListener(sensore); asseZ = 0; }
        sensoreAcceso = serve;
    }

    private final BroadcastReceiver pacchetti = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String app = i.getData() == null ? "" : i.getData().getSchemeSpecificPart();
            if (app.equals(getPackageName())) return;
            if (Intent.ACTION_PACKAGE_CHANGED.equals(i.getAction())) {
                // conta solo l'app intera, non un suo pezzo
                String[] pezzi = i.getStringArrayExtra(Intent.EXTRA_CHANGED_COMPONENT_NAME_LIST);
                if (pezzi == null || !java.util.Arrays.asList(pezzi).contains(app) || app.equals(getPackageName())) return;
                boolean accesa;
                try {
                    int st = getPackageManager().getApplicationEnabledSetting(app);
                    accesa = st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT || st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
                } catch (IllegalArgumentException nascosta) { accesa = false; }
                arriva(new Regole.Evento(accesa ? "APP_ABILITATA" : "APP_DISABILITATA", "app", app));
                return;
            }
            boolean cambio = i.getBooleanExtra(Intent.EXTRA_REPLACING, false);
            if (Intent.ACTION_PACKAGE_ADDED.equals(i.getAction())) arriva(new Regole.Evento(cambio ? "APP_AGGIORNATA" : "APP_INSTALLATA", "app", app));
            else if (!cambio) arriva(new Regole.Evento("APP_RIMOSSA", "app", app));
        }
    };

    private volatile String ipVisto;
    private final ConnectivityManager.NetworkCallback principale = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities k) {
            if (k.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) cambia("ROAMING", !k.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING));
            usaDati(k.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) && !k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI));
        }
        @Override public void onLost(Network n) { usaDati(false); }
        @Override public void onLinkPropertiesChanged(Network n, android.net.LinkProperties l) {
            String nuovo = ip4(l);
            if (nuovo.isEmpty() || nuovo.equals(ipVisto)) return;
            boolean prima = ipVisto != null;
            ipVisto = nuovo;
            if (prima && pronto) io.post(() -> arriva(new Regole.Evento("IP_CAMBIATO", "testo", nuovo)));
        }
    };
    private static String ip4(android.net.LinkProperties l) {
        if (l != null) for (android.net.LinkAddress a : l.getLinkAddresses())
            if (a.getAddress() instanceof java.net.Inet4Address) return a.getAddress().getHostAddress();
        return "";
    }

    private void usaDati(boolean ora) {
        if (ora == datiMobili) return;
        datiMobili = ora;
        if (pronto) arriva(new Regole.Evento(ora ? "DATI_ON" : "DATI_OFF"));
    }

    private final CameraManager.TorchCallback luce = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean accesa) {
            if (accesa) torce.add(id); else torce.remove(id);
            Esecutore.torcia = !torce.isEmpty();
            cambia("TORCIA", !torce.isEmpty());
        }
    };

    private boolean temaScuro(Configuration c) { return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (c.orientation != verso) {
            verso = c.orientation;
            arriva(new Regole.Evento(verso == Configuration.ORIENTATION_LANDSCAPE ? "VERSO_ORIZZONTALE" : "VERSO_VERTICALE"));
        }
        boolean ora = temaScuro(c);
        if (ora == scuro) return;
        scuro = ora;
        arriva(new Regole.Evento(ora ? "TEMA_SCURO" : "TEMA_CHIARO"));
    }

    @Override public String info(String cosa) {
        if (cosa.startsWith("var:")) return Variabili.leggi(this, cosa.substring(4));
        if (cosa.startsWith("notifica:")) return Notifiche.ce(cosa.substring(9));
        if (cosa.startsWith("vol:")) {
            int k = Esecutore.canale(cosa.substring(4)), max = audio.getStreamMaxVolume(k);
            return max <= 0 ? "" : String.valueOf(Math.round(audio.getStreamVolume(k) * 100f / max));
        }
        if (cosa.startsWith("schermo:")) return Accesso.vede(cosa.substring(8));
        if (cosa.startsWith("installata:")) {
            try { getPackageManager().getPackageInfo(cosa.substring(11), 0); return "esserci"; }
            catch (PackageManager.NameNotFoundException x) { return "non esserci"; }
        }
        if (cosa.startsWith("automazione:") || cosa.startsWith("corso:")) {
            String[] p = cosa.substring(cosa.indexOf(':') + 1).split("\\|", 2);
            Automazione x = App.trova(this, p[0], p.length > 1 ? p[1] : "");
            if (x == null) return "";
            if (cosa.startsWith("corso:")) return inCorso.containsKey(x.id) ? "in corso" : "ferma";
            return x.attiva ? "accesa" : "spenta";
        }
        if (cosa.startsWith("crono:")) {
            long da = getSharedPreferences("cronometri", MODE_PRIVATE).getLong(cosa.substring(6), -1);
            return da >= 0 && da <= android.os.SystemClock.elapsedRealtime() ? "in funzione" : "fermo";
        }
        if (cosa.startsWith("impostazione:")) {
            String[] p = cosa.split(":", 3);
            return p.length < 3 ? "" : Extra.impostazione(this, p[1], p[2]);
        }
        switch (cosa) {
            case "attivita": return Sentinelle.attivitaOra;
            case "cella": return Sentinelle.cella(this);
            case "reteMobile": return Sentinelle.reteMobile(this);
            case "segnale": { int t = Sentinelle.segnale(this); return t < 0 ? "" : String.valueOf(t); }
            case "lavoro": return Sentinelle.profiloLavoro(this);
            case "root": return new java.io.File("/system/bin/su").exists() || new java.io.File("/system/xbin/su").exists() ? "esserci" : "non esserci";
            case "auto": return Extra.inAuto(this) ? "collegato" : "scollegato";
            case "aod": return Settings.Secure.getInt(getContentResolver(), "doze_always_on", 0) == 1 ? "acceso" : "spento";
            case "tetherUsb": return Extra.tetherUsb(registerReceiver(null, new IntentFilter(Extra.TETHER), RECEIVER_NOT_EXPORTED)) ? "acceso" : "spento";
            case "accessibilita": {
                String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                return s != null && s.contains(getPackageName() + "/") ? "accesa" : "spenta";
            }
            case "shizuku": return Shz.acceso() ? "avviato" : "fermo";
            case "debugUsb": return Settings.Global.getInt(getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1 ? "acceso" : "spento";
            case "ip": {
                ConnectivityManager m = getSystemService(ConnectivityManager.class);
                return ip4(m.getLinkProperties(m.getActiveNetwork()));
            }
            case "hotspot": return acceso.get("HOTSPOT") == null ? "" : acceso.get("HOTSPOT") ? "acceso" : "spento";
            case "nfc": {
                android.nfc.NfcAdapter n = android.nfc.NfcAdapter.getDefaultAdapter(this);
                return n == null ? "" : n.isEnabled() ? "acceso" : "spento";
            }
            case "roaming": return getSystemService(android.telephony.TelephonyManager.class).isNetworkRoaming() ? "in roaming" : "non in roaming";
            case "rotazione": return rotazione() ? "accesa" : "spenta";
            case "luminosita": {
                int v = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, -1);
                return v < 0 ? "" : String.valueOf(Math.min(100, Math.round(v * 100f / 255)));
            }
            case "tastiera": return Accesso.tastiera();
            case "faccia": return asseZ > 7 ? "a faccia in su" : asseZ < -7 ? "a faccia in giù" : "";
            case "squillo": return audio.getMode() == AudioManager.MODE_RINGTONE ? "squillare" : "non squillare";
            case "vivavoce": return audio.isSpeakerphoneOn() ? "acceso" : "spento";
            case "micMuto": return audio.isMicrophoneMute() ? "muto" : "attivo";
            case "sincronia": return android.content.ContentResolver.getMasterSyncAutomatically() ? "accesa" : "spenta";
            case "camera": return fotocamere.isEmpty() ? "libera" : "in uso";
            case "microfono": return microfono ? "in uso" : "libero";
            case "datiMB": return String.valueOf(android.net.TrafficStats.getMobileRxBytes() / 1_000_000 + android.net.TrafficStats.getMobileTxBytes() / 1_000_000);
            case "accesoMinuti": return String.valueOf(android.os.SystemClock.elapsedRealtime() / 60_000);
            case "adesso": return String.valueOf(System.currentTimeMillis());
            case "gps": return getSystemService(LocationManager.class).isLocationEnabled() ? "accesa" : "spenta";
            case "vpn": return vpn.isEmpty() ? "staccata" : "collegata";
            case "posizione": return extra == null ? "" : extra.qui();
            case "wifiNome": return extra == null ? "" : extra.wifi();
            case "calendario": {
                if (checkSelfPermission(android.Manifest.permission.READ_CALENDAR) != 0) return "";
                long ora = System.currentTimeMillis();
                for (Extra.Impegno i : Extra.impegni(this, ora, ora + 1)) if (i.inizio <= ora && i.fine > ora) return "occupato";
                return "libero";
            }
            case "app": return Accesso.davanti();
            case "chiamata": return inChiamata(audio.getMode()) ? "in corso" : "nessuna";
            case "vicino": return vicino == null ? "" : vicino ? "coperto" : "libero";
            case "lux": return lux < 0 ? "" : String.valueOf(lux);
            case "giornoMese": return String.valueOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH));
            case "mese": return Catalogo.MESI[Calendar.getInstance().get(Calendar.MONTH)];
            case "gradi": {
                Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int t = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                return t < 0 ? "" : String.valueOf(t / 10);
            }
            case "risparmio": return getSystemService(PowerManager.class).isPowerSaveMode() ? "acceso" : "spento";
            case "aereo": return Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0 ? "accesa" : "spenta";
            case "rete": {
                ConnectivityManager cm = getSystemService(ConnectivityManager.class);
                NetworkCapabilities k = cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (k == null) return "nessuna";
                if (k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
                return k.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? "dati mobili" : "";
            }
            case "filo": {
                for (AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
                    if (d.getType() == AudioDeviceInfo.TYPE_WIRED_HEADSET || d.getType() == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                            || d.getType() == AudioDeviceInfo.TYPE_USB_HEADSET) return "inserite";
                return "tolte";
            }
            case "blocco": return getSystemService(KeyguardManager.class).isKeyguardLocked() ? "bloccato" : "sbloccato";
            case "dnd": return nonDisturbare() ? "acceso" : "spento";
            case "suoneria": return nomeModo(audio.getRingerMode());
            case "torcia": return Esecutore.torcia ? "accesa" : "spenta";
            case "tema": return temaScuro(getResources().getConfiguration()) ? "scuro" : "chiaro";
            case "verso": return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE ? "orizzontale" : "verticale";
            default: return "";
        }
    }

    private boolean rotazione() { return Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1; }

    private boolean simPresente() {
        int st = getSystemService(android.telephony.TelephonyManager.class).getSimState();
        return st != android.telephony.TelephonyManager.SIM_STATE_ABSENT && st != android.telephony.TelephonyManager.SIM_STATE_UNKNOWN;
    }

    /** Dice quali automazioni sono appena state accese o spente. */
    private void controllaAccese() {
        for (Automazione a : new java.util.ArrayList<>(App.tutte(this))) {
            Boolean prima = accese.put(a.id, a.attiva);
            if (prima != null && prima != a.attiva)
                arriva(new Regole.Evento(a.attiva ? "AUTOM_ACCESA" : "AUTOM_SPENTA", "id", a.id, "nome", a.nome));
        }
    }

    private boolean nonDisturbare() {
        int f = getSystemService(NotificationManager.class).getCurrentInterruptionFilter();
        return f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN;
    }

    private static String nomeModo(int m) {
        return m == AudioManager.RINGER_MODE_SILENT ? "silenzioso" : m == AudioManager.RINGER_MODE_VIBRATE ? "vibrazione" : "suona";
    }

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
                Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF, Intent.ACTION_USER_PRESENT, Intent.ACTION_BATTERY_CHANGED, PowerManager.ACTION_POWER_SAVE_MODE_CHANGED,
                Intent.ACTION_AIRPLANE_MODE_CHANGED, NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED,
                AudioManager.RINGER_MODE_CHANGED_ACTION, LocationManager.MODE_CHANGED_ACTION, NFC, HOTSPOT, USB,
                Intent.ACTION_DOCK_EVENT, Intent.ACTION_DREAMING_STARTED, Intent.ACTION_DREAMING_STOPPED, SIM,
                android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED, android.net.wifi.WifiManager.WIFI_STATE_CHANGED_ACTION,
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MANAGED_PROFILE_AVAILABLE, Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE,
                android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED, android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED}) f.addAction(a);
        android.bluetooth.BluetoothAdapter bt = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        acceso.put("BLUETOOTH", bt != null && bt.isEnabled());
        acceso.put("WIFIRADIO", getSystemService(android.net.wifi.WifiManager.class).isWifiEnabled());
        acceso.put("SIM", simPresente());
        acceso.put("ROTAZIONE", rotazione());
        acceso.put("SINCRONIA", android.content.ContentResolver.getMasterSyncAutomatically());
        verso = getResources().getConfiguration().orientation;
        for (Automazione a : App.tutte(this)) accese.put(a.id, a.attiva);
        sincronia = android.content.ContentResolver.addStatusChangeListener(android.content.ContentResolver.SYNC_OBSERVER_TYPE_SETTINGS,
                which -> io.post(() -> cambia("SINCRONIA", android.content.ContentResolver.getMasterSyncAutomatically())));
        modoSuono = audio.getRingerMode();
        scuro = temaScuro(getResources().getConfiguration());
        registerReceiver(ascolta, f);   // solo messaggi del sistema

        volumi = new ContentObserver(io) {
            @Override public void onChange(boolean io, Uri uri) {
                int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC), prima = volume;
                volume = v;
                cambia("ROTAZIONE", rotazione());
                if (prima > 0 && v == 0) arriva(new Regole.Evento("VOL_ZERO"));
                else if (prima == 0 && v > 0) arriva(new Regole.Evento("VOL_SU"));
            }
        };
        getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, volumi);
        audio.registerAudioPlaybackCallback(suoni, io);
        getSystemService(ConnectivityManager.class).registerNetworkCallback(
                new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), rete);
        IntentFilter p = new IntentFilter();
        p.addAction(Intent.ACTION_PACKAGE_ADDED);
        p.addAction(Intent.ACTION_PACKAGE_REMOVED);
        p.addAction(Intent.ACTION_PACKAGE_CHANGED);
        p.addDataScheme("package");
        registerReceiver(pacchetti, p);
        getSystemService(ConnectivityManager.class).registerNetworkCallback(new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_VPN).removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), reteVpn, io);
        getSystemService(CameraManager.class).registerAvailabilityCallback(usoCamera, io);
        audio.registerAudioRecordingCallback(usoMicrofono, io);
        acceso.put("GPS", getSystemService(LocationManager.class).isLocationEnabled());
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(principale, io);
        getSystemService(CameraManager.class).registerTorchCallback(luce, io);
        if (Build.VERSION.SDK_INT >= 31) {
            modoAudio = audio.getMode();
            AudioManager.OnModeChangedListener l = this::chiamata;
            audio.addOnModeChangedListener(getMainExecutor(), l);
            ascoltaChiamate = l;
        }
        extra = new Extra(this, this::arriva);
        aggiornaSensori();
        io.postDelayed(() -> pronto = true, 3000);
        io.postDelayed(novita, 60_000);
        programma(this);
    }

    /** Anche ad app chiusa: ogni 6 ore guarda se è uscita una versione nuova. */
    private final Runnable novita = new Runnable() {
        @Override public void run() {
            Aggiornamento.avvisa(getApplicationContext());
            io.postDelayed(this, 6 * 3600_000L);
        }
    };

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && EVENTO.equals(i.getAction()) && i.getExtras() != null) {
            Regole.Evento e = new Regole.Evento(i.getStringExtra("tipo"));
            for (String k : i.getExtras().keySet()) if (k.startsWith("d_")) e.dati.put(k.substring(2), i.getStringExtra(k));
            if (i.hasExtra("notifica")) getSystemService(NotificationManager.class).cancel(i.getIntExtra("notifica", 0));   // toccato un pulsante: via
            arriva(e);
            if ("ORA".equals(e.tipo) || "OGNI".equals(e.tipo) || e.tipo.startsWith("CAL_") || "ALBA".equals(e.tipo) || "TRAMONTO".equals(e.tipo)) programma(this);
        } else if (i != null && Sentinelle.SONNO.equals(i.getAction())) {
            aggiornaSensori();
            if (extra != null) extra.controllaSonno();
        } else if (i != null && Sentinelle.INTERNET.equals(i.getAction())) {
            aggiornaSensori();
            if (extra != null) extra.giroInternet();
        } else if (i != null && ESEGUI.equals(i.getAction())) {
            Automazione a = App.trova(this, i.getStringExtra("id"), i.getStringExtra("nome"));
            if (a == null) App.nota("Automazione da eseguire non trovata");
            // se la fa partire un'altra automazione vale il freno contro i giri a vuoto
            else if (i.getBooleanExtra("auto", false) && !freno.passa(a.id, android.os.SystemClock.elapsedRealtime()))
                App.nota("Fermata (partiva troppe volte): " + a.nome);
            else esegui(a, new Regole.Evento("MANUALE"));
        }
        controllaAccese();
        aggiornaSensori();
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
            inCorso.merge(a.id, 1, Integer::sum);
            Thread io_ = Thread.currentThread();
            synchronized (fili) { Thread.interrupted(); fili.computeIfAbsent(a.id, k -> new java.util.HashSet<>()).add(io_); }
            boolean[] errore = {false};
            try {
                Flusso.esegui(a.fai, se -> Regole.vale(a, Regole.condizione(se), this, e), b -> {
                    if (Thread.interrupted()) throw new InterruptedException();
                    try {
                        if (b.tipo.equals("ASPETTA_FINCHE")) aspetta(a, b, e);
                        else if (b.tipo.equals("SOLO_UNO")) { if (inCorso.getOrDefault(a.id, 0) > 1) throw new ArrestoChiesto(); }
                        else if (b.tipo.equals("FERMA_AUTOMAZIONE")) ferma(b);
                        else new Esecutore(this).soloPer(Regole.appMusica(a)).fai(b, e);
                    } catch (InterruptedException x) { throw x; }
                    catch (Exception x) { errore[0] = true; App.nota("✖ " + a.nome + ": " + Catalogo.frase(Catalogo.FAI, b) + " (" + x.getMessage() + ")"); }
                }, new Flusso.Elenco() {
                    @Override public java.util.List<String> voci(Blocco b) {
                        java.util.List<String> r = new java.util.ArrayList<>();
                        for (String v : new Esecutore(Motore.this).riempi(b.s("elenco"), e).split("[,;\n]")) if (!v.trim().isEmpty()) r.add(v.trim());
                        return r;
                    }
                    @Override public void metti(Blocco b, String voce) {
                        try { Variabili.scrivi(Motore.this, b.s("nome").trim().isEmpty() ? "voce" : b.s("nome"), voce); }
                        catch (Exception x) { errore[0] = true; App.nota("✖ " + a.nome + ": " + x.getMessage()); }
                    }
                });
                annuncia(errore[0] ? "AUTOMAZIONE_ERRORE" : "AUTOMAZIONE_FINITA", a);
            } catch (InterruptedException | ArrestoChiesto x) { App.nota("Fermata: " + a.nome); }
            finally {
                synchronized (fili) { java.util.Set<Thread> t = fili.get(a.id); if (t != null) t.remove(io_); }
                inCorso.computeIfPresent(a.id, (k, n) -> n > 1 ? n - 1 : null);
            }
        });
    }

    private static final class ArrestoChiesto extends RuntimeException { }

    private void aspetta(Automazione a, Blocco b, Regole.Evento e) throws InterruptedException {
        long fine = android.os.SystemClock.elapsedRealtime() + Math.max(1, Math.min(60, b.n("minuti", 5))) * 60_000L;
        while (!Regole.vale(a, Regole.condizione(b), this, e)) {
            if (android.os.SystemClock.elapsedRealtime() >= fine) {
                if ("fermati".equals(b.s("poi"))) throw new ArrestoChiesto();
                return;
            }
            Thread.sleep(1000);
        }
    }

    private void ferma(Blocco b) throws Exception {
        Automazione x = App.trova(this, b.s("quale"), b.s("quale_nome"));
        if (x == null) throw new Exception("scegli l'automazione");
        synchronized (fili) {
            for (Thread t : fili.getOrDefault(x.id, java.util.Collections.emptySet())) if (t != Thread.currentThread()) t.interrupt();
        }
    }

    /** Lo dice solo se qualcuno lo aspetta (e il freno ferma le catene che si inseguono). */
    private void annuncia(String tipo, Automazione a) {
        for (Automazione x : App.tutte(this)) if (x.attiva) for (Blocco b : x.quando)
            if (b.tipo.equals(tipo)) { manda(this, new Regole.Evento(tipo, "id", a.id, "nome", a.nome)); return; }
    }

    /** Mette la sveglia per il prossimo scatto di ogni orario. */
    static void programma(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (int k = 1; k <= 260; k++) {
            PendingIntent vecchia = PendingIntent.getForegroundService(c, k, new Intent(c, Motore.class).setAction(EVENTO),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
            if (vecchia != null) { am.cancel(vecchia); vecchia.cancel(); }
        }
        Calendar ora = Calendar.getInstance();
        boolean agenda = false;
        for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando) agenda |= b.tipo.equals("CAL_INIZIO") || b.tipo.equals("CAL_FINE");
        if (agenda) {
            long adesso = ora.getTimeInMillis(), domani = adesso + 26 * 3600_000L;
            int k = 150;    // sveglie 151-200: calendario
            for (Extra.Impegno i : Extra.impegni(c, adesso, domani)) {
                long[] quando = {i.inizio, i.fine};
                for (int w = 0; w < 2 && k < 199; w++) {
                    if (quando[w] <= adesso || quando[w] > domani) continue;
                    Intent x = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", w == 0 ? "CAL_INIZIO" : "CAL_FINE").putExtra("d_titolo", i.titolo);
                    sveglia(am, quando[w], PendingIntent.getForegroundService(c, ++k, x, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
                }
            }
            // ogni giorno si rileggono gli impegni nuovi
            Intent x = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", "CAL_RILEGGI");
            sveglia(am, adesso + 24 * 3600_000L, PendingIntent.getForegroundService(c, 200, x, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }
        // alba e tramonto: sveglie 201-260, ricalcolate ogni giorno
        int sole = 200;
        for (Automazione a : App.tutte(c)) {
            if (!a.attiva) continue;
            for (Blocco b : a.quando) {
                if (!b.tipo.equals("ALBA") && !b.tipo.equals("TRAMONTO")) continue;
                double[] z = Regole.zona(b.s("zona"));
                if (z == null || sole >= 259) continue;
                long adesso = ora.getTimeInMillis(), oggi = adesso / 86400_000L;
                for (long g = oggi - 1; g <= oggi + 2; g++) {
                    long q = Sole.quando(g, z[0], z[1], b.tipo.equals("ALBA"));
                    if (q < 0) continue;
                    q += b.n("dopo", 0) * 60_000L;
                    if (q <= adesso + 60_000L) continue;
                    Intent x = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", b.tipo).putExtra("d_id", a.id);
                    sveglia(am, q, PendingIntent.getForegroundService(c, ++sole, x, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
                    break;
                }
            }
        }
        int giorno = (ora.get(Calendar.DAY_OF_WEEK) + 5) % 7, minuti = ora.get(Calendar.HOUR_OF_DAY) * 60 + ora.get(Calendar.MINUTE);
        int n = 0;
        for (Automazione a : App.tutte(c)) {
            if (!a.attiva) continue;
            for (Blocco b : a.quando) {
                if (b.tipo.equals("OGNI") && n < 150) {
                    Intent i = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", "OGNI")
                            .putExtra("d_id", a.id).putExtra("d_minuti", b.s("minuti"));
                    sveglia(am, Regole.prossimoOgni(ora.getTimeInMillis(), b.n("minuti", 60)),
                            PendingIntent.getForegroundService(c, ++n, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
                }
                if (!b.tipo.equals("ORA")) continue;
                int tra = Regole.traQuanto(b.s("ora"), b.s("giorni"), giorno, minuti);
                if (tra < 0 || n >= 150) continue;
                Calendar q = (Calendar) ora.clone();
                q.set(Calendar.SECOND, 0); q.set(Calendar.MILLISECOND, 0);
                q.add(Calendar.MINUTE, tra);
                Intent i = new Intent(c, Motore.class).setAction(EVENTO).putExtra("tipo", "ORA")
                        .putExtra("d_id", a.id).putExtra("d_ora", b.s("ora"));
                PendingIntent p = PendingIntent.getForegroundService(c, ++n, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                sveglia(am, q.getTimeInMillis(), p);
            }
        }
    }

    private static void sveglia(AlarmManager am, long quando, PendingIntent p) {
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, p);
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
    /** Serve l'accesso alle notifiche: senza, risulta «non suona». */
    @Override public boolean musicaDi(String app) {
        try {
            for (android.media.session.MediaController m : getSystemService(android.media.session.MediaSessionManager.class)
                    .getActiveSessions(new android.content.ComponentName(this, Notifiche.class))) {
                android.media.session.PlaybackState s = m.getPlaybackState();
                if (m.getPackageName().equals(app) && s != null && (s.getState() == android.media.session.PlaybackState.STATE_PLAYING
                        || s.getState() == android.media.session.PlaybackState.STATE_BUFFERING)) return true;
            }
        } catch (SecurityException e) { /* accesso non dato */ }
        return false;
    }
    @Override public int minuti() { Calendar c = Calendar.getInstance(); return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
    @Override public int giorno() { return (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7; }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onDestroy() {
        io.removeCallbacks(novita);
        if (sincronia != null) android.content.ContentResolver.removeStatusChangeListener(sincronia);
        if (extra != null) extra.ferma();
        if (Build.VERSION.SDK_INT >= 31 && ascoltaChiamate != null) audio.removeOnModeChangedListener((AudioManager.OnModeChangedListener) ascoltaChiamate);
        getSystemService(SensorManager.class).unregisterListener(prossimita);
        getSystemService(SensorManager.class).unregisterListener(luminosita);
        unregisterReceiver(ascolta);
        unregisterReceiver(pacchetti);
        getSystemService(CameraManager.class).unregisterAvailabilityCallback(usoCamera);
        audio.unregisterAudioRecordingCallback(usoMicrofono);
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(reteVpn);
        getSystemService(SensorManager.class).unregisterListener(sensore);
        getSystemService(CameraManager.class).unregisterTorchCallback(luce);
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(principale);
        getContentResolver().unregisterContentObserver(volumi);
        audio.unregisterAudioPlaybackCallback(suoni);
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(rete);
        coda.shutdownNow();
        super.onDestroy();
    }
}
