package app.trofeo.scorciatoie;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;
import android.telephony.CellIdentity;
import android.telephony.CellInfo;
import android.telephony.SmsMessage;
import android.telephony.TelephonyManager;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Gli ascolti dell'ultimo gruppo: ognuno si accende solo se un'automazione accesa lo usa. */
final class Sentinelle {
    private final Context c;
    private final Consumer<Regole.Evento> arriva;
    private final Handler io = new Handler(Looper.getMainLooper());
    private final Soglie soglie = new Soglie();

    Sentinelle(Context c, Consumer<Regole.Evento> arriva) { this.c = c; this.arriva = arriva; }

    private List<Blocco> quando(String tipo) {
        List<Blocco> r = new ArrayList<>();
        for (Automazione a : App.tutte(c)) if (a.attiva) for (Blocco b : a.quando) if (b.tipo.equals(tipo)) r.add(b);
        return r;
    }

    void aggiorna() {
        sensori();
        movimento(!quando("MOVIMENTO").isEmpty());
        smsDati();
        giro(!quando("CELLA_ENTRA").isEmpty() || !quando("RETE_MOBILE").isEmpty() || !quando("SEGNALE").isEmpty());
        meteo(!quando("METEO_CAMBIA").isEmpty());
        registro(!quando("REGISTRO_SISTEMA").isEmpty());
    }

    void ferma() {
        c.getSystemService(SensorManager.class).unregisterListener(sensore);
        accesi = "";
        movimento(false);
        giro(false); meteo(false); registro(false);
        if (sms != null) { c.unregisterReceiver(sms); sms = null; porte = ""; }
    }

    // ---- sensori con un valore ----

    private static final Map<String, Integer> SENSORI = Map.of("pressione (hPa)", Sensor.TYPE_PRESSURE, "umidità (%)", Sensor.TYPE_RELATIVE_HUMIDITY,
            "temperatura (°C)", Sensor.TYPE_AMBIENT_TEMPERATURE, "campo magnetico (µT)", Sensor.TYPE_MAGNETIC_FIELD);
    private String accesi = "";

