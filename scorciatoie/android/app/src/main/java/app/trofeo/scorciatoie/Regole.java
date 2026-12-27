package app.trofeo.scorciatoie;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Decide quali automazioni partono. Nessuna parte di Android: si prova sul computer. */
final class Regole {

    /** Lo stato del telefono nel momento dell'evento. */
    interface Stato {
        int batteria(); boolean inCarica(); boolean bluetooth(String indirizzo); boolean wifi(); boolean schermo();
        int volumeMusica(); boolean musica(); boolean pausataDaNoi(); int minuti(); /** 0 = lunedi' */ int giorno();
        /** Altre informazioni per nome; "" se non si sa. */ String info(String cosa);
    }

    static final class Evento {
        final String tipo; final Map<String, String> dati = new HashMap<>();
        Evento(String tipo, String... coppie) {
            this.tipo = tipo;
            for (int i = 0; i + 1 < coppie.length; i += 2) dati.put(coppie[i], coppie[i + 1]);
        }
        String s(String k) { String v = dati.get(k); return v == null ? "" : v; }
    }

    static boolean scatta(Automazione a, Blocco b, Evento e) {
        if (!b.tipo.equals(e.tipo)) return false;
        switch (b.tipo) {
            case "BT_ON": case "BT_OFF":
                return b.s("disp").isEmpty() || b.s("disp").equalsIgnoreCase(e.s("disp"));
            case "BATT_SOTTO": case "BATT_SOPRA": {
                // solo nel momento in cui si attraversa la soglia, non a ogni variazione
                int soglia = b.n("livello", -1), prima = numero(e.s("prima")), ora = numero(e.s("ora"));
                if (soglia < 0 || prima < 0 || ora < 0) return false;
                return b.tipo.equals("BATT_SOTTO") ? prima > soglia && ora <= soglia : prima < soglia && ora >= soglia;
            }
            case "BATT_CALDA": {
                int soglia = b.n("gradi", -1), prima = numero(e.s("prima")), ora = numero(e.s("ora"));
                return soglia >= 0 && prima >= 0 && ora >= 0 && prima < soglia && ora >= soglia;
            }
            case "OGNI":
                return a.id.equals(e.s("id")) && b.s("minuti").equals(e.s("minuti"));
            case "MODO_SUONO":
                return b.s("modo").equals(e.s("modo"));
            case "APP_INSTALLATA": case "APP_AGGIORNATA":
                return b.s("app").isEmpty() || b.s("app").equals(e.s("app"));
            case "ORA":
                return a.id.equals(e.s("id")) && b.s("ora").equals(e.s("ora"));
            case "TASTO_ON": case "TASTO_OFF":
                return b.s("num").equals(e.s("num"));
            case "NOTIFICA":
                return (b.s("app").isEmpty() || b.s("app").equals(e.s("app")))
                        && (b.s("contiene").isEmpty() || e.s("testo").toLowerCase().contains(b.s("contiene").toLowerCase()));
            default:
                return true;
        }
    }

