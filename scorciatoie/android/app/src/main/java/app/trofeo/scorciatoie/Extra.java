package app.trofeo.scorciatoie;

import android.content.BroadcastReceiver;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.PixelFormat;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Gli ascolti che toccano dati personali (posizione, nome del Wi-Fi, SMS, calendario) e il pulsante fluttuante.
 * Ognuno si accende SOLO se un'automazione accesa lo usa e ha il permesso; niente viene salvato o mandato.
 */
final class Extra {
    private final Context c;
    private final Consumer<Regole.Evento> arriva;
    private final Handler io = new Handler(Looper.getMainLooper());

    private final ServerLocale server;
    Extra(Context c, Consumer<Regole.Evento> arriva) { this.c = c; this.arriva = arriva; server = new ServerLocale(c); }

    private Sentinelle sentinelle;

    void giroInternet() { if (sentinelle != null) sentinelle.giroInternet(); }

    void controllaSonno() { if (sentinelle != null) sentinelle.controllaSonno(); }

    void aggiorna() {
        if (sentinelle == null) sentinelle = new Sentinelle(c, arriva);
        sentinelle.aggiorna();
        componente(Assistente.class, usa("ASSISTENTE"));
        Accesso.ascoltaCuffie(usa("TASTO_CUFFIE"));
        posizione(usa("ZONA_ENTRA", "ZONA_ESCI", "S_ZONA"));
        wifi(usa("WIFI_NOME_ON", "WIFI_NOME_OFF", "S_WIFI_NOME"));
        sms(usa("SMS_ARRIVA"));
        calendario(usa("CAL_INIZIO", "CAL_FINE"));
        pulsanti();
        server.imposta(usa("WEBHOOK"));
        smsUsciti(usa("SMS_INVIATO"));
        nuoveFoto(usa("FOTO_SCATTATA"));
        Accesso.ascoltaVolume(usa("TASTO_VOLUME"));
        Accesso.ascoltaSchermo(usa("CLIC"), usa("TESTO_COMPARE"), usa("POPUP"));
        Accesso.ascoltaTastiera(usa("TASTIERA_ON") || usa("TASTIERA_OFF") || usa("S_TASTIERA"));
        schermate(usa("SCHERMATA"));
        spotify(usa("SPOTIFY_BRANO", "SPOTIFY_PARTE", "SPOTIFY_FERMA"));
        shizuku(usa("SHIZUKU_ON", "SHIZUKU_OFF"));
        accessibilita(usa("ACCESSIBILITA_ON", "ACCESSIBILITA_OFF"));
        componente(FileRicevuto.class, usa("FILE_APERTO"));
        componente(FileRicevuto.Condividi.class, usa("FILE_CONDIVISO"));
        scorciatoieIcona();
        cartelle(usa("FILE_NUOVO"));
        auto(usa("AUTO_ON", "AUTO_OFF"));
        tether(usa("TETHER_USB_ON", "TETHER_USB_OFF"));
        impostazioniOsservate(usa("IMPOSTAZIONE_CAMBIATA"));
        misure(usa("CRONO_SUPERA", "DATI_SUPERA"));
    }

    void ferma() {
        if (sentinelle != null) sentinelle.ferma();
        Accesso.ascoltaCuffie(false);
        posizione(false); wifi(false); sms(false); calendario(false);
        Accesso.ascoltaVolume(false);
        Accesso.ascoltaSchermo(false, false, false);
        Accesso.ascoltaTastiera(false);
        schermate(false); spotify(false); shizuku(false); accessibilita(false);
        nuoveFoto(false);
        cartelle(false);
        auto(false); tether(false); impostazioniOsservate(false); misure(false);
        server.imposta(false);
        smsUsciti(false);
        for (View v : mostrati.values()) c.getSystemService(WindowManager.class).removeView(v);
        mostrati.clear();
    }

