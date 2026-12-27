package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.List;

/** Automazioni gia' pronte: si scelgono e si ritoccano. Nessun dato personale qui dentro. */
final class Modelli {
    private Modelli() { }

    static final class Modello {
        final String icona, nome, spiega; final List<Automazione> cose = new ArrayList<>();
        Modello(String icona, String nome, String spiega) { this.icona = icona; this.nome = nome; this.spiega = spiega; }
    }

    private static Automazione a(String nome, Blocco[] quando, Blocco[] se, Blocco[] fai) {
        Automazione a = new Automazione();
        a.nome = nome;
        for (Blocco b : quando) a.quando.add(b);
        for (Blocco b : se) a.se.add(b);
        for (Blocco b : fai) a.fai.add(b);
        return a;
    }
    private static Blocco[] b(Blocco... x) { return x; }
    private static Blocco k(String tipo, String... p) { return new Blocco(tipo, p); }

    static List<Modello> tutti() {
        List<Modello> l = new ArrayList<>();
        Modello m = new Modello("🎧", "Cuffie Bluetooth", "Collegate: volume alto e apre la tua app. Scollegate: volume basso.");
        m.cose.add(a("Cuffie collegate", b(k("BT_ON", "disp", "")), b(),
                b(k("VOLUME", "canale", "musica", "percento", "100"), k("APRI_APP", "app", ""))));
        m.cose.add(a("Cuffie scollegate", b(k("BT_OFF", "disp", "")), b(),
                b(k("VOLUME", "canale", "musica", "percento", "35"))));
        l.add(m);
        m = new Modello("⏸️", "Pausa col volume", "Volume a zero: pausa. Lo rialzi: la musica riparte.");
        m.cose.add(a("Volume a zero: pausa", b(k("VOL_ZERO")), b(k("S_MUSICA", "stato", "in riproduzione")), b(k("MUSICA", "comando", "pausa"))));
        m.cose.add(a("Volume rialzato: riprendi", b(k("VOL_SU")), b(k("S_PAUSATA")), b(k("MUSICA", "comando", "riprendi"))));
        m.cose.add(a("Play mentre è muto: alza", b(k("MUSICA_ON")), b(k("S_VOLUME", "stato", "a zero")),
                b(k("MUSICA", "comando", "non riprendere più"), k("VOLUME_PASSO", "canale", "musica", "verso", "su"))));
        l.add(m);
        m = new Modello("🛡️", "Tasto VPN", "Un tasto accanto al Wi-Fi che toglie la pubblicità.");
        m.cose.add(a("VPN accesa", b(k("TASTO_ON", "num", "1", "nome", "VPN")), b(), b(k("DNS", "stato", "accendi", "server", "dns.adguard-dns.com"))));
        m.cose.add(a("VPN spenta", b(k("TASTO_OFF", "num", "1")), b(), b(k("DNS", "stato", "spegni", "server", "dns.adguard-dns.com"))));
        l.add(m);
        m = new Modello("🔕", "Silenzioso al lavoro", "Lun–ven: silenzioso alle 9, di nuovo suono alle 13.");
        m.cose.add(a("Silenzioso alle 9", b(k("ORA", "ora", "09:00", "giorni", "1111100")), b(), b(k("SUONERIA", "modo", "silenzioso"))));
        m.cose.add(a("Suoneria alle 13", b(k("ORA", "ora", "13:00", "giorni", "1111100")), b(),
                b(k("SUONERIA", "modo", "suona"), k("VOLUME", "canale", "suoneria", "percento", "100"))));
        for (Automazione x : m.cose) x.gruppo = "Silenzioso al lavoro";
        l.add(m);
        m = new Modello("📝", "Salva testo", "Selezioni un testo, tocchi «Scorciatoie» e finisce in un file.");
        m.cose.add(a("Salva il testo", b(k("TESTO")), b(), b(k("SALVA_TESTO", "file", "Testi salvati"), k("MESSAGGIO", "testo", "Testo salvato"))));
        l.add(m);
        m = new Modello("🪫", "Batteria scarica", "Ti avvisa a voce quando scende al 20%.");
        m.cose.add(a("Batteria scarica", b(k("BATT_SOTTO", "livello", "20")), b(), b(k("PARLA", "testo", "Batteria al venti per cento"))));
        l.add(m);
        m = new Modello("🌙", "Notte", "Di notte in carica: non disturbare.");
        m.cose.add(a("Notte in carica", b(k("CARICA_ON")), b(k("S_ORE", "da", "22:00", "a", "07:00")), b(k("DND", "stato", "acceso"))));
        m.cose.add(a("Sveglia: suona di nuovo", b(k("CARICA_OFF")), b(k("S_ORE", "da", "05:00", "a", "11:00")), b(k("DND", "stato", "spento"))));
        for (Automazione x : m.cose) x.gruppo = "Notte";
        l.add(m);
        return l;
    }
}