    static int numero(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; } }

    static int minutiDi(String ora) {
        if (!ora.matches("([01]?[0-9]|2[0-3]):[0-5][0-9]")) return -1;
        String[] p = ora.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    /** Una condizione che non si capisce vale «no»: meglio non fare niente. */
    static boolean vale(Blocco b, Stato s) {
        switch (b.tipo) {
            case "S_ORE": {
                int da = minutiDi(b.s("da")), a = minutiDi(b.s("a")), ora = s.minuti();
                if (da < 0 || a < 0) return false;
                return da <= a ? ora >= da && ora < a : ora >= da || ora < a;   // anche a cavallo di mezzanotte
            }
            case "S_GIORNI": return attivoIl(b.s("giorni"), s.giorno());
            case "S_BATT": return "sotto".equals(b.s("verso")) ? s.batteria() < b.n("livello", 0) : s.batteria() > b.n("livello", 100);
            case "S_CARICA": return s.inCarica() == "in carica".equals(b.s("stato"));
            case "S_BT": return s.bluetooth(b.s("disp")) == "collegato".equals(b.s("stato"));
            case "S_WIFI": return s.wifi() == "collegato".equals(b.s("stato"));
            case "S_SCHERMO": return s.schermo() == "acceso".equals(b.s("stato"));
            case "S_VOLUME": return (s.volumeMusica() == 0) == "a zero".equals(b.s("stato"));
            case "S_MUSICA": return s.musica() == "in riproduzione".equals(b.s("stato"));
            case "S_PAUSATA": return s.pausataDaNoi();
            case "S_GIORNO_MESE": {
                int oggi = numero(s.info("giornoMese")), da = b.n("da", -1), a = b.n("a", -1);
                if (oggi < 0 || da < 0 || a < 0) return false;
                return da <= a ? oggi >= da && oggi <= a : oggi >= da || oggi <= a;
            }
            case "S_MESE": return uguale(s, "mese", b.s("mese"));
            case "S_TEMP": {
                int t = numero(s.info("gradi")), soglia = b.n("gradi", -1);
                if (t < 0 || soglia < 0) return false;
                return "sotto".equals(b.s("verso")) ? t < soglia : t > soglia;
            }
            case "S_RISPARMIO": return uguale(s, "risparmio", b.s("stato"));
            case "S_AEREO": return uguale(s, "aereo", b.s("stato"));
            case "S_RETE": return uguale(s, "rete", b.s("stato"));
            case "S_FILO": return uguale(s, "filo", b.s("stato"));
            case "S_BLOCCO": return uguale(s, "blocco", b.s("stato"));
            case "S_DND": return uguale(s, "dnd", b.s("stato"));
            case "S_SUONERIA": return uguale(s, "suoneria", b.s("stato"));
            case "S_TORCIA": return uguale(s, "torcia", b.s("stato"));
            case "S_TEMA": return uguale(s, "tema", b.s("stato"));
            case "S_VERSO": return uguale(s, "verso", b.s("stato"));
            default: return false;
        }
    }

    private static boolean uguale(Stato s, String cosa, String voluto) { return !voluto.isEmpty() && voluto.equals(s.info(cosa)); }

    /** Sostituisce {ora} {data} {batteria} {testo} in una sola passata: il testo inserito non viene riletto. */
    static String riempi(String modello, String ora, String data, int batteria, String testo) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{(ora|data|batteria|testo)\\}").matcher(modello);
        StringBuffer esito = new StringBuffer();
        while (m.find()) {
            String v = m.group(1).equals("ora") ? ora : m.group(1).equals("data") ? data : m.group(1).equals("testo") ? testo : batteria + "%";
            m.appendReplacement(esito, java.util.regex.Matcher.quoteReplacement(v));
        }
        m.appendTail(esito);
        return esito.toString();
    }

    /** Prossimo scatto di «ogni N minuti», agganciato all'orologio cosi' salvare non lo rimanda. */
    static long prossimoOgni(long adesso, int minuti) {
        long passo = Math.max(15, Math.min(1440, minuti)) * 60_000L;
        return (adesso / passo + 1) * passo;
    }

    /** Riconosce scossoni e telefono capovolto dai numeri dell'accelerometro. */
    static final class Movimento {
        private final Deque<Long> colpi = new ArrayDeque<>();
        private long ultimaScossa = -10_000, giuDa = -1;
        private boolean capovolto;

        /** Restituisce SCUOTI, CAPOVOLTO, DRITTO oppure null. */
        String leggi(float x, float y, float z, long ms) {
            double g = Math.sqrt(x * x + y * y + z * z) / 9.81;
            if (g > 2.3) {
                if (colpi.isEmpty() || ms - colpi.peekLast() > 100) colpi.addLast(ms);
                while (ms - colpi.peekFirst() > 1000) colpi.pollFirst();
                if (colpi.size() >= 3 && ms - ultimaScossa > 2000) { ultimaScossa = ms; colpi.clear(); giuDa = -1; return "SCUOTI"; }
                return null;
            }
            if (z < -8.5f) {
                if (giuDa < 0) giuDa = ms;
                else if (!capovolto && ms - giuDa >= 800) { capovolto = true; return "CAPOVOLTO"; }
            } else {
                giuDa = -1;
                if (capovolto && z > 8.5f) { capovolto = false; return "DRITTO"; }
            }
            return null;
        }
    }

    static boolean attivoIl(String giorni, int giorno) { return giorni.length() == 7 && giorni.charAt(giorno) == '1'; }

    /** Minuti da adesso al prossimo scatto di un orario; -1 se non scatta mai. */
    static int traQuanto(String ora, String giorni, int giornoOra, int minutiOra) {
        int m = minutiDi(ora);
        if (m < 0) return -1;
        for (int d = 0; d <= 7; d++) {
            int tra = d * 1440 + m - minutiOra;
            if (tra > 0 && attivoIl(giorni, (giornoOra + d) % 7)) return tra;
        }
        return -1;
    }

    static List<Automazione> daEseguire(List<Automazione> tutte, Evento e, Stato s) {
        List<Automazione> esito = new ArrayList<>();
        for (Automazione a : tutte) {
            if (!a.attiva) continue;
            boolean si = false;
            for (Blocco b : a.quando) if (scatta(a, b, e)) { si = true; break; }
            if (!si) continue;
            for (Blocco b : a.se) if (!vale(b, s)) { si = false; break; }
            if (si) esito.add(a);
        }
        return esito;
    }

    /** Freno contro i giri a vuoto: la stessa automazione al massimo 8 volte in 10 secondi. */
    static final class Freno {
        private final Map<String, Deque<Long>> ultime = new HashMap<>();
        synchronized boolean passa(String id, long adesso) {
            Deque<Long> q = ultime.computeIfAbsent(id, k -> new ArrayDeque<>());
            while (!q.isEmpty() && adesso - q.peekFirst() > 10_000) q.pollFirst();
            if (q.size() >= 8) return false;
            q.addLast(adesso);
            return true;
        }
    }
}
