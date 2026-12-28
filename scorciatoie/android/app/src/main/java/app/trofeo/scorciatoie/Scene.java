package app.trofeo.scorciatoie;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Le schermate disegnate da te: un nome e una pila di pezzi. Restano nella memoria privata dell'app. */
final class Scene {
    static final class Una {
        String id = UUID.randomUUID().toString(), nome = "";
        final List<Blocco> pezzi = new ArrayList<>();
    }

    static final String[] TIPI = {"titolo", "testo", "pulsante", "campo", "interruttore", "cursore"};
    static final String[] NOMI = {"Titolo", "Testo", "Pulsante che fa partire un'automazione", "Casella da scrivere", "Interruttore", "Cursore 0-100"};

    static synchronized List<Una> tutte(Context c) {
        List<Una> r = new ArrayList<>();
        String s = c.getSharedPreferences("scene", Context.MODE_PRIVATE).getString("tutte", "");
        if (s.isEmpty()) return r;
        try {
            for (Object o : (List<?>) Json.leggi(s)) {
                Map<?, ?> m = (Map<?, ?>) o;
                Una u = new Una();
                u.id = String.valueOf(m.get("id"));
                u.nome = String.valueOf(m.get("nome"));
                for (Object x : (List<?>) m.get("pezzi")) {
                    Map<?, ?> p = (Map<?, ?>) x;
                    Blocco b = new Blocco(String.valueOf(p.get("tipo")));
                    for (Map.Entry<?, ?> e : ((Map<?, ?>) p.get("p")).entrySet()) b.p.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                    u.pezzi.add(b);
                }
                r.add(u);
            }
        } catch (RuntimeException e) { App.nota("Le schermate salvate non si leggono"); }
        return r;
    }

    static synchronized void salva(Context c, List<Una> tutte) {
        List<Object> l = new ArrayList<>();
        for (Una u : tutte) {
            List<Object> pezzi = new ArrayList<>();
            for (Blocco b : u.pezzi) {
                Map<String, Object> p = new LinkedHashMap<>();
                p.put("tipo", b.tipo); p.put("p", b.p); pezzi.add(p);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.id); m.put("nome", u.nome); m.put("pezzi", pezzi); l.add(m);
        }
        c.getSharedPreferences("scene", Context.MODE_PRIVATE).edit().putString("tutte", Json.scrivi(l)).apply();
    }

    static Una trova(Context c, String id) {
        for (Una u : tutte(c)) if (u.id.equals(id)) return u;
        return null;
    }
}