    private boolean usa(String... tipi) {
        for (Automazione a : App.tutte(c)) {
            if (!a.attiva) continue;
            for (String t : tipi) {
                for (Blocco b : a.quando) if (b.tipo.equals(t)) return true;
                for (Blocco b : a.se) if (b.tipo.equals(t)) return true;
                for (Blocco b : a.fai) if (b.s("c_tipo").equals(t)) return true;
            }
        }
        return false;
    }

    // ---- cartelle: si guardano una volta al minuto, solo quelle scelte ----

    private final Map<String, Cartelle> controllate = new HashMap<>();
    private java.util.concurrent.ScheduledExecutorService giro;

    private synchronized void cartelle(boolean serve) {
        if (serve == (giro != null)) return;
        if (!serve) { giro.shutdownNow(); giro = null; controllate.clear(); return; }
        giro = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        giro.scheduleWithFixedDelay(this::guardaCartelle, 2, 30, java.util.concurrent.TimeUnit.SECONDS);
    }

    private synchronized void guardaCartelle() {
        java.util.Set<String> volute = new java.util.HashSet<>();
        for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando)
            if (b.tipo.equals("FILE_NUOVO") && !b.s("cartella").isEmpty()) volute.add(b.s("cartella"));
        controllate.keySet().retainAll(volute);
        for (String cartella : volute) {
            try {
                Uri albero = Uri.parse(cartella);
                Uri figli = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(albero, android.provider.DocumentsContract.getTreeDocumentId(albero));
                Map<String, String> firme = new HashMap<>(), nomi = new HashMap<>();
                try (android.database.Cursor q = c.getContentResolver().query(figli, new String[]{
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED, android.provider.DocumentsContract.Document.COLUMN_SIZE,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE}, null, null, null)) {
                    if (q == null) continue;
                    while (q.moveToNext() && firme.size() < 2000) {
                        if (android.provider.DocumentsContract.Document.MIME_TYPE_DIR.equals(q.getString(4))) continue;
                        firme.put(q.getString(0), q.getLong(2) + "/" + q.getLong(3));
                        nomi.put(q.getString(0), q.getString(1));
                    }
                }
                Cartelle k = controllate.get(cartella);
                if (k == null) controllate.put(cartella, k = new Cartelle());
                int quanti = 0;
                for (String id : k.controlla(firme)) {
                    if (++quanti > 5) break;
                    Regole.Evento e = new Regole.Evento("FILE_NUOVO", "cartella", cartella, "testo", String.valueOf(nomi.get(id)),
                            "documento", android.provider.DocumentsContract.buildDocumentUriUsingTree(albero, id).toString());
                    io.post(() -> arriva.accept(e));
                }
            } catch (RuntimeException x) { controllate.remove(cartella); }   // cartella sparita o permesso tolto
        }
    }

    // ---- Android Auto ----

    private static final String AUTO = "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED";

    /** Lo chiede ad Android Auto stesso (0 = non collegato). Senza Android Auto: no. */
    static boolean inAuto(Context c) {
        try (Cursor q = c.getContentResolver().query(Uri.parse("content://androidx.car.app.connection"), new String[]{"CarConnectionState"}, null, null, null)) {
            return q != null && q.moveToFirst() && q.getInt(0) != 0;
        } catch (RuntimeException e) { return false; }
    }

    private BroadcastReceiver ascoltaAuto;
    private boolean eraInAuto;

    private void auto(boolean serve) {
        if (serve == (ascoltaAuto != null)) return;
        if (!serve) { c.unregisterReceiver(ascoltaAuto); ascoltaAuto = null; return; }
        eraInAuto = inAuto(c);
        ascoltaAuto = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                // l'avviso dice solo «guarda»: lo stato si rilegge, così un avviso finto non fa niente
                boolean ora = inAuto(c);
                if (ora != eraInAuto) { eraInAuto = ora; arriva.accept(new Regole.Evento(ora ? "AUTO_ON" : "AUTO_OFF")); }
            }
        };
        c.registerReceiver(ascoltaAuto, new IntentFilter(AUTO), Context.RECEIVER_EXPORTED);
    }

    // ---- internet via USB ----

    static final String TETHER = "android.net.conn.TETHER_STATE_CHANGED";

    static boolean tetherUsb(Intent i) {
        List<String> attive = i == null ? null : i.getStringArrayListExtra("tetherArray");
        if (attive != null) for (String n : attive) if (n.startsWith("rndis") || n.startsWith("usb") || n.startsWith("ncm")) return true;
        return false;
    }

    private BroadcastReceiver ascoltaTether;
    private boolean eraTether;

    private void tether(boolean serve) {
        if (serve == (ascoltaTether != null)) return;
        if (!serve) { c.unregisterReceiver(ascoltaTether); ascoltaTether = null; return; }
        ascoltaTether = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                boolean ora = tetherUsb(i);
                if (ora != eraTether) { eraTether = ora; if (!isInitialStickyBroadcast()) arriva.accept(new Regole.Evento(ora ? "TETHER_USB_ON" : "TETHER_USB_OFF")); }
            }
        };
        c.registerReceiver(ascoltaTether, new IntentFilter(TETHER), Context.RECEIVER_NOT_EXPORTED);
    }

    // ---- impostazioni di Android ----

    static String impostazione(Context c, String tabella, String nome) {
        try {
            String v = tabella.equals("secure") ? Settings.Secure.getString(c.getContentResolver(), nome)
                    : tabella.equals("global") ? Settings.Global.getString(c.getContentResolver(), nome)
                    : Settings.System.getString(c.getContentResolver(), nome);
            return v == null ? "" : v;
        } catch (RuntimeException riservata) { return ""; }
    }

    private final List<ContentObserver> osservatori = new ArrayList<>();
    private String osservate = "";

    private void impostazioniOsservate(boolean serve) {
        StringBuilder volute = new StringBuilder();
        if (serve) for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando)
            if (b.tipo.equals("IMPOSTAZIONE_CAMBIATA")) volute.append(b.s("tabella")).append(':').append(b.s("nome").trim()).append('\n');
        if (volute.toString().equals(osservate)) return;
        for (ContentObserver o : osservatori) c.getContentResolver().unregisterContentObserver(o);
        osservatori.clear();
        osservate = volute.toString();
        for (String riga : new HashSet<>(java.util.Arrays.asList(osservate.split("\n")))) {
            String[] p = riga.split(":", 2);
            if (p.length < 2 || p[1].isEmpty()) continue;
            Uri u = p[0].equals("secure") ? Settings.Secure.getUriFor(p[1]) : p[0].equals("global") ? Settings.Global.getUriFor(p[1]) : Settings.System.getUriFor(p[1]);
            ContentObserver o = new ContentObserver(io) {
                private String prima = impostazione(c, p[0], p[1]);
                @Override public void onChange(boolean mio) {
                    String ora = impostazione(c, p[0], p[1]);
                    if (ora.equals(prima)) return;
                    prima = ora;
                    arriva.accept(new Regole.Evento("IMPOSTAZIONE_CAMBIATA", "tabella", p[0], "nome", p[1], "testo", ora));
                }
            };
            try { c.getContentResolver().registerContentObserver(u, false, o); osservatori.add(o); }
            catch (SecurityException riservata) { App.nota("L'impostazione «" + p[1] + "» non si può osservare"); }
        }
    }

    // ---- cronometri e dati: un'occhiata ogni 5 secondi, solo se servono ----

    private final Soglie soglie = new Soglie();
    private boolean misurando;
    private final Runnable misura = new Runnable() {
        @Override public void run() {
            for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando) {
                if (b.tipo.equals("CRONO_SUPERA")) {
                    long da = c.getSharedPreferences("cronometri", Context.MODE_PRIVATE).getLong(b.s("crono").trim(), -1);
                    long passati = da < 0 ? 0 : (android.os.SystemClock.elapsedRealtime() - da) / 1000;
                    if (soglie.appenaSuperata("c|" + b.s("crono").trim() + "|" + b.s("secondi"), passati, b.n("secondi", 60)))
                        arriva.accept(new Regole.Evento("CRONO_SUPERA", "crono", b.s("crono").trim(), "secondi", b.s("secondi")));
                } else if (b.tipo.equals("DATI_SUPERA")) {
                    long mb = (android.net.TrafficStats.getMobileRxBytes() + android.net.TrafficStats.getMobileTxBytes()) / 1_000_000;
                    if (soglie.appenaSuperata("d|" + b.s("mb"), mb, b.n("mb", 500)))
                        arriva.accept(new Regole.Evento("DATI_SUPERA", "mb", b.s("mb")));
                }
            }
            io.postDelayed(this, 5000);
        }
    };

    private void misure(boolean serve) {
        if (serve == misurando) return;
        misurando = serve;
        if (serve) io.post(misura);
        else { io.removeCallbacks(misura); soglie.dimentica(); }
    }

    // ---- posizione ----

    private boolean cercaPosizione;
    private Location dove;
    private final Map<String, Boolean> dentro = new HashMap<>();

    private final LocationListener posizioni = new LocationListener() {
        @Override public void onLocationChanged(Location l) {
            if (l.getAccuracy() > 500) return;      // troppo vaga per decidere
            dove = l;
            for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando) {
                if (!b.tipo.equals("ZONA_ENTRA") && !b.tipo.equals("ZONA_ESCI")) continue;
                String k = b.s("zona") + "|" + b.s("raggio");
                Boolean prima = dentro.get(k);
                Boolean ora = Regole.inZona(l.getLatitude(), l.getLongitude(), b.s("zona"), b.n("raggio", 200), prima);
                if (ora == null || ora.equals(prima)) continue;
                dentro.put(k, ora);
                if (prima != null) arriva.accept(new Regole.Evento(ora ? "ZONA_ENTRA" : "ZONA_ESCI", "zona", b.s("zona"), "raggio", b.s("raggio")));
            }
        }
        @Override public void onProviderDisabled(String p) { }
        @Override public void onProviderEnabled(String p) { }
    };

    private void posizione(boolean serve) {
        if (serve == cercaPosizione) return;
        LocationManager lm = c.getSystemService(LocationManager.class);
        if (!serve) { lm.removeUpdates(posizioni); cercaPosizione = false; dove = null; dentro.clear(); return; }
        try {
            List<String> p = lm.getProviders(true);
            boolean fusa = Build.VERSION.SDK_INT >= 31 && p.contains(LocationManager.FUSED_PROVIDER);
            for (String x : new String[]{fusa ? LocationManager.FUSED_PROVIDER : LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER})
                if (p.contains(x)) { lm.requestLocationUpdates(x, 120_000, 30, posizioni, Looper.getMainLooper()); cercaPosizione = true; }
        } catch (SecurityException e) { App.nota("Manca il permesso: posizione"); }
    }

    /** "lat,lon" dell'ultima posizione, "" se non si sa. */
    String qui() { return dove == null ? "" : dove.getLatitude() + "," + dove.getLongitude(); }

    // ---- nome del Wi-Fi ----

    private ConnectivityManager.NetworkCallback reteWifi;
    private volatile String nomeWifi = "";

    String wifi() { return nomeWifi; }

    @SuppressWarnings("deprecation")
    private static String pulito(WifiInfo i) {
        String s = i == null ? null : i.getSSID();
        if (s == null || s.equals(WifiManager.UNKNOWN_SSID) || s.equals("<unknown ssid>")) return "";
        return s.length() > 1 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }

    private void nuovoNome(String n) {
        if (n.equals(nomeWifi)) return;
        String prima = nomeWifi;
        nomeWifi = n;
        if (!prima.isEmpty()) arriva.accept(new Regole.Evento("WIFI_NOME_OFF", "nome", prima));
        if (!n.isEmpty()) arriva.accept(new Regole.Evento("WIFI_NOME_ON", "nome", n));
    }

    private void wifi(boolean serve) {
        if (serve == (reteWifi != null)) return;
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        if (!serve) { cm.unregisterNetworkCallback(reteWifi); reteWifi = null; nomeWifi = ""; return; }
        if (Build.VERSION.SDK_INT >= 31) {
            reteWifi = new ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO) {
                @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities k) {
                    if (k.getTransportInfo() instanceof WifiInfo) { String s = pulito((WifiInfo) k.getTransportInfo()); if (!s.isEmpty()) io.post(() -> nuovoNome(s)); }
                }
                @Override public void onLost(Network n) { io.post(() -> nuovoNome("")); }
            };
        } else {
            reteWifi = new ConnectivityManager.NetworkCallback() {
                @SuppressWarnings("deprecation")
                @Override public void onAvailable(Network n) {
                    io.postDelayed(() -> nuovoNome(pulito(c.getSystemService(WifiManager.class).getConnectionInfo())), 1500);
                }
                @Override public void onLost(Network n) { io.post(() -> nuovoNome("")); }
            };
        }
        cm.registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), reteWifi);
    }

    // ---- SMS in arrivo ----

    private BroadcastReceiver messaggi;

    private void sms(boolean serve) {
        if (serve == (messaggi != null)) return;
        if (!serve) { c.unregisterReceiver(messaggi); messaggi = null; return; }
        messaggi = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                SmsMessage[] m = Telephony.Sms.Intents.getMessagesFromIntent(i);
                if (m == null || m.length == 0) return;
                StringBuilder t = new StringBuilder();
                for (SmsMessage s : m) if (s.getMessageBody() != null) t.append(s.getMessageBody());
                String da = String.valueOf(m[0].getOriginatingAddress());
                arriva.accept(new Regole.Evento("SMS_ARRIVA", "da", da, "testo", t.length() > 500 ? t.substring(0, 500) : t.toString()));
            }
        };
        // solo il sistema telefonico può mandarlo (permesso BROADCAST_SMS richiesto a chi trasmette)
        IntentFilter f = new IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(messaggi, f, "android.permission.BROADCAST_SMS", io, Context.RECEIVER_EXPORTED);
        else c.registerReceiver(messaggi, f, "android.permission.BROADCAST_SMS", io);
    }

    // ---- SMS inviati ----

    private ContentObserver usciti;
    private long ultimoSms;

    private void smsUsciti(boolean serve) {
        if (serve == (usciti != null)) return;
        if (!serve) { c.getContentResolver().unregisterContentObserver(usciti); usciti = null; return; }
        if (c.checkSelfPermission(android.Manifest.permission.READ_SMS) != 0) return;
        ultimoSms = System.currentTimeMillis();
        usciti = new ContentObserver(io) {
            @Override public void onChange(boolean x, Uri u) {
                try (Cursor q = c.getContentResolver().query(Telephony.Sms.Sent.CONTENT_URI, new String[]{"date", "address", "body"},
                        "date>?", new String[]{String.valueOf(ultimoSms)}, "date DESC")) {
                    if (q == null || !q.moveToFirst()) return;
                    ultimoSms = q.getLong(0);
                    String t = String.valueOf(q.getString(2));
                    arriva.accept(new Regole.Evento("SMS_INVIATO", "da", String.valueOf(q.getString(1)), "testo", t.length() > 500 ? t.substring(0, 500) : t));
                } catch (RuntimeException e) { /* permesso tolto */ }
            }
        };
        c.getContentResolver().registerContentObserver(Uri.parse("content://sms"), true, usciti);
    }

    // ---- foto nuove ----

    private ContentObserver galleria;
    private long ultimaFoto;

    private void nuoveFoto(boolean serve) {
        if (serve == (galleria != null)) return;
        if (!serve) { c.getContentResolver().unregisterContentObserver(galleria); galleria = null; return; }
        ultimaFoto = System.currentTimeMillis() / 1000;
        galleria = new ContentObserver(io) {
            @Override public void onChange(boolean x, Uri u) {
                // solo foto della fotocamera appena aggiunte
                try (Cursor q = c.getContentResolver().query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        new String[]{android.provider.MediaStore.Images.Media.DATE_ADDED},
                        android.provider.MediaStore.Images.Media.DATE_ADDED + ">? AND " + android.provider.MediaStore.MediaColumns.RELATIVE_PATH + " LIKE 'DCIM/%'",
                        new String[]{String.valueOf(ultimaFoto)}, android.provider.MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                    if (q == null || !q.moveToFirst()) return;
                    ultimaFoto = q.getLong(0);
                    arriva.accept(new Regole.Evento("FOTO_SCATTATA"));
                } catch (RuntimeException e) { /* permesso tolto */ }
            }
        };
        c.getContentResolver().registerContentObserver(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, galleria);
    }

    // ---- screenshot ----

    private ContentObserver catture;
    private long ultimaCattura;

    private void schermate(boolean serve) {
        if (serve == (catture != null)) return;
        if (!serve) { c.getContentResolver().unregisterContentObserver(catture); catture = null; return; }
        ultimaCattura = System.currentTimeMillis() / 1000 - 1;
        catture = new ContentObserver(io) {
            @Override public void onChange(boolean x, Uri u) {
                try (Cursor q = c.getContentResolver().query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        new String[]{android.provider.MediaStore.Images.Media.DATE_ADDED, android.provider.MediaStore.Images.Media._ID},
                        android.provider.MediaStore.Images.Media.DATE_ADDED + ">? AND " + android.provider.MediaStore.MediaColumns.RELATIVE_PATH + " LIKE '%Screenshots%'",
                        new String[]{String.valueOf(ultimaCattura)}, android.provider.MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                    if (q == null || !q.moveToFirst()) return;
                    ultimaCattura = q.getLong(0);
                    leggiCattura(ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q.getLong(1)));
                } catch (RuntimeException e) { /* permesso tolto */ }
            }
        };
        c.getContentResolver().registerContentObserver(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, catture);
    }

    /** Il testo si legge (sul telefono) solo se un'automazione cerca una parola nello screenshot. */
    private void leggiCattura(Uri u) {
        boolean leggere = false;
        for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando) leggere |= b.tipo.equals("SCHERMATA") && !b.s("contiene").isEmpty();
        if (!leggere) { arriva.accept(new Regole.Evento("SCHERMATA")); return; }
        new Thread(() -> {
            String testo = "";
            try {
                Thread.sleep(800);      // il file può non essere ancora completo
                android.graphics.Bitmap bm = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.getContentResolver(), u),
                        (d, i, s) -> d.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE));
                testo = Tess.leggi(c, bm, "ita");
            } catch (Exception e) { App.nota("Non riesco a leggere lo screenshot"); }
            String letto = testo.length() > 2000 ? testo.substring(0, 2000) : testo;
            io.post(() -> arriva.accept(new Regole.Evento("SCHERMATA", "testo", letto)));
        }).start();
    }

    // ---- Spotify ----

    private BroadcastReceiver musica;
    private Boolean suona;
    private String brano = "";

    private void spotify(boolean serve) {
        if (serve == (musica != null)) return;
        if (!serve) { c.unregisterReceiver(musica); musica = null; suona = null; brano = ""; return; }
        musica = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                String nome;
                boolean cambiaStato, ora;
                try {
                    String artista = i.getStringExtra("artist"), titolo = i.getStringExtra("track");
                    nome = artista == null && titolo == null ? "" : artista + " - " + titolo;
                    cambiaStato = i.hasExtra("playing");
                    ora = i.getBooleanExtra("playing", false);
                } catch (RuntimeException e) { return; }
                if (nome.length() > 300) nome = nome.substring(0, 300);
                if (!nome.isEmpty() && !nome.equals(brano)) { brano = nome; arriva.accept(new Regole.Evento("SPOTIFY_BRANO", "testo", nome)); }
                if (cambiaStato && (suona == null || suona != ora)) {
                    suona = ora;
                    arriva.accept(new Regole.Evento(ora ? "SPOTIFY_PARTE" : "SPOTIFY_FERMA", "testo", brano));
                }
            }
        };
        IntentFilter f = new IntentFilter("com.spotify.music.metadatachanged");
        f.addAction("com.spotify.music.playbackstatechanged");
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(musica, f, Context.RECEIVER_EXPORTED);
        else c.registerReceiver(musica, f);
    }

    // ---- Shizuku ----

    private boolean ascoltoShizuku;
    private final rikka.shizuku.Shizuku.OnBinderReceivedListener avviato = () -> io.post(() -> shizukuE(true));
    private final rikka.shizuku.Shizuku.OnBinderDeadListener fermato = () -> io.post(() -> shizukuE(false));
    private boolean shizukuVivo;

    private void shizukuE(boolean vivo) {
        if (vivo == shizukuVivo) return;
        shizukuVivo = vivo;
        arriva.accept(new Regole.Evento(vivo ? "SHIZUKU_ON" : "SHIZUKU_OFF"));
    }

    private void shizuku(boolean serve) {
        if (serve == ascoltoShizuku) return;
        ascoltoShizuku = serve;
        if (serve) {
            shizukuVivo = Shz.acceso();
            rikka.shizuku.Shizuku.addBinderReceivedListener(avviato);
            rikka.shizuku.Shizuku.addBinderDeadListener(fermato);
        } else {
            rikka.shizuku.Shizuku.removeBinderReceivedListener(avviato);
            rikka.shizuku.Shizuku.removeBinderDeadListener(fermato);
        }
    }

    // ---- accessibilità accesa o spenta ----

    private ContentObserver accessi;
    private boolean accessoAcceso;

    private boolean accessoOra() {
        String s = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(c.getPackageName() + "/");
    }

    private void accessibilita(boolean serve) {
        if (serve == (accessi != null)) return;
        if (!serve) { c.getContentResolver().unregisterContentObserver(accessi); accessi = null; return; }
        accessoAcceso = accessoOra();
        accessi = new ContentObserver(io) {
            @Override public void onChange(boolean x, Uri u) {
                boolean ora = accessoOra();
                if (ora == accessoAcceso) return;
                accessoAcceso = ora;
                arriva.accept(new Regole.Evento(ora ? "ACCESSIBILITA_ON" : "ACCESSIBILITA_OFF"));
            }
        };
        c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, accessi);
    }

    // ---- «apri con» / «condividi» e pressione lunga sull'icona ----

    private void componente(Class<?> quale, boolean serve) {
        android.content.pm.PackageManager pm = c.getPackageManager();
        android.content.ComponentName n = new android.content.ComponentName(c, quale);
        int voluto = serve ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        if (pm.getComponentEnabledSetting(n) != voluto) pm.setComponentEnabledSetting(n, voluto, android.content.pm.PackageManager.DONT_KILL_APP);
    }

    private void scorciatoieIcona() {
        List<android.content.pm.ShortcutInfo> l = new ArrayList<>();
        for (Automazione a : App.tutte(c)) if (a.attiva && l.size() < 4) for (Blocco b : a.quando) {
            if (!b.tipo.equals("ICONA_LUNGA")) continue;
            String nome = a.nome.trim().isEmpty() ? "Scorciatoia" : a.nome;
            l.add(new android.content.pm.ShortcutInfo.Builder(c, "lunga_" + a.id).setShortLabel(nome)
                    .setIcon(android.graphics.drawable.Icon.createWithResource(c, R.drawable.ic_tasto))
                    .setIntent(new Intent(c, Scorciatoia.class).setAction(Intent.ACTION_VIEW).putExtra("id", a.id).putExtra("lunga", true)).build());
            break;
        }
        try { c.getSystemService(android.content.pm.ShortcutManager.class).setDynamicShortcuts(l); }
        catch (RuntimeException e) { App.nota("Non riesco ad aggiungere le scorciatoie all'icona"); }
    }

    // ---- calendario ----

    private ContentObserver agenda;

    private void calendario(boolean serve) {
        if (serve == (agenda != null)) return;
        if (!serve) { c.getContentResolver().unregisterContentObserver(agenda); agenda = null; return; }
        agenda = new ContentObserver(io) {
            @Override public void onChange(boolean io, Uri u) { Motore.programma(c); }
        };
        try { c.getContentResolver().registerContentObserver(CalendarContract.CONTENT_URI, true, agenda); Motore.programma(c); }
        catch (SecurityException e) { agenda = null; App.nota("Manca il permesso: calendario"); }
    }

    static final class Impegno {
        final long inizio, fine; final String titolo;
        Impegno(long i, long f, String t) { inizio = i; fine = f; titolo = t; }
    }

    /** Gli impegni (non di tutto il giorno) tra «da» e «a». Vuoto se manca il permesso. */
    static List<Impegno> impegni(Context c, long da, long a) {
        List<Impegno> l = new ArrayList<>();
        Uri.Builder u = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(u, da);
        ContentUris.appendId(u, a);
        try (Cursor q = c.getContentResolver().query(u.build(), new String[]{CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.TITLE}, CalendarContract.Instances.ALL_DAY + "=0", null, CalendarContract.Instances.BEGIN)) {
            while (q != null && q.moveToNext() && l.size() < 50)
                l.add(new Impegno(q.getLong(0), q.getLong(1), q.getString(2) == null ? "" : q.getString(2)));
        } catch (SecurityException e) { /* permesso non dato */ }
        return l;
    }

    // ---- pulsante fluttuante ----

    private final Map<String, View> mostrati = new HashMap<>();

    private void pulsanti() {
        Map<String, String> voluti = new HashMap<>();
        if (Settings.canDrawOverlays(c)) for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando)
            if (b.tipo.equals("FLUTTUANTE") && voluti.size() < 4) voluti.put(a.id, a.nome);
        WindowManager wm = c.getSystemService(WindowManager.class);
        for (String id : new HashSet<>(mostrati.keySet())) if (!voluti.containsKey(id)) wm.removeView(mostrati.remove(id));
        int posto = mostrati.size();
        for (Map.Entry<String, String> e : voluti.entrySet()) {
            if (mostrati.containsKey(e.getKey())) continue;
            try { mostrati.put(e.getKey(), pulsante(wm, e.getKey(), e.getValue(), posto++)); }
            catch (RuntimeException x) { App.nota("Non riesco a mostrare il pulsante"); }
        }
    }

    private View pulsante(WindowManager wm, String id, String nome, int posto) {
        Stile s = new Stile(c);
        ImageView v = s.tondo("fulmine", Stile.colore(posto % 6), Stile.scuro(posto % 6), 54);
        v.setContentDescription(nome);
        v.setAlpha(0.92f);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(s.dp(54), s.dp(54), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.x = s.dp(8); p.y = s.dp(160 + 66 * posto);
        v.setOnTouchListener(new View.OnTouchListener() {
            float x0, y0; int px, py; boolean spostato;
            @Override public boolean onTouch(View w, MotionEvent m) {
                switch (m.getAction()) {
                    case MotionEvent.ACTION_DOWN: x0 = m.getRawX(); y0 = m.getRawY(); px = p.x; py = p.y; spostato = false; return true;
                    case MotionEvent.ACTION_MOVE:
                        spostato |= Math.abs(m.getRawX() - x0) > s.dp(10) || Math.abs(m.getRawY() - y0) > s.dp(10);
                        if (spostato) { p.x = px + (int) (m.getRawX() - x0); p.y = py + (int) (m.getRawY() - y0); wm.updateViewLayout(w, p); }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!spostato) { w.performClick(); arriva.accept(new Regole.Evento("FLUTTUANTE", "id", id)); }
                        return true;
                    default: return false;
                }
            }
        });
        wm.addView(v, p);
        return v;
    }
}
