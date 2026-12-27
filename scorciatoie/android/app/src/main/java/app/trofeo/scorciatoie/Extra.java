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

    void aggiorna() {
        posizione(usa("ZONA_ENTRA", "ZONA_ESCI", "S_ZONA"));
        wifi(usa("WIFI_NOME_ON", "WIFI_NOME_OFF", "S_WIFI_NOME"));
        sms(usa("SMS_ARRIVA"));
        calendario(usa("CAL_INIZIO", "CAL_FINE"));
        pulsanti();
        server.imposta(usa("WEBHOOK"));
        smsUsciti(usa("SMS_INVIATO"));
        nuoveFoto(usa("FOTO_SCATTATA"));
        Accesso.ascoltaVolume(usa("TASTO_VOLUME"));
    }

    void ferma() {
        posizione(false); wifi(false); sms(false); calendario(false);
        Accesso.ascoltaVolume(false);
        nuoveFoto(false);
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
