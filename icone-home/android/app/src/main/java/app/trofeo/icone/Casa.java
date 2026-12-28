package app.trofeo.icone;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * La disposizione della home, come su un telefono normale: pagine a griglia dove stanno app, cartelle e widget,
 * piu' la barra in basso. Resta solo nel telefono. Senza parti di Android, cosi' si prova in automatico.
 */
final class Casa {
    static final int COLONNE = 5, RIGHE = 6;
    static final int BARRA = -1, FUORI = -2;                 // «pagina» della barra in basso e di cio' che non e' ancora messo
    static final int APP = 0, CARTELLA = 1, WIDGET = 2;
    private static final int MAX_PAGINE = 40;

    static final class Cosa {
        final int tipo;
        int pagina = FUORI, x, y, l = 1, a = 1;
        String nome = "";
        int widget;
        final List<String> app = new ArrayList<>();
        Cosa(int tipo) { this.tipo = tipo; }

        static Cosa app(String id) {
            Cosa c = new Cosa(APP);
            c.app.add(id);
            return c;
        }

        static Cosa widget(int id, int l, int a) {
            Cosa c = new Cosa(WIDGET);
            c.widget = id;
            c.l = tra(l, 1, COLONNE);
            c.a = tra(a, 1, RIGHE);
            return c;
        }
    }

    final List<Cosa> cose = new ArrayList<>();
    final Set<String> nascoste = new LinkedHashSet<>();      // tolte dalla home: non ricompaiono da sole
    int principale;                                          // la pagina che si apre col tasto Home

    /** Scambia due pagine vicine (o lontane): il contenuto si sposta, la principale lo segue. */
    void scambiaPagine(int a, int b) {
        if (a == b || a < 0 || b < 0 || a >= MAX_PAGINE || b >= MAX_PAGINE) return;
        for (Cosa c : cose) {
            if (c.pagina == a) c.pagina = b;
            else if (c.pagina == b) c.pagina = a;
        }
        if (principale == a) principale = b;
        else if (principale == b) principale = a;
    }

