package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.List;

/**
 * L'elenco di tutto quello che l'app sa fare. Per aggiungere una funzione si aggiunge una riga qui
 * (la schermata si costruisce da sola) e il suo effetto in Esecutore o in Motore.
 */
final class Catalogo {
    private Catalogo() { }
    static final int QUANDO = 0, SE = 1, FAI = 2;

    /** Come si sceglie un valore. */
    enum Come { SCELTA, NUMERO, TESTO, ORA, GIORNI, BLUETOOTH, APP, APP_O_TUTTE, AUTOMAZIONE }

    static final class Campo {
        final String chiave, nome, iniziale; final Come come; final String[] scelte; final int min, max;
        Campo(String chiave, String nome, Come come, String iniziale, int min, int max, String... scelte) {
            this.chiave = chiave; this.nome = nome; this.come = come; this.iniziale = iniziale;
            this.min = min; this.max = max; this.scelte = scelte;
        }
    }

    static final class Tipo {
        final int genere; final String id, gruppo, icona, nome, permesso; final Campo[] campi;
        Tipo(int genere, String id, String gruppo, String icona, String nome, String permesso, Campo... campi) {
            this.genere = genere; this.id = id; this.gruppo = gruppo; this.icona = icona; this.nome = nome;
            this.permesso = permesso; this.campi = campi;
        }
        Blocco nuovo() {
            Blocco b = new Blocco(id);
            for (Campo c : campi) b.p.put(c.chiave, c.iniziale);
            return b;
        }
    }

    private static Campo scelta(String k, String n, String... s) { return new Campo(k, n, Come.SCELTA, s[0], 0, 0, s); }
    private static Campo numero(String k, String n, int iniziale, int min, int max) { return new Campo(k, n, Come.NUMERO, String.valueOf(iniziale), min, max); }
    private static Campo testo(String k, String n, String iniziale) { return new Campo(k, n, Come.TESTO, iniziale, 0, 0); }
    private static Campo di(String k, String n, Come c, String iniziale) { return new Campo(k, n, c, iniziale, 0, 0); }

    static final String[] MESI = {"gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"};

    static final List<Tipo> TUTTI = new ArrayList<>();
    private static void q(String id, String g, String i, String n, String perm, Campo... c) { TUTTI.add(new Tipo(QUANDO, id, g, i, n, perm, c)); }
    private static void s(String id, String g, String i, String n, String perm, Campo... c) { TUTTI.add(new Tipo(SE, id, g, i, n, perm, c)); }
    private static void f(String id, String g, String i, String n, String perm, Campo... c) { TUTTI.add(new Tipo(FAI, id, g, i, n, perm, c)); }

