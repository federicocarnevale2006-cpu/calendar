package app.trofeo.scorciatoie;

import java.util.HashMap;
import java.util.Map;

/** «Ha superato la soglia»: scatta una volta quando ci passa, e di nuovo solo dopo essere tornato sotto. */
final class Soglie {
    private final Map<String, Boolean> sopra = new HashMap<>();

    boolean appenaSuperata(String chiave, long valore, long soglia) {
        boolean ora = valore >= soglia;
        Boolean prima = sopra.put(chiave, ora);
        return ora && prima != null && !prima;    // la prima occhiata prende solo nota
    }

    void dimentica() { sopra.clear(); }
}
