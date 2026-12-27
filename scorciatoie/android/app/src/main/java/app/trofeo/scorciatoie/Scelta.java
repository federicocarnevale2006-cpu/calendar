package app.trofeo.scorciatoie;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** La schermata intera per scegliere una voce: categorie che si aprono, riquadri grandi a due colonne. */
final class Scelta {
    private static final Set<String> APERTE = new HashSet<>();   // le categorie lasciate aperte

    private final Stile st;
    private final int genere, tinta, fondo;
    private final Consumer<Catalogo.Tipo> scelto;
    private final Dialog d;
    private final LinearLayout corpo;
    private final ScrollView scorri;
    private String parola = "";

    static void apri(Activity a, Stile st, int genere, Consumer<Catalogo.Tipo> scelto) {
        new Scelta(a, st, genere, scelto).d.show();
    }

    private Scelta(Activity a, Stile st, int genere, Consumer<Catalogo.Tipo> scelto) {
        this.st = st;
        this.genere = genere;
        this.scelto = scelto;
        tinta = Stile.colore(genere == Catalogo.QUANDO ? Schede.ROSA : genere == Catalogo.SE ? Schede.MENTA : Schede.BLU);
        fondo = scurisci(tinta, 0.36f);
        d = new Dialog(a, R.style.Tema);
        LinearLayout tutto = st.colonna();
        tutto.setBackgroundColor(Stile.SFONDO);
        tutto.setPadding(st.dp(12), st.dp(8), st.dp(12), 0);      // se il sistema non passa i margini, restano questi
        tutto.setOnApplyWindowInsetsListener((v, in) -> {
            android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
            v.setPadding(i.left + st.dp(12), i.top + st.dp(8), i.right + st.dp(12), i.bottom);
            return WindowInsets.CONSUMED;
        });
        LinearLayout testa = st.riga();
        testa.setPadding(0, st.dp(4), 0, st.dp(12));
        ImageView indietro = st.tondo("indietro", Stile.VELO, Stile.TESTO, 44);
        indietro.setContentDescription("Indietro");
        indietro.setOnClickListener(v -> d.dismiss());
        testa.addView(indietro);
        TextView titolo = st.scritta(genere == Catalogo.QUANDO ? "Aggiungi evento" : genere == Catalogo.SE ? "Aggiungi condizione" : "Aggiungi azione", 22, Stile.TESTO, true);
        titolo.setPadding(st.dp(14), 0, 0, 0);
        testa.addView(titolo);
        tutto.addView(testa);
        EditText cerca = st.campo("Cerca (es. musica)", "", InputType.TYPE_CLASS_TEXT);
        cerca.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence x, int i, int c, int n) { }
            public void onTextChanged(CharSequence x, int i, int c, int n) { parola = x.toString().trim(); disegna(); scorri.scrollTo(0, 0); }
            public void afterTextChanged(Editable x) { }
        });
        tutto.addView(cerca);
        corpo = st.colonna();
        corpo.setPadding(0, st.dp(8), 0, st.dp(24));
        scorri = new ScrollView(a);
        scorri.addView(corpo);
        tutto.addView(scorri, new LinearLayout.LayoutParams(-1, 0, 1));
        d.setContentView(tutto);
        d.getWindow().setLayout(-1, -1);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        disegna();
    }

    private static int scurisci(int c, float quanto) {
        return Color.rgb((int) (Color.red(c) * quanto), (int) (Color.green(c) * quanto), (int) (Color.blue(c) * quanto));
    }

    private void disegna() {
        corpo.removeAllViews();
        if (!parola.isEmpty()) {
            List<Catalogo.Tipo> voci = Catalogo.cerca(genere, parola);
            if (voci.isEmpty()) corpo.addView(st.scritta("Niente trovato.", 15, Stile.GRIGIO, false));
            griglia(corpo, voci);
            return;
        }
        for (String g : Catalogo.CATEGORIE[genere]) {
            List<Catalogo.Tipo> voci = new ArrayList<>();
            for (Catalogo.Tipo t : Catalogo.TUTTI) if (t.genere == genere && t.gruppo.equals(g)) voci.add(t);
            if (!voci.isEmpty()) categoria(g, voci);
        }
    }

    private void categoria(String g, List<Catalogo.Tipo> voci) {
        String chiave = genere + g;
        LinearLayout r = st.riga();
        r.setMinimumHeight(st.dp(64));
        r.setPadding(st.dp(4), st.dp(8), st.dp(8), st.dp(8));
        r.setBackground(st.tocco(st.forma(0, 20), 20));
        r.addView(st.tondo("@" + g, scurisci(tinta, 0.24f), tinta, 46));
        TextView n = st.scritta(g, 17, Stile.TESTO, true);
        n.setPadding(st.dp(14), 0, st.dp(8), 0);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(st.scritta(String.valueOf(voci.size()), 13, Stile.GRIGIO, true));
        ImageView freccia = st.disegno(APERTE.contains(chiave) ? "su" : "giu", Stile.GRIGIO);
        LinearLayout.LayoutParams pf = new LinearLayout.LayoutParams(st.dp(20), st.dp(20));
        pf.leftMargin = st.dp(10);
        r.addView(freccia, pf);
        LinearLayout dentro = st.colonna();
        if (APERTE.contains(chiave)) griglia(dentro, voci);
        r.setOnClickListener(v -> {
            boolean apro = !APERTE.remove(chiave);
            if (apro) APERTE.add(chiave);
            dentro.removeAllViews();
            if (apro) griglia(dentro, voci);
            freccia.setImageResource(Stile.risorsa(apro ? "su" : "giu"));
        });
        corpo.addView(r);
        corpo.addView(dentro);
    }

    private void griglia(LinearLayout dove, List<Catalogo.Tipo> voci) {
        LinearLayout r = null;
        for (int i = 0; i < voci.size(); i++) {
            if (i % 2 == 0) {
                r = new LinearLayout(corpo.getContext());
                r.setBaselineAligned(false);
                dove.addView(r, new LinearLayout.LayoutParams(-1, -2));
            }
            r.addView(riquadro(voci.get(i)), posto());
        }
        if (voci.size() % 2 == 1) r.addView(new View(corpo.getContext()), posto());
    }

    private LinearLayout.LayoutParams posto() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.setMargins(st.dp(4), st.dp(4), st.dp(4), st.dp(4));
        return p;
    }

    private View riquadro(Catalogo.Tipo t) {
        LinearLayout q = st.riga();
        q.setGravity(Gravity.CENTER_VERTICAL);
        q.setMinimumHeight(st.dp(88));
        q.setPadding(st.dp(10), st.dp(10), st.dp(8), st.dp(10));
        q.setBackground(st.tocco(st.forma(fondo, 20), 20));
        q.addView(st.tondo("@" + t.id, 0x26FFFFFF, 0xFFFFFFFF, 40));
        TextView n = st.scritta(t.nome, 14, 0xFFFFFFFF, true);
        n.setPadding(st.dp(10), 0, 0, 0);
        q.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
        q.setOnClickListener(v -> { d.dismiss(); scelto.accept(t); });
        return q;
    }
}