    static int tra(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    static String pulito(String s) {
        String p = s.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        return p.length() > 30 ? p.substring(0, 30) : p;
    }

    int pagine() {
        int n = 1;
        for (Cosa c : cose) n = Math.max(n, c.pagina + 1);
        return n;
    }

    Cosa in(int pagina, int x, int y) {
        for (Cosa c : cose) if (c.pagina == pagina && x >= c.x && x < c.x + c.l && y >= c.y && y < c.y + c.a) return c;
        return null;
    }

    /** Il rettangolo sta nella griglia e non tocca niente (a parte «salvo»). */
    boolean libero(int pagina, int x, int y, int l, int a, Cosa salvo) {
        if (x < 0 || y < 0 || x + l > COLONNE || y + a > (pagina == BARRA ? 1 : RIGHE)) return false;
        for (Cosa c : cose)
            if (c != salvo && c.pagina == pagina && x < c.x + c.l && c.x < x + l && y < c.y + c.a && c.y < y + a) return false;
        return true;
    }

    /** Il primo posto libero a partire da una pagina; se serve se ne apre una nuova. */
    void sistema(Cosa c, int daPagina) {
        for (int p = Math.max(0, daPagina); ; p++)
            for (int y = 0; y <= RIGHE - c.a; y++)
                for (int x = 0; x <= COLONNE - c.l; x++)
                    if (libero(p, x, y, c.l, c.a, c)) {
                        c.pagina = p;
                        c.x = x;
                        c.y = y;
                        if (!cose.contains(c)) cose.add(c);
                        return;
                    }
    }

    Cosa trova(String id) {
        for (Cosa c : cose) if (c.app.contains(id)) return c;
        return null;
    }

    /** Tutte le app del telefono stanno sulla home, tranne quelle tolte. Vero se ha aggiunto qualcosa. */
    boolean completa(List<String> ids) {
        boolean cambiato = false;
        for (String id : ids) {
            if (nascoste.contains(id) || trova(id) != null) continue;
            sistema(Cosa.app(id), 0);
            cambiato = true;
        }
        return cambiato;
    }

    /** Leva un'app da dove si trova. Una cartella rimasta con un'app diventa quell'app, vuota sparisce. */
    void stacca(String id) {
        for (Iterator<Cosa> i = cose.iterator(); i.hasNext(); ) {
            Cosa c = i.next();
            if (c.tipo == WIDGET || !c.app.remove(id)) continue;
            if (c.app.isEmpty()) i.remove();
        }
        for (int i = 0; i < cose.size(); i++) {
            Cosa c = cose.get(i);
            if (c.tipo == CARTELLA && c.app.size() == 1) {
                Cosa sola = Cosa.app(c.app.get(0));
                sola.pagina = c.pagina;
                sola.x = c.x;
                sola.y = c.y;
                cose.set(i, sola);
            }
        }
    }

    void togliDallaHome(String id) {
        stacca(id);
        nascoste.add(id);
    }

    /** La cartella si scioglie: le sue app tornano sulla home. */
    void sciogli(Cosa cartella) {
        cose.remove(cartella);
        for (String id : cartella.app) sistema(Cosa.app(id), Math.max(0, cartella.pagina));
    }

    /**
     * Si lascia «c» in un punto. Spazio libero: ci va. Un'app sopra il centro di un'altra: cartella.
     * Sopra una cartella: entra. Sul bordo di un'icona: si scambiano di posto. Falso = non si puo'.
     */
    boolean lascia(Cosa c, int pagina, int x, int y, boolean alCentro) {
        if (pagina == BARRA && c.tipo == WIDGET) return false;
        if (libero(pagina, x, y, c.l, c.a, c)) {
            metti(c, pagina, x, y);
            return true;
        }
        Cosa sotto = in(pagina, x, y);
        if (c.tipo == WIDGET || sotto == null || sotto == c || sotto.tipo == WIDGET) return false;
        if (c.tipo == APP && alCentro) {
            cose.remove(c);
            if (sotto.tipo == CARTELLA) {
                sotto.app.add(c.app.get(0));
            } else {
                Cosa cartella = new Cosa(CARTELLA);
                cartella.nome = "Cartella";
                cartella.app.add(sotto.app.get(0));
                cartella.app.add(c.app.get(0));
                cartella.pagina = sotto.pagina;
                cartella.x = sotto.x;
                cartella.y = sotto.y;
                cose.set(cose.indexOf(sotto), cartella);
            }
            return true;
        }
        if (c.pagina == FUORI) {                              // arriva da fuori: chi c'era si sposta
            sotto.pagina = FUORI;
            metti(c, pagina, x, y);
            cose.remove(sotto);
            sistema(sotto, Math.max(0, pagina));
        } else {
            sotto.pagina = c.pagina;
            sotto.x = c.x;
            sotto.y = c.y;
            metti(c, pagina, x, y);
        }
        return true;
    }

    private void metti(Cosa c, int pagina, int x, int y) {
        c.pagina = pagina;
        c.x = x;
        c.y = y;
        if (!cose.contains(c)) cose.add(c);
    }

    /** Cio' che sta nella barra in basso, da sinistra. */
    List<Cosa> barra() {
        List<Cosa> fila = new ArrayList<>();
        for (Cosa c : cose) if (c.pagina == BARRA) fila.add(c);
        fila.sort((a, b) -> a.x - b.x);
        return fila;
    }

    /** La barra non ha buchi: le icone stanno una accanto all'altra. */
    private void stringi() {
        List<Cosa> fila = barra();
        for (int i = 0; i < fila.size(); i++) fila.get(i).x = i;
    }

    /**
     * Si lascia «c» nella barra. «dove» conta in icone da sinistra (1.5 = in mezzo alla seconda). Sopra il centro
     * di un'altra si fa una cartella, altrimenti si infila li'. Falso se non ci sta.
     */
    boolean nellaBarra(Cosa c, float dove) {
        if (c.tipo == WIDGET) return false;
        List<Cosa> fila = barra();
        int i = (int) Math.floor(dove);
        float parte = dove - i;
        if (c.tipo == APP && i >= 0 && i < fila.size() && fila.get(i) != c && parte > 0.22f && parte < 0.78f) {
            boolean fatto = lascia(c, BARRA, fila.get(i).x, 0, true);
            stringi();
            return fatto;
        }
        int posto = tra(Math.round(dove), 0, fila.size()), era = fila.indexOf(c);
        if (era < 0 && fila.size() >= COLONNE) return false;
        if (era >= 0) {
            fila.remove(era);
            if (era < posto) posto--;
        }
        metti(c, BARRA, 0, 0);
        fila.add(posto, c);
        for (int n = 0; n < fila.size(); n++) fila.get(n).x = n;
        return true;
    }

    /**
     * Cambia posto e misura a un widget. Le icone che si trova sotto si spostano nel primo posto libero; un altro
     * widget invece non si tocca: in quel caso risponde falso.
     */
    boolean ridimensiona(Cosa w, int x, int y, int l, int a) {
        l = tra(l, 1, COLONNE);
        a = tra(a, 1, RIGHE);
        x = tra(x, 0, COLONNE - l);
        y = tra(y, 0, RIGHE - a);
        List<Cosa> sotto = new ArrayList<>();
        for (Cosa c : cose) {
            if (c == w || c.pagina != w.pagina || x >= c.x + c.l || c.x >= x + l || y >= c.y + c.a || c.y >= y + a) continue;
            if (c.tipo == WIDGET) return false;
            sotto.add(c);
        }
        w.x = x;
        w.y = y;
        w.l = l;
        w.a = a;
        for (Cosa c : sotto) c.pagina = FUORI;
        for (Cosa c : sotto) sistema(c, w.pagina);
        return true;
    }

    /** Toglie le pagine rimaste vuote. */
    void compatta() {
        stringi();
        int scala = 0, casaPrima = principale;
        for (int p = 0, n = pagine(); p < n; p++) {
            boolean vuota = true;
            for (Cosa c : cose) if (c.pagina == p) vuota = false;
            if (vuota) {
                scala++;
                if (p < casaPrima) principale--;
            } else if (scala > 0) for (Cosa c : cose) if (c.pagina == p) c.pagina = p - scala;
        }
        principale = tra(principale, 0, pagine() - 1);
    }

    String scrivi() {
        StringBuilder s = new StringBuilder("v2\n");
        for (Cosa c : cose) {
            s.append(c.tipo == APP ? 'a' : c.tipo == CARTELLA ? 'c' : 'w')
                    .append('|').append(c.pagina).append('|').append(c.x).append('|').append(c.y);
            if (c.tipo == WIDGET) s.append('|').append(c.l).append('|').append(c.a).append('|').append(c.widget);
            else {
                if (c.tipo == CARTELLA) s.append('|').append(pulito(c.nome));
                for (String id : c.app) s.append('|').append(id);
            }
            s.append('\n');
        }
        for (String id : nascoste) s.append("n|").append(id).append('\n');
        if (principale > 0) s.append("p|").append(principale).append('\n');
        return s.toString();
    }

    /** Le righe che non si capiscono si saltano: una riga rotta non deve far perdere tutta la home. */
    static Casa leggi(String testo) {
        if (testo == null) return new Casa();
        if (!testo.startsWith("v2\n")) return daVecchia(testo);
        Casa casa = new Casa();
        for (String riga : testo.split("\n")) {
            String[] v = riga.split("\\|", -1);
            try {
                if (v[0].equals("n") && v.length == 2) casa.nascoste.add(v[1]);
                if (v[0].equals("p") && v.length == 2) casa.principale = tra(Integer.parseInt(v[1]), 0, MAX_PAGINE - 1);
                if (!v[0].equals("a") && !v[0].equals("c") && !v[0].equals("w")) continue;
                Cosa c = new Cosa(v[0].equals("a") ? APP : v[0].equals("c") ? CARTELLA : WIDGET);
                int pagina = Integer.parseInt(v[1]), x = Integer.parseInt(v[2]), y = Integer.parseInt(v[3]);
                if (c.tipo == WIDGET) {
                    c.l = tra(Integer.parseInt(v[4]), 1, COLONNE);
                    c.a = tra(Integer.parseInt(v[5]), 1, RIGHE);
                    c.widget = Integer.parseInt(v[6]);
                } else {
                    if (c.tipo == CARTELLA) c.nome = v[4];
                    for (int i = c.tipo == CARTELLA ? 5 : 4; i < v.length; i++) if (!v[i].isEmpty()) c.app.add(v[i]);
                    if (c.app.isEmpty()) continue;
                }
                if (pagina < BARRA || pagina >= MAX_PAGINE) continue;
                if (casa.libero(pagina, x, y, c.l, c.a, c)) casa.metti(c, pagina, x, y);
                else casa.sistema(c, Math.max(0, pagina));
            } catch (RuntimeException e) {
                // riga rotta
            }
        }
        return casa;
    }

    /** La disposizione della versione di prima (widget in colonna, due righe in basso, barra) si conserva. */
    private static Casa daVecchia(String testo) {
        Casa casa = new Casa();
        int riga = 0, meta = 0;
        for (String r : testo.split("\n")) {
            String[] v = r.split("\\|", -1);
            try {
                if (v[0].equals("w") && v.length == 4) {
                    int a = tra(Math.round(Integer.parseInt(v[2]) / 90f), 1, 4);
                    boolean stretto = v[3].equals("1");
                    Cosa c = Cosa.widget(Integer.parseInt(v[1]), stretto ? (meta == 0 ? 2 : 3) : COLONNE, a);
                    int x = stretto && meta == 1 ? 2 : 0;
                    int y = stretto && meta == 1 ? riga - a : riga;
                    if (casa.libero(0, x, y, c.l, c.a, c)) casa.metti(c, 0, x, y);
                    else casa.sistema(c, 0);
                    if (stretto && meta == 0) meta = 1;
                    else meta = 0;
                    riga = Math.max(riga, c.y + c.a);
                }
            } catch (RuntimeException e) {
                // riga rotta
            }
        }
        for (String r : testo.split("\n")) {
            String[] v = r.split("\\|", -1);
            try {
                boolean cartella = v[0].equals("c") && v.length >= 3;
                if (!cartella && !(v[0].equals("a") && v.length == 3)) continue;
                Cosa c = new Cosa(cartella ? CARTELLA : APP);
                if (cartella) c.nome = v[2];
                for (int i = cartella ? 3 : 2; i < v.length; i++) if (!v[i].isEmpty()) c.app.add(v[i]);
                if (c.app.isEmpty()) continue;
                if (c.app.size() == 1) c = Cosa.app(c.app.get(0));
                int posto = Integer.parseInt(v[1]);
                int pagina = posto >= 10 ? BARRA : 0;
                int y = posto >= 10 ? 0 : RIGHE - 2 + posto / COLONNE;
                if (casa.libero(pagina, posto % COLONNE, y, 1, 1, c)) casa.metti(c, pagina, posto % COLONNE, y);
                else casa.sistema(c, 0);
            } catch (RuntimeException e) {
                // riga rotta
            }
        }
        return casa;
    }
}
