package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Quando (uno qualsiasi) -> Solo se (tutte) -> Fai (in ordine). */
final class Automazione {
    String id = "", nome = "";
    /** La scheda in cui sta, se scelta a mano (vuoto = la decide Schede). */
    String gruppo = "";
    boolean attiva = true;
    /** Condizioni: false = devono valere tutte, true = ne basta una. */
    boolean unaBasta;
    final List<Blocco> quando = new ArrayList<>(), se = new ArrayList<>(), fai = new ArrayList<>();

    Map<String, Object> mappa() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("nome", nome); m.put("attiva", attiva);
        if (!gruppo.isEmpty()) m.put("gruppo", gruppo);
        if (unaBasta) m.put("una", true);
        m.put("quando", lista(quando)); m.put("se", lista(se)); m.put("fai", lista(fai));
        return m;
    }

    private static List<Object> lista(List<Blocco> b) {
        List<Object> l = new ArrayList<>();
        for (Blocco x : b) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tipo", x.tipo); m.put("p", x.p); l.add(m);
        }
        return l;
    }

    static String scriviTutte(List<Automazione> a) {
        List<Object> l = new ArrayList<>();
        for (Automazione x : a) l.add(x.mappa());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("versione", 1); m.put("automazioni", l);
        return Json.scrivi(m);
    }

    /** Legge un file salvato o importato. I blocchi sconosciuti o fuori posto fanno rifiutare tutto il file. */
    static List<Automazione> leggiTutte(String testo) {
        Object radice = Json.leggi(testo);
        if (!(radice instanceof Map) || !(((Map<?, ?>) radice).get("automazioni") instanceof List))
            throw new IllegalArgumentException("non e' un file di Scorciatoie");
        List<?> l = (List<?>) ((Map<?, ?>) radice).get("automazioni");
        if (l.size() > 500) throw new IllegalArgumentException("troppe automazioni");
        List<Automazione> esito = new ArrayList<>();
        for (Object o : l) {
            Map<?, ?> m = (Map<?, ?>) o;
            Automazione a = new Automazione();
            a.id = String.valueOf(m.get("id"));
            a.nome = String.valueOf(m.get("nome"));
            if (!a.id.matches("[A-Za-z0-9_-]{1,64}") || a.nome.length() > 100) throw new IllegalArgumentException("automazione non valida");
            a.attiva = Boolean.TRUE.equals(m.get("attiva"));
            a.unaBasta = Boolean.TRUE.equals(m.get("una"));
            if (m.get("gruppo") != null) a.gruppo = String.valueOf(m.get("gruppo"));
            if (a.gruppo.length() > 100) throw new IllegalArgumentException("automazione non valida");
            blocchi(m.get("quando"), Catalogo.QUANDO, a.quando);
            blocchi(m.get("se"), Catalogo.SE, a.se);
            blocchi(m.get("fai"), Catalogo.FAI, a.fai);
            chiamaVpn(a);
            esito.add(a);
        }
        return esito;
    }

    /** Le automazioni create con la 1.0.2 si chiamavano «DNS»: diventano «VPN», il resto non si tocca. */
    private static void chiamaVpn(Automazione a) {
        if (a.nome.equals("DNS acceso")) a.nome = "VPN accesa";
        else if (a.nome.equals("DNS spento")) a.nome = "VPN spenta";
        for (Blocco b : a.quando) if (b.tipo.equals("TASTO_ON") && b.s("nome").equals("DNS")) b.p.put("nome", "VPN");
    }

    private static void blocchi(Object o, int genere, List<Blocco> in) {
        List<?> l = (List<?>) o;
        if (l.size() > 50) throw new IllegalArgumentException("troppi blocchi");
        for (Object x : l) {
            Map<?, ?> m = (Map<?, ?>) x;
            String tipo = String.valueOf(m.get("tipo"));
            Catalogo.Tipo t = Catalogo.tipo(genere, tipo);
            if (t == null) throw new IllegalArgumentException("blocco sconosciuto: " + tipo);
            Blocco b = new Blocco(tipo);
            for (Map.Entry<?, ?> e : ((Map<?, ?>) m.get("p")).entrySet()) {
                String v = String.valueOf(e.getValue());
                if (v.length() > 500) throw new IllegalArgumentException("testo troppo lungo");
                b.p.put(String.valueOf(e.getKey()), v);
            }
            in.add(b);
        }
    }
}
