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
    private static final int IMMAGINE = 9, SCEGLI_FILE = 41, SCEGLI_CARTELLA = 42, SCEGLI_SCORCIATOIA = 43, SCEGLI_SUONERIA = 44;
    private Fatto sceltaImmagine;
    private long ultimoControllo, lasciata;
    private final android.os.Handler giroControllo = new android.os.Handler(android.os.Looper.getMainLooper());

    /** Finché l'app è davanti, in qualsiasi schermata: controlla ogni 5 minuti, e riprova presto se non c'era rete. */
    private final Runnable controlloPeriodico = new Runnable() {
        @Override public void run() {
            giroControllo.removeCallbacks(this);
            long attesa = ultimoControllo + 60_000L - System.currentTimeMillis();
            if (attesa > 0) { giroControllo.postDelayed(this, attesa); return; }
            ultimoControllo = System.currentTimeMillis();
            giroControllo.postDelayed(this, 5 * 60_000L);
            aggiornamento.controlla(false, (s, build) -> {
                if (s.equals("nuova")) proponi(build);
                else if (s.equals("errore") && davanti) { ultimoControllo = 0; giroControllo.removeCallbacks(this); giroControllo.postDelayed(this, 30_000L); }
            });
        }
    };
    private boolean davanti;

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

    @Override protected void onPause() {
        davanti = false;
        lasciata = System.currentTimeMillis();
        giroControllo.removeCallbacks(controlloPeriodico);
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (dove.equals("casa")) casa(); else if (dove.equals("permessi")) permessi();
        davanti = true;
        // tornando dopo un po' il popup si ripresenta, anche se prima avevi scelto «Più tardi»
        if (lasciata > 0 && System.currentTimeMillis() - lasciata > 60_000L) proposta = 0;
        lasciata = 0;
        if (nuovaBuild > 0) proponi(nuovaBuild);
        controlloPeriodico.run();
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
        android.app.NotificationChannel canale = getSystemService(android.app.NotificationManager.class).getNotificationChannel(App.CANALE_MOTORE);
        if (!schede.isEmpty() && canale != null && canale.getImportance() != android.app.NotificationManager.IMPORTANCE_NONE
                && !getSharedPreferences("app", MODE_PRIVATE).getBoolean("avviso_notifica", false))
            avviso("chiudi", "Via la notifica «attive»", "Tocca e spegni l'interruttore", v -> nascondiNotifica());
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
        sezione(a, a.quando, Catalogo.QUANDO, "Quando", "Nessun evento", Schede.ROSA);
        sezione(a, a.fai, Catalogo.FAI, "Fai", "Nessuna azione", Schede.BLU);
        sezione(a, a.se, Catalogo.SE, "Solo se", "Nessuna condizione", Schede.MENTA);
        spazio(12);
        bottone("Variabili", false, Stile.TESTO, v -> variabili());
        if (!a.id.isEmpty()) {
            spazio(14);
            bottone("Prova adesso", false, Stile.TESTO, v -> {
                if (!conserva(a)) return;
                Motore.avvia(this, new Intent(this, Motore.class).setAction(Motore.ESEGUI).putExtra("id", a.id));
            });
            bottone("Aggiungi un altro caso a questa scheda", false, Stile.TESTO, v -> {
                if (!conserva(a)) return;
                for (Schede.Scheda s : Schede.raggruppa(App.tutte(this)))
                    for (Automazione x : s.casi) if (x.id.equals(a.id)) { altroCaso(s); return; }
            });
            bottone("Metti un'icona sulla home", false, Stile.TESTO, v -> { if (conserva(a)) icona(a); });
            bottone("Metti un widget sulla home", false, Stile.TESTO, v -> { if (conserva(a)) widget(a); });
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

    /** Un blocco colorato: titolo, quanti sono, il tasto + e le righe. */
    private void sezione(Automazione a, List<Blocco> blocchi, int genere, String titolo, String vuoto, int colore) {
        int tinta = Stile.colore(colore);
        LinearLayout c = colonna();
        c.setBackground(st.forma(Stile.CARTA, 28));
        c.setClipToOutline(true);
        LinearLayout testa = st.riga();
        testa.setBackgroundColor((tinta & 0xFFFFFF) | 0x3D000000);
        testa.setPadding(dp(18), dp(12), dp(12), dp(12));
        testa.addView(scritta(titolo, 19, Stile.TESTO, true));
        TextView quanti = scritta(String.valueOf(blocchi.size()), 13, Stile.TESTO, true);
        quanti.setGravity(Gravity.CENTER);
        quanti.setMinWidth(dp(30));
        quanti.setPadding(dp(8), dp(2), dp(8), dp(2));
        quanti.setBackground(st.forma(0x2EFFFFFF, 14));
        LinearLayout.LayoutParams pq = new LinearLayout.LayoutParams(-2, -2);
        pq.leftMargin = dp(10);
        testa.addView(quanti, pq);
        testa.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        ImageView piu = st.tondo("piu", tinta, Stile.scuro(colore), 44);
        piu.setContentDescription("Aggiungi a " + titolo);
        View.OnClickListener aggiungi = v -> catalogo(genere, t -> nuovoBlocco(a, blocchi, genere, t));
        piu.setOnClickListener(aggiungi);
        testa.addView(piu);
        testa.setOnClickListener(aggiungi);
        c.addView(testa);
        if (blocchi.isEmpty()) {
            TextView t = scritta(vuoto, 14, Stile.GRIGIO, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(18), 0, dp(18));
            c.addView(t);
        }
        int[] rientri = genere == Catalogo.FAI ? Flusso.rientri(blocchi) : new int[blocchi.size()];
        for (int k = 0; k < blocchi.size(); k++) {
            Blocco b = blocchi.get(k);
            int posto = k;
            Catalogo.Tipo t = Catalogo.tipo(genere, b.tipo);
            if (k > 0) {
                View linea = new View(this);
                linea.setBackgroundColor(Stile.RIGA);
                c.addView(linea, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
            }
            LinearLayout r = st.riga();
            r.setMinimumHeight(dp(60));
            r.setPadding(dp(14) + dp(20) * Math.min(4, rientri[k]), dp(8), dp(8), dp(8));
            r.setBackground(st.tocco(st.forma(0, 0), 0));
            r.addView(st.tondo("@" + (t == null ? b.tipo : t.id), (tinta & 0xFFFFFF) | 0x33000000, tinta, 40));
            TextView f = scritta(Catalogo.frase(genere, b), 15, Stile.TESTO, true);
            f.setPadding(dp(14), 0, dp(6), 0);
            r.addView(f, new LinearLayout.LayoutParams(0, -2, 1));
            r.setOnClickListener(v -> menuBlocco(a, blocchi, genere, posto));
            c.addView(r);
        }
        if (genere == Catalogo.SE && blocchi.size() > 1) {
            TextView come = scritta(a.unaBasta ? "Basta che UNA sia vera · tocca per cambiare" : "Devono essere TUTTE vere · tocca per cambiare", 13, tinta, true);
            come.setGravity(Gravity.CENTER);
            come.setPadding(dp(12), dp(14), dp(12), dp(14));
            come.setOnClickListener(v -> { a.unaBasta = !a.unaBasta; modifica(a); });
            c.addView(come);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(12);
        pagina.addView(c, p);
    }

    private void nuovoBlocco(Automazione a, List<Blocco> blocchi, int genere, Catalogo.Tipo t) {
        Runnable aggiungi = () -> {
            Blocco b = t.nuovo();
            blocchi.add(b);
            // «Se» e «Ripeti» arrivano già chiusi: quello che ci va dentro si sposta con le frecce
            if (b.tipo.equals("SE")) blocchi.add(new Blocco("FINE_SE"));
            if (b.tipo.equals("RIPETI")) blocchi.add(new Blocco("FINE_RIPETI"));
            if (b.tipo.equals("PER_OGNI")) blocchi.add(new Blocco("FINE_PER"));
            modifica(a);
            impostazioni(t, b, 0, () -> modifica(a));
        };
        if (t.id.equals("WEB")) new Foglio(st, "Questa azione manda dati fuori")
                .testo("Quello che scrivi (indirizzo e testo) arriva al sito che scegli tu. Non metterci dati personali o password se non ti fidi del sito. Parte solo se la accendi tu.")
                .pulsante("Ho capito, aggiungi", true, 0, aggiungi).pulsante("Annulla", false, Stile.TESTO, null).mostra();
        else aggiungi.run();
    }

    /** Toccando una riga: modifica, sposta, copia, togli. */
    private void menuBlocco(Automazione a, List<Blocco> blocchi, int genere, int k) {
        Blocco b = blocchi.get(k);
        Catalogo.Tipo t = Catalogo.tipo(genere, b.tipo);
        Foglio f = new Foglio(st, Catalogo.frase(genere, b));
        if (t.campi.length > 0) f.voce("regola", "Modifica", null, false, () -> { f.chiudi(); impostazioni(t, b, 0, () -> modifica(a)); });
        if (genere == Catalogo.SE || b.tipo.equals("SE")) {
            String k2 = genere == Catalogo.SE ? "non" : "c_non";
            f.voce("chiudi", "Al contrario (NON)", null, "1".equals(b.s(k2)), () -> {
                f.chiudi();
                if (b.p.remove(k2) == null) b.p.put(k2, "1");
                modifica(a);
            });
        }
        if (genere == Catalogo.FAI && b.tipo.equals("SE")) f.voce("piu", "Aggiungi «Altrimenti»", null, false, () -> {
            f.chiudi();
            blocchi.add(k + 1, new Blocco("ALTRIMENTI"));
            modifica(a);
        });
        if (k > 0) f.voce("su", "Sposta su", null, false, () -> { f.chiudi(); java.util.Collections.swap(blocchi, k, k - 1); modifica(a); });
        if (k < blocchi.size() - 1) f.voce("giu", "Sposta giù", null, false, () -> { f.chiudi(); java.util.Collections.swap(blocchi, k, k + 1); modifica(a); });
        f.voce("testo", "Duplica", null, false, () -> {
            f.chiudi();
            Blocco copia = new Blocco(b.tipo);
            copia.p.putAll(b.p);
            blocchi.add(k + 1, copia);
            modifica(a);
        });
        f.voce("chiudi", "Togli", null, false, () -> { f.chiudi(); blocchi.remove(k); modifica(a); });
        f.mostra();
    }

    private interface Scelto { void tipo(Catalogo.Tipo t); }

    private void catalogo(int genere, Scelto s) { Scelta.apri(this, st, genere, s::tipo); }

    // ---------------------------------------------------------------- variabili

    private void variabili() {
        Foglio f = new Foglio(st, "Variabili");
        java.util.Map<String, String> m = Variabili.tutte(this);
        if (m.isEmpty()) f.testo("Una variabile è un valore con un nome (un numero, una parola) che le automazioni possono leggere e cambiare. Per scriverla in un testo usa {v:nome}.");
        for (java.util.Map.Entry<String, String> e : m.entrySet()) f.voce("testo", e.getKey(), e.getValue().isEmpty() ? "(vuota)" : e.getValue(), false, () -> {
            f.chiudi();
            Foglio g = new Foglio(st, e.getKey());
            g.voce("regola", "Cambia valore", e.getValue(), false, () -> { g.chiudi(); Foglio.scrivi(st, e.getKey(), e.getValue(), v -> scriviVariabile(e.getKey(), v)); });
            g.voce("chiudi", "Elimina", null, false, () -> { g.chiudi(); Variabili.togli(this, e.getKey()); variabili(); });
            g.mostra();
        });
        f.pulsante("Nuova variabile", true, 0, () -> Foglio.scrivi(st, "Nome della variabile", "", n -> {
            if (scriviVariabile(n, Variabili.leggi(this, n.trim()))) variabili();
        })).mostra();
    }

    private boolean scriviVariabile(String nome, String valore) {
        try { Variabili.scrivi(this, nome, valore); return true; }
        catch (Exception x) { Toast.makeText(this, x.getMessage(), Toast.LENGTH_LONG).show(); return false; }
    }

    private void scegliVariabile(Catalogo.Campo c, String attuale, boolean facoltativa, Fatto f) {
        List<String> nomi = new ArrayList<>(Variabili.tutte(this).keySet());
        nomi.add(0, "＋ Nuova variabile");
        if (facoltativa) nomi.add(1, "Nessuna");
        Foglio.scegli(st, c.nome, nomi.toArray(new String[0]), attuale, i -> {
            if (i == 0) Foglio.scrivi(st, "Nome della variabile", "", n -> {
                String nome = n.length() > 60 ? n.substring(0, 60) : n;
                if (!nome.isEmpty() && scriviVariabile(nome, Variabili.leggi(this, nome))) f.con(nome, null);
            });
            else f.con(facoltativa && i == 1 ? "" : nomi.get(i), null);
        });
    }

    private void posto(Catalogo.Campo c, String attuale, Fatto f) {
        Foglio g = new Foglio(st, c.nome);
        g.voce("apri", "Dove sono adesso", "Salva la posizione di questo momento", false, () -> {
            g.chiudi();
            if (!ha("posizione")) { chiedi("posizione"); return; }
            Toast.makeText(this, "Cerco la posizione…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                try {
                    String p = Posto.adesso(this);
                    runOnUiThread(() -> f.con(p, null));
                } catch (Exception x) { runOnUiThread(() -> Toast.makeText(this, x.getMessage(), Toast.LENGTH_LONG).show()); }
            }).start();
        });
        g.voce("testo", "Scrivo le coordinate", attuale.isEmpty() ? "Esempio: 45.4642, 9.1900" : attuale, false, () -> {
            g.chiudi();
            Foglio.scrivi(st, "Latitudine, longitudine", attuale, v -> {
                if (Regole.zona(v) == null) Toast.makeText(this, "Coordinate non valide", Toast.LENGTH_LONG).show();
                else f.con(v.replace(" ", ""), null);
            });
        });
        g.mostra();
    }

    private void widget(Automazione a) {
        boolean ha = false;
        for (Blocco b : a.quando) ha |= b.tipo.equals("WIDGET");
        if (!ha) { a.quando.add(new Blocco("WIDGET")); salva(a); }
        if (!Riquadro.aggiungi(this, a)) Toast.makeText(this, "La tua schermata home non lo permette", Toast.LENGTH_LONG).show();
        modifica(a);
    }

    private void intelligenza() {
        Foglio f = new Foglio(st, "Intelligenza artificiale")
                .testo("Serve una tua chiave. Resta cifrata sul telefono. Quando un'automazione chiede all'AI, la domanda va al servizio scelto.");
        for (String s : new String[]{Ai.CLAUDE, Ai.GEMINI}) {
            boolean c = Cassaforte.ha(this, s);
            f.voce("fulmine", s, c ? "Chiave salvata: tocca per cambiarla" : "Nessuna chiave", c, () -> {
                f.chiudi();
                android.widget.EditText e = st.campo("Incolla qui la chiave", "",
                        android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                Foglio g = new Foglio(st, "Chiave di " + s).testo(s.equals(Ai.GEMINI)
                        ? "Con la chiave gratuita Google usa quello che mandi per migliorare i suoi prodotti e può farlo leggere a persone. Non mandare cose private."
                        : "Le chiavi di Claude si pagano a consumo, a parte dall'abbonamento.");
                g.aggiungi(e).pulsante("Salva", true, 0, () -> {
                    try { Cassaforte.salva(this, s, e.getText().toString().trim()); }
                    catch (Exception x) { Toast.makeText(this, "Non sono riuscito a salvarla", Toast.LENGTH_LONG).show(); }
                });
                if (c) g.pulsante("Togli la chiave", false, Stile.ROSSO, () -> {
                    try { Cassaforte.salva(this, s, ""); } catch (Exception ignorato) { }
                });
                g.mostra();
            });
        }
        f.mostra();
    }

    private void posta() {
        android.content.SharedPreferences p = getSharedPreferences("posta", MODE_PRIVATE);
        boolean c = Cassaforte.ha(this, "posta");
        android.widget.EditText chi = st.campo("Il tuo indirizzo Gmail", p.getString("indirizzo", ""),
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        android.widget.EditText pw = st.campo(c ? "Password salvata (lascia vuoto per tenerla)" : "Password per app (16 lettere)", "",
                android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Foglio g = new Foglio(st, "Email automatica")
                .testo("Non la tua password di Google: una «password per app», che crei su myaccount.google.com/apppasswords (serve la verifica in due passaggi). "
                        + "Resta cifrata sul telefono e va solo a Gmail. La puoi revocare quando vuoi.")
                .aggiungi(chi).aggiungi(pw)
                .pulsante("Salva", true, 0, () -> {
                    try {
                        String indirizzo = Posta.indirizzo(chi.getText().toString());
                        String s = pw.getText().toString().replace(" ", "");
                        if (!s.isEmpty()) Cassaforte.salva(this, "posta", s);
                        p.edit().putString("indirizzo", indirizzo).apply();
                    } catch (Exception x) { Toast.makeText(this, "Indirizzo non valido: non ho salvato", Toast.LENGTH_LONG).show(); }
                });
        if (c) g.pulsante("Togli la password", false, Stile.ROSSO, () -> {
            try { Cassaforte.salva(this, "posta", ""); } catch (Exception ignorato) { }
        });
        g.mostra();
    }

    private void preparaTag(Fatto f) {
        android.nfc.NfcAdapter n = android.nfc.NfcAdapter.getDefaultAdapter(this);
        if (n == null || !n.isEnabled()) { Toast.makeText(this, n == null ? "Questo telefono non ha l'NFC" : "Accendi l'NFC e riprova", Toast.LENGTH_LONG).show(); return; }
        String codice = java.util.UUID.randomUUID().toString();
        Foglio g = new Foglio(st, "Avvicina il tag").testo("Tienilo dietro il telefono. Quello che c'è scritto sopra verrà sostituito.")
                .pulsante("Annulla", false, Stile.TESTO, null).allaChiusura(() -> n.disableReaderMode(this));
        g.mostra();
        n.enableReaderMode(this, tag -> {
            try {
                TagNfc.scrivi(tag, codice);
                runOnUiThread(() -> { g.chiudi(); f.con(codice, null); Toast.makeText(this, "Tag preparato", Toast.LENGTH_SHORT).show(); });
            } catch (Exception x) { runOnUiThread(() -> Toast.makeText(this, x.getMessage() == null ? "Riprova" : x.getMessage(), Toast.LENGTH_LONG).show()); }
        }, android.nfc.NfcAdapter.FLAG_READER_NFC_A | android.nfc.NfcAdapter.FLAG_READER_NFC_B | android.nfc.NfcAdapter.FLAG_READER_NFC_F
                | android.nfc.NfcAdapter.FLAG_READER_NFC_V, null);
    }

    private void collegamento(Catalogo.Tipo t, Blocco b, Catalogo.Campo c, Fatto f) {
        String codice = b.s(c.chiave).isEmpty() ? Catalogo.codice() : b.s(c.chiave);
        boolean web = t.id.equals("WEBHOOK");
        String testo = web ? "http://" + ServerLocale.mioIndirizzo() + ":" + ServerLocale.PORTA + "/" + codice + "?v=ciao"
                : "Azione: app.trofeo.scorciatoie.ESTERNO\nPacchetto: app.trofeo.scorciatoie\nExtra codice: " + codice + "\nExtra testo: (facoltativo)";
        new Foglio(st, "Il collegamento")
                .testo((web ? "Funziona solo dalla rete di casa. Chi sulla stessa rete vede questo indirizzo può far partire l'automazione: non darlo in giro.\n\n"
                        : "Chi ha questo codice può far partire l'automazione.\n\n") + testo)
                .pulsante("Copia", true, 0, () -> {
                    getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Scorciatoie", testo));
                    f.con(codice, null);
                })
                .pulsante("Crea un codice nuovo", false, Stile.ROSSO, () -> f.con(Catalogo.codice(), null))
                .pulsante("Chiudi", false, Stile.TESTO, () -> f.con(codice, null)).mostra();
    }

    private void icona(Automazione a) {
        android.content.pm.ShortcutManager m = getSystemService(android.content.pm.ShortcutManager.class);
        if (!m.isRequestPinShortcutSupported()) { Toast.makeText(this, "La tua schermata home non lo permette", Toast.LENGTH_LONG).show(); return; }
        boolean ha = false;
        for (Blocco b : a.quando) ha |= b.tipo.equals("ICONA");
        if (!ha) { a.quando.add(new Blocco("ICONA")); salva(a); }
        android.content.pm.ShortcutInfo info = new android.content.pm.ShortcutInfo.Builder(this, "a-" + a.id)
                .setShortLabel(a.nome.isEmpty() ? "Scorciatoia" : a.nome)
                .setIcon(android.graphics.drawable.Icon.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(new Intent(this, Scorciatoia.class).setAction(Intent.ACTION_VIEW).putExtra("id", a.id)).build();
        m.requestPinShortcut(info, null);
        modifica(a);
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
        if (n >= t.campi.length) { fine.run(); 
            if ("TRASCRIVI".equals(b.tipo)) proponiModello(Lingue.di(b.s("modello")));
            if ("TRADUCI".equals(b.tipo)) proponiModello(b.s("verso").startsWith("italiano") ? Lingue.IT_EN : Lingue.EN_IT);
            return;
        }
        Catalogo.Campo c = t.campi[n];
        if ("TRASCRIVI".equals(b.tipo) && c.come == Catalogo.Come.FILE && !"il file scelto".equals(b.s("da"))) { impostazioni(t, b, n + 1, fine); return; }
        Fatto avanti = (valore, nome) -> {
            b.p.put(c.chiave, valore);
            if (nome != null) b.p.put(c.chiave + "_nome", nome);
            fine.run();
            impostazioni(t, b, n + 1, fine);
        };
        switch (c.come) {
            case ZONA: posto(c, b.s(c.chiave), avanti); break;
            case IMMAGINE: {
                sceltaImmagine = avanti;
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), IMMAGINE);
                break;
            }
            case FILE: case CARTELLA: {
                sceltaImmagine = avanti;
                if (c.come == Catalogo.Come.FILE) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), SCEGLI_FILE);
                else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), SCEGLI_CARTELLA);
                break;
            }
            case SCORCIATOIA: scorciatoiaAltraApp(c, avanti); break;
            case SCENA: elencoScene(avanti); break;
            case PLUGIN: scegliPlugin(Plugin.CONFIGURA, avanti); break;
            case PLUGIN_CONDIZIONE: scegliPlugin(Plugin.CONFIGURA_CONDIZIONE, avanti); break;
            case PROGRAMMA: {
                Foglio g = new Foglio(st, c.nome);
                g.testo("s.leggi(\"nome\"), s.scrivi(\"nome\", valore), s.diario(testo), contesto. L'ultima riga è il risultato. Incolla solo codice che capisci: può fare tutto quello che fa l'app.");
                android.widget.EditText e = st.campo("", b.s(c.chiave), android.text.InputType.TYPE_CLASS_TEXT
                        | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                e.setSingleLine(false);
                e.setMinLines(8);
                e.setTypeface(android.graphics.Typeface.MONOSPACE);
                g.aggiungi(e).pulsante("Fatto", true, 0, () -> {
                    String codice = e.getText().toString();
                    avanti.con(codice.length() > 4000 ? codice.substring(0, 4000) : codice, null);
                }).mostra();
                break;
            }
            case SEGRETO: {
                String segreto = b.s(c.chiave).length() == 48 ? b.s(c.chiave) : Catalogo.codice() + Catalogo.codice();
                String comando = Internet.comando(segreto);
                new Foglio(st, "Comando da internet")
                        .testo("Passa dal Supabase del Calendario, che lo tiene al massimo 10 minuti. Chi ha questo comando può far partire l'automazione: non darlo in giro. "
                                + "Cambia «ciao» con il testo che vuoi. Arriva entro un minuto circa; a telefono fermo da tempo anche dopo 10.\n\n" + comando)
                        .pulsante("Copia", true, 0, () -> {
                            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Scorciatoie", comando));
                            avanti.con(segreto, null);
                        })
                        .pulsante("Crea un codice nuovo", false, Stile.ROSSO, () -> avanti.con(Catalogo.codice() + Catalogo.codice(), null))
                        .pulsante("Chiudi", false, Stile.TESTO, () -> avanti.con(segreto, null)).mostra();
                break;
            }
            case CELLA: {
                if (!ha("posizione")) { chiedi("posizione"); break; }
                String qui = Sentinelle.cella(this);
                if (qui.isEmpty()) { Toast.makeText(this, "Non vedo nessuna cella: accendi la posizione e riprova", Toast.LENGTH_LONG).show(); break; }
                Foglio.scegli(st, "Uso la cella a cui sei agganciato adesso?", new String[]{"Sì, questa"}, "", i -> avanti.con(qui, null));
                break;
            }
            case TASTIERA: {
                java.util.List<android.view.inputmethod.InputMethodInfo> l = getSystemService(android.view.inputmethod.InputMethodManager.class).getEnabledInputMethodList();
                String[] nomi = new String[l.size()];
                for (int i = 0; i < nomi.length; i++) nomi[i] = l.get(i).loadLabel(getPackageManager()).toString();
                Foglio.scegli(st, c.nome, nomi, "", i -> avanti.con(l.get(i).getId(), nomi[i]));
                break;
            }
            case SUONERIA: {
                sceltaImmagine = avanti;
                int tipo = "notifiche".equals(b.s("tipo")) ? android.media.RingtoneManager.TYPE_NOTIFICATION
                        : "sveglia".equals(b.s("tipo")) ? android.media.RingtoneManager.TYPE_ALARM : android.media.RingtoneManager.TYPE_RINGTONE;
                startActivityForResult(new Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, tipo)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false), SCEGLI_SUONERIA);
                break;
            }
            case TAG: preparaTag(avanti); break;
            case CODICE: collegamento(t, b, c, avanti); break;
            case CONDIZIONE:
                catalogo(Catalogo.SE, x -> {
                    Blocco cond = x.nuovo();
                    b.p.keySet().removeIf(k -> k.startsWith("c_"));
                    Runnable copia = () -> {
                        b.p.put("c_tipo", cond.tipo);
                        for (java.util.Map.Entry<String, String> e : cond.p.entrySet()) b.p.put("c_" + e.getKey(), e.getValue());
                        fine.run();
                    };
                    copia.run();
                    impostazioni(x, cond, 0, copia);
                });
                break;
            case VARIABILE: scegliVariabile(c, b.s(c.chiave), t.id.equals("WEB"), avanti); break;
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
                // «musica di un'app»: per saperlo serve l'accesso alle notifiche
                if (b.tipo.equals("S_MUSICA") && !b.s("app").isEmpty() || b.s("c_tipo").equals("S_MUSICA") && !b.s("c_app").isEmpty()) s.add("ascolto");
                Catalogo.Tipo dentro = Catalogo.tipo(Catalogo.SE, b.s("c_tipo"));
                if (dentro != null && !dentro.permesso.isEmpty()) s.add(dentro.permesso);
            }
        }
        return s;
    }

    private static String permessoFoto() {
        return android.os.Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE;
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
            case "fotocamera": return checkSelfPermission(Manifest.permission.CAMERA) == 0 && Settings.canDrawOverlays(this);
            case "microfono": return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == 0 && Settings.canDrawOverlays(this);
            case "shizuku": return Shz.permesso();
            case "contatti": return checkSelfPermission(Manifest.permission.READ_CONTACTS) == 0;
            case "sms_leggi": return checkSelfPermission(Manifest.permission.READ_SMS) == 0;
            case "foto": return checkSelfPermission(permessoFoto()) == 0;
            case "video": return checkSelfPermission(Manifest.permission.CAMERA) == 0 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == 0
                    && Settings.canDrawOverlays(this);
            case "chiamare": return checkSelfPermission(Manifest.permission.CALL_PHONE) == 0 && Settings.canDrawOverlays(this);
            case "posizione": return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == 0
                    && checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == 0;
            case "calendario": return checkSelfPermission(Manifest.permission.READ_CALENDAR) == 0;
            case "sms_ricevi": return checkSelfPermission(Manifest.permission.RECEIVE_SMS) == 0;
            case "sms_invia": return checkSelfPermission(Manifest.permission.SEND_SMS) == 0;
            case "telefono": return checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == 0;
            case "attivita": return checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == 0 && ha("posizione");
            case "registro": return checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) == 0;
            case "rete_tel": return checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == 0;
            case "admin": return getSystemService(android.app.admin.DevicePolicyManager.class).isAdminActive(new android.content.ComponentName(this, Guardia.class));
            case "assistente": return String.valueOf(Settings.Secure.getString(getContentResolver(), "assistant")).contains(getPackageName() + "/");
            case "accessibilita": {
                String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                return s != null && s.contains(getPackageName() + "/");
            }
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
                case "posizione":
                    // Android vuole due passaggi: prima «mentre usi l'app», poi «sempre»
                    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != 0)
                        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
                    else new Foglio(st, "Posizione sempre")
                            .testo("Perché funzioni ad app chiusa, nella prossima schermata scegli «Consenti sempre». La posizione resta sul telefono.")
                            .pulsante("Continua", true, 0, () -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 1))
                            .pulsante("Non ora", false, Stile.TESTO, null).mostra();
                    break;
                case "fotocamera": case "microfono": {
                    String permesso = p.equals("fotocamera") ? Manifest.permission.CAMERA : Manifest.permission.RECORD_AUDIO;
                    if (checkSelfPermission(permesso) != 0) requestPermissions(new String[]{permesso}, 1);
                    else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, mio));   // per il riquadro visibile
                    break;
                }
                case "shizuku":
                    if (Shz.acceso()) Shz.chiedi();
                    else new Foglio(st, "Serve Shizuku")
                            .testo("1. Installa l'app «Shizuku» dal Play Store.\n2. Aprila e scegli «Avvio tramite debug wireless», seguendo i suoi passi (serve il Wi-Fi, non il PC).\n3. Torna qui e tocca di nuovo il permesso.\n\nDopo ogni riavvio del telefono va riavviato. Dà poteri molto ampi: accendilo solo se ti serve.")
                            .pulsante("Ho capito", true, 0, () -> { }).mostra();
                    break;
                case "contatti": requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, 1); break;
                case "sms_leggi": requestPermissions(new String[]{Manifest.permission.READ_SMS}, 1); break;
                case "foto": requestPermissions(new String[]{permessoFoto()}, 1); break;
                case "video":
                    if (checkSelfPermission(Manifest.permission.CAMERA) != 0 || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != 0)
                        requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, 1);
                    else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, mio));
                    break;
                case "chiamare":
                    if (checkSelfPermission(Manifest.permission.CALL_PHONE) != 0) requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, 1);
                    else startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, mio));
                    break;
                case "calendario": requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 1); break;
                case "sms_ricevi": requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, 1); break;
                case "sms_invia": requestPermissions(new String[]{Manifest.permission.SEND_SMS}, 1); break;
                case "telefono": requestPermissions(new String[]{Manifest.permission.ANSWER_PHONE_CALLS}, 1); break;
                case "attivita":
                    if (checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != 0) requestPermissions(new String[]{Manifest.permission.ACTIVITY_RECOGNITION}, 1);
                    else chiedi("posizione");
                    break;
                case "registro": requestPermissions(new String[]{Manifest.permission.WRITE_CALL_LOG}, 1); break;
                case "rete_tel": requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1); break;
                case "admin": startActivity(new Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, new android.content.ComponentName(this, Guardia.class))
                        .putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Serve solo per sapere quando uno sblocco è sbagliato. Per disinstallare Scorciatoie dovrai prima toglierlo.")); break;
                case "assistente":
                    Toast.makeText(this, "Scegli Scorciatoie come app assistente", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)); break;
                case "accessibilita":
                    new Foglio(st, "Accessibilità")
                            .testo("Serve per sapere quale app hai davanti e, solo quando lo chiede una tua automazione, premere tasti, toccare o scrivere sullo schermo. Non salva e non manda niente.\n\nSe la voce è grigia: Impostazioni → App → Scorciatoie → i tre puntini → «Consenti impostazioni limitate», poi riprova. Alcune app della banca si lamentano quando c'è un servizio di accessibilità acceso.")
                            .pulsante("Apri le impostazioni", true, 0, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                            .pulsante("Non ora", false, Stile.TESTO, null).mostra();
                    break;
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
                case "accessibilita": n = new String[]{"Accessibilità", "Per app aperte, tasti di sistema e tocchi sullo schermo"}; break;
                case "posizione": n = new String[]{"Posizione, sempre", "Per i posti e il nome del Wi-Fi. Resta sul telefono"}; break;
                case "fotocamera": n = new String[]{"Fotocamera e riquadro", "Per le foto. Vedi sempre quando scatta"}; break;
                case "microfono": n = new String[]{"Microfono e riquadro", "Per registrare. Vedi sempre quando registra"}; break;
                case "shizuku": n = new String[]{"Shizuku", "Per comandi e interruttori. Deve essere acceso"}; break;
                case "contatti": n = new String[]{"Rubrica", "Per cercare un nome o un numero"}; break;
                case "sms_leggi": n = new String[]{"Leggere SMS", "Per sapere quando ne mandi uno"}; break;
                case "foto": n = new String[]{"Foto", "Per l'ultima foto e le foto nuove"}; break;
                case "video": n = new String[]{"Fotocamera, microfono e riquadro", "Per i video. Vedi sempre quando filma"}; break;
                case "chiamare": n = new String[]{"Chiamare", "Per le chiamate che partono da sole"}; break;
                case "calendario": n = new String[]{"Calendario", "Per reagire ai tuoi impegni"}; break;
                case "sms_ricevi": n = new String[]{"Ricevere SMS", "Per reagire agli SMS"}; break;
                case "sms_invia": n = new String[]{"Inviare SMS", "Per mandare gli SMS delle tue automazioni"}; break;
                case "telefono": n = new String[]{"Rispondere alle chiamate", "Per rispondere o chiudere"}; break;
                case "attivita": n = new String[]{"Passi e posizione", "Per capire se cammini o sei in auto. Resta sul telefono"}; break;
                case "registro": n = new String[]{"Registro chiamate", "Per cancellare le voci, sempre con conferma"}; break;
                case "rete_tel": n = new String[]{"Stato del telefono", "Per sapere se sei in 4G o 5G"}; break;
                case "admin": n = new String[]{"Amministratore (solo sblocchi)", "Per sapere quando uno sblocco è sbagliato"}; break;
                case "assistente": n = new String[]{"App assistente", "Scegli Scorciatoie come assistente"}; break;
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

    /** Android obbliga a mostrarla a chi lavora in sottofondo, ma chi vuole la può spegnere dal canale: l'app continua. */
    private void nascondiNotifica() {
        getSharedPreferences("app", MODE_PRIVATE).edit().putBoolean("avviso_notifica", true).apply();
        try {
            startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()).putExtra(Settings.EXTRA_CHANNEL_ID, App.CANALE_MOTORE));
        } catch (android.content.ActivityNotFoundException e) { Toast.makeText(this, "Apri le notifiche di Scorciatoie dalle impostazioni", Toast.LENGTH_LONG).show(); }
    }

    private void altro() {
        Foglio f = new Foglio(st, "Impostazioni");
        f.voce("campana", "Permessi", null, false, () -> { f.chiudi(); permessi(); });
        f.voce("chiudi", "Nascondi la notifica «attive»", "Spegni l'interruttore nella schermata che si apre", false, () -> { f.chiudi(); nascondiNotifica(); });
        f.voce("fulmine", "Cerca aggiornamenti", null, false, () -> {
            f.chiudi();
            aggiornamento.controlla(false, (s, b) -> {
                if (s.equals("nuova")) { proposta = 0; proponi(b); }
                else Toast.makeText(this, s.equals("aggiornata") ? "Hai l'ultima versione" : "Controllo non riuscito", Toast.LENGTH_LONG).show();
            });
        });
        f.voce("fulmine", "Intelligenza artificiale", null, false, () -> { f.chiudi(); intelligenza(); });
        f.voce("testo", "Email automatica", "Gmail con password per app", false, () -> { f.chiudi(); posta(); });
        f.voce("testo", "Variabili", null, false, () -> { f.chiudi(); variabili(); });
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
        boolean primaVolta = nuovaBuild != build;
        nuovaBuild = build;
        if (primaVolta && dove.equals("casa")) casa();
        if (proposta == build || isFinishing() || isDestroyed() || !davanti) return;
        proposta = build;
        new Foglio(st, "Nuova versione 1.0." + build).alCentro()
                .testo("La scarico, la controllo e Android ti chiede di confermare. Le tue automazioni restano."
                        + (dove.equals("modifica") ? " Prima salva quella che stai modificando." : ""))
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
        if (che == SCEGLI_PLUGIN && esito == RESULT_OK && dati != null) { pluginConfigurato(dati); return; }
        if (che == SCEGLI_SCORCIATOIA && esito == RESULT_OK && dati != null) { scorciatoiaScelta(dati); return; }
        if (che == SCEGLI_SUONERIA && esito == RESULT_OK && dati != null) {
            android.net.Uri u = dati.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (u == null || sceltaImmagine == null) return;
            android.media.Ringtone suono = android.media.RingtoneManager.getRingtone(this, u);
            sceltaImmagine.con(u.toString(), suono == null ? "suono scelto" : suono.getTitle(this));
            return;
        }
        if (esito != RESULT_OK || dati == null || dati.getData() == null) return;
        try {
            if (che == IMMAGINE) {
                getContentResolver().takePersistableUriPermission(dati.getData(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (sceltaImmagine != null) sceltaImmagine.con(dati.getData().toString(), null);
            } else if (che == SCEGLI_FILE || che == SCEGLI_CARTELLA) {
                Uri u = dati.getData();
                // scrivere serve alle cartelle e a «sposta»; per un file solo se Android lo concede
                int dati_ = dati.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                getContentResolver().takePersistableUriPermission(u, dati_ == 0 ? Intent.FLAG_GRANT_READ_URI_PERMISSION : dati_);
                if (sceltaImmagine != null) sceltaImmagine.con(u.toString(), nomeDocumento(u, che == SCEGLI_CARTELLA));
            } else if (che == ESPORTA) {
                try (OutputStream out = getContentResolver().openOutputStream(dati.getData(), "wt")) {
                    List<Automazione> copie = Automazione.leggiTutte(Automazione.scriviTutte(App.tutte(this)));
                    for (Automazione a : copie) for (Blocco k : a.fai) if (k.tipo.equals("HOTSPOT_SHIZUKU")) k.p.remove("password");
                    for (Automazione a : copie) for (Blocco k : a.fai) if (k.tipo.startsWith("PLUGIN")) k.p.remove("plugin");
                    // il segreto dei comandi da internet non esce dal telefono
                    for (Automazione a : copie) for (Blocco k : a.quando) if (k.tipo.equals("COMANDO_INTERNET")) k.p.remove("codice");
                    out.write(Automazione.scriviTutte(copie).getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Copia salvata", Toast.LENGTH_SHORT).show();
            } else if (che == APRI) {
                byte[] b;
                try (InputStream in = getContentResolver().openInputStream(dati.getData())) { b = App.leggi(in, 1_000_000); }
                List<Automazione> nuove = Automazione.leggiTutte(new String(b, StandardCharsets.UTF_8));
                new Foglio(st, "Aggiungere " + nuove.size() + " automazioni?")
                        .testo("Arrivano spente: controllale e accendile." + (nuove.stream().anyMatch(x -> x.quando.stream().anyMatch(y -> y.tipo.equals("WEBHOOK") || y.tipo.equals("INTENT_RICEVUTO") || y.tipo.equals("COMANDO_INTERNET"))) || nuove.stream().anyMatch(x -> x.fai.stream().anyMatch(y -> y.tipo.equals("WEB") || y.tipo.equals("SMS_INVIA") || y.tipo.equals("WHATSAPP") || y.tipo.equals("CHIAMA_SUBITO") || y.tipo.equals("NOTIFICA_RISPONDI") || y.tipo.equals("VIDEO") || y.tipo.equals("METEO") || y.tipo.equals("INTENT_INVIA") || y.tipo.equals("SHELL") || y.tipo.equals("INTERRUTTORE_SHIZUKU") || y.tipo.equals("CHIUDI_APP") || y.tipo.equals("OCR_LEGGI") || y.tipo.equals("JAVASCRIPT") || y.tipo.equals("AI_CHIEDI") || y.tipo.equals("EMAIL_INVIA") || y.tipo.equals("JAVA") || y.tipo.startsWith("PLUGIN") || y.tipo.equals("RISPOSTA_WEB") || y.tipo.startsWith("CANCELLA_") || y.tipo.equals("SMS_DATI_INVIA") || y.tipo.equals("CONTATTA") || y.tipo.equals("RUMORE") || y.tipo.equals("TASTIERA_SCEGLI") || y.tipo.equals("ASSISTENTE_SCEGLI") || y.tipo.equals("LEGGI_SCHERMATA") || y.tipo.equals("COLORE_PUNTO") || y.tipo.equals("CERCA_IMMAGINE") || y.tipo.equals("IMPOSTAZIONE") || y.tipo.equals("MODO_AUTO") || y.tipo.equals("BLOCCA_TOCCHI") || y.tipo.equals("APP_ATTIVA") || y.tipo.equals("RIAVVIA") || y.tipo.equals("UDP") || y.tipo.equals("PING") || y.tipo.equals("FILE_SPOSTA") || y.tipo.equals("FILE_NUOVO_METTI") || y.tipo.equals("HOTSPOT_SHIZUKU") || y.tipo.equals("SCHERMO_LEGGI") || y.tipo.equals("NOTIFICHE_ELENCO") || y.tipo.equals("FOTO") || y.tipo.equals("REGISTRA") || y.tipo.startsWith("TOCCA") || y.tipo.equals("SCRIVI_CAMPO")))
                                ? "\n\nAttenzione: alcune mandano dati o SMS, toccano lo schermo, scattano o registrano da sole. Controllale bene prima di accenderle." : ""))
                        .pulsante("Aggiungi", true, 0, () -> {
                            for (Automazione a : nuove) { a.id = ""; a.attiva = false;
                                // i collegamenti segreti arrivati da fuori li conosce anche chi ha fatto il file: se ne creano di nuovi
                                for (Blocco k : a.quando) if (k.tipo.equals("WEBHOOK") || k.tipo.equals("INTENT_RICEVUTO")) k.p.put("codice", Catalogo.codice());
                                for (Blocco k : a.quando) if (k.tipo.equals("COMANDO_INTERNET")) k.p.put("codice", Catalogo.codice() + Catalogo.codice());
                                for (Blocco k : a.fai) if (k.tipo.equals("SCORCIATOIA_APRI")) k.p.remove("scorciatoia");
                                    else if (k.tipo.equals("JAVA")) k.p.remove("codice");
                                    else if (k.tipo.startsWith("PLUGIN")) k.p.remove("plugin");
                                App.salva(this, a); }
                            casa();
                        }).pulsante("Annulla", false, Stile.TESTO, null).mostra();
            }
        } catch (Exception e) { Toast.makeText(this, "File non valido", Toast.LENGTH_LONG).show(); }
    }

    private void proponiModello(Lingue.Modello... m) {
        if (Lingue.presenti(this, m)) return;
        long tutti = 0;
        for (Lingue.Modello x : m) tutti += x.grandezza;
        String mega = (tutti + 500_000) / 1_000_000 + " MB";
        Foglio.scegli(st, "Serve il file della lingua (" + mega + ", una volta sola)",
                new String[]{"Scarica adesso", "Più tardi"}, "", i -> {
            if (i != 0) return;
            Toast.makeText(this, "Scarico " + mega + ": ti avviso quando è pronto", Toast.LENGTH_LONG).show();
            android.content.Context app = getApplicationContext();
            new Thread(() -> {
                String esito;
                try { for (Lingue.Modello x : m) if (!Lingue.presente(app, x)) Lingue.scarica(app, x); esito = "File della lingua pronto"; }
                catch (Exception e) { esito = "Scaricamento non riuscito: " + e.getMessage(); }
                String testo = esito;
                App.nota(testo);
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> Toast.makeText(app, testo, Toast.LENGTH_LONG).show());
            }).start();
        });
    }

    private static final int SCEGLI_PLUGIN = 45;
    private Fatto sceltaPlugin;
    private String pluginScelto;

    private void scegliPlugin(String azione, Fatto f) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(azione), 0);
        l.removeIf(x -> !x.activityInfo.exported);
        if (l.isEmpty()) { Toast.makeText(this, "Non hai plugin di Tasker installati per questa cosa", Toast.LENGTH_LONG).show(); return; }
        String[] nomi = new String[l.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = l.get(i).loadLabel(pm).toString();
        Foglio.scegli(st, "Plugin", nomi, "", i -> {
            sceltaPlugin = f;
            pluginScelto = l.get(i).activityInfo.packageName;
            try {
                startActivityForResult(new Intent(azione).setClassName(pluginScelto, l.get(i).activityInfo.name), SCEGLI_PLUGIN);
            } catch (RuntimeException x) { Toast.makeText(this, "Non riesco ad aprire il plugin", Toast.LENGTH_LONG).show(); }
        });
    }

    private void pluginConfigurato(Intent dati) {
        try {
            android.os.Bundle pacco = dati.getBundleExtra(Plugin.PACCO);
            if (pacco == null || sceltaPlugin == null) return;
            String frase = dati.getStringExtra(Plugin.FRASE);
            sceltaPlugin.con(Plugin.salva(pluginScelto, pacco), frase == null || frase.isEmpty() ? "plugin configurato" : frase.length() > 60 ? frase.substring(0, 60) : frase);
        } catch (RuntimeException x) { Toast.makeText(this, "Questo plugin usa dati che non so salvare", Toast.LENGTH_LONG).show(); }
    }

    // ---------------------------------------------------------------- schermate disegnate

    private void elencoScene(Fatto f) {
        Foglio g = new Foglio(st, "Le tue schermate");
        for (Scene.Una u : Scene.tutte(this)) {
            g.voce(null, u.nome, u.pezzi.size() + " pezzi", false, () -> {
                g.chiudi();
                new Foglio(st, u.nome)
                        .pulsante("Usa questa", true, 0, () -> f.con(u.id, u.nome))
                        .pulsante("Modifica", false, Stile.TESTO, () -> disegna(u, f))
                        .pulsante("Elimina", false, Stile.TESTO, () -> {
                            List<Scene.Una> l = Scene.tutte(this);
                            l.removeIf(x -> x.id.equals(u.id));
                            Scene.salva(this, l);
                            elencoScene(f);
                        }).mostra();
            });
        }
        g.pulsante("Nuova schermata", true, 0, () -> Foglio.scrivi(st, "Nome della schermata", "", nome -> {
            Scene.Una u = new Scene.Una();
            u.nome = nome.isEmpty() ? "Schermata" : nome.length() > 40 ? nome.substring(0, 40) : nome;
            salvaScena(u);
            disegna(u, f);
        })).mostra();
    }

    private void salvaScena(Scene.Una u) {
        List<Scene.Una> l = Scene.tutte(this);
        int i = 0;
        while (i < l.size() && !l.get(i).id.equals(u.id)) i++;
        if (i < l.size()) l.set(i, u); else l.add(u);
        Scene.salva(this, l);
    }

    /** L'editor: i pezzi uno sotto l'altro, nell'ordine in cui si vedranno. */
    private void disegna(Scene.Una u, Fatto f) {
        Foglio g = new Foglio(st, u.nome);
        for (int i = 0; i < u.pezzi.size(); i++) {
            Blocco b = u.pezzi.get(i);
            int k = i;
            String tipo = b.tipo;
            for (int j = 0; j < Scene.TIPI.length; j++) if (Scene.TIPI[j].equals(b.tipo)) tipo = Scene.NOMI[j];
            g.voce(null, b.s("testo"), tipo, false, () -> {
                g.chiudi();
                Foglio m = new Foglio(st, b.s("testo"));
                m.pulsante("Modifica", true, 0, () -> pezzo(b, () -> { salvaScena(u); disegna(u, f); }));
                if (k > 0) m.pulsante("Sposta su", false, Stile.TESTO, () -> { u.pezzi.remove(k); u.pezzi.add(k - 1, b); salvaScena(u); disegna(u, f); });
                m.pulsante("Togli", false, Stile.TESTO, () -> { u.pezzi.remove(k); salvaScena(u); disegna(u, f); }).mostra();
            });
        }
        g.pulsante("Aggiungi un pezzo", false, Stile.TESTO, () -> Foglio.scegli(st, "Che pezzo?", Scene.NOMI, "", i -> {
            if (u.pezzi.size() >= 30) { Toast.makeText(this, "Al massimo 30 pezzi", Toast.LENGTH_SHORT).show(); disegna(u, f); return; }
            Blocco b = new Blocco(Scene.TIPI[i]);
            pezzo(b, () -> { u.pezzi.add(b); salvaScena(u); disegna(u, f); });
        }));
        g.pulsante("Fatto, usa questa", true, 0, () -> f.con(u.id, u.nome)).mostra();
    }

    private void pezzo(Blocco b, Runnable poi) {
        Foglio.scrivi(st, b.tipo.equals("campo") ? "Suggerimento nella casella" : "Scritta", b.s("testo"), t -> {
            b.p.put("testo", t.length() > 200 ? t.substring(0, 200) : t);
            if (b.tipo.equals("pulsante")) {
                List<Automazione> l = App.tutte(this);
                String[] nomi = new String[l.size()];
                for (int i = 0; i < nomi.length; i++) nomi[i] = l.get(i).nome;
                if (nomi.length == 0) { Toast.makeText(this, "Prima salva un'automazione da far partire", Toast.LENGTH_LONG).show(); return; }
                Foglio.scegli(st, "Cosa fa partire", nomi, b.s("azione_nome"), i -> {
                    b.p.put("azione", l.get(i).id);
                    b.p.put("azione_nome", l.get(i).nome);
                    Foglio.scegli(st, "Dopo il tocco la schermata", new String[]{"si chiude", "resta aperta"}, "", j -> {
                        b.p.put("chiudi", j == 0 ? "sì" : "no");
                        poi.run();
                    });
                });
            } else if (b.tipo.equals("campo") || b.tipo.equals("interruttore") || b.tipo.equals("cursore")) {
                Foglio.scrivi(st, "Salva nella variabile", b.s("var"), v -> {
                    if (v.isEmpty()) { Toast.makeText(this, "Serve il nome della variabile", Toast.LENGTH_SHORT).show(); return; }
                    b.p.put("var", v.length() > 60 ? v.substring(0, 60) : v);
                    poi.run();
                });
            } else poi.run();
        });
    }

    private void scorciatoiaAltraApp(Catalogo.Campo c, Fatto f) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_CREATE_SHORTCUT), 0);
        l.removeIf(x -> x.activityInfo.packageName.equals(getPackageName()) || !x.activityInfo.exported);
        if (l.isEmpty()) { Toast.makeText(this, "Nessuna app offre scorciatoie", Toast.LENGTH_LONG).show(); return; }
        String[] nomi = new String[l.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = l.get(i).loadLabel(pm).toString();
        Foglio.scegli(st, c.nome, nomi, "", i -> {
            sceltaImmagine = f;
            try {
                startActivityForResult(new Intent(Intent.ACTION_CREATE_SHORTCUT)
                        .setClassName(l.get(i).activityInfo.packageName, l.get(i).activityInfo.name), SCEGLI_SCORCIATOIA);
            } catch (RuntimeException x) { Toast.makeText(this, "Quell'app non me la lascia creare", Toast.LENGTH_LONG).show(); }
        });
    }

    @SuppressWarnings("deprecation")
    private void scorciatoiaScelta(Intent dati) {
        Intent vera = dati.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT);
        if (vera == null || sceltaImmagine == null) { Toast.makeText(this, "Quell'app usa un tipo di scorciatoia che non posso salvare", Toast.LENGTH_LONG).show(); return; }
        String nome = dati.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);
        sceltaImmagine.con(vera.toUri(Intent.URI_INTENT_SCHEME), nome == null ? "scorciatoia" : nome);
    }

    private String nomeDocumento(Uri u, boolean cartella) {
        Uri d = cartella ? android.provider.DocumentsContract.buildDocumentUriUsingTree(u, android.provider.DocumentsContract.getTreeDocumentId(u)) : u;
        try (android.database.Cursor q = getContentResolver().query(d, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) return q.getString(0);
        }
        return cartella ? "cartella" : "file";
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