    static {
        Campo disp = di("disp", "Quale dispositivo", Come.BLUETOOTH, "");
        Campo num = scelta("num", "Quale tasto", "1", "2", "3");
        Campo giorni = di("giorni", "In quali giorni", Come.GIORNI, "1111111");

        q("BT_ON", "Collegamenti", "🎧", "Bluetooth collegato", "bt", disp);
        q("BT_OFF", "Collegamenti", "🎧", "Bluetooth scollegato", "bt", disp);
        q("CUFFIE_ON", "Collegamenti", "🔌", "Cuffie col filo inserite", "");
        q("CUFFIE_OFF", "Collegamenti", "🔌", "Cuffie col filo tolte", "");
        q("WIFI_ON", "Collegamenti", "📶", "Wi-Fi collegato", "");
        q("WIFI_OFF", "Collegamenti", "📶", "Wi-Fi scollegato", "");
        q("CARICA_ON", "Batteria", "⚡", "Messo in carica", "");
        q("CARICA_OFF", "Batteria", "⚡", "Tolto dalla carica", "");
        q("BATT_SOTTO", "Batteria", "🪫", "Batteria scende a", "", numero("livello", "Percentuale", 20, 1, 100));
        q("BATT_SOPRA", "Batteria", "🔋", "Batteria sale a", "", numero("livello", "Percentuale", 80, 1, 100));
        q("ORA", "Tempo", "⏰", "A un orario", "", di("ora", "Ora", Come.ORA, "08:00"), giorni);
        q("SCHERMO_ON", "Telefono", "📱", "Schermo acceso", "");
        q("SCHERMO_OFF", "Telefono", "🌙", "Schermo spento", "");
        q("SBLOCCO", "Telefono", "🔓", "Telefono sbloccato", "");
        q("AVVIO", "Telefono", "🚀", "Telefono riacceso", "");
        q("VOL_ZERO", "Musica", "🔇", "Volume musica a zero", "");
        q("VOL_SU", "Musica", "🔊", "Volume musica rialzato da zero", "");
        q("MUSICA_ON", "Musica", "▶️", "Parte della musica", "");
        q("MUSICA_OFF", "Musica", "⏸️", "La musica si ferma", "");
        q("NOTIFICA", "Messaggi", "🔔", "Arriva una notifica", "ascolto", di("app", "Da quale app", Come.APP_O_TUTTE, ""), testo("contiene", "Che contiene (vuoto = qualsiasi)", ""));
        q("TASTO_ON", "Tasti", "🟦", "Tasto rapido acceso", "", num, testo("nome", "Nome del tasto", "Scorciatoia"));
        q("TASTO_OFF", "Tasti", "⬜", "Tasto rapido spento", "", num);
        q("TESTO", "Tasti", "✂️", "Condividi o seleziona un testo", "");

        q("BATT_CALDA", "Batteria", "🌡️", "La batteria si scalda", "", numero("gradi", "Gradi", 40, 25, 60));
        q("RISPARMIO_ON", "Batteria", "🍃", "Risparmio energetico acceso", "");
        q("RISPARMIO_OFF", "Batteria", "🍃", "Risparmio energetico spento", "");
        q("OGNI", "Tempo", "🔁", "Ogni tot minuti", "", numero("minuti", "Ogni quanti minuti", 60, 15, 1440));
        q("AEREO_ON", "Collegamenti", "✈️", "Modalità aereo accesa", "");
        q("AEREO_OFF", "Collegamenti", "✈️", "Modalità aereo spenta", "");
        q("DATI_ON", "Collegamenti", "📡", "Inizi a usare i dati mobili", "");
        q("DATI_OFF", "Collegamenti", "📡", "Smetti di usare i dati mobili", "");
        q("DND_ON", "Telefono", "⛔", "Non disturbare acceso", "");
        q("DND_OFF", "Telefono", "⛔", "Non disturbare spento", "");
        q("MODO_SUONO", "Telefono", "📳", "Cambia suoneria, vibrazione o silenzioso", "", scelta("modo", "Passa a", "silenzioso", "vibrazione", "suona"));
        q("TEMA_SCURO", "Telefono", "🌓", "Tema scuro acceso", "");
        q("TEMA_CHIARO", "Telefono", "🌓", "Tema chiaro acceso", "");
        q("SCUOTI", "Movimento", "🫨", "Scuoti il telefono (a schermo acceso)", "");
        q("CAPOVOLTO", "Movimento", "🙃", "Metti a faccia in giù (a schermo acceso)", "");
        q("DRITTO", "Movimento", "🙂", "Rigiri a faccia in su (a schermo acceso)", "");
        Campo quale = di("app", "Quale app", Come.APP_O_TUTTE, "");
        q("APP_INSTALLATA", "App", "📥", "Installi un'app", "", quale);
        q("APP_AGGIORNATA", "App", "♻️", "Un'app si aggiorna", "", quale);
        q("APP_RIMOSSA", "App", "🗑️", "Disinstalli un'app", "");

        s("S_ORE", "Tempo", "🕒", "Tra due orari", "", di("da", "Dalle", Come.ORA, "08:00"), di("a", "Alle", Come.ORA, "18:00"));
        s("S_GIORNI", "Tempo", "📅", "Solo in certi giorni", "", di("giorni", "Giorni", Come.GIORNI, "1111100"));
        s("S_BATT", "Batteria", "🔋", "Batteria", "", scelta("verso", "Deve essere", "sotto", "sopra"), numero("livello", "Percentuale", 30, 1, 100));
        s("S_CARICA", "Batteria", "⚡", "Carica", "", scelta("stato", "Il telefono è", "in carica", "non in carica"));
        s("S_BT", "Collegamenti", "🎧", "Bluetooth", "bt", disp, scelta("stato", "Deve essere", "collegato", "scollegato"));
        s("S_WIFI", "Collegamenti", "📶", "Wi-Fi", "", scelta("stato", "Deve essere", "collegato", "scollegato"));
        s("S_SCHERMO", "Telefono", "📱", "Schermo", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_VOLUME", "Musica", "🔇", "Volume musica", "", scelta("stato", "Deve essere", "a zero", "sopra zero"));
        s("S_MUSICA", "Musica", "🎵", "Musica", "", scelta("stato", "Deve essere", "in riproduzione", "ferma"));
        s("S_PAUSATA", "Musica", "⏸️", "Messa in pausa da Scorciatoie", "");

        s("S_GIORNO_MESE", "Tempo", "🗓️", "Giorni del mese", "", numero("da", "Dal giorno", 1, 1, 31), numero("a", "Al giorno", 31, 1, 31));
        s("S_MESE", "Tempo", "🗓️", "Mese", "", scelta("mese", "Quale mese", MESI));
        s("S_TEMP", "Batteria", "🌡️", "Temperatura batteria", "", scelta("verso", "Deve essere", "sotto", "sopra"), numero("gradi", "Gradi", 40, 0, 60));
        s("S_RISPARMIO", "Batteria", "🍃", "Risparmio energetico", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_AEREO", "Collegamenti", "✈️", "Modalità aereo", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_RETE", "Collegamenti", "📡", "Rete in uso", "", scelta("stato", "Sto usando", "Wi-Fi", "dati mobili", "nessuna"));
        s("S_FILO", "Collegamenti", "🔌", "Cuffie col filo", "", scelta("stato", "Devono essere", "inserite", "tolte"));
        s("S_BLOCCO", "Telefono", "🔒", "Blocco schermo", "", scelta("stato", "Il telefono è", "bloccato", "sbloccato"));
        s("S_DND", "Telefono", "⛔", "Non disturbare", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_SUONERIA", "Telefono", "📳", "Suoneria", "", scelta("stato", "Deve essere", "silenzioso", "vibrazione", "suona"));
        s("S_TORCIA", "Telefono", "🔦", "Torcia", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_TEMA", "Telefono", "🌓", "Tema", "", scelta("stato", "Deve essere", "scuro", "chiaro"));
        s("S_VERSO", "Telefono", "🔄", "Come è girato lo schermo", "", scelta("stato", "Deve essere", "verticale", "orizzontale"));

        Campo canale = scelta("canale", "Quale volume", "musica", "suoneria", "notifiche", "sveglia", "chiamata");
        f("VOLUME", "Audio", "🔊", "Imposta il volume", "", canale, numero("percento", "Percentuale", 50, 0, 100));
        f("VOLUME_PASSO", "Audio", "🎚️", "Volume di un passo", "", canale, scelta("verso", "Verso", "su", "giù"));
        f("SUONERIA", "Audio", "📳", "Suona, vibra o silenzioso", "dnd", scelta("modo", "Modo", "silenzioso", "vibrazione", "suona"));
        f("DND", "Audio", "⛔", "Non disturbare", "dnd", scelta("stato", "Stato", "acceso", "spento"));
        f("MUSICA", "Musica", "🎵", "Comanda la musica", "", scelta("comando", "Cosa fare", "pausa", "riprendi", "play/pausa", "avanti", "indietro", "non riprendere più"));
        f("APRI_APP", "Apri", "📦", "Apri un'app", "sopra", di("app", "Quale app", Come.APP, ""));
        f("APRI_SITO", "Apri", "🌐", "Apri un sito", "sopra", testo("url", "Indirizzo (https://…)", "https://"));
        f("DNS", "Rete", "🛡️", "DNS senza pubblicità", "vpn", scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"), testo("server", "Indirizzo del DNS", "dns.adguard-dns.com"));
        f("NOTIFICA_MIA", "Avvisi", "🔔", "Mostra una notifica", "", testo("titolo", "Titolo", "Scorciatoie"), testo("testo", "Testo", ""));
        f("MESSAGGIO", "Avvisi", "💬", "Messaggio veloce a schermo", "", testo("testo", "Testo", ""));
        f("PARLA", "Avvisi", "🗣️", "Leggi ad alta voce", "", testo("testo", "Testo", ""));
        f("VIBRA", "Avvisi", "📳", "Vibra", "", numero("ms", "Durata in millesimi", 400, 50, 5000));
        f("TORCIA", "Telefono", "🔦", "Torcia", "", scelta("stato", "Cosa fare", "inverti", "accendi", "spegni"));
        f("LUMINOSITA", "Telefono", "☀️", "Luminosità", "scrivi", numero("percento", "Percentuale", 50, 1, 100));
        f("SPEGNIMENTO", "Telefono", "⏲️", "Spegni schermo dopo", "scrivi", numero("secondi", "Secondi", 60, 15, 1800));
        f("SALVA_TESTO", "Altro", "📝", "Salva il testo in Download", "", testo("file", "Nome del file", "Testi salvati"));
        f("APPUNTI", "Testo", "📋", "Copia un testo", "", testo("testo", "Testo (puoi usare {ora} {data} {batteria})", ""));
        f("CONDIVIDI", "Testo", "📤", "Condividi un testo (scegli tu a chi)", "sopra", testo("testo", "Testo", ""));
        f("SUONO", "Audio", "🛎️", "Suona", "", scelta("quale", "Quale suono", "notifica", "sveglia", "suoneria"));
        f("FERMA_SUONO", "Audio", "🔕", "Ferma il suono", "");
        f("ORA_VOCE", "Avvisi", "🕰️", "Di' che ora è", "");
        f("SVEGLIA", "Orologio", "⏰", "Metti una sveglia", "sopra", di("ora", "Ora", Come.ORA, "07:00"), testo("nome", "Nome", "Sveglia"));
        f("TIMER", "Orologio", "⏱️", "Avvia un timer", "sopra", numero("minuti", "Minuti", 10, 1, 1440), testo("nome", "Nome", "Timer"));
        f("HOME", "Apri", "🏠", "Vai alla schermata principale", "sopra");
        f("PANNELLO", "Apri", "⚙️", "Apri un pannello del telefono", "sopra", scelta("quale", "Quale", "internet", "Wi-Fi", "Bluetooth", "volume", "NFC", "posizione", "aereo", "batteria", "schermo"));
        f("CHIAMA", "Apri", "📞", "Prepara una chiamata (premi tu)", "sopra", testo("numero", "Numero", ""));
        f("SMS_PRONTO", "Apri", "✉️", "Prepara un SMS (invii tu)", "sopra", testo("numero", "Numero", ""), testo("testo", "Testo", ""));
        f("NAVIGA", "Apri", "🗺️", "Apri le mappe su un posto", "sopra", testo("posto", "Indirizzo o posto", ""));
        f("ROTAZIONE", "Telefono", "🔄", "Rotazione automatica", "scrivi", scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"));
        f("CANCELLA_NOTIFICHE", "Avvisi", "🧹", "Togli le notifiche di un'app", "ascolto", di("app", "Quale app", Come.APP, ""));
        f("AUTOMAZIONE", "Scorciatoie", "🧩", "Accendi o spegni un'automazione", "", di("quale", "Quale automazione", Come.AUTOMAZIONE, ""), scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"));
        f("ESEGUI_ALTRA", "Scorciatoie", "▶️", "Fai partire un'altra automazione", "", di("quale", "Quale automazione", Come.AUTOMAZIONE, ""));
        f("ATTENDI", "Altro", "⏳", "Aspetta", "", numero("secondi", "Secondi", 2, 1, 600));
    }

    static Tipo tipo(int genere, String id) {
        for (Tipo t : TUTTI) if (t.genere == genere && t.id.equals(id)) return t;
        return null;
    }

    /** Cerca nel nome e nel gruppo, senza badare alle maiuscole. */
    static List<Tipo> cerca(int genere, String parola) {
        String p = parola.trim().toLowerCase(java.util.Locale.ITALY);
        List<Tipo> esito = new ArrayList<>();
        for (Tipo t : TUTTI) if (t.genere == genere && (t.nome + " " + t.gruppo).toLowerCase(java.util.Locale.ITALY).contains(p)) esito.add(t);
        return esito;
    }

    static final String[] GIORNI = {"lun", "mar", "mer", "gio", "ven", "sab", "dom"};

    static String giorni(String g) {
        if ("1111111".equals(g)) return "ogni giorno";
        if ("1111100".equals(g)) return "lun–ven";
        if ("0000011".equals(g)) return "sab e dom";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7 && i < g.length(); i++) if (g.charAt(i) == '1') b.append(b.length() > 0 ? " " : "").append(GIORNI[i]);
        return b.length() == 0 ? "mai" : b.toString();
    }

    /** La frase che descrive un blocco, es. «Imposta il volume: musica, 100%». */
    static String frase(int genere, Blocco b) {
        Tipo t = tipo(genere, b.tipo);
        if (t == null) return b.tipo;
        StringBuilder d = new StringBuilder();
        for (Campo c : t.campi) {
            String v = b.s(c.chiave);
            if (c.come == Come.BLUETOOTH) v = v.isEmpty() ? "qualsiasi" : b.s(c.chiave + "_nome");
            else if (c.come == Come.AUTOMAZIONE) v = v.isEmpty() ? "scegli quale" : b.s(c.chiave + "_nome");
            else if (c.come == Come.APP) v = v.isEmpty() ? "scegli l'app" : b.s(c.chiave + "_nome");
            else if (c.come == Come.APP_O_TUTTE) v = v.isEmpty() ? "qualsiasi app" : b.s(c.chiave + "_nome");
            else if (c.come == Come.GIORNI) v = giorni(v);
            else if (c.chiave.equals("percento") || c.chiave.equals("livello")) v = v + "%";
            else if (c.chiave.equals("num")) v = "n. " + v;
            else if (c.chiave.equals("gradi")) v = v + " °C";
            else if (c.chiave.equals("minuti")) v = v + " min";
            else if (c.chiave.equals("ms")) v = v + " ms";
            else if (c.chiave.equals("secondi")) v = v + " s";
            if (!v.isEmpty()) d.append(d.length() > 0 ? ", " : "").append(v);
        }
        return d.length() == 0 ? t.nome : t.nome + ": " + d;
    }
}
