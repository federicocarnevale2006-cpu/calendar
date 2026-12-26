package app.trofeo.scorciatoie;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * VPN che resta nel telefono: nel tunnel entrano solo le domande DNS, che escono cifrate (DNS su TLS, porta 853)
 * verso il server scelto. Tutto il resto del traffico non passa di qui.
 */
public final class DnsVpn extends VpnService {
    static final String SPEGNI = "spegni";
    private static final String IO_STESSO = "10.111.222.1", FINTO_DNS = "10.111.222.2";
    private static volatile boolean attivo;
    static boolean acceso() { return attivo; }

    private ParcelFileDescriptor tunnel;
    private ThreadPoolExecutor coda;
    private volatile String server = "";
    private volatile InetAddress[] indirizzi = new InetAddress[0];
    private final ThreadLocal<SSLSocket> linea = new ThreadLocal<>();

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null || SPEGNI.equals(i.getAction())) { spegni(); return START_NOT_STICKY; }
        String s = i.getStringExtra("server");
        PendingIntent apri = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent basta = PendingIntent.getService(this, 1, new Intent(this, DnsVpn.class).setAction(SPEGNI), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, App.CANALE_MOTORE).setSmallIcon(R.drawable.ic_tasto)
                .setContentTitle("DNS acceso: " + s).setContentIntent(apri).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Spegni", basta).build()).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED);
        else startForeground(2, n);
        if (!Dns.nomeValido(s) || prepare(this) != null) { App.nota("DNS: manca il permesso o indirizzo non valido"); spegni(); return START_NOT_STICKY; }
        chiudi();
        server = s;
        try {
            // l'app e' fuori dalla VPN: il suo traffico (e questa ricerca) usa la rete normale
            tunnel = new Builder().setSession("Scorciatoie DNS").setMtu(4096).setBlocking(true)
                    .addAddress(IO_STESSO, 32).addDnsServer(FINTO_DNS).addRoute(FINTO_DNS, 32)
                    .addDisallowedApplication(getPackageName()).setMetered(false).establish();
            if (tunnel == null) throw new IllegalStateException("VPN non concessa");
        } catch (Exception e) { App.nota("DNS non avviato: " + e.getMessage()); spegni(); return START_NOT_STICKY; }
        coda = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(128), new ThreadPoolExecutor.DiscardOldestPolicy());
        attivo = true;
        App.nota("DNS acceso (" + s + ")");
        Tasti.aggiorna(this);
        new Thread(this::leggi, "dns").start();
        return START_NOT_STICKY;
    }

    private void leggi() {
        ParcelFileDescriptor mio = tunnel;
        ThreadPoolExecutor esecutore = coda;
        byte[] buf = new byte[4096];
        try (FileInputStream in = new FileInputStream(mio.getFileDescriptor());
             FileOutputStream out = new FileOutputStream(mio.getFileDescriptor())) {
            while (tunnel == mio) {
                int n = in.read(buf);
                if (n <= 0) continue;
                byte[] pacchetto = java.util.Arrays.copyOf(buf, n);
                byte[] domanda = Dns.domanda(pacchetto, n);
                if (domanda == null) continue;
                esecutore.execute(() -> {
                    byte[] r = chiedi(domanda);
                    byte[] p = Dns.risposta(pacchetto, r != null ? r : Dns.errore(domanda));
                    if (p == null) return;
                    try { synchronized (out) { out.write(p); } } catch (Exception ignorato) { }
                });
            }
        } catch (Exception e) { if (tunnel == mio) App.nota("DNS interrotto"); }
    }

    private byte[] chiedi(byte[] domanda) {
        for (int prova = 0; prova < 2; prova++) {
            try {
                SSLSocket s = linea.get();
                if (s == null || s.isClosed()) { s = collega(); linea.set(s); }
                OutputStream out = s.getOutputStream();
                byte[] m = new byte[domanda.length + 2];
                m[0] = (byte) (domanda.length >> 8); m[1] = (byte) domanda.length;
                System.arraycopy(domanda, 0, m, 2, domanda.length);
                out.write(m); out.flush();
                DataInputStream in = new DataInputStream(s.getInputStream());
                byte[] r = new byte[in.readUnsignedShort()];
                in.readFully(r);
                if (r.length < 12 || r[0] != domanda[0] || r[1] != domanda[1]) throw new Exception("risposta strana");
                return r;
            } catch (Exception e) {
                try { if (linea.get() != null) linea.get().close(); } catch (Exception ignorato) { }
                linea.remove();
            }
        }
        return null;
    }

    private SSLSocket collega() throws Exception {
        if (indirizzi.length == 0) indirizzi = InetAddress.getAllByName(server);
        Exception ultimo = new Exception("nessun indirizzo");
        for (InetAddress a : indirizzi) {
            Socket nudo = new Socket();
            try {
                protect(nudo);
                nudo.connect(new InetSocketAddress(a, 853), 4000);
                SSLSocket s = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(nudo, server, 853, true);
                SSLParameters p = s.getSSLParameters();
                p.setEndpointIdentificationAlgorithm("HTTPS");   // controlla che il certificato sia di quel server
                s.setSSLParameters(p);
                s.setSoTimeout(5000);
                s.startHandshake();
                return s;
            } catch (Exception e) { ultimo = e; nudo.close(); }
        }
        indirizzi = new InetAddress[0];
        throw ultimo;
    }

    private void chiudi() {
        ParcelFileDescriptor t = tunnel;
        tunnel = null;
        indirizzi = new InetAddress[0];
        if (coda != null) coda.shutdownNow();
        try { if (t != null) t.close(); } catch (Exception ignorato) { }
    }

    private void spegni() {
        chiudi();
        if (attivo) App.nota("DNS spento");
        attivo = false;
        Tasti.aggiorna(this);
        stopForeground(true);
        stopSelf();
    }

    @Override public void onRevoke() { spegni(); }
    @Override public void onDestroy() { chiudi(); attivo = false; super.onDestroy(); }
}
