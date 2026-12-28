package app.trofeo.scorciatoie;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;

/**
 * I comandi mandati da internet passano dal Supabase del Calendario (funzioni separate, vedi scorciatoie/supabase.sql).
 * Il segreto resta sul telefono; chi manda conosce solo il suo SHA-256 e non può leggere niente.
 */
final class Internet {
    private Internet() { }
    static final String BASE = "https://ittsmkvywqnoqyugfckh.supabase.co/rest/v1/rpc/";
    /** Chiave «pubblicabile»: è fatta per stare nelle app ed è già quella pubblica del Calendario. */
    static final String CHIAVE = "sb_publishable_XGU1Aw_MuNkJV67cp1wLoQ_FATnQfLJ";

    static String codiceInvio(String segreto) {
        try {
            StringBuilder s = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(segreto.getBytes(StandardCharsets.UTF_8))) s.append(String.format("%02x", b & 255));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    static String comando(String segreto) {
        return "curl -X POST " + BASE + "sc_comando_invia -H \"apikey: " + CHIAVE + "\" -H \"Content-Type: application/json\" "
                + "-d \"{\\\"p_codice\\\":\\\"" + codiceInvio(segreto) + "\\\",\\\"p_testo\\\":\\\"ciao\\\"}\"";
    }

    /** I testi in attesa per questo segreto (e li toglie dal server). */
    static List<String> ritira(String segreto) throws Exception {
        HttpsURLConnection h = (HttpsURLConnection) new URL(BASE + "sc_comando_ritira").openConnection();
        try {
            h.setInstanceFollowRedirects(false);
            h.setConnectTimeout(10000);
            h.setReadTimeout(10000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("apikey", CHIAVE);
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) { o.write(new JSONObject().put("p_segreto", segreto).toString().getBytes(StandardCharsets.UTF_8)); }
            if (h.getResponseCode() != 200) throw new Exception("il server dei comandi non risponde");
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] p = new byte[4096];
                for (int n; (n = in.read(p)) > 0 && b.size() < 100_000; ) b.write(p, 0, n);
            }
            JSONArray a = new JSONArray(new String(b.toByteArray(), StandardCharsets.UTF_8));
            List<String> r = new ArrayList<>();
            for (int i = 0; i < a.length() && i < 10; i++) r.add(a.isNull(i) ? "" : a.getString(i));
            return r;
        } finally { h.disconnect(); }
    }
}
