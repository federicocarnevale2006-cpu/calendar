package app.trofeo.scorciatoie;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

/**
 * Il meteo di adesso da Open-Meteo (gratis, senza chiave). Al servizio va solo il posto scelto,
 * arrotondato a circa 1 km, e solo quando un'automazione lo chiede.
 */
final class Meteo {
    private Meteo() { }

    static String chiedi(String zona, String cosa) throws Exception {
        double[] z = Regole.zona(zona);
        if (z == null) throw new Exception("scegli il posto");
        URL u = new URL(String.format(Locale.ROOT,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m,precipitation,weather_code,wind_speed_10m", z[0], z[1]));
        HttpsURLConnection h = (HttpsURLConnection) u.openConnection();
        try {
            h.setInstanceFollowRedirects(false);
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            if (h.getResponseCode() != 200) throw new Exception("meteo non disponibile");
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = h.getInputStream()) {
                byte[] p = new byte[4096];
                for (int n; (n = in.read(p)) > 0 && b.size() < 50_000; ) b.write(p, 0, n);
            }
            JSONObject o = new JSONObject(new String(b.toByteArray(), StandardCharsets.UTF_8)).getJSONObject("current");
            switch (cosa) {
                case "temperatura": return String.valueOf(Math.round(o.getDouble("temperature_2m")));
                case "vento (km/h)": return String.valueOf(Math.round(o.getDouble("wind_speed_10m")));
                case "sta piovendo": return o.getDouble("precipitation") > 0 ? "sì" : "no";
                default: return descrivi(o.getInt("weather_code"));
            }
        } finally { h.disconnect(); }
    }

    /** Codici WMO. */
    static String descrivi(int c) {
        if (c == 0) return "sereno";
        if (c <= 2) return "poco nuvoloso";
        if (c == 3) return "coperto";
        if (c == 45 || c == 48) return "nebbia";
        if (c >= 95) return "temporale";
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return "neve";
        return "pioggia";
    }
}
