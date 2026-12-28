package app.trofeo.icone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/** La cornice con le quattro maniglie per cambiare misura a un widget. Toccando fuori si chiude. */
final class Cornice extends FrameLayout {
    interface Azioni {
        /** Il nuovo rettangolo scelto, nelle coordinate di questa vista. */
        void misura(RectF r);
        void togli();
        void colore();   // colorato come le icone oppure coi suoi colori
        void chiudi();
    }

    private final RectF r = new RectF();
    private final RectF partenza = new RectF();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final Azioni azioni;
    private final View area;          // occupa il posto del widget (serve anche a chi usa la lettura dello schermo)
    private final TextView togli, colore;
    private int lato;                 // 0 niente, 1 sinistra, 2 sopra, 3 destra, 4 sotto, 5 tutto
    private float x0, y0;

    /** «scelta» e' la scritta del pulsante del colore; null se le icone non sono colorate. */
    Cornice(Context c, String scelta, Azioni azioni) {
        super(c);
        this.azioni = azioni;
        d = c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        area = new View(c);
        area.setContentDescription("Cornice del widget");
        addView(area, new LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT));
        togli = pulsante("✕  Togli il widget", azioni::togli);
        colore = scelta == null ? null : pulsante(scelta, azioni::colore);
    }

    private TextView pulsante(String scritta, Runnable cosa) {
        TextView t = new TextView(getContext());
        t.setText(scritta);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(14);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xE6202026);
        g.setCornerRadius(20 * d);
        t.setBackground(g);
        t.setOnClickListener(v -> cosa.run());
        addView(t, new LayoutParams(Math.round(210 * d), Math.round(40 * d), Gravity.TOP | Gravity.LEFT));
        return t;
    }

    void su(float sinistra, float sopra, float destra, float sotto) {
        r.set(sinistra, sopra, destra, sotto);
        sistema();
    }

    private void sistema() {
        LayoutParams a = (LayoutParams) area.getLayoutParams();
        a.width = Math.round(r.width());
        a.height = Math.round(r.height());
        a.leftMargin = Math.round(r.left);
        a.topMargin = Math.round(r.top);
        area.setLayoutParams(a);
        // i pulsanti sotto il widget; se non ci stanno, sopra
        float passo = 48 * d, alti = colore == null ? 40 * d : 40 * d + passo, sotto = r.bottom + 18 * d;
        float da = sotto + alti < getHeight() - 30 * d || r.top < alti + 40 * d ? sotto : r.top - alti - 18 * d;
        da = Math.max(0, Math.min(da, getHeight() - alti - 30 * d));
        metti(togli, da);
        if (colore != null) metti(colore, da + passo);
        invalidate();
    }

    private void metti(View v, float alto) {
        LayoutParams l = (LayoutParams) v.getLayoutParams();
        l.leftMargin = Math.round(r.centerX() - l.width / 2f);
        l.topMargin = Math.round(alto);
        v.setLayoutParams(l);
    }

    @Override protected void dispatchDraw(Canvas tela) {
        super.dispatchDraw(tela);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0xF2FFFFFF);
        tela.drawRoundRect(r, 22 * d, 22 * d, p);
        p.setStyle(Paint.Style.FILL);
        float[] punti = {r.left, r.centerY(), r.centerX(), r.top, r.right, r.centerY(), r.centerX(), r.bottom};
        for (int i = 0; i < 8; i += 2) tela.drawCircle(punti[i], punti[i + 1], 9 * d, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY(), vicino = 30 * d, piccolo = 50 * d;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                x0 = x;
                y0 = y;
                partenza.set(r);
                boolean alto = y > r.top - vicino && y < r.bottom + vicino, largo = x > r.left - vicino && x < r.right + vicino;
                lato = largo && Math.abs(y - r.bottom) < vicino ? 4 : largo && Math.abs(y - r.top) < vicino ? 2
                        : alto && Math.abs(x - r.right) < vicino ? 3 : alto && Math.abs(x - r.left) < vicino ? 1
                        : r.contains(x, y) ? 5 : 0;
                if (lato == 0) azioni.chiudi();
                break;
            case MotionEvent.ACTION_MOVE:
                if (lato == 0) break;
                r.set(partenza);
                if (lato == 1) r.left = Math.min(x, r.right - piccolo);
                else if (lato == 2) r.top = Math.min(y, r.bottom - piccolo);
                else if (lato == 3) r.right = Math.max(x, r.left + piccolo);
                else if (lato == 4) r.bottom = Math.max(y, r.top + piccolo);
                else r.offset(x - x0, y - y0);
                sistema();
                break;
            case MotionEvent.ACTION_UP:
                if (lato != 0) azioni.misura(new RectF(r));
                lato = 0;
                break;
            default:
        }
        return true;
    }
}
