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
        int volumeMusica(); boolean musica(); boolean pausataDaNoi(); /** Quella app sta suonando adesso? */ default boolean musicaDi(String app) { return false; } int minuti(); /** 0 = lunedi' */ int giorno();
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

    private static boolean dentro(String testo, String cercato) {
        return cercato.isEmpty() || testo.toLowerCase().contains(cercato.toLowerCase());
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
            case "BUIO": case "CHIARO": {
                int soglia = b.n("lux", -1), prima = numero(e.s("prima")), ora = numero(e.s("ora"));
                if (soglia < 0 || prima < 0 || ora < 0) return false;
                return b.tipo.equals("BUIO") ? prima >= soglia && ora < soglia : prima <= soglia && ora > soglia;
            }
            case "USB_DISPOSITIVO_ON": case "USB_DISPOSITIVO_OFF": return dentro(e.s("testo"), b.s("contiene"));
            case "NOTIFICA_PULSANTE": return b.s("pulsante").trim().isEmpty() || b.s("pulsante").trim().equalsIgnoreCase(e.s("testo"));
            case "TESTO_TOCCATO": return dentro(e.s("testo"), b.s("contiene"));
            case "IMPOSTAZIONE_CAMBIATA": return b.s("tabella").equals(e.s("tabella")) && b.s("nome").trim().equals(e.s("nome"));
            case "CRONO_SUPERA": return b.s("crono").trim().equals(e.s("crono")) && b.s("secondi").equals(e.s("secondi"));
            case "DATI_SUPERA": return b.s("mb").equals(e.s("mb"));
            case "ATTIVITA": return b.s("che").equals(e.s("che"));
            case "ADDORMENTATO": return b.s("minuti").equals(e.s("minuti")) && b.s("dalle").equals(e.s("dalle")) && b.s("alle").equals(e.s("alle"));
            case "BOLLA_TOCCATA": return b.s("nome").trim().equalsIgnoreCase(e.s("nome"));
            case "TASTO_CUFFIE": return b.s("quale").equals("qualsiasi") || b.s("quale").equals(e.s("quale"));
            case "SENSORE_VALORE": return b.s("sensore").equals(e.s("sensore")) && b.s("verso").equals(e.s("verso")) && b.s("valore").equals(e.s("valore"));
            case "METEO_CAMBIA": return b.s("zona").equals(e.s("zona")) && b.s("cosa").equals(e.s("cosa")) && b.s("gradi").equals(e.s("gradi"));
            case "CELLA_ENTRA": return !b.s("cella").isEmpty() && b.s("cella").equals(e.s("testo"));
            case "RETE_MOBILE": return b.s("tipo").equals(e.s("testo"));
            case "SEGNALE": return b.s("verso").equals(e.s("verso")) && b.s("tacche").equals(e.s("tacche"));
            case "SMS_DATI": return b.s("porta").equals(e.s("porta")) && dentro(e.s("testo"), b.s("contiene"));
            case "REGISTRO_SISTEMA": return b.s("contiene").trim().equals(e.s("cercato"));
            case "FILE_NUOVO":
                return !b.s("cartella").isEmpty() && b.s("cartella").equals(e.s("cartella")) && dentro(e.s("testo"), b.s("contiene"));
            case "ZONA_ENTRA": case "ZONA_ESCI":
                return !b.s("zona").isEmpty() && b.s("zona").equals(e.s("zona")) && b.s("raggio").equals(e.s("raggio"));
            case "WIFI_NOME_ON": case "WIFI_NOME_OFF":
                return !b.s("nome").isEmpty() && b.s("nome").equalsIgnoreCase(e.s("nome"));
            case "SMS_ARRIVA":
                return stessoNumero(b.s("da"), e.s("da"))
                        && (b.s("contiene").isEmpty() || e.s("testo").toLowerCase().contains(b.s("contiene").toLowerCase()));
            case "CAL_INIZIO": case "CAL_FINE":
                return b.s("contiene").isEmpty() || e.s("titolo").toLowerCase().contains(b.s("contiene").toLowerCase());
            case "FLUTTUANTE":
                return a.id.equals(e.s("id"));
            case "TASTO_VOLUME":
                return b.s("quale").equals(e.s("quale")) && b.s("volte").equals(e.s("volte"));
            case "ALBA": case "TRAMONTO":
                return a.id.equals(e.s("id"));
            case "AUTOMAZIONE_FINITA": case "AUTOMAZIONE_ERRORE": case "AUTOM_ACCESA": case "AUTOM_SPENTA":
                // mai su se stessa, altrimenti girerebbe da sola
                return !a.id.equals(e.s("id")) && (b.s("quale").isEmpty() || b.s("quale").equals(e.s("id")) || b.s("quale_nome").equals(e.s("nome")));
            case "TAG_NFC":
                return !b.s("tag").isEmpty() && b.s("tag").equals(e.s("tag"));
            case "WEBHOOK": case "INTENT_RICEVUTO": case "COMANDO_INTERNET":
                return !b.s("codice").isEmpty() && b.s("codice").equals(e.s("codice"));
            case "VAR_CAMBIATA":
                return !b.s("nome").isEmpty() && b.s("nome").equals(e.s("nome"));
            case "WIDGET":
                return a.id.equals(e.s("id"));
            case "ICONA":
                return a.id.equals(e.s("id"));
            case "APP_APERTA": case "APP_CHIUSA": case "NOTIFICA_TOLTA":
            case "APP_INSTALLATA": case "APP_AGGIORNATA":
                return b.s("app").isEmpty() || b.s("app").equals(e.s("app"));
            case "APP_DISABILITATA": case "APP_ABILITATA":
                return b.s("app").isEmpty() || b.s("app").equals(e.s("app"));
            case "ATTIVITA_APERTA": case "ATTIVITA_CHIUSA":
                return (b.s("app").isEmpty() || b.s("app").equals(e.s("app"))) && dentro(e.s("schermata"), b.s("contiene"));
            case "TESTO_COMPARE":
                // qui «contiene» è la cosa cercata: l'evento porta proprio quella
                return (b.s("app").isEmpty() || b.s("app").equals(e.s("app"))) && b.s("contiene").equals(e.s("cercato"));
            case "CLIC": case "POPUP":
                return (b.s("app").isEmpty() || b.s("app").equals(e.s("app"))) && dentro(e.s("testo"), b.s("contiene"));
            case "SCHERMATA": case "FILE_APERTO": case "FILE_CONDIVISO": case "LINK_CONDIVISO": case "SPOTIFY_BRANO":
                return dentro(e.s("testo"), b.s("contiene"));
            case "ICONA_LUNGA":
                return a.id.equals(e.s("id"));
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
    /** Tutte vere, oppure almeno una se l'automazione lo chiede. Senza condizioni: sempre. */
    static boolean condizioni(Automazione a, Stato s) { return condizioni(a, s, null); }

    static boolean condizioni(Automazione a, Stato s, Evento e) {
        if (a.se.isEmpty()) return true;
        for (Blocco b : a.se) if (vale(a, b, s, e) == a.unaBasta) return a.unaBasta;
        return !a.unaBasta;
    }

    /** L'app della condizione «sta suonando», se c'è: allora i comandi della musica vanno solo a lei. */
    static String appMusica(Automazione a) {
        if (a.unaBasta && a.se.size() > 1) return "";
        for (Blocco b : a.se)
            if (b.tipo.equals("S_MUSICA") && !"1".equals(b.s("non")) && "in riproduzione".equals(b.s("stato"))) return b.s("app");
        return "";
    }

    /** Come sotto, ma sa anche da quale «Quando» è partita l'automazione. */
    static boolean vale(Automazione a, Blocco b, Stato s, Evento e) {
        if (!b.tipo.equals("S_EVENTO")) return vale(b, s);
        int n = b.n("n", 0) - 1;
        boolean si = e != null && n >= 0 && n < a.quando.size() && scatta(a, a.quando.get(n), e);
        return "1".equals(b.s("non")) != si;
    }

    /** Con «non» la condizione vale al contrario. */
    static boolean vale(Blocco b, Stato s) { return "1".equals(b.s("non")) != valeDritta(b, s); }

    private static boolean valeDritta(Blocco b, Stato s) {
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
            case "S_MUSICA": return (b.s("app").isEmpty() ? s.musica() : s.musicaDi(b.s("app"))) == "in riproduzione".equals(b.s("stato"));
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
            case "S_VAR": return confronta(s.info("var:" + b.s("nome")), b.s("confronto"), b.s("valore"));
            case "S_SOLE": {
                double[] z = zona(b.s("zona"));
                String ora = s.info("adesso");
                if (z == null || ora.isEmpty()) return false;
                return Sole.giorno(Long.parseLong(ora), z[0], z[1]) == "giorno".equals(b.s("stato"));
            }
            case "S_SINCRONIA": return uguale(s, "sincronia", b.s("stato"));
            case "S_CAMERA": return uguale(s, "camera", b.s("stato"));
            case "S_MIC": return uguale(s, "microfono", b.s("stato"));
            case "S_DATI_USATI": case "S_ACCESO_DA": {
                boolean dati = b.tipo.equals("S_DATI_USATI");
                int v = numero(s.info(dati ? "datiMB" : "accesoMinuti")), soglia = b.n(dati ? "mb" : "minuti", -1);
                if (v < 0 || soglia < 0) return false;
                return "sotto".equals(b.s("verso")) || "meno di".equals(b.s("verso")) ? v < soglia : v > soglia;
            }
            case "S_MIC_MUTO": return uguale(s, "micMuto", b.s("stato"));
            case "S_HOTSPOT": return uguale(s, "hotspot", b.s("stato"));
            case "S_NFC": return uguale(s, "nfc", b.s("stato"));
            case "S_ATTIVITA": return uguale(s, "attivita", b.s("che"));
            case "S_CELLA": return !b.s("cella").isEmpty() && b.s("cella").equals(s.info("cella"));
            case "S_RETE_MOBILE": return uguale(s, "reteMobile", b.s("tipo"));
            case "S_SEGNALE": {
                int v = numero(s.info("segnale")), soglia = b.n("tacche", -1);
                if (v < 0 || soglia < 0) return false;
                return "sotto".equals(b.s("verso")) ? v < soglia : v > soglia;
            }
            case "S_LAVORO": return uguale(s, "lavoro", b.s("stato"));
            case "S_ROOT": return uguale(s, "root", b.s("stato"));
            case "S_AUTO": return uguale(s, "auto", b.s("stato"));
            case "S_AOD": return uguale(s, "aod", b.s("stato"));
            case "S_TETHER_USB": return uguale(s, "tetherUsb", b.s("stato"));
            case "S_IMPOSTAZIONE": return confronta(s.info("impostazione:" + b.s("tabella") + ":" + b.s("nome").trim()), b.s("confronto"), b.s("valore"));
            case "S_ACCESSIBILITA": return uguale(s, "accessibilita", b.s("stato"));
            case "S_SHIZUKU": return uguale(s, "shizuku", b.s("stato"));
            case "S_DEBUG_USB": return uguale(s, "debugUsb", b.s("stato"));
            case "S_IP": return !b.s("ip").trim().isEmpty() && s.info("ip").startsWith(b.s("ip").trim());
            case "S_CRONO": return s.info("crono:" + b.s("crono").trim()).equals(b.s("stato"));
            case "S_ROAMING": return uguale(s, "roaming", b.s("stato"));
            case "S_ROTAZIONE": return uguale(s, "rotazione", b.s("stato"));
            case "S_TASTIERA": return uguale(s, "tastiera", b.s("stato"));
            case "S_FACCIA": return uguale(s, "faccia", b.s("stato"));
            case "S_SQUILLA": return uguale(s, "squillo", b.s("stato"));
            case "S_VIVAVOCE": return uguale(s, "vivavoce", b.s("stato"));
            case "S_LUMINOSITA": {
                int v = numero(s.info("luminosita")), soglia = b.n("percento", -1);
                if (v < 0 || soglia < 0) return false;
                return "sotto".equals(b.s("verso")) ? v < soglia : v > soglia;
            }
            case "S_INSTALLATA":
                return !b.s("app").isEmpty() && uguale(s, "installata:" + b.s("app"), b.s("stato"));
            case "S_AUTOMAZIONE": case "S_IN_CORSO":
                return !b.s("quale").isEmpty() && uguale(s, (b.tipo.equals("S_AUTOMAZIONE") ? "automazione:" : "corso:")
                        + b.s("quale") + "|" + b.s("quale_nome"), b.s("stato"));
            case "S_GPS": return uguale(s, "gps", b.s("stato"));
            case "S_VPN_ATTIVA": return uguale(s, "vpn", b.s("stato"));
            case "S_ZONA": {
                String[] qui = s.info("posizione").split(",");
                if (qui.length != 2) return false;
                Boolean d;
                try { d = inZona(Double.parseDouble(qui[0]), Double.parseDouble(qui[1]), b.s("zona"), b.n("raggio", 200), null); }
                catch (NumberFormatException x) { return false; }
                return d != null && d == "dentro".equals(b.s("stato"));
            }
            case "S_WIFI_NOME":
                return !b.s("nome").isEmpty() && b.s("nome").equalsIgnoreCase(s.info("wifiNome")) == "collegato".equals(b.s("stato"));
            case "S_CALENDARIO": return uguale(s, "calendario", b.s("stato"));
            case "S_TESTO_SCHERMO": {
                String c = b.s("testo").isEmpty() ? "" : s.info("schermo:" + b.s("testo"));
                return !c.isEmpty() && c.equals("sì") == "esserci".equals(b.s("stato"));
            }
            case "S_APP": {
                String davanti = s.info("app");
                return !davanti.isEmpty() && !b.s("app").isEmpty() && davanti.equals(b.s("app")) == "aperta".equals(b.s("stato"));
            }
            case "S_CHIAMATA": return uguale(s, "chiamata", b.s("stato"));
            case "S_VICINO": return uguale(s, "vicino", b.s("stato"));
            case "S_LUCE": {
                int lux = numero(s.info("lux")), soglia = b.n("lux", -1);
                if (lux < 0 || soglia < 0) return false;
                return "sotto".equals(b.s("verso")) ? lux < soglia : lux > soglia;
            }
            case "S_LIVELLO": {
                int v = numero(s.info("vol:" + b.s("canale"))), soglia = b.n("percento", -1);
                if (v < 0 || soglia < 0) return false;
                return "sotto".equals(b.s("verso")) ? v < soglia : v > soglia;
            }
            case "S_NOTIFICA": {
                String c = s.info("notifica:" + b.s("app"));
                return !c.isEmpty() && c.equals("sì") == "esserci".equals(b.s("stato"));
            }
            default: return false;
        }
    }

    /** Due numeri sono lo stesso se coincidono le ultime 9 cifre (con o senza +39). Vuoto = chiunque. */
    static boolean stessoNumero(String voluto, String vero) {
        String a = voluto.replaceAll("[ ().-]", ""), b = vero.replaceAll("[ ().-]", "");
        if (a.isEmpty()) return true;
        if (a.length() < 9 || b.length() < 9) return a.equalsIgnoreCase(b);
        return a.substring(a.length() - 9).equals(b.substring(b.length() - 9));
    }

    /** "lat,lon" valido, altrimenti null. */
    static double[] zona(String s) {
        String[] p = s.split(",");
        if (p.length != 2) return null;
        try {
            double a = Double.parseDouble(p[0].trim()), o = Double.parseDouble(p[1].trim());
            return Math.abs(a) <= 90 && Math.abs(o) <= 180 ? new double[]{a, o} : null;
        } catch (NumberFormatException e) { return null; }
    }

    /**
     * Sei nel posto? Con un margine del 20% in uscita, così sul bordo non va avanti e indietro.
     * prima = com'era l'ultima volta (null se non si sa). Restituisce null se il posto non è scelto.
     */
    static Boolean inZona(double lat, double lon, String zona, int raggio, Boolean prima) {
        double[] z = zona(zona);
        if (z == null || raggio <= 0) return null;
        double dLat = Math.toRadians(z[0] - lat), dLon = Math.toRadians(z[1] - lon);
        double h = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(z[0])) * Math.pow(Math.sin(dLon / 2), 2);
        double metri = 2 * 6371000 * Math.asin(Math.min(1, Math.sqrt(h)));
        return metri <= (Boolean.TRUE.equals(prima) ? raggio * 1.2 : raggio);
    }

    /** La condizione scritta dentro un blocco «Se» (c_tipo, c_…). */
    static Blocco condizione(Blocco se) {
        Blocco b = new Blocco(se.s("c_tipo"));
        for (Map.Entry<String, String> e : se.p.entrySet())
            if (e.getKey().startsWith("c_") && !e.getKey().equals("c_tipo")) b.p.put(e.getKey().substring(2), e.getValue());
        return b;
    }

    /** Numeri se lo sono entrambi, altrimenti testo senza badare alle maiuscole. */
    static boolean confronta(String vera, String come, String voluta) {
        Double a = decimale(vera), b = decimale(voluta);
        boolean numeri = a != null && b != null;
        switch (come) {
            case "uguale a": return numeri ? a.doubleValue() == b.doubleValue() : vera.equalsIgnoreCase(voluta);
            case "diversa da": return numeri ? a.doubleValue() != b.doubleValue() : !vera.equalsIgnoreCase(voluta);
            case "maggiore di": return numeri && a > b;
            case "minore di": return numeri && a < b;
            case "che contiene": return !voluta.isEmpty() && vera.toLowerCase().contains(voluta.toLowerCase());
            default: return false;
        }
    }

    private static Double decimale(String s) {
        String t = s.trim().replace(',', '.');
        return t.matches("-?[0-9]{1,12}(\\.[0-9]{1,6})?") ? Double.valueOf(t) : null;
    }

    /** Somma a una variabile; se non è un numero parte da zero. */
    static String somma(String vera, String quanto) {
        Double q = decimale(quanto), v = decimale(vera);
        double r = (v == null ? 0 : v) + (q == null ? 0 : q);
        return r == Math.rint(r) && Math.abs(r) < 1e15 ? String.valueOf((long) r) : String.valueOf(r);
    }

    private static boolean uguale(Stato s, String cosa, String voluto) { return !voluto.isEmpty() && voluto.equals(s.info(cosa)); }

    /** Sostituisce {ora} {data} {batteria} {testo} {v:nome} in una sola passata: il testo inserito non viene riletto. */
    static String riempi(String modello, String ora, String data, int batteria, String testo, java.util.function.Function<String, String> variabile) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{(ora|data|batteria|testo|v:[^{}]{1,60})\\}").matcher(modello);
        StringBuffer esito = new StringBuffer();
        while (m.find()) {
            String k = m.group(1);
            String v = k.equals("ora") ? ora : k.equals("data") ? data : k.equals("testo") ? testo : k.equals("batteria") ? batteria + "%" : variabile.apply(k.substring(2));
            m.appendReplacement(esito, java.util.regex.Matcher.quoteReplacement(v));
        }
        m.appendTail(esito);
        return esito.toString();
    }

    static String riempi(String modello, String ora, String data, int batteria, String testo) {
        return riempi(modello, ora, data, batteria, testo, n -> "");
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
            si = condizioni(a, s, e);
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
