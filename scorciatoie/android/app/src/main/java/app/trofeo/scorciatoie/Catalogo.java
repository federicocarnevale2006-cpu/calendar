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
    enum Come { SCELTA, NUMERO, TESTO, ORA, GIORNI, BLUETOOTH, APP, APP_O_TUTTE, AUTOMAZIONE, VARIABILE, CONDIZIONE, ZONA, IMMAGINE, TAG, CODICE, FILE, CARTELLA, SCORCIATOIA, SUONERIA, CELLA, TASTIERA, SCENA, PLUGIN, PLUGIN_CONDIZIONE, PROGRAMMA, SEGRETO }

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
            for (Campo c : campi) b.p.put(c.chiave, c.come == Come.CODICE ? codice() : c.come == Come.SEGRETO ? codice() + codice() : c.iniziale);
            return b;
        }
    }

    /** 24 cifre a caso: la «password» di un collegamento. */
    static String codice() {
        byte[] b = new byte[12];
        new java.security.SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 255));
        return s.toString();
    }

    private static Campo scelta(String k, String n, String... s) { return new Campo(k, n, Come.SCELTA, s[0], 0, 0, s); }
    private static Campo numero(String k, String n, int iniziale, int min, int max) { return new Campo(k, n, Come.NUMERO, String.valueOf(iniziale), min, max); }
    private static Campo testo(String k, String n, String iniziale) { return new Campo(k, n, Come.TESTO, iniziale, 0, 0); }
    private static Campo di(String k, String n, Come c, String iniziale) { return new Campo(k, n, c, iniziale, 0, 0); }

    static final String[] MESI = {"gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"};

    /** Le categorie nello stesso ordine di MacroDroid (Quando, Solo se, Fai). Quelle ancora vuote si vedono come «presto». */
    static final String[][] CATEGORIE = {
            {"Applicazioni", "Batteria/Energia", "Chiamata/SMS", "Connettività", "Data/Orario", "Eventi del dispositivo",
                    "Input utente", "Località", "Sensori", "Specifiche di Scorciatoie"},
            {"Batteria/Energia", "Connettività", "Data/Orario", "Località", "Media", "Notifiche", "Schermo", "Sensori",
                    "Specifiche di Scorciatoie", "Stato del dispositivo", "Telefono", "Volume"},
            {"Applicazioni", "Azioni del dispositivo", "Camera/Cartella", "Condizioni/Loop", "Connettività", "Data/Orario",
                    "File", "Impostazioni del dispositivo", "Interazioni web", "Lista Macro", "Località", "Media",
                    "Messaggistica", "Notifiche", "Registro", "Schermo", "Telefono", "Variabili", "Volume"}};

    static final List<Tipo> TUTTI = new ArrayList<>();
    private static void q(String id, String g, String i, String n, String perm, Campo... c) { TUTTI.add(new Tipo(QUANDO, id, g, i, n, perm, c)); }
    private static void s(String id, String g, String i, String n, String perm, Campo... c) { TUTTI.add(new Tipo(SE, id, g, i, n, perm, c)); }
    private static void f(String id, String g, String i, String n, String perm, Campo... c) { TUTTI.add(new Tipo(FAI, id, g, i, n, perm, c)); }

    static {
        Campo disp = di("disp", "Quale dispositivo", Come.BLUETOOTH, "");
        Campo num = scelta("num", "Quale tasto", "1", "2", "3");
        Campo giorni = di("giorni", "In quali giorni", Come.GIORNI, "1111111");

        q("BT_ON", "Connettività", "🎧", "Bluetooth collegato", "bt", disp);
        q("BT_OFF", "Connettività", "🎧", "Bluetooth scollegato", "bt", disp);
        q("CUFFIE_ON", "Eventi del dispositivo", "🔌", "Cuffie col filo inserite", "");
        q("CUFFIE_OFF", "Eventi del dispositivo", "🔌", "Cuffie col filo tolte", "");
        q("WIFI_ON", "Connettività", "📶", "Wi-Fi collegato", "");
        q("WIFI_OFF", "Connettività", "📶", "Wi-Fi scollegato", "");
        q("CARICA_ON", "Batteria/Energia", "⚡", "Messo in carica", "");
        q("CARICA_OFF", "Batteria/Energia", "⚡", "Tolto dalla carica", "");
        q("BATT_SOTTO", "Batteria/Energia", "🪫", "Batteria scende a", "", numero("livello", "Percentuale", 20, 1, 100));
        q("BATT_SOPRA", "Batteria/Energia", "🔋", "Batteria sale a", "", numero("livello", "Percentuale", 80, 1, 100));
        q("ORA", "Data/Orario", "⏰", "A un orario", "", di("ora", "Ora", Come.ORA, "08:00"), giorni);
        q("SCHERMO_ON", "Eventi del dispositivo", "📱", "Schermo acceso", "");
        q("SCHERMO_OFF", "Eventi del dispositivo", "🌙", "Schermo spento", "");
        q("SBLOCCO", "Eventi del dispositivo", "🔓", "Telefono sbloccato", "");
        q("AVVIO", "Eventi del dispositivo", "🚀", "Telefono riacceso", "");
        q("VOL_ZERO", "Eventi del dispositivo", "🔇", "Volume musica a zero", "");
        q("VOL_SU", "Eventi del dispositivo", "🔊", "Volume musica rialzato da zero", "");
        q("MUSICA_ON", "Eventi del dispositivo", "▶️", "Parte della musica", "");
        q("MUSICA_OFF", "Eventi del dispositivo", "⏸️", "La musica si ferma", "");
        q("NOTIFICA", "Eventi del dispositivo", "🔔", "Arriva una notifica", "ascolto", di("app", "Da quale app", Come.APP_O_TUTTE, ""), testo("contiene", "Che contiene (vuoto = qualsiasi)", ""));
        q("TASTO_ON", "Input utente", "🟦", "Tasto rapido acceso", "", num, testo("nome", "Nome del tasto", "Scorciatoia"));
        q("TASTO_OFF", "Input utente", "⬜", "Tasto rapido spento", "", num);
        q("TESTO", "Input utente", "✂️", "Condividi o seleziona un testo", "");

        q("BATT_CALDA", "Batteria/Energia", "🌡️", "La batteria si scalda", "", numero("gradi", "Gradi", 40, 25, 60));
        q("RISPARMIO_ON", "Batteria/Energia", "🍃", "Risparmio energetico acceso", "");
        q("RISPARMIO_OFF", "Batteria/Energia", "🍃", "Risparmio energetico spento", "");
        q("OGNI", "Data/Orario", "🔁", "Ogni tot minuti", "", numero("minuti", "Ogni quanti minuti", 60, 15, 1440));
        q("AEREO_ON", "Connettività", "✈️", "Modalità aereo accesa", "");
        q("AEREO_OFF", "Connettività", "✈️", "Modalità aereo spenta", "");
        q("DATI_ON", "Connettività", "📡", "Inizi a usare i dati mobili", "");
        q("DATI_OFF", "Connettività", "📡", "Smetti di usare i dati mobili", "");
        q("DND_ON", "Eventi del dispositivo", "⛔", "Non disturbare acceso", "");
        q("DND_OFF", "Eventi del dispositivo", "⛔", "Non disturbare spento", "");
        q("MODO_SUONO", "Eventi del dispositivo", "📳", "Cambia suoneria, vibrazione o silenzioso", "", scelta("modo", "Passa a", "silenzioso", "vibrazione", "suona"));
        q("TEMA_SCURO", "Eventi del dispositivo", "🌓", "Tema scuro acceso", "");
        q("TEMA_CHIARO", "Eventi del dispositivo", "🌓", "Tema chiaro acceso", "");
        q("SCUOTI", "Sensori", "🫨", "Scuoti il telefono (a schermo acceso)", "");
        q("CAPOVOLTO", "Sensori", "🙃", "Metti a faccia in giù (a schermo acceso)", "");
        q("DRITTO", "Sensori", "🙂", "Rigiri a faccia in su (a schermo acceso)", "");
        Campo quale = di("app", "Quale app", Come.APP_O_TUTTE, "");
        q("APP_INSTALLATA", "Applicazioni", "📥", "Installi un'app", "", quale);
        q("APP_AGGIORNATA", "Applicazioni", "♻️", "Un'app si aggiorna", "", quale);
        q("APP_RIMOSSA", "Applicazioni", "🗑️", "Disinstalli un'app", "");

        s("S_ORE", "Data/Orario", "🕒", "Tra due orari", "", di("da", "Dalle", Come.ORA, "08:00"), di("a", "Alle", Come.ORA, "18:00"));
        s("S_GIORNI", "Data/Orario", "📅", "Solo in certi giorni", "", di("giorni", "Giorni", Come.GIORNI, "1111100"));
        s("S_BATT", "Batteria/Energia", "🔋", "Batteria", "", scelta("verso", "Deve essere", "sotto", "sopra"), numero("livello", "Percentuale", 30, 1, 100));
        s("S_CARICA", "Batteria/Energia", "⚡", "Carica", "", scelta("stato", "Il telefono è", "in carica", "non in carica"));
        s("S_BT", "Connettività", "🎧", "Bluetooth", "bt", disp, scelta("stato", "Deve essere", "collegato", "scollegato"));
        s("S_WIFI", "Connettività", "📶", "Wi-Fi", "", scelta("stato", "Deve essere", "collegato", "scollegato"));
        s("S_SCHERMO", "Schermo", "📱", "Schermo", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_VOLUME", "Volume", "🔇", "Volume musica", "", scelta("stato", "Deve essere", "a zero", "sopra zero"));
        s("S_MUSICA", "Media", "🎵", "Musica", "", scelta("stato", "Deve essere", "in riproduzione", "ferma"));
        s("S_PAUSATA", "Media", "⏸️", "Messa in pausa da Scorciatoie", "");

        s("S_GIORNO_MESE", "Data/Orario", "🗓️", "Giorni del mese", "", numero("da", "Dal giorno", 1, 1, 31), numero("a", "Al giorno", 31, 1, 31));
        s("S_MESE", "Data/Orario", "🗓️", "Mese", "", scelta("mese", "Quale mese", MESI));
        s("S_TEMP", "Batteria/Energia", "🌡️", "Temperatura batteria", "", scelta("verso", "Deve essere", "sotto", "sopra"), numero("gradi", "Gradi", 40, 0, 60));
        s("S_RISPARMIO", "Batteria/Energia", "🍃", "Risparmio energetico", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_AEREO", "Connettività", "✈️", "Modalità aereo", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_RETE", "Connettività", "📡", "Rete in uso", "", scelta("stato", "Sto usando", "Wi-Fi", "dati mobili", "nessuna"));
        s("S_FILO", "Connettività", "🔌", "Cuffie col filo", "", scelta("stato", "Devono essere", "inserite", "tolte"));
        s("S_BLOCCO", "Schermo", "🔒", "Blocco schermo", "", scelta("stato", "Il telefono è", "bloccato", "sbloccato"));
        s("S_DND", "Volume", "⛔", "Non disturbare", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_SUONERIA", "Volume", "📳", "Suoneria", "", scelta("stato", "Deve essere", "silenzioso", "vibrazione", "suona"));
        s("S_TORCIA", "Stato del dispositivo", "🔦", "Torcia", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_TEMA", "Schermo", "🌓", "Tema", "", scelta("stato", "Deve essere", "scuro", "chiaro"));
        s("S_VERSO", "Schermo", "🔄", "Come è girato lo schermo", "", scelta("stato", "Deve essere", "verticale", "orizzontale"));

        Campo canale = scelta("canale", "Quale volume", "musica", "suoneria", "notifiche", "sveglia", "chiamata");
        f("VOLUME", "Volume", "🔊", "Imposta il volume", "", canale, numero("percento", "Percentuale", 50, 0, 100));
        f("VOLUME_PASSO", "Volume", "🎚️", "Volume di un passo", "", canale, scelta("verso", "Verso", "su", "giù"));
        f("SUONERIA", "Volume", "📳", "Suona, vibra o silenzioso", "dnd", scelta("modo", "Modo", "silenzioso", "vibrazione", "suona"));
        f("DND", "Volume", "⛔", "Non disturbare", "dnd", scelta("stato", "Stato", "acceso", "spento"));
        f("MUSICA", "Media", "🎵", "Comanda la musica", "ascolto", scelta("comando", "Cosa fare", "pausa", "riprendi", "play/pausa", "avanti", "indietro", "non riprendere più"),
                scelta("dove", "Quali app", "solo app di musica", "anche video e siti"));
        f("APRI_APP", "Applicazioni", "📦", "Apri un'app", "sopra", di("app", "Quale app", Come.APP, ""));
        f("APRI_SITO", "Applicazioni", "🌐", "Apri un sito", "sopra", testo("url", "Indirizzo (https://…)", "https://"));
        f("DNS", "Connettività", "🛡️", "VPN senza pubblicità", "vpn", scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"), testo("server", "Indirizzo del DNS", "dns.adguard-dns.com"));
        f("NOTIFICA_MIA", "Notifiche", "🔔", "Mostra una notifica", "", testo("titolo", "Titolo", "Scorciatoie"), testo("testo", "Testo", ""));
        f("MESSAGGIO", "Notifiche", "💬", "Messaggio veloce a schermo", "", testo("testo", "Testo", ""));
        f("PARLA", "Media", "🗣️", "Leggi ad alta voce", "", testo("testo", "Testo", ""));
        f("VIBRA", "Notifiche", "📳", "Vibra", "", numero("ms", "Durata in millesimi", 400, 50, 5000));
        f("TORCIA", "Azioni del dispositivo", "🔦", "Torcia", "", scelta("stato", "Cosa fare", "inverti", "accendi", "spegni"));
        f("LUMINOSITA", "Schermo", "☀️", "Luminosità", "scrivi", numero("percento", "Percentuale", 50, 1, 100));
        f("SPEGNIMENTO", "Impostazioni del dispositivo", "⏲️", "Spegni schermo dopo", "scrivi", numero("secondi", "Secondi", 60, 15, 1800));
        f("SALVA_TESTO", "File", "📝", "Salva il testo in Download", "", testo("file", "Nome del file", "Testi salvati"));
        f("APPUNTI", "Azioni del dispositivo", "📋", "Copia un testo", "", testo("testo", "Testo (puoi usare {ora} {data} {batteria})", ""));
        f("CONDIVIDI", "Azioni del dispositivo", "📤", "Condividi un testo (scegli tu a chi)", "sopra", testo("testo", "Testo", ""));
        f("SUONO", "Media", "🛎️", "Suona", "", scelta("quale", "Quale suono", "notifica", "sveglia", "suoneria"));
        f("FERMA_SUONO", "Media", "🔕", "Ferma il suono", "");
        f("ORA_VOCE", "Data/Orario", "🕰️", "Di' che ora è", "");
        f("SVEGLIA", "Data/Orario", "⏰", "Metti una sveglia", "sopra", di("ora", "Ora", Come.ORA, "07:00"), testo("nome", "Nome", "Sveglia"));
        f("TIMER", "Data/Orario", "⏱️", "Avvia un timer", "sopra", numero("minuti", "Minuti", 10, 1, 1440), testo("nome", "Nome", "Timer"));
        f("HOME", "Applicazioni", "🏠", "Vai alla schermata principale", "sopra");
        f("PANNELLO", "Connettività", "⚙️", "Apri un pannello del telefono", "sopra", scelta("quale", "Quale", "internet", "Wi-Fi", "Bluetooth", "volume", "NFC", "posizione", "aereo", "batteria", "schermo", "accessibilità", "blocco schermo"));
        f("CHIAMA", "Telefono", "📞", "Prepara una chiamata (premi tu)", "sopra", testo("numero", "Numero", ""));
        f("SMS_PRONTO", "Messaggistica", "✉️", "Prepara un SMS (invii tu)", "sopra", testo("numero", "Numero", ""), testo("testo", "Testo", ""));
        f("NAVIGA", "Località", "🗺️", "Apri le mappe su un posto", "sopra", testo("posto", "Indirizzo o posto", ""));
        f("ROTAZIONE", "Impostazioni del dispositivo", "🔄", "Rotazione automatica", "scrivi", scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"));
        f("CANCELLA_NOTIFICHE", "Notifiche", "🧹", "Togli le notifiche di un'app", "ascolto", di("app", "Quale app", Come.APP, ""));
        f("AUTOMAZIONE", "Lista Macro", "🧩", "Accendi o spegni un'automazione", "", di("quale", "Quale automazione", Come.AUTOMAZIONE, ""), scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"));
        f("ESEGUI_ALTRA", "Lista Macro", "▶️", "Fai partire un'altra automazione", "", di("quale", "Quale automazione", Come.AUTOMAZIONE, ""));
        f("ATTENDI", "Condizioni/Loop", "⏳", "Aspetta", "", numero("secondi", "Secondi", 2, 1, 600));

        Campo var = di("nome", "Quale variabile", Come.VARIABILE, "");
        Campo aperta = di("app", "Quale app", Come.APP_O_TUTTE, "");
        q("APP_APERTA", "Applicazioni", "▶️", "Apri un'app", "accessibilita", aperta);
        q("APP_CHIUSA", "Applicazioni", "⏹️", "Esci da un'app", "accessibilita", aperta);
        q("CHIAMATA_ARRIVA", "Chiamata/SMS", "📞", "Il telefono squilla", "");
        q("CHIAMATA_INIZIO", "Chiamata/SMS", "📞", "Inizia una chiamata", "");
        q("CHIAMATA_FINE", "Chiamata/SMS", "📞", "Finisce una chiamata", "");
        q("VICINO", "Sensori", "🖐️", "Copri il sensore in alto", "");
        q("LONTANO", "Sensori", "✋", "Scopri il sensore in alto", "");
        q("BUIO", "Sensori", "🌑", "Si fa buio (a schermo acceso)", "", numero("lux", "Sotto quanti lux", 10, 1, 10000));
        q("CHIARO", "Sensori", "☀️", "Si fa luce (a schermo acceso)", "", numero("lux", "Sopra quanti lux", 200, 1, 10000));
        q("NOTIFICA_TOLTA", "Eventi del dispositivo", "🔕", "Una notifica sparisce", "ascolto", di("app", "Di quale app", Come.APP_O_TUTTE, ""));
        q("VAR_CAMBIATA", "Specifiche di Scorciatoie", "🔤", "Cambia una variabile", "", var);
        q("ICONA", "Input utente", "🔘", "Tocchi un'icona sulla home", "");

        s("S_VAR", "Specifiche di Scorciatoie", "🔤", "Variabile", "", var, scelta("confronto", "Deve essere", "uguale a", "diversa da", "maggiore di", "minore di", "che contiene"), testo("valore", "Valore", ""));
        s("S_APP", "Stato del dispositivo", "📱", "App davanti", "accessibilita", di("app", "Quale app", Come.APP, ""), scelta("stato", "Deve essere", "aperta", "non aperta"));
        s("S_CHIAMATA", "Telefono", "📞", "Chiamata", "", scelta("stato", "Deve essere", "in corso", "nessuna"));
        s("S_VICINO", "Sensori", "🖐️", "Sensore in alto", "", scelta("stato", "Deve essere", "coperto", "libero"));
        s("S_LUCE", "Sensori", "☀️", "Luce intorno (lux)", "", scelta("verso", "Deve essere", "sotto", "sopra"), numero("lux", "Lux", 50, 1, 10000));
        s("S_LIVELLO", "Volume", "🔊", "Livello di un volume", "", scelta("canale", "Quale volume", "musica", "suoneria", "notifiche", "sveglia", "chiamata"), scelta("verso", "Deve essere", "sotto", "sopra"), numero("percento", "Percentuale", 50, 0, 100));
        s("S_NOTIFICA", "Notifiche", "🔔", "C'è una notifica di un'app", "ascolto", di("app", "Quale app", Come.APP, ""), scelta("stato", "Deve", "esserci", "non esserci"));

        f("SE", "Condizioni/Loop", "❓", "Se", "", di("c", "Quale condizione", Come.CONDIZIONE, ""));
        f("ALTRIMENTI", "Condizioni/Loop", "↪️", "Altrimenti", "");
        f("FINE_SE", "Condizioni/Loop", "⏹️", "Fine se", "");
        f("RIPETI", "Condizioni/Loop", "🔁", "Ripeti", "", numero("volte", "Quante volte", 3, 1, Flusso.MAX_RIPETIZIONI));
        f("FINE_RIPETI", "Condizioni/Loop", "⏹️", "Fine ripeti", "");
        f("ESCI", "Condizioni/Loop", "🚪", "Fermati qui", "");
        f("VAR_IMPOSTA", "Variabili", "🔤", "Imposta una variabile", "", var, testo("valore", "Valore (puoi usare {ora} {data} {batteria} {testo} {v:nome})", ""));
        f("VAR_SOMMA", "Variabili", "➕", "Aggiungi a un numero", "", var, testo("quanto", "Quanto aggiungere (es. 1 o -1)", "1"));
        f("VAR_INVERTI", "Variabili", "🔀", "Inverti vero / falso", "", var);
        f("TASTO_SISTEMA", "Azioni del dispositivo", "⌨️", "Premi un tasto di sistema", "accessibilita", scelta("quale", "Quale", "indietro", "home", "app recenti", "tendina notifiche", "impostazioni rapide", "blocca schermo", "schermata (screenshot)", "menù spegnimento"));
        f("ACCENDI_SCHERMO", "Schermo", "💡", "Accendi lo schermo", "");
        f("VOLUME_MUTO", "Volume", "🔇", "Muto", "", scelta("canale", "Quale volume", "musica", "notifiche", "suoneria", "sveglia"), scelta("stato", "Cosa fare", "inverti", "attiva", "togli"));
        f("SCRIVI_FILE", "File", "📄", "Scrivi una riga in un file", "", testo("file", "Nome del file", "Note"), testo("testo", "Testo", "{data} {ora}"));
        f("WEB", "Interazioni web", "🌐", "Richiesta web (manda dati fuori)", "", testo("url", "Indirizzo (https://…)", "https://"), scelta("metodo", "Come", "leggi", "invia"), testo("corpo", "Testo da inviare", ""), di("nome", "Salva la risposta nella variabile", Come.VARIABILE, ""));
        f("REGISTRO", "Registro", "📒", "Scrivi nel diario", "", testo("testo", "Testo", ""));

        Campo zona = di("zona", "Quale posto", Come.ZONA, "");
        Campo raggio = numero("raggio", "Raggio in metri", 200, 50, 20000);
        q("ZONA_ENTRA", "Località", "📍", "Arrivi in un posto", "posizione", zona, raggio);
        q("ZONA_ESCI", "Località", "📍", "Esci da un posto", "posizione", zona, raggio);
        q("WIFI_NOME_ON", "Connettività", "📶", "Ti colleghi a un Wi-Fi preciso", "posizione", testo("nome", "Nome del Wi-Fi", ""));
        q("WIFI_NOME_OFF", "Connettività", "📶", "Lasci un Wi-Fi preciso", "posizione", testo("nome", "Nome del Wi-Fi", ""));
        q("SMS_ARRIVA", "Chiamata/SMS", "✉️", "Arriva un SMS", "sms_ricevi", testo("da", "Dal numero (vuoto = chiunque)", ""), testo("contiene", "Che contiene (vuoto = qualsiasi)", ""));
        q("CAL_INIZIO", "Data/Orario", "📅", "Inizia un impegno del calendario", "calendario", testo("contiene", "Nel titolo (vuoto = tutti)", ""));
        q("CAL_FINE", "Data/Orario", "📅", "Finisce un impegno del calendario", "calendario", testo("contiene", "Nel titolo (vuoto = tutti)", ""));
        q("FLUTTUANTE", "Input utente", "🔘", "Tocchi il pulsante fluttuante", "sopra");

        s("S_ZONA", "Località", "📍", "Posto", "posizione", zona, raggio, scelta("stato", "Devo essere", "dentro", "fuori"));
        s("S_WIFI_NOME", "Connettività", "📶", "Nome del Wi-Fi", "posizione", testo("nome", "Nome del Wi-Fi", ""), scelta("stato", "Deve essere", "collegato", "non collegato"));
        s("S_CALENDARIO", "Data/Orario", "📅", "Calendario", "calendario", scelta("stato", "In questo momento", "occupato", "libero"));
        s("S_TESTO_SCHERMO", "Schermo", "🔎", "Testo sullo schermo", "accessibilita", testo("testo", "Quale testo", ""), scelta("stato", "Deve", "esserci", "non esserci"));

        f("SMS_INVIA", "Messaggistica", "✉️", "Invia un SMS (parte da solo)", "sms_invia", testo("numero", "Numero", ""), testo("testo", "Testo", ""));
        f("RISPONDI", "Telefono", "📞", "Rispondi alla chiamata", "telefono");
        f("RIAGGANCIA", "Telefono", "📵", "Chiudi la chiamata", "telefono");
        f("TOCCA_TESTO", "Azioni del dispositivo", "👆", "Tocca una scritta sullo schermo", "accessibilita", testo("testo", "Quale scritta", ""));
        f("TOCCA_PUNTO", "Azioni del dispositivo", "🎯", "Tocca un punto dello schermo", "accessibilita", numero("x", "Da sinistra (%)", 50, 0, 100), numero("y", "Dall'alto (%)", 50, 0, 100));
        f("SCORRI", "Azioni del dispositivo", "↕️", "Scorri lo schermo", "accessibilita", scelta("verso", "Verso", "su", "giù", "sinistra", "destra"));
        f("SCRIVI_CAMPO", "Azioni del dispositivo", "⌨️", "Scrivi nel campo selezionato", "accessibilita", testo("testo", "Testo", ""));
        f("CHIEDI_CONFERMA", "Notifiche", "❔", "Chiedi conferma (se annulli si ferma)", "sopra", testo("testo", "Domanda", "Continuo?"));
        f("CHIEDI_TESTO", "Variabili", "✍️", "Chiedimi un valore", "sopra", testo("testo", "Domanda", "Quanto?"), var);
        f("CHIEDI_SCELTA", "Variabili", "📝", "Fammi scegliere da un elenco", "sopra", testo("testo", "Domanda", "Quale?"), testo("scelte", "Scelte separate da ;", "uno;due"), var);
        f("POSIZIONE_VAR", "Località", "📌", "Salva dove sono in una variabile", "posizione", var);
        f("APRI_FOTOCAMERA", "Camera/Cartella", "📷", "Apri la fotocamera", "sopra");
        q("WIDGET", "Input utente", "🔳", "Tocchi un widget sulla home", "");

        f("AI_CHIEDI", "Variabili", "✨", "Chiedi all'AI (manda dati fuori)", "", scelta("servizio", "A chi", "Claude", "Gemini"), testo("testo", "Domanda (puoi usare {testo} e {v:nome})", ""), var);
        f("FOTO", "Camera/Cartella", "📸", "Scatta una foto", "fotocamera", scelta("lato", "Fotocamera", "dietro", "davanti"));
        f("REGISTRA", "Camera/Cartella", "🎙️", "Registra l'audio", "microfono", numero("secondi", "Per quanti secondi", 30, 1, 600));

        q("CHIAMATA_PERSA", "Chiamata/SMS", "📵", "Chiamata persa o rifiutata", "");
        q("CHIAMATA_USCITA", "Chiamata/SMS", "📲", "Chiami qualcuno", "");
        q("GPS_ON", "Località", "📡", "Localizzazione accesa", "");
        q("GPS_OFF", "Località", "📡", "Localizzazione spenta", "");
        q("VPN_ON", "Connettività", "🛡️", "Una VPN si collega", "");
        q("VPN_OFF", "Connettività", "🛡️", "La VPN si stacca", "");
        q("HOTSPOT_ON", "Connettività", "📶", "Hotspot acceso", "");
        q("HOTSPOT_OFF", "Connettività", "📶", "Hotspot spento", "");
        q("NFC_ON", "Connettività", "💳", "NFC acceso", "");
        q("NFC_OFF", "Connettività", "💳", "NFC spento", "");
        q("USB_ON", "Connettività", "🔌", "Cavo USB collegato a un computer", "");
        q("USB_OFF", "Connettività", "🔌", "Cavo USB del computer staccato", "");
        q("TASTO_VOLUME", "Input utente", "🔊", "Premi un tasto del volume (a schermo acceso)", "accessibilita", scelta("quale", "Quale tasto", "su", "giù"), scelta("volte", "Quante volte di fila", "2", "3", "1"));
        Campo dove = di("zona", "Quale posto (per calcolare il sole)", Come.ZONA, "");
        q("ALBA", "Data/Orario", "🌅", "Sorge il sole", "", dove, numero("dopo", "Minuti dopo (negativo = prima)", 0, -180, 180));
        q("TRAMONTO", "Data/Orario", "🌇", "Tramonta il sole", "", dove, numero("dopo", "Minuti dopo (negativo = prima)", 0, -180, 180));

        s("S_SOLE", "Data/Orario", "🌅", "Fuori è", "", scelta("stato", "È", "giorno", "notte"), dove);
        s("S_GPS", "Località", "📡", "Localizzazione", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_VPN_ATTIVA", "Connettività", "🛡️", "VPN", "", scelta("stato", "Deve essere", "collegata", "staccata"));

        Campo var2 = di("nome", "In quale variabile", Come.VARIABILE, "");
        f("CONTINUA", "Condizioni/Loop", "⏭️", "Passa al giro dopo", "");
        f("INTERROMPI", "Condizioni/Loop", "⏹️", "Interrompi il ripeti", "");
        f("TESTO_MODIFICA", "Variabili", "✂️", "Lavora su un testo", "", scelta("cosa", "Cosa fare", "MAIUSCOLO", "minuscolo", "togli gli spazi in più", "solo i numeri", "conta le lettere", "sostituisci", "quello che viene dopo", "quello che viene prima"),
                testo("testo", "Testo di partenza (anche {testo} o {v:nome})", "{testo}"), testo("con", "Cercando (se serve)", ""), testo("al", "Sostituire con (se serve)", ""), var2);
        f("ELENCO", "Variabili", "📋", "Lavora su un elenco", "", scelta("cosa", "Cosa fare", "aggiungi", "togli", "prendi il numero", "conta", "uno a caso"),
                di("da", "Variabile con l'elenco (voci separate da ;)", Come.VARIABILE, ""), testo("valore", "Voce o posizione (se serve)", ""), var2);
        f("VAR_CALCOLA", "Variabili", "🧮", "Fai un calcolo", "", testo("a", "Primo numero", "{v:nome}"), scelta("op", "Operazione", "più", "meno", "per", "diviso"), testo("b", "Secondo numero", "1"), var2);
        f("CASUALE", "Variabili", "🎲", "Numero a caso", "", numero("min", "Da", 1, -100000, 100000), numero("max", "A", 6, -100000, 100000), var2);
        f("VAR_TOGLI", "Variabili", "🗑️", "Elimina una variabile", "", var2);
        f("JSON_LEGGI", "Interazioni web", "🧩", "Prendi un valore da un JSON", "", di("da", "Variabile con il JSON", Come.VARIABILE, ""), testo("percorso", "Percorso (es. dati.0.nome)", ""), var2);
        f("FINESTRA", "Notifiche", "🗨️", "Mostra una finestra con Ok", "sopra", testo("testo", "Testo", "Ciao"));
        f("TESTO_FLUTTUANTE", "Schermo", "💬", "Testo sopra lo schermo", "sopra", testo("testo", "Testo", "Ciao"), numero("secondi", "Per quanti secondi", 10, 1, 600));
        f("IMPRONTA", "Azioni del dispositivo", "👆", "Chiedi l'impronta (se annulli si ferma)", "sopra", testo("testo", "Cosa scrivere", "Confermi?"));
        f("A_VOCE", "Variabili", "🎤", "Chiedimi a voce (usa il riconoscimento del telefono)", "sopra", var2);
        f("WHATSAPP", "Messaggistica", "💬", "Messaggio WhatsApp", "sopra", testo("numero", "Numero", ""), testo("testo", "Testo", ""), scelta("invio", "Invio", "premo Invia io", "invia da solo"));
        f("EMAIL_PRONTA", "Messaggistica", "📧", "Prepara un'email (invii tu)", "sopra", testo("a", "A chi", ""), testo("oggetto", "Oggetto", ""), testo("testo", "Testo", ""));
        f("CHIAMA_SUBITO", "Telefono", "📞", "Chiama un numero (parte da solo)", "chiamare", testo("numero", "Numero", ""));
        f("REGISTRO_CHIAMATE", "Telefono", "🧾", "Apri il registro chiamate", "sopra");
        f("POPUP_VOLUME", "Volume", "🎚️", "Mostra il pannello del volume", "");
        f("TIENI_ACCESO", "Schermo", "💡", "Tieni lo schermo acceso", "", scelta("stato", "Tienilo", "acceso", "normale"), numero("minuti", "Al massimo per minuti", 30, 1, 240));
        f("SFONDO", "Impostazioni del dispositivo", "🖼️", "Cambia sfondo", "", di("foto", "Immagine", Come.IMMAGINE, ""), scelta("dove", "Dove", "home e blocco", "solo home", "solo blocco"));

        Campo finita = di("quale", "Quale automazione (vuoto = qualsiasi)", Come.AUTOMAZIONE, "");
        q("AUTOMAZIONE_FINITA", "Specifiche di Scorciatoie", "🏁", "Un'automazione finisce", "", finita);
        q("AUTOMAZIONE_ERRORE", "Specifiche di Scorciatoie", "⚠️", "Un'automazione va in errore", "", finita);
        q("DOCK_ON", "Eventi del dispositivo", "🔌", "Metti il telefono nella base", "");
        q("DOCK_OFF", "Eventi del dispositivo", "🔌", "Togli il telefono dalla base", "");
        q("SALVASCHERMO_ON", "Eventi del dispositivo", "🌙", "Parte il salvaschermo", "");
        q("SALVASCHERMO_OFF", "Eventi del dispositivo", "🌙", "Si ferma il salvaschermo", "");
        q("ROAMING_ON", "Connettività", "🌍", "Vai in roaming", "");
        q("ROAMING_OFF", "Connettività", "🌍", "Esci dal roaming", "");
        q("CAMERA_ON", "Eventi del dispositivo", "📷", "Un'app usa la fotocamera", "");
        q("CAMERA_OFF", "Eventi del dispositivo", "📷", "La fotocamera si libera", "");
        q("MIC_ON", "Eventi del dispositivo", "🎙️", "Un'app usa il microfono", "");
        q("MIC_OFF", "Eventi del dispositivo", "🎙️", "Il microfono si libera", "");
        q("FOTO_SCATTATA", "Eventi del dispositivo", "🖼️", "Scatti una foto", "foto");
        q("TAG_NFC", "Input utente", "💳", "Avvicini un tag NFC", "", di("tag", "Il tag", Come.TAG, ""));

        s("S_SINCRONIA", "Connettività", "🔄", "Sincronizzazione automatica", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_DATI_USATI", "Connettività", "📊", "Dati mobili usati dall'accensione", "", scelta("verso", "Sono", "sopra", "sotto"), numero("mb", "Megabyte", 500, 1, 100000));
        s("S_ACCESO_DA", "Stato del dispositivo", "⏱️", "Telefono acceso da", "", scelta("verso", "Da", "più di", "meno di"), numero("minuti", "Minuti", 60, 1, 100000));
        s("S_CAMERA", "Stato del dispositivo", "📷", "Fotocamera", "", scelta("stato", "Deve essere", "in uso", "libera"));
        s("S_MIC", "Stato del dispositivo", "🎙️", "Microfono", "", scelta("stato", "Deve essere", "in uso", "libero"));

        Campo v3 = di("nome", "In quale variabile", Come.VARIABILE, "");
        f("CRONOMETRO", "Data/Orario", "⏱️", "Cronometro", "", scelta("cosa", "Cosa fare", "avvia", "leggi i secondi", "ferma", "azzera"), testo("crono", "Nome del cronometro", "1"), di("nome", "Variabile (per leggere o fermare)", Come.VARIABILE, ""));
        f("SCHEDA", "Lista Macro", "🗂️", "Accendi o spegni una scheda intera", "", testo("scheda", "Nome della scheda", ""), scelta("stato", "Cosa fare", "spegni", "accendi", "inverti"));
        f("SINCRONIA", "Connettività", "🔄", "Sincronizzazione automatica", "", scelta("stato", "Cosa fare", "accendi", "spegni", "inverti"));
        f("NOTIFICA_PREMI", "Notifiche", "👆", "Premi un pulsante di una notifica", "ascolto", di("app", "Di quale app", Come.APP, ""), testo("pulsante", "Scritta del pulsante", ""));
        f("NOTIFICA_APRI", "Notifiche", "↗️", "Apri una notifica", "ascolto", di("app", "Di quale app", Come.APP, ""));
        f("NOTIFICA_RISPONDI", "Messaggistica", "↩️", "Rispondi a una notifica (parte da solo)", "ascolto", di("app", "Di quale app", Come.APP, ""), testo("testo", "Risposta", ""));
        f("ULTIMA_FOTO", "Camera/Cartella", "🖼️", "Ultima foto", "foto", scelta("cosa", "Cosa fare", "aprila", "condividila"));
        f("VIDEO", "Camera/Cartella", "🎥", "Registra un video", "video", scelta("lato", "Fotocamera", "dietro", "davanti"), numero("secondi", "Per quanti secondi", 15, 1, 300));
        f("METEO", "Interazioni web", "⛅", "Meteo di adesso (manda il posto fuori)", "", scelta("cosa", "Cosa", "descrizione", "temperatura", "sta piovendo", "vento (km/h)"), di("zona", "Di quale posto", Come.ZONA, ""), v3);
        f("CRIPTA", "Variabili", "🔐", "Cifra o decifra un testo", "", scelta("cosa", "Cosa fare", "cifra", "decifra"), testo("testo", "Testo", "{testo}"), testo("password", "Password", ""), v3);

        Campo codice = di("codice", "Il collegamento", Come.CODICE, "");
        q("WEBHOOK", "Connettività", "🕸️", "Arriva una richiesta dalla rete di casa", "", codice);
        q("INTENT_RICEVUTO", "Specifiche di Scorciatoie", "📨", "Un'altra app manda un comando", "", codice);
        q("SMS_INVIATO", "Chiamata/SMS", "📤", "Mandi un SMS", "sms_leggi");

        s("S_MIC_MUTO", "Telefono", "🔇", "Microfono in silenzio", "", scelta("stato", "Deve essere", "muto", "attivo"));

        Campo v4 = di("nome", "In quale variabile", Come.VARIABILE, "");
        f("QR_CREA", "Camera/Cartella", "🔳", "Crea un codice QR", "sopra", testo("testo", "Cosa metterci", "{testo}"));
        f("QR_LEGGI", "Camera/Cartella", "🔎", "Leggi un codice QR o a barre", "foto", scelta("da", "Da dove", "scatta una foto ora", "ultima foto"), v4);
        f("CONTATTO", "Telefono", "👤", "Cerca in rubrica", "contatti", scelta("cosa", "Cosa cercare", "il numero di un nome", "il nome di un numero"), testo("chi", "Nome o numero", ""), v4);
        f("VIVAVOCE", "Telefono", "📢", "Premi Vivavoce (durante una chiamata)", "accessibilita");
        f("MICROFONO", "Telefono", "🔇", "Microfono in silenzio", "", scelta("stato", "Cosa fare", "muto", "attivo", "inverti"));
        f("JAVASCRIPT", "Variabili", "🧠", "Esegui un JavaScript", "", testo("codice", "Codice (usa testo e v.nome, chiudi con return)", "return testo.length"), v4);
        f("INTENT_INVIA", "Applicazioni", "📡", "Invia un comando a un'altra app", "sopra", scelta("tipo", "Come", "messaggio", "apri schermata"), testo("azione", "Azione", ""), testo("app", "Pacchetto dell'app", ""), testo("dati", "Indirizzo (facoltativo)", ""), testo("extra", "Extra chiave=valore separati da ;", ""));
        Campo v5 = di("nome", "In quale variabile", Come.VARIABILE, "");
        f("OCR_LEGGI", "Camera/Cartella", "📖", "Leggi il testo da un'immagine", "foto", scelta("da", "Da dove", "scatta una foto ora", "ultima foto"), scelta("lingua", "Lingua", "italiano", "inglese"), v5);
        f("INTERRUTTORE_SHIZUKU", "Impostazioni del dispositivo", "🔌", "Interruttori del telefono (Shizuku)", "shizuku", scelta("cosa", "Cosa", "Wi-Fi", "Bluetooth", "dati mobili", "modalità aereo", "NFC", "posizione", "risparmio batteria", "tema scuro"), scelta("stato", "Come", "acceso", "spento"));
        f("CHIUDI_APP", "Applicazioni", "⛔", "Chiudi del tutto un'app (Shizuku)", "shizuku", di("app", "Quale app", Come.APP, ""));
        f("SHELL", "Azioni del dispositivo", "⌨️", "Comando (Shizuku)", "shizuku", testo("comando", "Comando (il testo arrivato è \"$TESTO\")", ""), di("nome", "Risultato in quale variabile (facoltativo)", Come.VARIABILE, ""));
        f("SCEGLI_MACRO", "Lista Macro", "🎛️", "Pannello: scegli quale automazione eseguire", "sopra", testo("titolo", "Titolo", "Cosa faccio?"), testo("nomi", "Nomi delle automazioni separati da ;", ""));

        Campo qualunque = di("app", "In quale app", Come.APP_O_TUTTE, "");
        Campo filtro = testo("contiene", "Che contiene (vuoto = qualsiasi)", "");
        String ap = "Applicazioni";
        q("APP_DISABILITATA", ap, "🚫", "Un'app viene disattivata", "", qualunque);
        q("APP_ABILITATA", ap, "✅", "Un'app viene riattivata", "", qualunque);
        q("ATTIVITA_APERTA", ap, "🪟", "Si apre una schermata precisa di un'app", "accessibilita", qualunque, testo("contiene", "Nome della schermata (es. Settings)", ""));
        q("ATTIVITA_CHIUSA", ap, "🗕", "Si chiude una schermata precisa di un'app", "accessibilita", qualunque, testo("contiene", "Nome della schermata (es. Settings)", ""));
        q("CLIC", ap, "👆", "Tocchi un pulsante o una scritta", "accessibilita", qualunque, filtro);
        q("TESTO_COMPARE", ap, "📃", "Compare un testo sullo schermo", "accessibilita", qualunque, testo("contiene", "Il testo da aspettare", ""));
        q("POPUP", ap, "💬", "Compare un messaggio pop-up", "accessibilita", qualunque, filtro);
        q("SCHERMATA", ap, "📸", "Fai uno screenshot", "foto", testo("contiene", "Con scritto (vuoto = sempre)", ""));
        q("FILE_APERTO", ap, "📂", "Apri un file con Scorciatoie", "", testo("contiene", "Nel nome del file (vuoto = tutti)", ""));
        q("FILE_CONDIVISO", ap, "📤", "Condividi un file con Scorciatoie", "", testo("contiene", "Nel nome del file (vuoto = tutti)", ""));
        q("LINK_CONDIVISO", ap, "🔗", "Condividi un link con Scorciatoie", "", testo("contiene", "Nel link (es. youtube)", ""));
        q("SHIZUKU_OFF", ap, "🔌", "Shizuku si ferma", "");
        q("SHIZUKU_ON", ap, "🔌", "Shizuku si avvia", "");
        q("ICONA_LUNGA", ap, "👇", "Tieni premuta l'icona di Scorciatoie e scegli", "");
        q("SPOTIFY_BRANO", ap, "🎵", "Spotify: cambia brano", "", testo("contiene", "Artista o titolo (vuoto = tutti)", ""));
        q("SPOTIFY_PARTE", ap, "▶️", "Spotify: parte", "");
        q("SPOTIFY_FERMA", ap, "⏸️", "Spotify: si ferma", "");
        q("ACCESSIBILITA_ON", ap, "♿", "L'accessibilità di Scorciatoie si accende", "");
        q("ACCESSIBILITA_OFF", ap, "♿", "L'accessibilità di Scorciatoie si spegne", "");

        // ---- primo gruppo di mancanti ----
        q("BLUETOOTH_ON", "Connettività", "🔵", "Bluetooth acceso", "");
        q("BLUETOOTH_OFF", "Connettività", "⚪", "Bluetooth spento", "");
        q("WIFIRADIO_ON", "Connettività", "📶", "Wi-Fi acceso", "");
        q("WIFIRADIO_OFF", "Connettività", "📴", "Wi-Fi spento", "");
        q("SIM_ON", "Eventi del dispositivo", "💳", "SIM inserita", "");
        q("SIM_OFF", "Eventi del dispositivo", "🚫", "SIM tolta", "");
        q("TORCIA_ON", "Eventi del dispositivo", "🔦", "Torcia accesa", "");
        q("TORCIA_OFF", "Eventi del dispositivo", "🌑", "Torcia spenta", "");
        q("ROTAZIONE_ON", "Eventi del dispositivo", "🔄", "Rotazione automatica accesa", "");
        q("ROTAZIONE_OFF", "Eventi del dispositivo", "🔒", "Rotazione automatica spenta", "");
        q("VERSO_ORIZZONTALE", "Sensori", "↔️", "Schermo girato in orizzontale", "");
        q("VERSO_VERTICALE", "Sensori", "↕️", "Schermo girato in verticale", "");
        q("TASTIERA_ON", "Eventi del dispositivo", "⌨️", "Si apre la tastiera", "accessibilita");
        q("TASTIERA_OFF", "Eventi del dispositivo", "⌨️", "Si chiude la tastiera", "accessibilita");
        q("SINCRONIA_ON", "Connettività", "🔁", "Sincronizzazione automatica accesa", "");
        q("SINCRONIA_OFF", "Connettività", "⏸️", "Sincronizzazione automatica spenta", "");
        Campo quella = di("quale", "Quale automazione", Come.AUTOMAZIONE, "");
        q("AUTOM_ACCESA", "Specifiche di Scorciatoie", "✅", "Un'automazione viene accesa", "", quella);
        q("AUTOM_SPENTA", "Specifiche di Scorciatoie", "⛔", "Un'automazione viene spenta", "", quella);

        s("S_HOTSPOT", "Connettività", "📡", "Hotspot", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_NFC", "Connettività", "💳", "NFC", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_ROAMING", "Connettività", "🌍", "Roaming", "", scelta("stato", "Deve essere", "in roaming", "non in roaming"));
        s("S_ROTAZIONE", "Schermo", "🔄", "Rotazione automatica", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_LUMINOSITA", "Schermo", "🔆", "Luminosità", "", scelta("verso", "Deve essere", "sotto", "sopra"), numero("percento", "Percentuale", 50, 0, 100));
        s("S_TASTIERA", "Schermo", "⌨️", "Tastiera", "accessibilita", scelta("stato", "Deve essere", "visibile", "nascosta"));
        s("S_FACCIA", "Sensori", "🙃", "Telefono girato (a schermo acceso)", "", scelta("stato", "Deve essere", "a faccia in su", "a faccia in giù"));
        s("S_INSTALLATA", "Stato del dispositivo", "📦", "App installata", "", di("app", "Quale app", Come.APP, ""), scelta("stato", "Deve", "esserci", "non esserci"));
        s("S_AUTOMAZIONE", "Specifiche di Scorciatoie", "✅", "Automazione accesa o spenta", "", quella, scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_IN_CORSO", "Specifiche di Scorciatoie", "🏃", "Automazione in esecuzione", "", quella, scelta("stato", "Deve essere", "in corso", "ferma"));
        s("S_SQUILLA", "Telefono", "📳", "Il telefono sta squillando", "", scelta("stato", "Deve", "squillare", "non squillare"));
        s("S_VIVAVOCE", "Telefono", "📢", "Vivavoce", "", scelta("stato", "Deve essere", "acceso", "spento"));

        Campo file = di("file", "Quale file", Come.FILE, "");
        f("FILE_LEGGI", "File", "📖", "Leggi un file di testo", "", file, di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("FILE_APRI", "File", "📂", "Apri un file", "sopra", file);
        f("FILE_COPIA", "File", "📋", "Copia un file in una cartella", "", file, di("cartella", "In quale cartella", Come.CARTELLA, ""));
        f("CALENDARIO_PREPARA", "Data/Orario", "📅", "Prepara un evento del calendario (salvi tu)", "sopra", testo("titolo", "Titolo", "Impegno"), numero("ore", "Tra quante ore", 1, 0, 720));
        f("CALENDARIO_PROSSIMO", "Data/Orario", "🗓️", "Leggi il prossimo impegno", "calendario", di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("SCHERMO_LEGGI", "Schermo", "👀", "Leggi il testo sullo schermo", "accessibilita", di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("APP_ELENCO", "Applicazioni", "📱", "Elenco delle app installate", "", di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("NOTIFICHE_ELENCO", "Notifiche", "🗒️", "Elenco delle notifiche", "ascolto", di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        q("FILE_NUOVO", "Eventi del dispositivo", "📥", "File nuovo o cambiato in una cartella", "", di("cartella", "Quale cartella", Come.CARTELLA, ""), testo("contiene", "Nel nome (vuoto = tutti)", ""));
        s("S_EVENTO", "Specifiche di Scorciatoie", "🔢", "Partita dal «Quando» numero", "", numero("n", "Numero", 1, 1, 20));
        f("FILE_SPOSTA", "File", "✂️", "Sposta un file in una cartella", "", di("file", "Quale file", Come.FILE, ""), di("cartella", "In quale cartella", Come.CARTELLA, ""));
        f("FILE_NUOVO_METTI", "File", "🗂️", "Metti il file nuovo in una cartella", "", scelta("cosa", "Cosa fare", "copialo", "spostalo"), di("cartella", "In quale cartella", Come.CARTELLA, ""));
        q("ORA_CAMBIATA", "Data/Orario", "🕰️", "Ora o fuso orario cambiati", "");
        q("IP_CAMBIATO", "Connettività", "🔢", "Cambia l'indirizzo IP", "");
        q("USB_DISPOSITIVO_ON", "Eventi del dispositivo", "🔌", "Dispositivo USB collegato", "", testo("contiene", "Nel nome (vuoto = tutti)", ""));
        q("USB_DISPOSITIVO_OFF", "Eventi del dispositivo", "⏏️", "Dispositivo USB staccato", "", testo("contiene", "Nel nome (vuoto = tutti)", ""));
        s("S_ACCESSIBILITA", "Specifiche di Scorciatoie", "♿", "Accessibilità di Scorciatoie", "", scelta("stato", "Deve essere", "accesa", "spenta"));
        s("S_SHIZUKU", "Specifiche di Scorciatoie", "🛠️", "Shizuku", "", scelta("stato", "Deve essere", "avviato", "fermo"));
        s("S_DEBUG_USB", "Stato del dispositivo", "🐞", "Debug USB", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_IP", "Connettività", "🔢", "Indirizzo IP", "", testo("ip", "Comincia con (es. 192.168.1.)", ""));
        s("S_CRONO", "Data/Orario", "⏱️", "Cronometro", "", testo("crono", "Nome del cronometro", "1"), scelta("stato", "Deve essere", "in funzione", "fermo"));
        f("PER_OGNI", "Condizioni/Loop", "🔂", "Per ogni voce di un elenco", "", testo("elenco", "Voci separate da virgola o a capo", "{v:elenco}"), di("nome", "Metti la voce nella variabile", Come.VARIABILE, ""));
        f("FINE_PER", "Condizioni/Loop", "⏹️", "Fine per ogni", "");
        f("ASPETTA_FINCHE", "Condizioni/Loop", "⏳", "Aspetta finché una condizione è vera", "", di("c", "Quale condizione", Come.CONDIZIONE, ""),
                numero("minuti", "Al massimo per quanti minuti", 5, 1, 60), scelta("poi", "Se non succede", "vai avanti lo stesso", "fermati"));
        f("FERMA_AUTOMAZIONE", "Lista Macro", "🛑", "Ferma un'automazione in corso", "", di("quale", "Quale automazione", Come.AUTOMAZIONE, ""));
        f("APP_ATTIVA", "Applicazioni", "🚫", "Disattiva o riattiva un'app (Shizuku)", "shizuku", di("app", "Quale app", Come.APP, ""), scelta("stato", "Cosa fare", "disattiva", "riattiva"));
        f("RIAVVIA", "Azioni del dispositivo", "🔄", "Riavvia o spegni il telefono (Shizuku)", "shizuku", scelta("cosa", "Cosa fare", "riavvia", "spegni"));
        f("DENSITA", "Schermo", "🔍", "Grandezza di tutto sullo schermo (Shizuku)", "shizuku", scelta("cosa", "Cosa fare", "imposta", "torna normale"), numero("dpi", "Densità (più alta = più grande)", 420, 240, 640));
        f("CARATTERE", "Schermo", "🔠", "Grandezza del testo (Shizuku)", "shizuku", scelta("quanto", "Testo", "normale", "piccolo", "grande", "molto grande"));
        f("PING", "Connettività", "📶", "Prova se un indirizzo risponde", "", testo("host", "Indirizzo (es. 192.168.1.1)", ""), di("nome", "Salva sì/no nella variabile", Come.VARIABILE, ""));
        f("UDP", "Connettività", "📨", "Manda un comando UDP", "", testo("host", "Indirizzo", ""), numero("porta", "Porta", 9000, 1, 65535), testo("testo", "Testo da mandare", ""));
        f("ESPORTA_DIARIO", "File", "🧾", "Salva il diario in Download", "");
        q("NOTIFICA_PULSANTE", "Input utente", "🔳", "Tocchi un pulsante di una notifica di Scorciatoie", "", testo("pulsante", "Quale pulsante (vuoto = tutti)", ""));
        q("TESTO_TOCCATO", "Input utente", "👆", "Tocchi il testo sopra lo schermo", "", testo("contiene", "Nel testo (vuoto = tutti)", ""));
        q("AUTO_ON", "Connettività", "🚗", "Collegato ad Android Auto", "");
        q("AUTO_OFF", "Connettività", "🅿️", "Scollegato da Android Auto", "");
        q("IMPOSTAZIONE_CAMBIATA", "Eventi del dispositivo", "⚙️", "Cambia un'impostazione di Android", "", scelta("tabella", "Dove", "system", "secure", "global"), testo("nome", "Nome dell'impostazione", "screen_off_timeout"));
        q("CRONO_SUPERA", "Data/Orario", "⏲️", "Il cronometro supera un tempo", "", testo("crono", "Nome del cronometro", "1"), numero("secondi", "Secondi", 60, 1, 86400));
        q("DATI_SUPERA", "Connettività", "📊", "Dati mobili oltre una soglia (dall'accensione)", "", numero("mb", "MB", 500, 1, 100000));
        q("TETHER_USB_ON", "Connettività", "🔗", "Internet via USB acceso", "");
        q("TETHER_USB_OFF", "Connettività", "⛓️", "Internet via USB spento", "");
        s("S_AUTO", "Connettività", "🚗", "Android Auto", "", scelta("stato", "Deve essere", "collegato", "scollegato"));
        s("S_AOD", "Stato del dispositivo", "🌙", "Schermo sempre attivo (ambientale)", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_TETHER_USB", "Connettività", "🔗", "Internet via USB", "", scelta("stato", "Deve essere", "acceso", "spento"));
        s("S_IMPOSTAZIONE", "Stato del dispositivo", "⚙️", "Valore di un'impostazione di Android", "", scelta("tabella", "Dove", "system", "secure", "global"), testo("nome", "Nome dell'impostazione", "screen_off_timeout"), scelta("confronto", "Deve essere", "uguale a", "diverso da", "maggiore di", "minore di"), testo("valore", "Valore", ""));
        f("NOTIFICA_PULSANTI", "Notifiche", "🔳", "Notifica con pulsanti", "", testo("titolo", "Titolo", "Scorciatoie"), testo("testo", "Testo", "Cosa faccio?"),
                testo("p1", "Primo pulsante", "Sì"), testo("p2", "Secondo (facoltativo)", "No"), testo("p3", "Terzo (facoltativo)", ""), scelta("come", "Come appare", "normale", "scende dall'alto"));
        f("LUCE_BORDO", "Schermo", "🌈", "Luce sul bordo dello schermo", "sopra", scelta("colore", "Colore", "viola", "rosso", "verde", "blu", "bianco"), numero("secondi", "Per quanti secondi", 5, 1, 60));
        f("OSCURA", "Schermo", "🕶️", "Scurisci lo schermo", "sopra", scelta("cosa", "Cosa fare", "scurisci", "togli"), numero("percento", "Quanto (%)", 50, 10, 80));
        f("BLOCCA_TOCCHI", "Schermo", "🧤", "Blocca i tocchi per un po'", "sopra", numero("secondi", "Per quanti secondi", 30, 5, 600));
        f("ROTAZIONE_BLOCCA", "Schermo", "🧭", "Blocca lo schermo in verticale o orizzontale", "scrivi", scelta("verso", "Come", "verticale", "orizzontale", "libera"));
        f("SUONERIA_IMPOSTA", "Volume", "🎼", "Cambia suoneria o suono", "scrivi", scelta("tipo", "Quale", "suoneria", "notifiche", "sveglia"), di("suono", "Quale suono", Come.SUONERIA, ""));
        f("NOTIFICHE_POSTICIPA", "Notifiche", "💤", "Nascondi le notifiche di un'app per un po'", "ascolto", di("app", "Quale app", Come.APP, ""), numero("minuti", "Per quanti minuti", 30, 1, 1440));
        f("ASSISTENTE_VOCALE", "Applicazioni", "🗣️", "Apri la ricerca vocale", "sopra");
        f("SCANSIONE_WIFI", "Connettività", "📡", "Elenco delle reti Wi-Fi vicine", "posizione", di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("IMPOSTAZIONE", "Azioni del dispositivo", "⚙️", "Cambia un'impostazione di Android (Shizuku)", "shizuku", scelta("tabella", "Dove", "system", "secure", "global"), testo("nome", "Nome dell'impostazione", "screen_off_timeout"), testo("valore", "Valore", ""));
        f("MODO_AUTO", "Azioni del dispositivo", "🚘", "Modalità auto (Shizuku)", "shizuku", scelta("stato", "Cosa fare", "accendi", "spegni"));
        f("SOLO_UNO", "Condizioni/Loop", "1️⃣", "Se sta già girando, fermati", "");
        q("TASTO_CUFFIE", "Input utente", "🎧", "Premi un tasto delle cuffie", "accessibilita", scelta("quale", "Quale", "qualsiasi", "play/pausa", "avanti", "indietro"));
        q("MOVIMENTO", "Sensori", "🚶", "Il telefono comincia a spostarsi", "");
        q("SENSORE_VALORE", "Sensori", "🌡️", "Un sensore passa un valore", "", scelta("sensore", "Sensore", "pressione (hPa)", "umidità (%)", "temperatura (°C)", "campo magnetico (µT)"), scelta("verso", "Quando è", "sopra", "sotto"), numero("valore", "Valore", 1000, 0, 100000));
        q("METEO_CAMBIA", "Data/Orario", "⛅", "Il meteo cambia", "", di("zona", "Posto", Come.ZONA, ""), scelta("cosa", "Quando", "fa più caldo di", "fa più freddo di", "comincia a piovere"), numero("gradi", "Gradi (non serve per la pioggia)", 10, 0, 50));
        q("CELLA_ENTRA", "Località", "🗼", "Entri in una cella telefonica", "posizione", di("cella", "Quale cella", Come.CELLA, ""));
        q("RETE_MOBILE", "Connettività", "📱", "La rete mobile diventa", "rete_tel", scelta("tipo", "Tipo", "5G", "4G", "3G", "2G"));
        q("SEGNALE", "Connettività", "📶", "Il segnale passa una soglia", "", scelta("verso", "Quando è", "sotto", "sopra"), numero("tacche", "Tacche", 2, 0, 4));
        q("LAVORO_ON", "Eventi del dispositivo", "💼", "Profilo lavoro attivato", "");
        q("LAVORO_OFF", "Eventi del dispositivo", "🏖️", "Profilo lavoro in pausa", "");
        q("SMS_DATI", "Chiamata/SMS", "📦", "Arriva un SMS di dati", "sms_ricevi", numero("porta", "Porta", 6000, 1, 65535), testo("contiene", "Nel testo (vuoto = tutti)", ""));
        q("ASSISTENTE", "Input utente", "🎙️", "Chiami l'assistente (se è Scorciatoie)", "assistente");
        q("ACCESSO_FALLITO", "Eventi del dispositivo", "🚨", "Sblocco sbagliato", "admin");
        q("REGISTRO_SISTEMA", "Eventi del dispositivo", "📜", "Una scritta nel registro di sistema (Shizuku)", "shizuku", testo("contiene", "Che scritta (almeno 4 lettere)", ""));
        s("S_CELLA", "Località", "🗼", "Cella telefonica", "posizione", di("cella", "Quale cella", Come.CELLA, ""));
        s("S_RETE_MOBILE", "Connettività", "📱", "Tipo di rete mobile", "rete_tel", scelta("tipo", "Deve essere", "5G", "4G", "3G", "2G"));
        s("S_SEGNALE", "Connettività", "📶", "Segnale mobile", "", scelta("verso", "Quando è", "sotto", "sopra"), numero("tacche", "Tacche", 2, 0, 4));
        s("S_LAVORO", "Stato del dispositivo", "💼", "Profilo lavoro", "", scelta("stato", "Deve essere", "attivo", "in pausa", "assente"));
        s("S_ROOT", "Stato del dispositivo", "🌳", "Telefono con root", "", scelta("stato", "Deve", "esserci", "non esserci"));
        f("ETICHETTA", "Condizioni/Loop", "🏷️", "Punto con un nome", "", testo("nome", "Nome del punto", "inizio"));
        f("VAI_A", "Condizioni/Loop", "⤵️", "Vai a un punto", "", testo("nome", "Nome del punto", "inizio"));
        f("CANCELLA_AUTOMAZIONE", "Lista Macro", "🗑️", "Cancella un'automazione (chiede conferma)", "sopra", di("quale", "Quale automazione", Come.AUTOMAZIONE, ""));
        f("CANCELLA_DATI_APP", "Applicazioni", "🧹", "Cancella i dati di un'app (chiede conferma, Shizuku)", "shizuku", di("app", "Quale app", Come.APP, ""));
        f("CANCELLA_CHIAMATE", "Telefono", "🧽", "Cancella il registro chiamate (chiede conferma)", "registro", scelta("cosa", "Cosa", "le perse", "di un numero", "tutto"), testo("numero", "Numero (solo «di un numero»)", ""));
        f("TASTIERA_SCEGLI", "Azioni del dispositivo", "🔡", "Cambia tastiera (Shizuku)", "shizuku", di("tastiera", "Quale tastiera", Come.TASTIERA, ""));
        f("ASSISTENTE_SCEGLI", "Azioni del dispositivo", "🤖", "Cambia assistente (Shizuku)", "shizuku", di("app", "Quale app", Come.APP, ""));
        f("DEMO", "Azioni del dispositivo", "🎬", "Barra pulita per le schermate (Shizuku)", "shizuku", scelta("stato", "Cosa fare", "accendi", "spegni"));
        f("ANIMAZIONI", "Schermo", "🎞️", "Velocità delle animazioni (Shizuku)", "shizuku", scelta("quanto", "Animazioni", "normali", "veloci", "spente"));
        f("COLORE_PUNTO", "Schermo", "🎨", "Leggi il colore di un punto", "accessibilita", numero("x", "Da sinistra (%)", 50, 0, 100), numero("y", "Dall'alto (%)", 50, 0, 100), di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("CERCA_IMMAGINE", "Schermo", "🔎", "Cerca un'immagine sullo schermo", "accessibilita", di("immagine", "Ritaglio di una schermata", Come.IMMAGINE, ""), di("nome", "Variabile (poi nome_x e nome_y)", Come.VARIABILE, ""));
        f("LEGGI_SCHERMATA", "Schermo", "👓", "Leggi tutto lo schermo come foto", "accessibilita", scelta("lingua", "Lingua", "italiano", "inglese"), di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("COORDINATE_TOCCO", "Schermo", "📍", "Chiedi di toccare un punto e salva dove", "sopra", di("nome", "Variabile (poi nome_x e nome_y)", Come.VARIABILE, ""));
        f("RUMORE", "Azioni del dispositivo", "🔉", "Misura il rumore intorno", "microfono", di("nome", "Salva nella variabile (0-90)", Come.VARIABILE, ""));
        f("CONTATTA", "Applicazioni", "✉️", "Manda un testo a un'app", "sopra", di("app", "Quale app", Come.APP, ""), testo("testo", "Testo", ""));
        f("GRAFICO", "Schermo", "📈", "Mostra un grafico", "sopra", testo("titolo", "Titolo", "Grafico"), testo("numeri", "Numeri separati da virgola", "{v:numeri}"));
        f("WIDGET_TESTO", "Schermo", "🔤", "Cambia la scritta di un widget", "", di("quale", "Widget di quale automazione", Come.AUTOMAZIONE, ""), testo("testo", "Scritta", "{ora}"));
        f("SMS_DATI_INVIA", "Telefono", "📤", "Manda un SMS di dati", "sms_invia", testo("numero", "Numero", ""), numero("porta", "Porta", 6000, 1, 65535), testo("testo", "Testo", ""));
        q("ADDORMENTATO", "Sensori", "😴", "Ti addormenti (stima)", "", numero("minuti", "Telefono fermo e spento da", 45, 10, 180), di("dalle", "Dalle", Come.ORA, "22:00"), di("alle", "Alle", Come.ORA, "08:00"));
        q("SVEGLIATO", "Sensori", "🥱", "Ti svegli (stima)", "");
        q("ATTIVITA", "Sensori", "🏃", "Cosa stai facendo cambia", "attivita", scelta("che", "Diventa", "a piedi", "in auto", "fermo"));
        s("S_ATTIVITA", "Sensori", "🏃", "Cosa stai facendo", "attivita", scelta("che", "Deve essere", "a piedi", "in auto", "fermo"));
        q("BOLLA_TOCCATA", "Input utente", "🫧", "Tocchi una bolla", "", testo("nome", "Nome della bolla", "bolla"));
        f("BOLLA", "Schermo", "🫧", "Mostra una bolla", "sopra", testo("testo", "Dentro la bolla", "⚡"), testo("nome", "Nome della bolla", "bolla"));
        f("BOLLA_TOGLI", "Schermo", "💨", "Togli una bolla", "", testo("nome", "Nome della bolla", "bolla"));
        f("APPUNTI_LEGGI", "Variabili", "📋", "Leggi gli appunti", "sopra", di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("RISPOSTA_WEB", "Interazioni web", "📨", "Prepara la risposta a un comando di rete", "", di("quale", "Automazione con il comando di rete", Come.AUTOMAZIONE, ""), testo("testo", "Risposta (testo o JSON)", "{\"ora\":\"{ora}\"}"));
        f("SCENA_MOSTRA", "Schermo", "🖼️", "Mostra una tua schermata", "sopra", di("scena", "Quale schermata", Come.SCENA, ""));
        f("PLUGIN", "Applicazioni", "🔧", "Plugin di Tasker: fai", "sopra", di("plugin", "Quale plugin", Come.PLUGIN, ""));
        f("PLUGIN_CHIEDI", "Applicazioni", "🔍", "Plugin di Tasker: controlla", "", di("plugin", "Quale plugin", Come.PLUGIN_CONDIZIONE, ""), di("nome", "Salva sì / no nella variabile", Come.VARIABILE, ""));
        f("JAVA", "Azioni del dispositivo", "☕", "Esegui codice Java", "", di("codice", "Il codice", Come.PROGRAMMA, ""), di("nome", "Risultato nella variabile (facoltativo)", Come.VARIABILE, ""));
        q("COMANDO_INTERNET", "Connettività", "🌍", "Arriva un comando da internet", "", di("codice", "Il comando da mandare", Come.SEGRETO, ""));
        f("EMAIL_INVIA", "Messaggistica", "📧", "Manda un'email da sola", "", testo("a", "A chi (email)", ""), testo("oggetto", "Oggetto", "Da Scorciatoie"), testo("testo", "Testo", ""));
        f("TRASCRIVI", "File", "📝", "Trascrivi un audio (sul telefono)", "",
                scelta("da", "Quale audio", "il file condiviso o aperto", "l'ultima registrazione", "il file scelto"),
                di("file", "Il file (solo con «il file scelto»)", Come.FILE, ""),
                scelta("lingua", "Lingua parlata", "italiano", "inglese", "riconosci da sola"),
                scelta("uscita", "Il testo", "nella lingua parlata", "tradotto in inglese"),
                scelta("modello", "Precisione", "veloce (60 MB)", "precisa (190 MB)"),
                scelta("anche", "Poi", "copialo negli appunti", "salvalo in Download", "tienilo solo nella variabile"),
                di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("TRADUCI", "File", "🌍", "Traduci un testo (sul telefono)", "",
                testo("testo", "Che testo", "{testo}"),
                scelta("verso", "Direzione", "italiano → inglese", "inglese → italiano"),
                scelta("anche", "Poi", "copialo negli appunti", "leggilo ad alta voce", "tienilo solo nella variabile"),
                di("nome", "Salva nella variabile", Come.VARIABILE, ""));
        f("SCORCIATOIA_APRI", "Applicazioni", "⤴️", "Avvia una scorciatoia di un'altra app", "sopra", di("scorciatoia", "Quale scorciatoia", Come.SCORCIATOIA, ""));
        f("HOTSPOT_SHIZUKU", "Connettività", "📡", "Hotspot (Shizuku)", "shizuku", scelta("stato", "Cosa fare", "accendi", "spegni"), testo("nome", "Nome della rete", "Telefono"), testo("password", "Password (almeno 8)", ""));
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
        return ("1".equals(b.s("non")) ? "NON · " : "") + fraseDritta(genere, b);
    }

    private static String fraseDritta(int genere, Blocco b) {
        Tipo t = tipo(genere, b.tipo);
        if (t == null) return b.tipo;
        StringBuilder d = new StringBuilder();
        for (Campo c : t.campi) {
            String v = b.s(c.chiave);
            if (c.come == Come.CONDIZIONE) {
                Blocco x = Regole.condizione(b);
                v = tipo(SE, x.tipo) == null ? "scegli la condizione" : frase(SE, x);
            }
            else if (c.come == Come.ZONA) v = v.isEmpty() ? "scegli il posto" : "il posto scelto";
            else if (c.come == Come.CODICE) v = "codice " + (v.length() < 4 ? "?" : v.substring(0, 4) + "…");
            else if (c.come == Come.TAG) v = v.isEmpty() ? "prepara il tag" : "tag preparato";
            else if (c.come == Come.IMMAGINE) v = v.isEmpty() ? "scegli l'immagine" : "immagine scelta";
            else if (c.come == Come.CELLA) v = v.isEmpty() ? "scegli la cella" : "la cella scelta";
            else if (c.come == Come.SEGRETO) v = "tocca per il comando";
            else if (c.come == Come.SCENA) v = v.isEmpty() ? "scegli la schermata" : b.s(c.chiave + "_nome");
            else if (c.come == Come.PLUGIN || c.come == Come.PLUGIN_CONDIZIONE) v = v.isEmpty() ? "scegli il plugin" : b.s(c.chiave + "_nome");
            else if (c.come == Come.PROGRAMMA) v = v.isEmpty() ? "scrivi il codice" : "codice scritto";
            else if (c.come == Come.TASTIERA) v = v.isEmpty() ? "scegli la tastiera" : b.s(c.chiave + "_nome");
            else if (c.come == Come.SUONERIA) v = v.isEmpty() ? "scegli il suono" : b.s(c.chiave + "_nome");
            else if (c.come == Come.SCORCIATOIA) v = v.isEmpty() ? "scegli la scorciatoia" : b.s(c.chiave + "_nome");
            else if (c.chiave.equals("password")) v = v.isEmpty() ? "" : "password nascosta";
            else if (c.come == Come.FILE) v = v.isEmpty() ? "scegli il file" : b.s(c.chiave + "_nome");
            else if (c.come == Come.CARTELLA) v = v.isEmpty() ? "scegli la cartella" : "in " + b.s(c.chiave + "_nome");
            else if (c.chiave.equals("raggio")) v = v + " m";
            else if (c.come == Come.VARIABILE) v = v.isEmpty() ? (b.tipo.equals("WEB") ? "" : "scegli la variabile") : v;
            else if (c.come == Come.BLUETOOTH) v = v.isEmpty() ? "qualsiasi" : b.s(c.chiave + "_nome");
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
            else if (c.chiave.equals("volte")) v = v + " volte";
            else if (c.chiave.equals("lux")) v = v + " lux";
            if (!v.isEmpty()) d.append(d.length() > 0 ? ", " : "").append(v);
        }
        return d.length() == 0 ? t.nome : t.nome + ": " + d;
    }
}
