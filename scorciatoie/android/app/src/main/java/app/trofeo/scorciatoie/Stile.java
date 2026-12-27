package app.trofeo.scorciatoie;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Lo stile «sobrio»: fondo scuro, colore solo su icone e interruttori. */
final class Stile {
    static final int SFONDO = 0xFF0E0E12, CARTA = 0xFF1A1A21, SPENTA = 0xFF17171D, FOGLIO = 0xFF1C1C24,
            TESTO = 0xFFF5F5F7, GRIGIO = 0xFFADADB8, RIGA = 0x14FFFFFF, VELO = 0x17FFFFFF, ROSSO = 0xFFFF8A8A;
    private static final int[] COLORI = {0xFFC4B5FD, 0xFFFDC9A0, 0xFF9BE7CB, 0xFFA8D1FF, 0xFFF9B8D0, 0xFFF6DE8D};
    private static final int[] SCURI = {0xFF1E1638, 0xFF331A08, 0xFF062A1E, 0xFF0B2038, 0xFF3A0F22, 0xFF332705};

    final Context c;
    Stile(Context c) { this.c = c; }

    static int colore(int i) { return COLORI[i]; }
    static int scuro(int i) { return SCURI[i]; }

    int dp(float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

    Typeface font(boolean forte) { return c.getResources().getFont(forte ? R.font.jakarta_bold : R.font.jakarta_medium); }

    TextView scritta(String t, int grande, int colore, boolean forte) {
        TextView v = new TextView(c);
        v.setText(t); v.setTextSize(grande); v.setTextColor(colore);
        v.setTypeface(font(forte));
        if (grande >= 17) v.setLetterSpacing(-0.015f);
        return v;
    }

    LinearLayout colonna() { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }

    LinearLayout riga() { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }

    GradientDrawable forma(int colore, float raggio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore); g.setCornerRadius(dp(raggio));
        return g;
    }

    /** Sfondo che risponde al tocco. */
    Drawable tocco(Drawable sotto, float raggio) {
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), sotto, forma(0xFFFFFFFF, raggio));
    }

    /** Il fondo di una scheda: se accesa, un alone del suo colore in alto a sinistra. */
    Drawable scheda(int colore, boolean accesa) {
        GradientDrawable base = forma(accesa ? CARTA : SPENTA, 28);
        base.setStroke(Math.max(1, dp(1)), 0x12FFFFFF);
        if (!accesa) return tocco(base, 28);
        GradientDrawable alone = new GradientDrawable();
        alone.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        alone.setGradientCenter(0f, 0f);
        alone.setGradientRadius(dp(240));
        alone.setColors(new int[]{(colore(colore) & 0xFFFFFF) | 0x2E000000, colore(colore) & 0xFFFFFF});
        alone.setCornerRadius(dp(28));
        return tocco(new LayerDrawable(new Drawable[]{base, alone}), 28);
    }

    /** Un disegno al tratto dentro un cerchio. */
    ImageView tondo(String icona, int fondo, int tratto, int grande) {
        ImageView v = disegno(icona, tratto);
        v.setBackground(forma(fondo, grande / 2f));
        int m = dp(grande * 0.24f);
        v.setPadding(m, m, m, m);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(grande), dp(grande)));
        return v;
    }

    ImageView disegno(String icona, int tratto) {
        ImageView v = new ImageView(c);
        // «@chiave»: il simbolo proprio di una voce o di una categoria
        String simbolo = icona.startsWith("@") ? Icone.simbolo(icona.substring(1)) : null;
        if (simbolo != null) v.setImageDrawable(new Simbolo(c.getResources().getFont(R.font.icone), simbolo));
        else v.setImageResource(risorsa(icona));
        v.setImageTintList(ColorStateList.valueOf(tratto));
        return v;
    }

    static int risorsa(String icona) {
        switch (icona) {
            case "cuffie": return R.drawable.ic_l_cuffie;
            case "nota": return R.drawable.ic_l_nota;
            case "scudo": return R.drawable.ic_l_scudo;
            case "casa": return R.drawable.ic_l_casa;
            case "idea": return R.drawable.ic_l_idea;
            case "orologio": return R.drawable.ic_l_orologio;
            case "piu": return R.drawable.ic_l_piu;
            case "regola": return R.drawable.ic_l_regola;
            case "indietro": return R.drawable.ic_l_indietro;
            case "avanti": return R.drawable.ic_l_avanti;
            case "chiudi": return R.drawable.ic_l_chiudi;
            case "batteria": return R.drawable.ic_l_batteria;
            case "wifi": return R.drawable.ic_l_wifi;
            case "telefono": return R.drawable.ic_l_telefono;
            case "campana": return R.drawable.ic_l_campana;
            case "tasto": return R.drawable.ic_l_tasto;
            case "volume": return R.drawable.ic_l_volume;
            case "testo": return R.drawable.ic_l_testo;
            case "apri": return R.drawable.ic_l_apri;
            case "movimento": return R.drawable.ic_l_movimento;
            case "cerca": return R.drawable.ic_l_cerca;
            case "spunta": return R.drawable.ic_l_spunta;
            case "play": return R.drawable.ic_l_play;
            case "su": return R.drawable.ic_l_su;
            case "giu": return R.drawable.ic_l_giu;
            default: return R.drawable.ic_l_fulmine;
        }
    }

    /** Pulsante largo: pieno (chiaro) oppure velato. */
    TextView pulsante(String t, boolean pieno, int colore, View.OnClickListener f) {
        TextView v = scritta(t, 16, pieno ? SFONDO : colore, true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(54));
        v.setPadding(dp(18), dp(12), dp(18), dp(12));
        v.setBackground(tocco(forma(pieno ? TESTO : VELO, 27), 27));
        v.setOnClickListener(f);
        return v;
    }

    EditText campo(String suggerimento, String valore, int tipo) {
        EditText e = new EditText(c);
        e.setHint(suggerimento); e.setText(valore); e.setInputType(tipo);
        e.setTextSize(17); e.setTypeface(font(false));
        e.setTextColor(TESTO); e.setHintTextColor(0xFF7C7C88);
        e.setMinHeight(dp(54));
        e.setPadding(dp(18), dp(12), dp(18), dp(12));
        e.setBackground(forma(VELO, 20));
        if ((tipo & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) e.setSingleLine(true);
        return e;
    }

    /** L'interruttore disegnato da noi. */
    static final class Interruttore extends CompoundButton {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Stile s; private final int colore;
        Interruttore(Stile s, int colore) {
            super(s.c);
            this.s = s; this.colore = colore;
            setClickable(true); setFocusable(true);
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(s.dp(52), s.dp(46)); }
        @Override protected void onDraw(Canvas c) {
            boolean on = isChecked();
            float su = (getHeight() - s.dp(30)) / 2f;
            p.setColor(on ? Stile.colore(colore) : 0xFF3A3A44);
            c.drawRoundRect(s.dp(1), su, s.dp(51), su + s.dp(30), s.dp(15), s.dp(15), p);
            p.setColor(on ? Stile.scuro(colore) : 0xFFD0D0D8);
            c.drawCircle(on ? s.dp(36) : s.dp(16), su + s.dp(15), s.dp(12), p);
        }
    }
}