    private final SensorEventListener sensore = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent s) {
            double v = s.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD
                    ? Math.sqrt(s.values[0] * s.values[0] + s.values[1] * s.values[1] + s.values[2] * s.values[2]) : s.values[0];
            for (Blocco b : quando("SENSORE_VALORE")) {
                Integer tipo = SENSORI.get(b.s("sensore"));
                if (tipo == null || tipo != s.sensor.getType()) continue;
                boolean sotto = b.s("verso").equals("sotto");
                long x = Math.round(v), limite = b.n("valore", 0);
                if (soglie.appenaSuperata("s|" + b.s("sensore") + b.s("verso") + limite, sotto ? -x : x, sotto ? -limite + 1 : limite + 1))
                    arriva.accept(new Regole.Evento("SENSORE_VALORE", "sensore", b.s("sensore"), "verso", b.s("verso"), "valore", b.s("valore")));
            }
        }
        @Override public void onAccuracyChanged(Sensor s, int a) { }
    };

    private void sensori() {
        StringBuilder voluti = new StringBuilder();
        for (Blocco b : quando("SENSORE_VALORE")) voluti.append(b.s("sensore")).append(';');
        if (voluti.toString().equals(accesi)) return;
        SensorManager m = c.getSystemService(SensorManager.class);
        m.unregisterListener(sensore);
        accesi = voluti.toString();
        for (Map.Entry<String, Integer> e : SENSORI.entrySet()) if (accesi.contains(e.getKey())) {
            Sensor x = m.getDefaultSensor(e.getValue());
            if (x == null) App.nota("Questo telefono non ha il sensore: " + e.getKey());
            else m.registerListener(sensore, x, SensorManager.SENSOR_DELAY_NORMAL, io);
        }
    }

    // ---- movimento (sensore di Android, non consuma) ----

    private boolean cercaMovimento;
    private final TriggerEventListener mosso = new TriggerEventListener() {
        @Override public void onTrigger(TriggerEvent e) {
            io.post(() -> {
                if (!cercaMovimento) return;
                arriva.accept(new Regole.Evento("MOVIMENTO"));
                chiediMovimento();          // il sensore avvisa una volta sola: si richiede
            });
        }
    };

    private void chiediMovimento() {
        SensorManager m = c.getSystemService(SensorManager.class);
        Sensor s = m.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
        if (s != null) m.requestTriggerSensor(mosso, s);
    }

    private void movimento(boolean serve) {
        if (serve == cercaMovimento) return;
        cercaMovimento = serve;
        if (serve) chiediMovimento();
        else {
            SensorManager m = c.getSystemService(SensorManager.class);
            Sensor s = m.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
            if (s != null) m.cancelTriggerSensor(mosso, s);
        }
    }

    // ---- SMS di dati, solo sulle porte scelte ----

    private BroadcastReceiver sms;
    private String porte = "";

    private void smsDati() {
        java.util.TreeSet<String> volute = new java.util.TreeSet<>();
        for (Blocco b : quando("SMS_DATI")) volute.add(String.valueOf(b.n("porta", 6000)));
        if (String.join(",", volute).equals(porte)) return;
        if (sms != null) { c.unregisterReceiver(sms); sms = null; }
        porte = String.join(",", volute);
        if (volute.isEmpty()) return;
        sms = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                StringBuilder testo = new StringBuilder();
                Object[] pdu = (Object[]) i.getSerializableExtra("pdus");
                if (pdu == null || i.getData() == null) return;
                for (Object p : pdu) {
                    SmsMessage m = SmsMessage.createFromPdu((byte[]) p, i.getStringExtra("format"));
                    if (m != null && m.getUserData() != null) testo.append(new String(m.getUserData(), StandardCharsets.UTF_8));
                }
                arriva.accept(new Regole.Evento("SMS_DATI", "porta", String.valueOf(i.getData().getPort()), "testo", testo.toString()));
            }
        };
        IntentFilter f = new IntentFilter("android.intent.action.DATA_SMS_RECEIVED");
        f.addDataScheme("sms");
        for (String p : volute) f.addDataAuthority("*", p);
        // solo il sistema (che ha BROADCAST_SMS) può mandare questo avviso
        c.registerReceiver(sms, f, android.Manifest.permission.BROADCAST_SMS, io, Context.RECEIVER_EXPORTED);
    }

    // ---- cella, tipo di rete, segnale: un'occhiata ogni 20 secondi ----

    private boolean girando;
    private String cellaPrima, retePrima;
    private final Runnable occhiata = new Runnable() {
        @Override public void run() {
            if (!quando("CELLA_ENTRA").isEmpty()) {
                String ora = cella(c);
                if (!ora.isEmpty()) {
                    if (cellaPrima != null && !ora.equals(cellaPrima)) arriva.accept(new Regole.Evento("CELLA_ENTRA", "testo", ora));
                    cellaPrima = ora;
                }
            }
            if (!quando("RETE_MOBILE").isEmpty()) {
                String ora = reteMobile(c);
                if (!ora.isEmpty()) {
                    if (retePrima != null && !ora.equals(retePrima)) arriva.accept(new Regole.Evento("RETE_MOBILE", "testo", ora));
                    retePrima = ora;
                }
            }
            int tacche = segnale(c);
            if (tacche >= 0) for (Blocco b : quando("SEGNALE")) {
                boolean sotto = b.s("verso").equals("sotto");
                int limite = b.n("tacche", 2);
                if (soglie.appenaSuperata("g|" + b.s("verso") + limite, sotto ? -tacche : tacche, sotto ? -limite + 1 : limite + 1))
                    arriva.accept(new Regole.Evento("SEGNALE", "verso", b.s("verso"), "tacche", b.s("tacche")));
            }
            io.postDelayed(this, 20_000);
        }
    };

    private void giro(boolean serve) {
        if (serve == girando) return;
        girando = serve;
        if (serve) io.post(occhiata);
        else { io.removeCallbacks(occhiata); cellaPrima = null; retePrima = null; }
    }

    /** Un nome per la cella a cui si è agganciati. "" se non si sa. */
    static String cella(Context c) {
        try {
            for (CellInfo i : c.getSystemService(TelephonyManager.class).getAllCellInfo()) {
                if (!i.isRegistered()) continue;
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    CellIdentity id = i instanceof android.telephony.CellInfoLte ? ((android.telephony.CellInfoLte) i).getCellIdentity()
                            : i instanceof android.telephony.CellInfoGsm ? ((android.telephony.CellInfoGsm) i).getCellIdentity()
                            : i instanceof android.telephony.CellInfoWcdma ? ((android.telephony.CellInfoWcdma) i).getCellIdentity()
                            : i instanceof android.telephony.CellInfoNr ? ((android.telephony.CellInfoNr) i).getCellIdentity() : null;
                    if (id != null) return pulita(id.toString());
                }
            }
        } catch (SecurityException | NullPointerException e) { return ""; }
        return "";
    }

    /** Solo i numeri che identificano la cella (il resto, come il nome dell'operatore, può cambiare da solo). */
    private static String pulita(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(mCi|mNci|mCid|mTac|mLac|mMcc|mMnc)=?\\s*([0-9]+)").matcher(s);
        StringBuilder r = new StringBuilder();
        while (m.find()) r.append(m.group(1)).append(m.group(2)).append('-');
        return r.toString();
    }

    static String reteMobile(Context c) {
        try {
            switch (c.getSystemService(TelephonyManager.class).getDataNetworkType()) {
                case TelephonyManager.NETWORK_TYPE_NR: return "5G";
                case TelephonyManager.NETWORK_TYPE_LTE: return "4G";
                case TelephonyManager.NETWORK_TYPE_UNKNOWN: return "";
                case TelephonyManager.NETWORK_TYPE_GPRS: case TelephonyManager.NETWORK_TYPE_EDGE: case TelephonyManager.NETWORK_TYPE_GSM:
                case TelephonyManager.NETWORK_TYPE_CDMA: case TelephonyManager.NETWORK_TYPE_1xRTT: return "2G";
                default: return "3G";
            }
        } catch (SecurityException e) { return ""; }
    }

    static int segnale(Context c) {
        android.telephony.SignalStrength s = c.getSystemService(TelephonyManager.class).getSignalStrength();
        return s == null ? -1 : s.getLevel();
    }

    static String profiloLavoro(Context c) {
        UserManager u = c.getSystemService(UserManager.class);
        for (android.os.UserHandle h : u.getUserProfiles())
            if (!h.equals(android.os.Process.myUserHandle())) return u.isQuietModeEnabled(h) ? "in pausa" : "attivo";
        return "assente";
    }

    // ---- meteo: ogni mezz'ora, al servizio va solo il posto arrotondato ----

    private ScheduledExecutorService tempo;

    private void meteo(boolean serve) {
        if (serve == (tempo != null)) return;
        if (!serve) { tempo.shutdownNow(); tempo = null; return; }
        tempo = Executors.newSingleThreadScheduledExecutor();
        tempo.scheduleWithFixedDelay(() -> {
            for (Blocco b : quando("METEO_CAMBIA")) {
                try {
                    String cosa = b.s("cosa");
                    boolean pioggia = cosa.startsWith("comincia"), freddo = cosa.contains("freddo");
                    long v = pioggia ? "sì".equals(Meteo.chiedi(b.s("zona"), "sta piovendo")) ? 1 : 0 : Long.parseLong(Meteo.chiedi(b.s("zona"), "temperatura"));
                    long limite = pioggia ? 1 : b.n("gradi", 10);
                    if (soglie.appenaSuperata("m|" + b.s("zona") + cosa + limite, freddo ? -v : v, freddo ? -limite + 1 : pioggia ? 1 : limite + 1))
                        io.post(() -> arriva.accept(new Regole.Evento("METEO_CAMBIA", "zona", b.s("zona"), "cosa", cosa, "gradi", b.s("gradi"))));
                } catch (Exception e) { /* senza rete si riprova al giro dopo */ }
            }
        }, 5, 1800, TimeUnit.SECONDS);
    }

    // ---- registro di sistema (Shizuku): ogni 15 secondi, solo le righe nuove ----

    private ScheduledExecutorService righe;
    private final Map<String, Long> visto = new HashMap<>();

    private void registro(boolean serve) {
        if (serve == (righe != null)) return;
        if (!serve) { righe.shutdownNow(); righe = null; visto.clear(); return; }
        righe = Executors.newSingleThreadScheduledExecutor();
        righe.scheduleWithFixedDelay(() -> {
            for (Blocco b : quando("REGISTRO_SISTEMA")) {
                String cercato = b.s("contiene").trim();
                if (cercato.length() < 4) continue;
                long ora = System.currentTimeMillis() / 1000;
                Long da = visto.put(cercato, ora);
                if (da == null) continue;
                try {
                    // il testo cercato passa come variabile, mai dentro il comando
                    String r = Shz.esegui(c, "logcat -d -T " + da + ".000 | grep -v Scorciatoie | grep -F -i -m1 -- \"$CERCA\" || true", new String[]{"CERCA=" + cercato});
                    if (r != null && !r.trim().isEmpty()) io.post(() -> arriva.accept(new Regole.Evento("REGISTRO_SISTEMA", "cercato", cercato)));
                } catch (Exception e) { visto.remove(cercato); }
            }
        }, 15, 15, TimeUnit.SECONDS);
    }
}
