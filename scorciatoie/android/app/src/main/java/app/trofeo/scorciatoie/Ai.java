package app.trofeo.scorciatoie;

import android.content.Context;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;

import javax.net.ssl.HttpsURLConnection;

/**
 * Chiede a Claude o Gemini. Parte SOLO quando un'automazione ha il blocco «Chiedi all'AI», e manda solo il testo
 * scritto in quel blocco (con dentro le variabili o il testo che hai messo tu). Indirizzi fissi, niente rimbalzi.
 */
final class Ai {
    private Ai() { }
    static final String CLAUDE = "Claude", GEMINI = "Gemini";
    private static final ArrayDeque<Long> fatte = new ArrayDeque<>();

    /** Al massimo 30 domande l'ora: un errore in un'automazione non deve costare soldi. */
    private static synchronized boolean freno() {
        long ora = SystemClock.elapsedRealtime();
        while (!fatte.isEmpty() && ora - fatte.peekFirst() > 3600_000L) fatte.pollFirst();
        if (fatte.size() >= 30) return false;
        fatte.addLast(ora);
        return true;
    }

    static String chiedi(Context c, String servizio, String domanda) throws Exception {
        if (domanda.trim().isEmpty()) throw new Exception("scrivi la domanda");
        if (domanda.length() > 4000) domanda = domanda.substring(0, 4000);
        boolean claude = CLAUDE.equals(servizio);
        String segreto = Cassaforte.leggi(c, claude ? CLAUDE : GEMINI);
        if (!freno()) throw new Exception("troppe domande all'AI: al massimo 30 in un'ora");
        URL u = new URL(claude ? "https://api.anthropic.com/v1/messages"
                : "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent");
        JSONObject corpo = claude
                ? new JSONObject().put("model", "claude-haiku-5-5").put("max_tokens", 500)
                        .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", domanda)))
                : new JSONObject().put("contents", new JSONArray().put(new JSONObject()
                        .put("parts", new JSONArray().put(new JSONObject().put("text", domanda)))));
        HttpsURLConnection h = (HttpsURLConnection) u.openConnection();
        try {
            h.setInstanceFollowRedirects(false);
            h.setConnectTimeout(15000);
            h.setReadTimeout(45000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            if (claude) { h.setRequestProperty("x-api-key", segreto); h.setRequestProperty("anthropic-version", "2023-06-01"); }
            else h.setRequestProperty("x-goog-api-key", segreto);
            try (OutputStream o = h.getOutputStream()) { o.write(corpo.toString().getBytes(StandardCharsets.UTF_8)); }
            int esito = h.getResponseCode();
            if (esito == 401 || esito == 403) throw new Exception("chiave AI non accettata");
            if (esito == 429) throw new Exception("AI: limite raggiunto, riprova più tardi");
            if (esito != 200) throw new Exception("AI: errore " + esito);
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] pezzo = new byte[4096];
                for (int n; (n = in.read(pezzo)) > 0; ) {
                    b.write(pezzo, 0, n);
                    if (b.size() > 200_000) throw new Exception("risposta troppo lunga");
                }
            }
            JSONObject r = new JSONObject(new String(b.toByteArray(), StandardCharsets.UTF_8));
            JSONArray parti = claude ? r.getJSONArray("content")
                    : r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts");
            StringBuilder t = new StringBuilder();
            for (int i = 0; i < parti.length(); i++) t.append(parti.getJSONObject(i).optString("text"));
            if (t.length() == 0) throw new Exception("l'AI non ha risposto");
            return t.toString().trim();
        } finally { h.disconnect(); }
    }
}
