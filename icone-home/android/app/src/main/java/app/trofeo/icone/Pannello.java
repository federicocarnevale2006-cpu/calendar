package app.trofeo.icone;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * I menu e le finestre di Icone Home, al posto di quelli di Android: una lastra di vetro scuro con titolo, righe e
 * pulsanti. Sta dentro la schermata; si chiude toccando fuori o con «indietro».
 */
final class Pannello extends FrameLayout {
    final LinearLayout corpo;
    private final LinearLayout scheda;
    private final float d;
    Runnable allaChiusura;
    private View ancora;   // se c'e', il pannello e' un fumetto accanto a questa vista

    Pannello(Context c, Vetro vetro) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setOnClickListener(v -> chiudi());
        scheda = new LinearLayout(c);
        scheda.setOrientation(LinearLayout.VERTICAL);
        scheda.setClickable(true);
        scheda.setPadding(dp(10), dp(12), dp(10), dp(12));
        GradientDrawable scuro = new GradientDrawable();
        scuro.setColor(0xC2141418);
        scuro.setCornerRadius(dp(28));
        scheda.setBackground(new LayerDrawable(new Drawable[]{vetro.lastra(scheda, dp(28)), scuro}));
        corpo = new LinearLayout(c);
        corpo.setOrientation(LinearLayout.VERTICAL);
        ScrollView scorri = new ScrollView(c) {
            // non piu' alto di due terzi dello schermo: il resto si scorre
            @Override protected void onMeasure(int l, int a) {
                int massimo = c.getResources().getDisplayMetrics().heightPixels * 2 / 3;
                super.onMeasure(l, MeasureSpec.makeMeasureSpec(massimo, MeasureSpec.AT_MOST));
            }
        };
        scorri.setVerticalScrollBarEnabled(false);
        scorri.addView(corpo);
        scheda.addView(scorri);
    }

    /** Il foglio chiaro di iPhone, per «Personalizza». */
    Pannello chiaro() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xEBF2F2F6);
        g.setCornerRadius(dp(36));
        scheda.setBackground(g);
        scheda.setPadding(dp(10), dp(16), dp(10), dp(16));
        return this;
    }

    Pannello titolo(String scritta) {
        TextView t = testo(scritta, 18);
        t.setPadding(dp(14), dp(4), dp(14), dp(10));
        corpo.addView(t);
        return this;
    }

    /** Una riga da toccare: chiude il pannello e fa quello che dice. */
    Pannello riga(String scritta, Drawable figura, Runnable cosa) {
        LinearLayout r = new LinearLayout(getContext());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), 0, dp(14), 0);
        if (figura != null) {
            ImageView i = new ImageView(getContext());
            i.setImageDrawable(figura);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(28), dp(28));
            p.rightMargin = dp(14);
            r.addView(i, p);
        }
        TextView t = testo(scritta, 15);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(0x1AFFFFFF);
        fondo.setCornerRadius(dp(18));
        r.setBackground(fondo);
        r.setOnClickListener(v -> {
            chiudi();
            cosa.run();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(6);
        r.setMinimumHeight(dp(50));
        corpo.addView(r, p);
        return this;
    }

    /** Una scheda grande da toccare: nome, misura e sopra l'anteprima. */
    Pannello scheda(String nome, String misura, View anteprima, Runnable cosa) {
        LinearLayout r = new LinearLayout(getContext());
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(12), dp(12), dp(12), dp(10));
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(0x1AFFFFFF);
        fondo.setCornerRadius(dp(22));
        r.setBackground(fondo);
        r.addView(anteprima, new LinearLayout.LayoutParams(-1, dp(160)));
        TextView t = testo(nome, 14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(8), 0, 0);
        r.addView(t);
        TextView m = testo(misura, 12);
        m.setGravity(Gravity.CENTER);
        m.setAlpha(0.6f);
        r.addView(m);
        r.setOnClickListener(v -> {
            chiudi();
            cosa.run();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        corpo.addView(r, p);
        return this;
    }

    /** Il pulsante chiaro in fondo. */
    Pannello pulsante(String scritta, Runnable cosa) {
        TextView t = testo(scritta, 15);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(0xFF15151A);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(0xF2FFFFFF);
        fondo.setCornerRadius(dp(24));
        t.setBackground(fondo);
        t.setOnClickListener(v -> {
            chiudi();
            cosa.run();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.topMargin = dp(12);
        corpo.addView(t, p);
        return this;
    }

    Pannello nota(String scritta) {
        TextView t = testo(scritta, 13);
        t.setAlpha(0.75f);
        t.setPadding(dp(14), dp(10), dp(14), dp(2));
        corpo.addView(t);
        return this;
    }

    /** In basso, a tutta larghezza. */
    Pannello mostra(FrameLayout radice) {
        LayoutParams p = new LayoutParams(-1, -2, Gravity.BOTTOM);
        p.setMargins(dp(10), dp(40), dp(10), dp(24));
        addView(scheda, p);
        radice.addView(this, new LayoutParams(-1, -1));
        return this;
    }

    /** Al centro in alto: per scrivere, con la tastiera che sale da sotto. */
    Pannello mostraInAlto(FrameLayout radice) {
        LayoutParams p = new LayoutParams(-1, -2, Gravity.TOP);
        p.setMargins(dp(24), dp(120), dp(24), 0);
        addView(scheda, p);
        radice.addView(this, new LayoutParams(-1, -1));
        return this;
    }

    /** Un fumetto piccolo sopra (o sotto) l'icona tenuta premuta. */
    Pannello fumetto(FrameLayout radice, View accanto) {
        ancora = accanto;
        addView(scheda, new LayoutParams(dp(230), -2, Gravity.TOP | Gravity.START));
        scheda.setVisibility(INVISIBLE);
        radice.addView(this, new LayoutParams(-1, -1));
        return this;
    }

    @Override protected void onLayout(boolean cambiato, int sx, int su, int dx, int giu) {
        super.onLayout(cambiato, sx, su, dx, giu);
        if (ancora == null) return;
        int[] qui = new int[2], la = new int[2];
        getLocationOnScreen(qui);
        ancora.getLocationOnScreen(la);
        int l = scheda.getMeasuredWidth(), a = scheda.getMeasuredHeight();
        int x = Casa.tra(la[0] - qui[0] + ancora.getWidth() / 2 - l / 2, dp(10), Math.max(dp(10), getWidth() - l - dp(10)));
        int y = la[1] - qui[1] - a - dp(6);
        if (y < dp(40)) y = la[1] - qui[1] + ancora.getHeight() + dp(6);
        scheda.layout(x, y, x + l, y + a);
        scheda.setVisibility(VISIBLE);
    }

    void chiudi() {
        if (getParent() == null) return;
        ((FrameLayout) getParent()).removeView(this);
        if (allaChiusura != null) allaChiusura.run();
    }

    private TextView testo(String scritta, int grande) {
        TextView t = new TextView(getContext());
        t.setText(scritta);
        t.setTextSize(grande);
        t.setTextColor(0xFFFFFFFF);
        return t;
    }

    private int dp(int v) { return Math.round(v * d); }
}
