package app.trofeo.icone;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntFunction;

/** Il foglio «Personalizza» di iPhone: grandezza, i quattro aspetti, le due barre del colore. */
final class Personalizza extends LinearLayout {
    interface Azioni {
        void colore(Colore nuovo);
        void grandi(boolean si);
        void scurisciSfondo();
        Integer coloreDelloSfondo();   // null se il telefono non lo dice
        void sfondo();
        void vetro();
    }

    private static final String[] NOMI = {"Chiare", "Scure", "Automatiche", "Colorate"};
    private static final int SCRITTA = 0xFF1C1C1E;

    private final float d;
    private final Azioni azioni;
    private Colore colore;
    private boolean grandi;
    private final IntFunction<Bitmap> anteprima;   // l'icona di prova in un aspetto
    private final ImageView[] figure = new ImageView[4];
    private final FrameLayout[] cornici = new FrameLayout[4];
    private final TextView[] nomi = new TextView[4];
    private final TextView[] misure = new TextView[2];
    private final LinearLayout barre;
    private final BarraColore tono, intensita;

    Personalizza(Context c, Colore colore, boolean grandi, IntFunction<Bitmap> anteprima, Azioni azioni) {
        super(c);
        this.colore = colore;
        this.grandi = grandi;
        this.anteprima = anteprima;
        this.azioni = azioni;
        d = c.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setPadding(dp(8), 0, dp(8), 0);

        LinearLayout sopra = riga();
        sopra.addView(tondo(Simbolo.SOLE, "Scurisci lo sfondo", azioni::scurisciSfondo), new LayoutParams(dp(38), dp(38)));
        LinearLayout scelta = riga();
        scelta.setPadding(dp(3), dp(3), dp(3), dp(3));
        scelta.setBackground(forma(0x1F767680, 19));
        String[] due = {"Piccole", "Grandi"};
        for (int i = 0; i < 2; i++) {
            final boolean si = i == 1;
            misure[i] = testo(due[i], 14);
            misure[i].setGravity(Gravity.CENTER);
            misure[i].setOnClickListener(v -> {
                this.grandi = si;
                segna();
                azioni.grandi(si);
            });
            scelta.addView(misure[i], new LayoutParams(0, -1, 1));
        }
        LayoutParams lungo = new LayoutParams(0, dp(38), 1);
        lungo.setMargins(dp(34), 0, dp(34), 0);
        sopra.addView(scelta, lungo);
        sopra.addView(tondo(Simbolo.CONTAGOCCE, "Colore preso dallo sfondo", this::contagocce), new LayoutParams(dp(38), dp(38)));
        addView(sopra, new LayoutParams(-1, -2));

        LinearLayout quattro = riga();
        for (int i = 0; i < 4; i++) {
            final int modo = i;
            LinearLayout una = new LinearLayout(c);
            una.setOrientation(VERTICAL);
            una.setGravity(Gravity.CENTER_HORIZONTAL);
            cornici[i] = new FrameLayout(c);
            figure[i] = new ImageView(c);
            cornici[i].addView(figure[i], new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER));
            una.addView(cornici[i], new LayoutParams(dp(66), dp(66)));
            nomi[i] = testo(NOMI[i], 12);
            nomi[i].setGravity(Gravity.CENTER);
            nomi[i].setSingleLine(true);
            una.addView(nomi[i], new LayoutParams(-1, -2));
            una.setContentDescription(NOMI[i]);
            una.setOnClickListener(v -> cambia(new Colore(modo, this.colore.tono, this.colore.intensita)));
            quattro.addView(una, new LayoutParams(0, -2, 1));
        }
        LayoutParams q = new LayoutParams(-1, -2);
        q.topMargin = dp(14);
        addView(quattro, q);

