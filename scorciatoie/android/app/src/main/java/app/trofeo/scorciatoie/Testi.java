package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.List;

/** Lavori su testi, numeri ed elenchi (separati da «;»). Senza parti di Android: si prova sul computer. */
final class Testi {
    private Testi() { }

    static String modifica(String cosa, String t, String con, String al) throws Exception {
        switch (cosa) {
            case "MAIUSCOLO": return t.toUpperCase(java.util.Locale.ITALY);
            case "minuscolo": return t.toLowerCase(java.util.Locale.ITALY);
            case "togli gli spazi in più": return t.trim().replaceAll("\\s+", " ");
            case "solo i numeri": return t.replaceAll("[^0-9]", "");
            case "conta le lettere": return String.valueOf(t.length());
            case "sostituisci": return con.isEmpty() ? t : t.replace(con, al);
            case "quello che viene dopo": { int i = con.isEmpty() ? -1 : t.indexOf(con); return i < 0 ? "" : t.substring(i + con.length()); }
            case "quello che viene prima": { int i = con.isEmpty() ? -1 : t.indexOf(con); return i < 0 ? "" : t.substring(0, i); }
            default: throw new Exception("scegli cosa fare col testo");
        }
    }

    private static List<String> voci(String elenco) {
        List<String> l = new ArrayList<>();
        for (String s : elenco.split(";")) if (!s.trim().isEmpty()) l.add(s.trim());
        return l;
    }

    /** Il nuovo elenco (aggiungi, togli) oppure il risultato (prendi, conta, a caso). */
    static String elenco(String cosa, String elenco, String valore, int acaso) throws Exception {
        List<String> l = voci(elenco);
        String v = valore.trim();
        switch (cosa) {
            case "aggiungi": if (!v.isEmpty()) l.add(v.replace(";", ",")); return String.join(";", l);
            case "togli": l.removeIf(x -> x.equalsIgnoreCase(v)); return String.join(";", l);
            case "prendi il numero": {
                int i;
                try { i = Integer.parseInt(v); } catch (NumberFormatException e) { throw new Exception("scrivi un numero"); }
                return i >= 1 && i <= l.size() ? l.get(i - 1) : "";
            }
            case "conta": return String.valueOf(l.size());
            case "uno a caso": return l.isEmpty() ? "" : l.get(Math.floorMod(acaso, l.size()));
            default: throw new Exception("scegli cosa fare con l'elenco");
        }
    }

    static String calcola(String a, String op, String b) throws Exception {
        double x = numero(a), y = numero(b), r;
        switch (op) {
            case "più": r = x + y; break;
            case "meno": r = x - y; break;
            case "per": r = x * y; break;
            case "diviso": if (y == 0) throw new Exception("non si può dividere per zero"); r = x / y; break;
            default: throw new Exception("scegli l'operazione");
        }
        return r == Math.rint(r) && Math.abs(r) < 1e15 ? String.valueOf((long) r) : String.valueOf(Math.round(r * 1e6) / 1e6);
    }

    private static double numero(String s) throws Exception {
        try {
            double d = Double.parseDouble(s.trim().replace(',', '.'));
            if (Double.isNaN(d) || Double.isInfinite(d)) throw new NumberFormatException();
            return d;
        } catch (NumberFormatException e) { throw new Exception("«" + s + "» non è un numero"); }
    }

    /** Numero per WhatsApp: solo cifre col prefisso; un cellulare italiano senza prefisso prende il 39. */
    static String internazionale(String s) throws Exception {
        String n = s.replaceAll("[ ().-]", "");
        if (n.startsWith("+")) n = n.substring(1);
        else if (n.startsWith("00")) n = n.substring(2);
        else if (n.length() <= 10 && n.startsWith("3")) n = "39" + n;
        if (!n.matches("[0-9]{8,15}")) throw new Exception("numero non valido");
        return n;
    }
}
