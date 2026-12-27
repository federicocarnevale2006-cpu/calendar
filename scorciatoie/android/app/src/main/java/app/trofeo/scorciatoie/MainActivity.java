package app.trofeo.scorciatoie;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Le schermate: elenco, modelli pronti, modifica (Quando / Solo se / Fai), permessi, diario. */
public final class MainActivity extends Activity {
    private static final int APRI = 1, ESPORTA = 2;

    private interface Fatto { void con(String valore, String nome); }

    private Stile st;
    private LinearLayout pagina, barra;
    private ScrollView scorri;
    private Automazione bozza;            // quella che si sta modificando
    private String dove = "casa";
    private String argomento = "";        // la scheda aperta (chiave di Schede), vuoto = nessuna
    private final List<String> daUnire = new ArrayList<>();  // chi entra nella stessa scheda al salvataggio
    private Aggiornamento aggiornamento;
    private int nuovaBuild, proposta;
    private long ultimoControllo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        st = new Stile(this);
        aggiornamento = new Aggiornamento(this);
        LinearLayout radice = new LinearLayout(this);
        radice.setOrientation(LinearLayout.VERTICAL);
        radice.setBackgroundColor(Stile.SFONDO);
        scorri = new ScrollView(this);
        pagina = colonna();
        pagina.setPadding(dp(16), dp(22), dp(16), dp(24));
        scorri.addView(pagina);
        radice.addView(scorri, new LinearLayout.LayoutParams(-1, 0, 1));
        barra = colonna();
        barra.setPadding(dp(16), dp(8), dp(16), dp(12));
        radice.addView(barra);
        radice.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            }
            return in;
        });
        setContentView(radice);
        Motore.avvia(this, null);
    }

    @Override protected void onResume() {
        super.onResume();
        if (dove.equals("casa")) casa(); else if (dove.equals("permessi")) permessi();
        // l'app resta in memoria: si ricontrolla ogni volta che si torna, al massimo una volta l'ora
        if (System.currentTimeMillis() - ultimoControllo > 3600_000L) {
            ultimoControllo = System.currentTimeMillis();
            aggiornamento.controlla(false, (s, build) -> { if (s.equals("nuova")) proponi(build); });
        }
    }

    @Override @SuppressWarnings("deprecation") public void onBackPressed() {
        if (dove.equals("casa")) super.onBackPressed(); else indietro();
    }

    private void indietro() {
        if (dove.equals("modifica") && !argomento.isEmpty()) argomento(argomento); else casa();
    }

    // ---------------------------------------------------------------- schermate

    private void apri(String nome, String titolo, String sotto) {
        boolean stessa = dove.equals(nome) && nome.equals("modifica");
        int y = scorri.getScrollY();
        dove = nome;
        pagina.removeAllViews();
        barra.removeAllViews();
        LinearLayout testa = st.riga();
        testa.setPadding(dp(4), 0, dp(4), dp(20));
        if (nome.equals("modifica") || nome.equals("argomento") || nome.equals("permessi")) {
            ImageView i = st.tondo("indietro", Stile.VELO, Stile.TESTO, 44);
            i.setContentDescription("Indietro");
            i.setOnClickListener(v -> indietro());
            testa.addView(i);
        }
        LinearLayout t = colonna();
        t.setPadding(testa.getChildCount() > 0 ? dp(14) : dp(4), 0, dp(8), 0);
        t.addView(scritta(titolo, testa.getChildCount() > 0 ? 22 : 28, Stile.TESTO, true));
        if (sotto != null) t.addView(scritta(sotto, 14, Stile.GRIGIO, false));
        testa.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (nome.equals("casa")) {
            ImageView i = st.tondo("regola", Stile.VELO, Stile.TESTO, 44);
            i.setContentDescription("Impostazioni");
            i.setOnClickListener(v -> altro());
            testa.addView(i);
        }
        pagina.addView(testa);
        if (nome.equals("casa") || nome.equals("modelli") || nome.equals("diario")) menuInBasso();
        if (stessa) scorri.post(() -> scorri.scrollTo(0, y)); else scorri.scrollTo(0, 0);
    }

    private void menuInBasso() {
        LinearLayout r = st.riga();
        LinearLayout pillola = st.riga();
        pillola.setBackground(st.forma(0xFF1D1D25, 34));
        pillola.setPadding(dp(6), dp(6), dp(6), dp(6));
        String[][] voci = {{"casa", "casa", "Casa"}, {"modelli", "idea", "Idee"}, {"diario", "orologio", "Diario"}};
        for (String[] v : voci) {
            boolean qui = dove.equals(v[0]);
            int colore = qui ? Stile.TESTO : 0xFFB4B4BE;
            LinearLayout b = colonna();
            b.setGravity(Gravity.CENTER);
            if (qui) b.setBackground(st.forma(0x1FFFFFFF, 26));
            b.addView(st.disegno(v[1], colore), new LinearLayout.LayoutParams(dp(21), dp(21)));
            TextView n = scritta(v[2], 11, colore, true);
            n.setGravity(Gravity.CENTER);
            b.addView(n);
            b.setSelected(qui);
            b.setOnClickListener(x -> { if (v[0].equals("casa")) casa(); else if (v[0].equals("modelli")) modelli(); else diario(); });
            pillola.addView(b, new LinearLayout.LayoutParams(0, dp(54), 1));
        }
        r.addView(pillola, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView piu = st.tondo("piu", Stile.TESTO, Stile.SFONDO, 66);
        piu.setContentDescription("Nuova scorciatoia");
        piu.setOnClickListener(v -> {
            Foglio f = new Foglio(st, "Come vuoi iniziare?");
            f.voce("idea", "Da un'idea pronta", "La scegli e poi la ritocchi", false, () -> { f.chiudi(); modelli(); });
            f.voce("piu", "Da zero", "Scegli tu quando e cosa fare", false, () -> { f.chiudi(); nuova(); });
            f.mostra();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(66), dp(66));
        p.leftMargin = dp(10);
        r.addView(piu, p);
        barra.addView(r);
    }

    private void nuova() {
        argomento = "";
        daUnire.clear();
        modifica(new Automazione());
    }

    private void casa() {
        bozza = null;
        argomento = "";
        daUnire.clear();
        List<Schede.Scheda> schede = Schede.raggruppa(App.tutte(this));
        int accese = 0;
        for (Schede.Scheda s : schede) if (s.accese() > 0) accese++;
        apri("casa", "Scorciatoie", schede.isEmpty() ? "Il telefono fa le cose da solo" : accese + (accese == 1 ? " accesa su " : " accese su ") + schede.size());
        if (nuovaBuild > 0) avviso("fulmine", "Nuova versione 1.0." + nuovaBuild, "Tocca per installare", v -> aggiorna());
        int mancano = 0;
        for (String p : serviti()) if (!ha(p)) mancano++;
        if (!ha("batteria")) mancano++;
        if (mancano > 0) avviso("campana", "Manca qualche permesso (" + mancano + ")", "Tocca per sistemare", v -> permessi());
        if (schede.isEmpty()) avviso("idea", "Inizia da qui", "Scegli un'idea già pronta", v -> modelli());
        for (Schede.Scheda s : schede) scheda(s);
    }

    /** Il cerchio con il disegno, il nome e l'interruttore. */
    private void testata(LinearLayout c, String icona, int colore, String titolo, String sotto, boolean accesa, java.util.function.Consumer<Boolean> cambia) {
        LinearLayout r = st.riga();
        r.addView(accesa ? st.tondo(icona, Stile.colore(colore), Stile.scuro(colore), 46) : st.tondo(icona, Stile.VELO, 0xFFD0D0D8, 46));
        LinearLayout t = colonna();
        t.setPadding(dp(14), 0, dp(10), 0);
        t.addView(scritta(titolo, 18, accesa ? Stile.TESTO : 0xFFEDEDF0, true));
        TextView so = scritta(sotto, 13, Stile.GRIGIO, false);
        so.setMaxLines(2);
        so.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(so);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Stile.Interruttore i = new Stile.Interruttore(st, colore);
        i.setChecked(accesa);
        i.setContentDescription(titolo);
        i.setOnCheckedChangeListener((v, on) -> cambia.accept(on));
        r.addView(i);
        c.addView(r);
    }

    private void scheda(Schede.Scheda s) {
        boolean accesa = s.accese() > 0;
        LinearLayout c = riquadro(st.scheda(s.colore, accesa));
        String sotto = accesa && s.accese() < s.casi.size() ? s.sotto + " · " + s.accese() + " di " + s.casi.size() + " accesi" : s.sotto;
        testata(c, s.icona, s.colore, s.titolo, sotto, accesa, on -> {
            for (Automazione a : s.casi) { a.attiva = on; salva(a); }
            casa();
        });
        if (accesa && s.casi.size() > 1) {
            LinearLayout righe = colonna();
            righe.setPadding(0, dp(12), 0, 0);
            for (Automazione a : s.casi) {
                View linea = new View(this);
                linea.setBackgroundColor(Stile.RIGA);
                righe.addView(linea, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
                LinearLayout r = st.riga();
                r.setMinimumHeight(dp(44));
                r.addView(scritta(Schede.quando(a), 14, Stile.GRIGIO, false), new LinearLayout.LayoutParams(0, -2, 1));
                TextView f = scritta(a.attiva ? Schede.fai(a) : "spento", 14, a.attiva ? Stile.TESTO : Stile.GRIGIO, true);
                f.setGravity(Gravity.END);
                r.addView(f, new LinearLayout.LayoutParams(0, -2, 1.3f));
                r.setOnClickListener(v -> { argomento = ""; daUnire.clear(); modifica(copia(a)); });
                righe.addView(r);
            }
            c.addView(righe);
        }
        c.setOnClickListener(v -> {
            if (s.casi.size() == 1) { argomento = ""; daUnire.clear(); modifica(copia(s.casi.get(0))); }
            else argomento(s.chiave);
        });
    }

    private static Automazione copia(Automazione a) {
        return Automazione.leggiTutte(Automazione.scriviTutte(java.util.Collections.singletonList(a))).get(0);
    }

    /** Una scheda aperta: tutti i suoi casi. */
    private void argomento(String chiave) {
        Schede.Scheda trovata = null;
        for (Schede.Scheda s : Schede.raggruppa(App.tutte(this))) if (s.chiave.equals(chiave)) trovata = s;
        if (trovata == null) { casa(); return; }
        Schede.Scheda s = trovata;
        argomento = chiave;
        daUnire.clear();
        bozza = null;
        apri("argomento", s.titolo, s.sotto);
        for (Automazione a : s.casi) {
            LinearLayout c = riquadro(st.scheda(s.colore, a.attiva));
            testata(c, s.icona, s.colore, Schede.quando(a), Schede.fai(a), a.attiva, on -> { a.attiva = on; salva(a); argomento(chiave); });
            c.setOnClickListener(v -> modifica(copia(a)));
        }
        spazio(16);
        bottone("Aggiungi un caso", false, Stile.TESTO, v -> altroCaso(s));
        bottone("Cambia nome alla scheda", false, Stile.TESTO, v -> Foglio.scrivi(st, "Nome della scheda", s.titolo, nome -> {
            if (nome.isEmpty()) return;
            String n = nome.length() > 100 ? nome.substring(0, 100) : nome;
            for (Automazione a : s.casi) { a.gruppo = n; salva(a); }
            argomento("g:" + n);
        }));
    }

    /** Un nuovo caso nella stessa scheda: i vecchi cambiano solo quando si salva quello nuovo. */
    private void altroCaso(Schede.Scheda s) {
        Automazione a = new Automazione();
        a.gruppo = s.titolo.length() > 100 ? s.titolo.substring(0, 100) : s.titolo;
        daUnire.clear();
        for (Automazione x : s.casi) daUnire.add(x.id);
        argomento = s.chiave;
        modifica(a);
    }

    private void modelli() {
        argomento = "";
        apri("modelli", "Idee", "Tocca, poi ritocca quello che vuoi");
        for (Modelli.Modello m : Modelli.tutti()) {
            String icona = Schede.raggruppa(m.cose).get(0).icona;
            avviso(icona, m.nome, m.spiega, v -> {
                for (Automazione a : m.cose) { a.id = ""; App.salva(this, a); }
                Motore.programma(this);
                Tasti.aggiorna(this);
                Toast.makeText(this, m.cose.size() == 1 ? "Aggiunta" : "Aggiunte " + m.cose.size(), Toast.LENGTH_SHORT).show();
                casa();
                if (m.nome.equals("Cuffie Bluetooth")) spiega("Ora scegli le cuffie e l'app", "Apri la scheda Cuffie: nel caso «Collegato» tocca il blocco in «Quando» per scegliere le tue cuffie e «Apri un'app» per l'app. Poi fai lo stesso con «Scollegato».");
                if (m.nome.equals("Tasto VPN")) spiega("Ancora due passi", "1. In «Permessi» accetta la VPN locale.\n2. Trascina il riquadro «Tasto 1» accanto al Wi-Fi (matita nelle impostazioni rapide).\n\nIl «DNS privato» del telefono lascialo su Automatico.");
            });
        }
    }

    private void modifica(Automazione a) {
        bozza = a;
        apri("modifica", a.id.isEmpty() ? "Nuova" : "Modifica", a.gruppo.isEmpty() ? null : a.gruppo);
        EditText nome = st.campo("Nome", a.nome, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        nome.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int c, int d) { }
            public void onTextChanged(CharSequence s, int i, int c, int d) { a.nome = s.toString(); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        pagina.addView(nome);
        sezione(a, a.quando, Catalogo.QUANDO, "Quando", "Ne basta una", Schede.VIOLA);
        sezione(a, a.se, Catalogo.SE, "Solo se", "Facoltativo, devono valere tutte", Schede.GIALLO);
        sezione(a, a.fai, Catalogo.FAI, "Fai", "Nell'ordine in cui sono scritte", Schede.MENTA);
        if (!a.id.isEmpty()) {
            spazio(22);
            bottone("Prova adesso", false, Stile.TESTO, v -> {
                if (!conserva(a)) return;
                Motore.avvia(this, new Intent(this, Motore.class).setAction(Motore.ESEGUI).putExtra("id", a.id));
            });
            bottone("Aggiungi un altro caso a questa scheda", false, Stile.TESTO, v -> {
                if (!conserva(a)) return;
                for (Schede.Scheda s : Schede.raggruppa(App.tutte(this)))
                    for (Automazione x : s.casi) if (x.id.equals(a.id)) { altroCaso(s); return; }
            });
            bottone("Elimina", false, Stile.ROSSO, v -> new Foglio(st, "Eliminare «" + a.nome + "»?")
                    .testo("Non si può recuperare.")
                    .pulsante("Elimina", false, Stile.ROSSO, () -> { App.togli(this, a.id); Motore.programma(this); Tasti.aggiorna(this); indietro(); })
                    .pulsante("Annulla", true, 0, null).mostra());
        }
        barra.addView(st.pulsante("Salva", true, 0, v -> { if (conserva(a)) indietro(); }));
    }

    private boolean conserva(Automazione a) {
        if (a.quando.isEmpty() || a.fai.isEmpty()) { Toast.makeText(this, "Serve almeno un «Quando» e un «Fai»", Toast.LENGTH_LONG).show(); return false; }
        if (a.nome.trim().isEmpty()) a.nome = Catalogo.tipo(Catalogo.QUANDO, a.quando.get(0).tipo).nome;
        if (a.nome.length() > 100) a.nome = a.nome.substring(0, 100);
        salva(a);
        if (!a.gruppo.isEmpty() && !daUnire.isEmpty()) {
            for (Automazione x : App.tutte(this)) if (daUnire.contains(x.id)) { x.gruppo = a.gruppo; App.salva(this, x); }
            daUnire.clear();
            argomento = "g:" + a.gruppo;
        }
        for (String p : serviti()) if (!ha(p)) { Toast.makeText(this, "Ricorda i permessi", Toast.LENGTH_SHORT).show(); break; }
        return true;
    }

    private void salva(Automazione a) {
        App.salva(this, a);
        Motore.programma(this);
        Tasti.aggiorna(this);
        Motore.avvia(this, null);
    }

    private void sezione(Automazione a, List<Blocco> blocchi, int genere, String titolo, String aiuto, int colore) {
        spazio(22);
        TextView t0 = scritta(titolo, 18, Stile.colore(colore), true);
        t0.setPadding(dp(6), 0, 0, 0);
        pagina.addView(t0);
        TextView t1 = scritta(aiuto, 13, Stile.GRIGIO, false);
        t1.setPadding(dp(6), 0, 0, 0);
        pagina.addView(t1);
        for (Blocco b : blocchi) {
            Catalogo.Tipo t = Catalogo.tipo(genere, b.tipo);
            LinearLayout c = riquadro(st.scheda(colore, false));
            c.setPadding(dp(14), dp(10), dp(6), dp(10));
            LinearLayout r = st.riga();
            r.addView(st.tondo(Schede.icona(t), Stile.colore(colore), Stile.scuro(colore), 40));
            TextView f = scritta(Catalogo.frase(genere, b), 15, Stile.TESTO, true);
            f.setPadding(dp(14), 0, dp(6), 0);
            r.addView(f, new LinearLayout.LayoutParams(0, -2, 1));
            ImageView x = st.disegno("chiudi", Stile.GRIGIO);
            x.setPadding(dp(13), dp(13), dp(13), dp(13));
            x.setContentDescription("Togli");
            x.setOnClickListener(v -> { blocchi.remove(b); modifica(a); });
            r.addView(x, new LinearLayout.LayoutParams(dp(44), dp(44)));
            c.addView(r);
            c.setOnClickListener(v -> impostazioni(t, b, 0, () -> modifica(a)));
        }
        spazio(10);
        bottone("＋ Aggiungi", false, Stile.colore(colore), v -> catalogo(genere, t -> {
            Blocco b = t.nuovo();
            blocchi.add(b);
            modifica(a);
            impostazioni(t, b, 0, () -> modifica(a));
        }));
    }

    private interface Scelto { void tipo(Catalogo.Tipo t); }

    /** Un solo pannello: gruppi, voci e ricerca. */
    private void catalogo(int genere, Scelto s) {
        String titolo = genere == Catalogo.QUANDO ? "Quando succede…" : genere == Catalogo.SE ? "Solo se…" : "Cosa deve fare?";
        Foglio f = new Foglio(st, titolo);
        Set<String> gruppi = new LinkedHashSet<>();
        for (Catalogo.Tipo t : Catalogo.TUTTI) if (t.genere == genere) gruppi.add(t.gruppo);
        java.util.function.Consumer<List<Catalogo.Tipo>> elenca = voci -> {
            for (Catalogo.Tipo t : voci) f.voce(Schede.icona(t), t.nome, null, false, () -> { f.chiudi(); s.tipo(t); });
        };
        Runnable[] tutti = new Runnable[1];
        tutti[0] = () -> {
            f.svuota();
            for (String g : gruppi) {
                List<Catalogo.Tipo> voci = new ArrayList<>();
                for (Catalogo.Tipo t : Catalogo.TUTTI) if (t.genere == genere && t.gruppo.equals(g)) voci.add(t);
                f.voce(Schede.icona(voci.get(0)), g, voci.size() == 1 ? "1 scelta" : voci.size() + " scelte", false, () -> {
                    f.svuota();
                    f.voce("indietro", "Tutti i gruppi", null, false, () -> tutti[0].run());
                    elenca.accept(voci);
                });
            }
        };
        f.ricerca("Cerca (es. musica)", parola -> {
            if (parola.trim().isEmpty()) { tutti[0].run(); return; }
            f.svuota();
            List<Catalogo.Tipo> voci = Catalogo.cerca(genere, parola);
            if (voci.isEmpty()) f.testo("Niente trovato.");
            elenca.accept(voci);
        });
        tutti[0].run();
        f.mostra();
    }

    private void automazioni(Catalogo.Campo c, String attuale, Fatto f) {
        List<Automazione> l = new ArrayList<>(App.tutte(this));
        if (bozza != null) l.removeIf(a -> a.id.equals(bozza.id));
        if (l.isEmpty()) { Toast.makeText(this, "Prima salva un'altra automazione", Toast.LENGTH_LONG).show(); return; }
        String[] nomi = new String[l.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = l.get(i).nome;
        Foglio.scegli(st, c.nome, nomi, attuale, i -> f.con(l.get(i).id, l.get(i).nome));
    }

    /** Chiede i valori del blocco, uno dopo l'altro. */
    private void impostazioni(Catalogo.Tipo t, Blocco b, int n, Runnable fine) {
        if (n >= t.campi.length) { fine.run(); return; }
        Catalogo.Campo c = t.campi[n];
        Fatto avanti = (valore, nome) -> {
            b.p.put(c.chiave, valore);
            if (nome != null) b.p.put(c.chiave + "_nome", nome);
            fine.run();
            impostazioni(t, b, n + 1, fine);
        };
        switch (c.come) {
            case SCELTA: Foglio.scegli(st, c.nome, c.scelte, b.s(c.chiave), i -> avanti.con(c.scelte[i], null)); break;
            case ORA: Foglio.orario(st, c.nome, Math.max(0, Regole.minutiDi(b.s(c.chiave))), v -> avanti.con(v, null)); break;
            case GIORNI: Foglio.giorni(st, c.nome, b.s(c.chiave), v -> avanti.con(v, null)); break;
            case NUMERO:
                Foglio.numero(st, c.nome, b.s(c.chiave), c.min, c.max, Integer.parseInt(c.iniziale), v -> avanti.con(String.valueOf(v), null));
                break;
            case TESTO: Foglio.scrivi(st, c.nome, b.s(c.chiave), v -> avanti.con(v.length() > 500 ? v.substring(0, 500) : v, null)); break;
            case BLUETOOTH: dispositivi(c, b.s(c.chiave + "_nome"), avanti); break;
            case AUTOMAZIONE: automazioni(c, b.s(c.chiave + "_nome"), avanti); break;
            default: app(c, b.s(c.chiave + "_nome"), avanti);
        }
    }

    private void dispositivi(Catalogo.Campo c, String attuale, Fatto f) {
        if (!ha("bt")) { chiedi("bt"); Toast.makeText(this, "Consenti, poi tocca di nuovo il blocco", Toast.LENGTH_LONG).show(); return; }
        List<String> nomi = new ArrayList<>(), indirizzi = new ArrayList<>();
        nomi.add("Qualsiasi dispositivo"); indirizzi.add("");
        try {
            for (BluetoothDevice d : getSystemService(BluetoothManager.class).getAdapter().getBondedDevices()) {
                nomi.add(String.valueOf(d.getName())); indirizzi.add(d.getAddress());
            }
        } catch (SecurityException | NullPointerException e) { Toast.makeText(this, "Bluetooth non disponibile", Toast.LENGTH_SHORT).show(); }
        Foglio.scegli(st, c.nome, nomi.toArray(new String[0]), attuale, i -> f.con(indirizzi.get(i), nomi.get(i)));
    }

    private void app(Catalogo.Campo c, String attuale, Fatto f) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        List<String[]> voci = new ArrayList<>();
        for (ResolveInfo r : l) voci.add(new String[]{r.loadLabel(pm).toString(), r.activityInfo.packageName});
        voci.sort((x, y) -> x[0].compareToIgnoreCase(y[0]));
        if (c.come == Catalogo.Come.APP_O_TUTTE) voci.add(0, new String[]{"Qualsiasi app", ""});
        String[] nomi = new String[voci.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = voci.get(i)[0];
        Foglio.scegli(st, c.nome, nomi, attuale, i -> f.con(voci.get(i)[1], voci.get(i)[0]));
    }

    // ---------------------------------------------------------------- permessi

    /** I permessi che servono alle automazioni accese. */
    private Set<String> serviti() {
        Set<String> s = new LinkedHashSet<>();
        s.add("notifiche");
        for (Automazione a : App.tutte(this)) {
            if (!a.attiva) continue;
            List<Blocco>[] parti = new List[]{a.quando, a.se, a.fai};
            for (int g = 0; g < 3; g++) for (Blocco b : parti[g]) {
                String p = Catalogo.tipo(g, b.tipo).permesso;
                if (!p.isEmpty()) s.add(p);
            }
        }
        return s;
    }

    private boolean ha(String p) {
        switch (p) {
            case "bt": return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == 0;
            case "notifiche": return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == 0;
            case "batteria": return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            case "sopra": return Settings.canDrawOverlays(this);
            case "dnd": return getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
            case "scrivi": return Settings.System.canWrite(this);
            case "vpn": return VpnService.prepare(this) == null;
            case "ascolto": return getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Notifiche.class));
            default: return true;
        }
    }

    private void chiedi(String p) {
        Uri mio = Uri.parse("package:" + getPackageName());
        try {
            switch (p) {
                case "bt": requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 1); break;
                case "notifiche": requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1); break;
                case "batteria": startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, mio)); break;
                case "sopra": startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, mio)); break;
                case "dnd": startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); break;
                case "scrivi": startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, mio)); break;
                case "vpn": { Intent i = VpnService.prepare(this); if (i != null) startActivityForResult(i, 3); break; }
                case "ascolto": startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); break;
                default:
            }
        } catch (Exception e) { Toast.makeText(this, "Apri le impostazioni del telefono e cerca Scorciatoie", Toast.LENGTH_LONG).show(); }
    }

    private void permessi() {
        apri("permessi", "Permessi", "Solo quelli che servono alle tue automazioni");
        Set<String> s = serviti();
        s.add("batteria");
        for (String p : s) {
            String[] n;
            switch (p) {
                case "bt": n = new String[]{"Dispositivi vicini", "Per sapere quando colleghi le cuffie"}; break;
                case "notifiche": n = new String[]{"Notifiche", "Per gli avvisi e l'icona «attive»"}; break;
                case "batteria": n = new String[]{"Nessun risparmio batteria", "Perché il telefono non chiuda l'app. Su Honor controlla anche: Batteria → Avvio app → Gestisci a mano"}; break;
                case "sopra": n = new String[]{"Mostra sopra le altre app", "Per aprire app e siti da solo"}; break;
                case "dnd": n = new String[]{"Non disturbare", "Per silenzioso e non disturbare"}; break;
                case "scrivi": n = new String[]{"Modifica impostazioni", "Per luminosità e spegnimento schermo"}; break;
                case "vpn": n = new String[]{"VPN locale", "Per il tasto VPN. Passano da qui solo le richieste DNS, cifrate"}; break;
                default: n = new String[]{"Accesso alle notifiche", "Per reagire alle notifiche. Il testo non viene salvato"};
            }
            avviso(ha(p) ? "spunta" : "campana", n[0], n[1], v -> chiedi(p));
        }
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (dove.equals("permessi")) permessi(); else if (dove.equals("casa")) casa(); }

    // ---------------------------------------------------------------- diario e altro

    private void diario() {
        argomento = "";
        apri("diario", "Diario", "Cosa è successo da quando l'app è accesa");
        List<String> d = App.diario();
        if (d.isEmpty()) pagina.addView(scritta("Ancora niente.", 15, Stile.GRIGIO, false));
        for (String r : d) {
            TextView v = scritta(r, 13, Stile.TESTO, false);
            v.setPadding(dp(4), dp(5), dp(4), dp(5));
            pagina.addView(v);
        }
    }

    private void altro() {
        Foglio f = new Foglio(st, "Impostazioni");
        f.voce("campana", "Permessi", null, false, () -> { f.chiudi(); permessi(); });
        f.voce("fulmine", "Cerca aggiornamenti", null, false, () -> {
            f.chiudi();
            aggiornamento.controlla(false, (s, b) -> {
                if (s.equals("nuova")) { proposta = 0; proponi(b); }
                else Toast.makeText(this, s.equals("aggiornata") ? "Hai l'ultima versione" : "Controllo non riuscito", Toast.LENGTH_LONG).show();
            });
        });
        f.voce("testo", "Salva una copia", "Le tue automazioni in un file", false, () -> {
            f.chiudi();
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "Scorciatoie.json"), ESPORTA);
        });
        f.voce("apri", "Importa automazioni", "Da un file", false, () -> {
            f.chiudi();
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), APRI);
        });
        f.mostra();
    }

    /** La finestra in mezzo allo schermo: una volta per versione; dopo «Più tardi» resta la scheda in casa. */
    private void proponi(int build) {
        nuovaBuild = build;
        if (dove.equals("casa")) casa();
        if (proposta == build || isFinishing()) return;
        proposta = build;
        new Foglio(st, "Nuova versione 1.0." + build).alCentro()
                .testo("La scarico, la controllo e Android ti chiede di confermare. Le tue automazioni restano.")
                .pulsante("Aggiorna", true, 0, this::aggiorna)
                .pulsante("Più tardi", false, Stile.TESTO, null).mostra();
    }

    private void aggiorna() {
        Toast.makeText(this, "Scarico…", Toast.LENGTH_SHORT).show();
        aggiornamento.controlla(true, (s, b) -> {
            if (s.equals("permesso")) Toast.makeText(this, "Consenti l'installazione, poi riprova", Toast.LENGTH_LONG).show();
            if (s.equals("errore")) Toast.makeText(this, "Aggiornamento non riuscito", Toast.LENGTH_LONG).show();
        });
    }

    @Override protected void onActivityResult(int che, int esito, Intent dati) {
        if (esito != RESULT_OK || dati == null || dati.getData() == null) return;
        try {
            if (che == ESPORTA) {
                try (OutputStream out = getContentResolver().openOutputStream(dati.getData(), "wt")) {
                    out.write(Automazione.scriviTutte(App.tutte(this)).getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Copia salvata", Toast.LENGTH_SHORT).show();
            } else if (che == APRI) {
                byte[] b;
                try (InputStream in = getContentResolver().openInputStream(dati.getData())) { b = App.leggi(in, 1_000_000); }
                List<Automazione> nuove = Automazione.leggiTutte(new String(b, StandardCharsets.UTF_8));
                new Foglio(st, "Aggiungere " + nuove.size() + " automazioni?")
                        .testo("Arrivano spente: controllale e accendile.")
                        .pulsante("Aggiungi", true, 0, () -> {
                            for (Automazione a : nuove) { a.id = ""; a.attiva = false; App.salva(this, a); }
                            casa();
                        }).pulsante("Annulla", false, Stile.TESTO, null).mostra();
            }
        } catch (Exception e) { Toast.makeText(this, "File non valido", Toast.LENGTH_LONG).show(); }
    }

    // ---------------------------------------------------------------- pezzi grafici

    private int dp(int n) { return st.dp(n); }
    private LinearLayout colonna() { return st.colonna(); }
    private void spazio(int h) { pagina.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(h))); }
    private TextView scritta(String t, int grande, int colore, boolean forte) { return st.scritta(t, grande, colore, forte); }

    private LinearLayout riquadro(android.graphics.drawable.Drawable fondo) {
        LinearLayout c = colonna();
        c.setBackground(fondo);
        c.setPadding(dp(18), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        pagina.addView(c, p);
        return c;
    }

    private void avviso(String icona, String titolo, String sotto, View.OnClickListener tocco) {
        int k = Schede.colore(icona);
        LinearLayout c = riquadro(st.scheda(k, false));
        LinearLayout r = st.riga();
        r.addView(st.tondo(icona, Stile.colore(k), Stile.scuro(k), 46));
        LinearLayout t = colonna();
        t.setPadding(dp(14), 0, 0, 0);
        t.addView(scritta(titolo, 17, Stile.TESTO, true));
        t.addView(scritta(sotto, 13, Stile.GRIGIO, false));
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(r);
        c.setOnClickListener(tocco);
    }

    private void bottone(String t, boolean pieno, int colore, View.OnClickListener f) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        pagina.addView(st.pulsante(t, pieno, colore, f), p);
    }

    private void spiega(String titolo, String testo) {
        new Foglio(st, titolo).testo(testo).pulsante("Ho capito", true, 0, null).mostra();
    }
}
