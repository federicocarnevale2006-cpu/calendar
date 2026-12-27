package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Una scheda per argomento: le automazioni restano separate (il motore non cambia),
 * qui si decide solo quali mostrare insieme e con che parole.
 */
final class Schede {
    private Schede() { }

    static final class Scheda {
        final String chiave; String titolo, sotto, icona; int colore;
        final List<Automazione> casi = new ArrayList<>();
        Scheda(String chiave) { this.chiave = chiave; }
        int accese() { int n = 0; for (Automazione a : casi) if (a.attiva) n++; return n; }
    }

    static final int VIOLA = 0, ARANCIO = 1, MENTA = 2, BLU = 3, ROSA = 4, GIALLO = 5;

    static List<Scheda> raggruppa(List<Automazione> tutte) {
        Map<String, Scheda> m = new LinkedHashMap<>();
        for (Automazione a : tutte) {
            String k = chiave(a);
            Scheda s = m.get(k);
            if (s == null) m.put(k, s = new Scheda(k));
            s.casi.add(a);
        }
        for (Scheda s : m.values()) vesti(s);
        return new ArrayList<>(m.values());
    }

    static String chiave(Automazione a) {
        if (!a.gruppo.isEmpty()) return "g:" + a.gruppo;
        String f = null;
        for (Blocco b : a.quando) {
            String x = famiglia(a, b);
            if (x == null || (f != null && !f.equals(x))) return "a:" + a.id;
            f = x;
        }
        return f == null ? "a:" + a.id : f;
    }

    /** Eventi che sono due facce della stessa cosa (collegato/scollegato...). null = sta da sola. */
    private static String famiglia(Automazione a, Blocco b) {
        switch (b.tipo) {
            case "BT_ON": case "BT_OFF": return "bt:" + b.s("disp");
            case "TASTO_ON": case "TASTO_OFF": return "tasto:" + b.s("num");
            case "VOL_ZERO": case "VOL_SU": return "volume";
            case "MUSICA_ON":
                for (Blocco c : a.se) if (c.tipo.equals("S_VOLUME")) return "volume";
                return null;
            case "CUFFIE_ON": case "CUFFIE_OFF": return "filo";
            case "WIFI_ON": case "WIFI_OFF": return "wifi";
            case "CARICA_ON": case "CARICA_OFF": return "carica";
            case "AEREO_ON": case "AEREO_OFF": return "aereo";
            case "DATI_ON": case "DATI_OFF": return "dati";
            case "DND_ON": case "DND_OFF": return "dnd";
            case "TEMA_SCURO": case "TEMA_CHIARO": return "tema";
            case "RISPARMIO_ON": case "RISPARMIO_OFF": return "risparmio";
            default: return null;
        }
    }

    private static void vesti(Scheda s) {
        Automazione primo = s.casi.get(0);
        String tipo = primo.quando.isEmpty() ? "" : primo.quando.get(0).tipo;
        boolean vpn = false;
        for (Automazione a : s.casi) for (Blocco b : a.fai) if (b.tipo.equals("DNS")) vpn = true;
        s.icona = vpn ? "scudo" : primo.quando.isEmpty() ? "fulmine" : icona(Catalogo.tipo(Catalogo.QUANDO, tipo));
        s.colore = colore(s.icona);
        String disp = "";
        for (Automazione a : s.casi) for (Blocco b : a.quando) if (disp.isEmpty() && b.tipo.startsWith("BT_") && !b.s("disp").isEmpty()) disp = b.s("disp_nome");
        s.sotto = disp;

        if (s.chiave.startsWith("g:")) s.titolo = primo.gruppo;
        else if (s.casi.size() == 1) s.titolo = primo.nome;
        else if (vpn) s.titolo = "VPN senza pubblicità";
        else if (s.chiave.startsWith("bt:")) {
            boolean cuffie = false;
            for (Automazione a : s.casi) if (a.nome.toLowerCase(java.util.Locale.ITALY).contains("cuffie")) cuffie = true;
            s.titolo = cuffie ? "Cuffie" : disp.isEmpty() ? "Bluetooth" : disp;
            if (s.titolo.equals(disp)) s.sotto = "Bluetooth";
        } else switch (s.chiave) {
            case "volume": s.titolo = "Musica col volume"; s.icona = "nota"; s.colore = ARANCIO; break;
            case "filo": s.titolo = "Cuffie col filo"; break;
            case "wifi": s.titolo = "Wi-Fi"; break;
            case "carica": s.titolo = "Carica"; break;
            case "aereo": s.titolo = "Modalità aereo"; break;
            case "dati": s.titolo = "Dati mobili"; break;
            case "dnd": s.titolo = "Non disturbare"; break;
            case "tema": s.titolo = "Tema"; break;
            case "risparmio": s.titolo = "Risparmio energetico"; break;
            default: s.titolo = primo.nome;
        }
        if (s.sotto.isEmpty()) {
            if (s.casi.size() > 1) s.sotto = s.chiave.startsWith("tasto:") ? "Tasto rapido " + s.chiave.substring(6) : s.casi.size() + " casi";
            else s.sotto = quando(primo) + " → " + fai(primo);
        }
    }

