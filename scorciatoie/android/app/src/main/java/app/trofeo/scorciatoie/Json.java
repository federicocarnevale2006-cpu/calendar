package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JSON ridotto al necessario (oggetti, liste, testi, numeri, vero/falso), senza librerie: si prova anche sul computer. */
final class Json {
    private final String s; private int i, livello;
    private Json(String s) { this.s = s; }

    static Object leggi(String testo) {
        if (testo == null || testo.length() > 1_000_000) throw new IllegalArgumentException("troppo grande");
        Json j = new Json(testo);
        Object o = j.valore();
        j.spazi();
        if (j.i != testo.length()) throw new IllegalArgumentException("testo in piu'");
        return o;
    }

    private void spazi() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    private char prossimo() { spazi(); if (i >= s.length()) throw new IllegalArgumentException("incompleto"); return s.charAt(i); }
    private void atteso(char c) { if (prossimo() != c) throw new IllegalArgumentException("atteso " + c); i++; }

    private Object valore() {
        if (++livello > 20) throw new IllegalArgumentException("troppo annidato");
        try {
            char c = prossimo();
            if (c == '{') {
                i++; Map<String, Object> m = new LinkedHashMap<>();
                if (prossimo() == '}') { i++; return m; }
                while (true) {
                    String k = stringa(); atteso(':'); m.put(k, valore());
                    if (prossimo() == ',') { i++; continue; }
                    atteso('}'); return m;
                }
            }
            if (c == '[') {
                i++; List<Object> l = new ArrayList<>();
                if (prossimo() == ']') { i++; return l; }
                while (true) {
                    l.add(valore());
                    if (prossimo() == ',') { i++; continue; }
                    atteso(']'); return l;
                }
            }
            if (c == '"') return stringa();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            int da = i;
            while (i < s.length() && "-+.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
            return Double.valueOf(s.substring(da, i));
        } finally { livello--; }
    }

    private String stringa() {
        atteso('"');
        StringBuilder b = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            if (i >= s.length()) break;
            char e = s.charAt(i++);
            if (e == 'n') b.append('\n');
            else if (e == 't') b.append('\t');
            else if (e == 'r') b.append('\r');
            else if (e == 'b') b.append('\b');
            else if (e == 'f') b.append('\f');
            else if (e == 'u') {
                if (i + 4 > s.length()) break;
                b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4;
            } else b.append(e);
        }
        throw new IllegalArgumentException("testo non chiuso");
    }

    static String scrivi(Object o) { StringBuilder b = new StringBuilder(); scrivi(o, b); return b.toString(); }

    private static void scrivi(Object o, StringBuilder b) {
        if (o instanceof Map) {
            b.append('{'); String v = "";
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                b.append(v); v = ","; scrivi(String.valueOf(e.getKey()), b); b.append(':'); scrivi(e.getValue(), b);
            }
            b.append('}');
        } else if (o instanceof List) {
            b.append('['); String v = "";
            for (Object x : (List<?>) o) { b.append(v); v = ","; scrivi(x, b); }
            b.append(']');
        } else if (o instanceof String) {
            b.append('"');
            for (char c : ((String) o).toCharArray()) {
                if (c == '"' || c == '\\') b.append('\\').append(c);
                else if (c == '\n') b.append("\\n");
                else if (c < 32) b.append(String.format("\\u%04x", (int) c));
                else b.append(c);
            }
            b.append('"');
        } else b.append(o);
    }
}
