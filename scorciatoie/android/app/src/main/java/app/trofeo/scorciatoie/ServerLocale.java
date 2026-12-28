package app.trofeo.scorciatoie;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Riceve richieste dalla rete di casa: http://telefono:8723/CODICE?v=testo. Acceso solo se un'automazione lo usa.
 * Risponde solo a indirizzi della rete locale, legge solo la prima riga e restituisce solo la risposta preparata per quel codice.
 */
final class ServerLocale {
    static final int PORTA = 8723;
    private final Context c;
    private ServerSocket presa;

    ServerLocale(Context c) { this.c = c; }

    void imposta(boolean serve) {
        if (serve == (presa != null)) return;
        if (!serve) { try { presa.close(); } catch (IOException ignorato) { } presa = null; return; }
        try {
            ServerSocket s = new ServerSocket(PORTA);
            presa = s;
            Thread t = new Thread(() -> ascolta(s), "scorciatoie-webhook");
            t.setDaemon(true);
            t.start();
        } catch (IOException e) { App.nota("Non riesco ad aprire la porta " + PORTA); }
    }

    private void ascolta(ServerSocket s) {
        while (!s.isClosed()) {
            try (Socket x = s.accept()) {
                x.setSoTimeout(2000);
                if (!locale(x.getInetAddress())) continue;
                String[] richiesta = leggi(primaRiga(x.getInputStream()));
                boolean buona = richiesta != null;
                try (OutputStream o = x.getOutputStream()) {
                    String r = buona ? c.getSharedPreferences("risposte", Context.MODE_PRIVATE).getString(richiesta[0], "") : "";
                    byte[] corpo = r.getBytes(StandardCharsets.UTF_8);
                    String tipo = r.startsWith("{") || r.startsWith("[") ? "application/json" : "text/plain";
                    o.write(("HTTP/1.1 " + (!buona ? "404 Not Found" : corpo.length == 0 ? "204 No Content" : "200 OK")
                            + (corpo.length == 0 ? "" : "\r\nContent-Type: " + tipo + "; charset=utf-8\r\nX-Content-Type-Options: nosniff")
                            + "\r\nContent-Length: " + corpo.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    o.write(corpo);
                }
                if (buona) Motore.manda(c, new Regole.Evento("WEBHOOK", "codice", richiesta[0], "testo", richiesta[1]));
                Thread.sleep(250);      // al massimo poche richieste al secondo: indovinare il codice è impossibile
            } catch (IOException e) {
                // richiesta rotta o porta chiusa: si va avanti
            } catch (InterruptedException e) { return; }
        }
    }

    static boolean locale(InetAddress a) { return a.isSiteLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress(); }

    private static String primaRiga(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        long fine = System.currentTimeMillis() + 3000;
        for (int ch; b.length() < 2048 && System.currentTimeMillis() < fine && (ch = in.read()) >= 0 && ch != '\n'; )
            if (ch != '\r') b.append((char) ch);
        return b.toString();
    }

    /** {codice, testo} da «GET /codice?v=testo HTTP/1.1», oppure null. */
    static String[] leggi(String riga) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:GET|POST) /([0-9a-f]{24})(?:\\?v=([^ &]*))?(?:&[^ ]*)? HTTP/1\\.[01]").matcher(riga);
        if (!m.matches()) return null;
        String testo = "";
        try { if (m.group(2) != null) testo = URLDecoder.decode(m.group(2), "UTF-8"); }
        catch (java.io.UnsupportedEncodingException | IllegalArgumentException e) { return null; }
        return new String[]{m.group(1), testo.length() > 500 ? testo.substring(0, 500) : testo};
    }

    /** L'indirizzo del telefono sulla rete di casa, per mostrare il collegamento. */
    static String mioIndirizzo() {
        try {
            for (java.util.Enumeration<java.net.NetworkInterface> e = java.net.NetworkInterface.getNetworkInterfaces(); e.hasMoreElements(); ) {
                java.net.NetworkInterface n = e.nextElement();
                if (!n.getName().startsWith("wlan")) continue;
                for (java.util.Enumeration<InetAddress> a = n.getInetAddresses(); a.hasMoreElements(); ) {
                    InetAddress x = a.nextElement();
                    if (x instanceof java.net.Inet4Address && x.isSiteLocalAddress()) return x.getHostAddress();
                }
            }
        } catch (java.net.SocketException ignorato) { }
        return "indirizzo-del-telefono";
    }
}
