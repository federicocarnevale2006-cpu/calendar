package app.trofeo.lavoro;

import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Le regole dell'aggiornamento, senza parti di Android: cosi' si possono provare. */
final class Controlli {
    private Controlli() { }

    static final String BASE = "https://github.com/federicocarnevale2006-cpu/calendar/releases/download/";
    static final String VERSIONE_URL = BASE + "lavoro-aggiornamento/lavoro.json";

    /** L'indirizzo dell'APK si costruisce qui dal solo numero: dal file scaricato non arriva mai un indirizzo. */
    static String apkUrl(int build) { return BASE + "lavoro-1.0." + build + "/Lavoro.apk"; }

    static final class Versione {
        final int build; final String sha;
        Versione(int b, String s) { build = b; sha = s; }
    }

    /** null se il file non e' come ce lo aspettiamo. */
    static Versione leggi(String json) {
        if (json == null || json.length() > 1000) return null;
        Matcher m = Pattern.compile("^\\s*\\{\\s*\"build\"\\s*:\\s*([1-9][0-9]{0,8})\\s*,\\s*\"apk_sha256\"\\s*:\\s*\"([0-9a-f]{64})\"\\s*\\}\\s*$").matcher(json);
        return m.matches() ? new Versione(Integer.parseInt(m.group(1)), m.group(2)) : null;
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
