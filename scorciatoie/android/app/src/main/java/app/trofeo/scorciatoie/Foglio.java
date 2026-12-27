package app.trofeo.scorciatoie;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Il pannello che sale dal basso: prende il posto di tutte le finestrelle di Android. */
final class Foglio {
    private final Stile s;
    private final Dialog d;
    private final LinearLayout tutto, testa, corpo, piede;
    private final ScrollView scorri;

    Foglio(Stile s, String titolo) {
        this.s = s;
        d = new Dialog(s.c, android.R.style.Theme_Material_Dialog_NoActionBar);
        tutto = s.colonna();
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(Stile.FOGLIO);
        float r = s.dp(32);
        fondo.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        tutto.setBackground(fondo);
        tutto.setPadding(s.dp(16), s.dp(10), s.dp(16), s.dp(16));
        View maniglia = new View(s.c);
        maniglia.setBackground(s.forma(0x40FFFFFF, 2));
        LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(s.dp(36), s.dp(4));
        m.gravity = Gravity.CENTER_HORIZONTAL;
        tutto.addView(maniglia, m);
        TextView t = s.scritta(titolo, 21, Stile.TESTO, true);
        t.setPadding(s.dp(6), s.dp(16), s.dp(6), s.dp(14));
        tutto.addView(t);
        testa = s.colonna();
        tutto.addView(testa);
        scorri = new ScrollView(s.c) {
            @Override protected void onMeasure(int w, int h) {
                int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.62f);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST));
            }
        };
        corpo = s.colonna();
        scorri.addView(corpo);
        tutto.addView(scorri, new LinearLayout.LayoutParams(-1, -2));
        piede = s.colonna();
        tutto.addView(piede);
        d.setContentView(tutto);
    }

    private boolean centro;

    /** Finestra in mezzo allo schermo, come l'avviso di aggiornamento delle altre app. */
    Foglio alCentro() { centro = true; return this; }

    /** Chiamata quando il pannello si chiude in qualsiasi modo (dopo l'eventuale scelta). */
    Foglio allaChiusura(Runnable r) { d.setOnDismissListener(x -> new android.os.Handler(android.os.Looper.getMainLooper()).post(r)); return this; }

    Foglio testo(String t) {
        TextView v = s.scritta(t, 15, Stile.GRIGIO, false);
        v.setPadding(s.dp(6), 0, s.dp(6), s.dp(12));
        v.setLineSpacing(s.dp(3), 1);
        corpo.addView(v);
        return this;
    }

    Foglio aggiungi(View v) { corpo.addView(v); return this; }

    void svuota() { corpo.removeAllViews(); scorri.scrollTo(0, 0); }

    /** Una riga da toccare: disegno (facoltativo), titolo, spiegazione. */
    void voce(String icona, String titolo, String sotto, boolean scelta, Runnable f) {
        LinearLayout r = s.riga();
        r.setMinimumHeight(s.dp(56));
        r.setPadding(s.dp(10), s.dp(8), s.dp(10), s.dp(8));
        r.setBackground(s.tocco(s.forma(scelta ? Stile.VELO : 0, 20), 20));
        if (icona != null) {
            int k = Schede.colore(icona);
            r.addView(s.tondo(icona, Stile.colore(k), Stile.scuro(k), 40));
        }
        LinearLayout c = s.colonna();
        c.setPadding(icona != null ? s.dp(14) : s.dp(6), 0, s.dp(8), 0);
        c.addView(s.scritta(titolo, 16, Stile.TESTO, true));
        if (sotto != null) c.addView(s.scritta(sotto, 13, Stile.GRIGIO, false));
        r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        if (scelta) r.addView(s.disegno("spunta", Stile.TESTO), new LinearLayout.LayoutParams(s.dp(22), s.dp(22)));
        r.setOnClickListener(v -> f.run());
        corpo.addView(r);
    }

    /** Casella di ricerca fissa sopra l'elenco. */
    EditText ricerca(String suggerimento, Consumer<String> f) {
        EditText e = s.campo(suggerimento, "", InputType.TYPE_CLASS_TEXT);
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence x, int i, int c, int n) { }
            public void onTextChanged(CharSequence x, int i, int c, int n) { f.accept(x.toString()); }
            public void afterTextChanged(Editable x) { }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = s.dp(10);
        testa.addView(e, p);
        return e;
    }

    Foglio pulsante(String t, boolean pieno, int colore, Runnable f) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = s.dp(10);
        piede.addView(s.pulsante(t, pieno, colore, v -> { d.dismiss(); if (f != null) f.run(); }), p);
        return this;
    }

    void chiudi() { d.dismiss(); }

    void mostra() {
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        if (centro) {
            w.setGravity(Gravity.CENTER);
            w.setLayout(Math.min(s.dp(360), s.c.getResources().getDisplayMetrics().widthPixels - s.dp(32)), -2);
            tutto.setBackground(s.forma(Stile.FOGLIO, 32));
            tutto.getChildAt(0).setVisibility(View.GONE);
        } else {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(-1, -2);
        }
        w.setDimAmount(0.65f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        d.show();
    }

    // ---------------------------------------------------------------- domande pronte

    static void scegli(Stile s, String titolo, String[] voci, String attuale, IntConsumer f) {
        Foglio g = new Foglio(s, titolo);
        Consumer<String> riempi = cerca -> {
            g.svuota();
            String q = cerca.trim().toLowerCase(Locale.ITALY);
            for (int i = 0; i < voci.length; i++) {
                if (!voci[i].toLowerCase(Locale.ITALY).contains(q)) continue;
                int k = i;
                g.voce(null, voci[i], null, voci[i].equals(attuale), () -> { g.chiudi(); f.accept(k); });
            }
        };
        if (voci.length > 12) g.ricerca("Cerca", riempi);
        riempi.accept("");
        g.mostra();
    }

    static void scrivi(Stile s, String titolo, String valore, Consumer<String> f) {
        Foglio g = new Foglio(s, titolo);
        EditText e = s.campo("", valore, InputType.TYPE_CLASS_TEXT);
        g.aggiungi(e).pulsante("Fatto", true, 0, () -> f.accept(e.getText().toString().trim())).mostra();
        e.requestFocus();
    }

    /** Un numero con i tasti meno e più; si può anche scrivere. */
    static void numero(Stile s, String titolo, String valore, int min, int max, int iniziale, IntConsumer f) {
        Foglio g = new Foglio(s, titolo);
        EditText e = s.campo("", valore, InputType.TYPE_CLASS_NUMBER);
        e.setGravity(Gravity.CENTER);
        e.setTextSize(34);
        e.setTypeface(s.font(true));
        int passo = max - min > 50 ? 5 : 1;
        LinearLayout r = s.riga();
        for (int verso : new int[]{-1, 0, 1}) {
            if (verso == 0) { r.addView(e, new LinearLayout.LayoutParams(0, -2, 1)); continue; }
            TextView b = s.pulsante(verso < 0 ? "−" : "+", false, Stile.TESTO, v ->
                    e.setText(String.valueOf(Math.max(min, Math.min(max, leggi(e, iniziale) + verso * passo)))));
            b.setTextSize(26);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s.dp(64), s.dp(64));
            p.setMargins(s.dp(6), 0, s.dp(6), 0);
            r.addView(b, p);
        }
        g.aggiungi(r).pulsante("Fatto", true, 0, () -> f.accept(Math.max(min, Math.min(max, leggi(e, iniziale))))).mostra();
    }

    private static int leggi(EditText e, int se) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException x) { return se; }
    }

    static void orario(Stile s, String titolo, int minuti, Consumer<String> f) {
        Foglio g = new Foglio(s, titolo);
        int[] ora = {minuti / 60, minuti % 60};
        TextView grande = s.scritta("", 46, Stile.TESTO, true);
        grande.setGravity(Gravity.CENTER);
        Runnable aggiorna = () -> grande.setText(String.format(Locale.ROOT, "%02d:%02d", ora[0], ora[1]));
        aggiorna.run();
        g.testa.addView(grande);
        g.griglia("Ore", 24, 1, ora, 0, aggiorna);
        g.griglia("Minuti", 12, 5, ora, 1, aggiorna);
        LinearLayout r = s.riga();
        for (int verso : new int[]{-1, 1}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(s.dp(4), s.dp(8), s.dp(4), 0);
            r.addView(s.pulsante(verso < 0 ? "−1 minuto" : "+1 minuto", false, Stile.TESTO, v -> {
                ora[1] = (ora[1] + verso + 60) % 60;
                aggiorna.run();
            }), p);
        }
        g.aggiungi(r).pulsante("Fatto", true, 0, () -> f.accept(grande.getText().toString())).mostra();
    }

    private void griglia(String nome, int quanti, int passo, int[] ora, int quale, Runnable cambiato) {
        TextView t = s.scritta(nome, 13, Stile.GRIGIO, true);
        t.setPadding(s.dp(6), s.dp(10), 0, s.dp(4));
        corpo.addView(t);
        GridLayout gr = new GridLayout(s.c);
        gr.setColumnCount(6);
        TextView[] tasti = new TextView[quanti];
        Runnable colora = () -> {
            for (int i = 0; i < quanti; i++) {
                boolean si = ora[quale] == i * passo;
                tasti[i].setTextColor(si ? Stile.SFONDO : Stile.TESTO);
                tasti[i].setBackground(s.forma(si ? Stile.TESTO : Stile.VELO, 16));
            }
        };
        for (int i = 0; i < quanti; i++) {
            int v = i * passo;
            tasti[i] = s.scritta(String.format(Locale.ROOT, "%02d", v), 15, Stile.TESTO, true);
            tasti[i].setGravity(Gravity.CENTER);
            tasti[i].setOnClickListener(x -> { ora[quale] = v; colora.run(); cambiato.run(); });
            GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(i / 6), GridLayout.spec(i % 6, 1f));
            p.width = 0; p.height = s.dp(44);
            p.setMargins(s.dp(3), s.dp(3), s.dp(3), s.dp(3));
            gr.addView(tasti[i], p);
        }
        colora.run();
        corpo.addView(gr, new LinearLayout.LayoutParams(-1, -2));
    }

    /** I sette giorni, da accendere e spegnere. */
    static void giorni(Stile s, String titolo, String valore, Consumer<String> f) {
        Foglio g = new Foglio(s, titolo);
        boolean[] si = new boolean[7];
        for (int i = 0; i < 7; i++) si[i] = Regole.attivoIl(valore, i);
        String[] nomi = {"Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica"};
        Runnable[] riempi = new Runnable[1];
        riempi[0] = () -> {
            g.svuota();
            for (int i = 0; i < 7; i++) {
                int k = i;
                g.voce(null, nomi[i], null, si[i], () -> { si[k] = !si[k]; riempi[0].run(); });
            }
        };
        riempi[0].run();
        g.pulsante("Fatto", true, 0, () -> {
            StringBuilder b = new StringBuilder();
            for (boolean x : si) b.append(x ? '1' : '0');
            f.accept(b.toString());
        }).mostra();
    }
}