    /** Poche parole per «quando». */
    static String quando(Automazione a) {
        if (a.quando.isEmpty()) return "A mano";
        Blocco b = a.quando.get(0);
        String t;
        switch (b.tipo) {
            case "BT_ON": case "WIFI_ON": t = "Collegato"; break;
            case "BT_OFF": case "WIFI_OFF": t = "Scollegato"; break;
            case "TASTO_ON": t = "Tasto acceso"; break;
            case "TASTO_OFF": t = "Tasto spento"; break;
            case "VOL_ZERO": t = "Volume a zero"; break;
            case "VOL_SU": t = "Lo rialzi"; break;
            case "MUSICA_ON": t = "Premi play"; break;
            case "ORA": t = "Alle " + b.s("ora"); break;
            case "CARICA_ON": t = "In carica"; break;
            case "CARICA_OFF": t = "Staccato"; break;
            default: t = Catalogo.frase(Catalogo.QUANDO, b);
        }
        return a.quando.size() > 1 ? t + " +" + (a.quando.size() - 1) : t;
    }

    /** Poche parole per «fai»: al massimo due azioni, poi «+n». */
    static String fai(Automazione a) {
        StringBuilder s = new StringBuilder();
        int n = 0;
        for (Blocco b : a.fai) {
            if (n == 2) break;
            s.append(n++ > 0 ? " · " : "").append(breve(b));
        }
        if (a.fai.size() > n) s.append(" +").append(a.fai.size() - n);
        return s.toString();
    }

    private static String breve(Blocco b) {
        switch (b.tipo) {
            case "VOLUME": return (b.s("canale").equals("musica") ? "Volume " : "Volume " + b.s("canale") + " ") + b.s("percento") + "%";
            case "APRI_APP": return b.s("app").isEmpty() ? "Scegli l'app" : b.s("app_nome");
            case "MUSICA":
                switch (b.s("comando")) {
                    case "pausa": return "Pausa";
                    case "riprendi": return "Riparte";
                    default: return "Musica: " + b.s("comando");
                }
            case "DNS": return b.s("stato").equals("accendi") ? "Si accende" : b.s("stato").equals("spegni") ? "Si spegne" : "Inverti VPN";
            default: return Catalogo.frase(Catalogo.FAI, b);
        }
    }

    /** Il disegno di una voce del catalogo (nome del file senza «ic_l_»). */
    static String icona(Catalogo.Tipo t) {
        if (t == null) return "fulmine";
        String id = t.id;
        if (id.equals("DNS")) return "scudo";
        if (id.contains("BT") || id.contains("CUFFIE") || id.equals("S_FILO")) return "cuffie";
        if (id.contains("WIFI") || id.contains("DATI") || id.equals("S_RETE")) return "wifi";
        if (id.contains("CARICA")) return "fulmine";
        if (id.contains("CHIAMA")) return "telefono";
        if (id.startsWith("VOL") || id.equals("SUONERIA") || id.equals("S_VOLUME")) return "volume";
        if (id.contains("MUSICA") || id.equals("S_PAUSATA")) return "nota";
        if (id.contains("NOTIFIC")) return "campana";
        return iconaCategoria(t.gruppo);
    }

    static String iconaCategoria(String gruppo) {
        switch (gruppo) {
            case "Applicazioni": return "tasto";
            case "Batteria/Energia": return "batteria";
            case "Chiamata/SMS": case "Telefono": return "telefono";
            case "Connettività": return "wifi";
            case "Data/Orario": return "orologio";
            case "Eventi del dispositivo": case "Stato del dispositivo": case "Impostazioni del dispositivo": case "Schermo": return "telefono";
            case "Input utente": return "tasto";
            case "Sensori": return "movimento";
            case "Volume": return "volume";
            case "Media": return "nota";
            case "Notifiche": case "Messaggistica": return "campana";
            case "File": case "Registro": return "testo";
            case "Interazioni web": case "Località": return "apri";
            case "Variabili": return "testo";
            default: return "fulmine";
        }
    }

    static int colore(String icona) {
        switch (icona) {
            case "cuffie": return VIOLA;
            case "nota": case "volume": return ARANCIO;
            case "scudo": case "batteria": case "fulmine": return MENTA;
            case "wifi": case "telefono": case "apri": return BLU;
            case "campana": case "testo": case "movimento": return ROSA;
            default: return GIALLO;
        }
    }
}
