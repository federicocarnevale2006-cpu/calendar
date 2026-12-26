package app.trofeo.scorciatoie;

import java.util.LinkedHashMap;
import java.util.Map;

/** Un pezzo di un'automazione: cosa (tipo) e con quali scelte. */
final class Blocco {
    final String tipo;
    final Map<String, String> p = new LinkedHashMap<>();
    Blocco(String tipo, String... coppie) {
        this.tipo = tipo;
        for (int i = 0; i + 1 < coppie.length; i += 2) p.put(coppie[i], coppie[i + 1]);
    }
    String s(String k) { String v = p.get(k); return v == null ? "" : v; }
    int n(String k, int se) { try { return Integer.parseInt(s(k)); } catch (NumberFormatException e) { return se; } }
}
