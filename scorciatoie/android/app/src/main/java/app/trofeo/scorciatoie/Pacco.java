package app.trofeo.scorciatoie;

import java.util.LinkedHashMap;
import java.util.Map;

/** Le impostazioni di un plugin (solo testi, numeri e sì/no) scritte come testo, per salvarle nell'automazione. */
final class Pacco {
    private Pacco() { }

    static String chiudi(Map<String, Object> m) {
        Map<String, Object> r = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : m.entrySet()) {
            Object v = e.getValue();
            String t = v instanceof String ? "s" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Boolean ? "b" : null;
            if (t == null) throw new IllegalArgumentException("il plugin usa dati che non so salvare");
            r.put(e.getKey(), t + v);
        }
        String s = Json.scrivi(r);
        if (s.length() > 20_000) throw new IllegalArgumentException("il plugin manda troppi dati");
        return s;
    }

    static Map<String, Object> apri(String s) {
        Map<String, Object> r = new LinkedHashMap<>();
        Object o = Json.leggi(s);
        if (!(o instanceof Map)) throw new IllegalArgumentException("plugin da configurare di nuovo");
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
            String k = String.valueOf(e.getKey()), v = String.valueOf(e.getValue());
            if (v.isEmpty()) continue;
            String x = v.substring(1);
            switch (v.charAt(0)) {
                case 'i': r.put(k, Integer.parseInt(x)); break;
                case 'l': r.put(k, Long.parseLong(x)); break;
                case 'b': r.put(k, Boolean.parseBoolean(x)); break;
                default: r.put(k, x);
            }
        }
        return r;
    }
}
