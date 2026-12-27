package app.trofeo.telecomando;

import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Le regole dell'aggiornamento, senza parti di Android: cosi' si possono provare. */
final class Controlli {
    private Controlli() { }

    static final String BASE = "https://github.com/federicocarnevale2006-cpu/calendar/releases/download/";
    static final String VERSIONE_URL = BASE + "telecomando-aggiornamento/telecomando.json";

    /** L'indirizzo dell'APK si costruisce qui dal solo numero: dal file scaricato non arriva mai un indirizzo. */
    static String apkUrl(int build) { return BASE + "telecomando-1.0." + build + "/Telecomando.apk"; }

    static final class Versione {
        final int build; final String sha;
        Versione(int b, String s) { build = b; sha = s; }
    }

    /** null se il file non e' come ce lo aspettiamo. */
    static Versione leggi(String json) {
        if (json == null || json.length() > 1000) return null;
        // il file descrive anche l'exe del PC: qui servono solo numero e impronta dell'APK
        Matcher n = Pattern.compile("\"build\"\\s*:\\s*([1-9][0-9]{0,8})\\s*[,}]").matcher(json);
        Matcher h = Pattern.compile("\"apk_sha256\"\\s*:\\s*\"([0-9a-f]{64})\"").matcher(json);
        return n.find() && h.find() ? new Versione(Integer.parseInt(n.group(1)), h.group(1)) : null;
    }

    /** Solo https verso GitHub, anche dopo i reindirizzamenti. */
    static boolean consentito(String u) {
        try {
            URL x = new URL(u);
            String h = x.getHost().toLowerCase(Locale.ROOT);
            return x.getProtocol().equals("https") && x.getUserInfo() == null && (h.equals("github.com") || h.endsWith(".githubusercontent.com"));
        } catch (Exception e) { return false; }
    }

    static String hex(MessageDigest md) {
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
