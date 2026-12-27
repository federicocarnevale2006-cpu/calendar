package app.trofeo.scorciatoie;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** La richiesta web che l'utente scrive da sé: solo https, senza seguire rimandi, risposta corta. */
final class Web {
    private Web() { }

    static URL indirizzo(String s) throws Exception {
        URL u = new URL(s.trim());
        if (!"https".equals(u.getProtocol()) || u.getHost().isEmpty() || u.getUserInfo() != null)
            throw new Exception("serve un indirizzo https");
        return u;
    }

    static String chiama(String url, boolean invia, String corpo) throws Exception {
        HttpURLConnection c = (HttpURLConnection) indirizzo(url).openConnection();
        try {
            c.setConnectTimeout(15000); c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(false); c.setUseCaches(false);
            if (invia) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
                try (OutputStream o = c.getOutputStream()) { o.write(corpo.getBytes(StandardCharsets.UTF_8)); }
            }
            int esito = c.getResponseCode();
            if (esito < 200 || esito > 299) throw new Exception("il sito risponde " + esito);
            try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] b = new byte[4096]; int n;
                while ((n = in.read(b)) > 0 && out.size() < 4096) out.write(b, 0, n);
                String t = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
                return t.length() > 500 ? t.substring(0, 500) : t;
            }
        } finally { c.disconnect(); }
    }
}