        barre = new LinearLayout(c);
        barre.setOrientation(VERTICAL);
        int[] arcobaleno = new int[21];
        for (int i = 0; i < 21; i++) arcobaleno[i] = Colore.hsv(i * 18f % 360, 0.75f, 1);
        tono = new BarraColore(c, arcobaleno, colore.tono, v -> cambia(new Colore(Colore.COLORATE, v, this.colore.intensita)));
        tono.setContentDescription("Colore");
        intensita = new BarraColore(c, sfumature(), colore.intensita,
                v -> cambia(new Colore(Colore.COLORATE, this.colore.tono, v)));
        intensita.setContentDescription("Intensità");
        for (BarraColore b : new BarraColore[]{tono, intensita}) {
            LayoutParams l = new LayoutParams(-1, dp(42));
            l.topMargin = dp(12);
            barre.addView(b, l);
        }
        addView(barre, new LayoutParams(-1, -2));

        LinearLayout sotto = riga();
        String[] altro = {"Sfondo", "Effetto vetro"};
        Runnable[] cose = {azioni::sfondo, azioni::vetro};
        for (int i = 0; i < 2; i++) {
            final Runnable cosa = cose[i];
            TextView t = testo(altro[i], 14);
            t.setGravity(Gravity.CENTER);
            t.setBackground(forma(0x1F767680, 19));
            t.setOnClickListener(v -> cosa.run());
            LayoutParams l = new LayoutParams(0, dp(38), 1);
            if (i == 1) l.leftMargin = dp(10);
            sotto.addView(t, l);
        }
        LayoutParams s = new LayoutParams(-1, -2);
        s.topMargin = dp(16);
        addView(sotto, s);
        segna();
    }

    private void contagocce() {
        Integer c = azioni.coloreDelloSfondo();
        if (c == null) return;
        int t = Colore.tonoDi(c);
        tono.valore(t);
        cambia(new Colore(Colore.COLORATE, t, colore.intensita));
    }

    private void cambia(Colore nuovo) {
        colore = nuovo;
        azioni.colore(nuovo);   // prima la home, cosi' le anteprime usano il colore nuovo
        segna();
    }

    private int[] sfumature() {
        int[] c = new int[11];
        for (int i = 0; i < 11; i++) c[i] = Colore.dalleBarre(colore.tono, i * 10);
        return c;
    }

    private void segna() {
        for (int i = 0; i < 4; i++) {
            figure[i].setImageBitmap(anteprima.apply(i));
            GradientDrawable g = forma(colore.modo == i ? 0x33767680 : 0, 19);
            cornici[i].setBackground(g);
            nomi[i].setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL), colore.modo == i ? Typeface.BOLD : Typeface.NORMAL);
            nomi[i].setAlpha(colore.modo == i ? 1 : 0.55f);
        }
        for (int i = 0; i < 2; i++) {
            boolean si = (i == 1) == grandi;
            misure[i].setBackground(si ? forma(0xFFFFFFFF, 16) : null);
        }
        barre.setVisibility(colore.modo == Colore.COLORATE ? View.VISIBLE : View.GONE);
        if (intensita != null) intensita.colori(sfumature());
    }

    private ImageView tondo(int simbolo, String nome, Runnable cosa) {
        ImageView v = new ImageView(getContext());
        v.setImageDrawable(new Simbolo(simbolo, SCRITTA));
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setPadding(dp(9), dp(9), dp(9), dp(9));
        v.setBackground(forma(0x1F767680, 19));
        v.setContentDescription(nome);
        v.setOnClickListener(x -> cosa.run());
        return v;
    }

    private LinearLayout riga() {
        LinearLayout r = new LinearLayout(getContext());
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private TextView testo(String scritta, int grande) {
        TextView t = new TextView(getContext());
        t.setText(scritta);
        t.setTextSize(grande);
        t.setTextColor(SCRITTA);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable forma(int colore, int raggio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore);
        g.setCornerRadius(dp(raggio));
        return g;
    }

    private int dp(int v) { return Math.round(v * d); }
}
