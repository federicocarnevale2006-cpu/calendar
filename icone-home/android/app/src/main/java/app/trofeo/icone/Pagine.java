package app.trofeo.icone;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.OverScroller;

/** Le pagine della home: si scorre col dito di lato. Ogni pagina e' una griglia. */
final class Pagine extends ViewGroup {
    /** Una pagina: i figli occupano le caselle indicate nei loro LayoutParams. */
    static final class Foglio extends ViewGroup {
        /** Se maggiori di zero la griglia sta qui dentro (scheda in modifica: la home intera in piccolo). */
        int sopra, grigliaAlta;
        /** Spazio libero a destra e a sinistra della griglia. */
        int fianco;

        private int alta(int tutta) {
            return grigliaAlta > 0 ? grigliaAlta : tutta;
        }

        Foglio(Context c) {
            super(c);
        }

        static final class Casella extends LayoutParams {
            final int x, y, l, a;
            Casella(int x, int y, int l, int a) {
                super(0, 0);
                this.x = x;
                this.y = y;
                this.l = l;
                this.a = a;
            }
        }

        @Override protected void onMeasure(int l, int a) {
            int larga = MeasureSpec.getSize(l), alta = MeasureSpec.getSize(a);
            setMeasuredDimension(larga, alta);
            for (int i = 0; i < getChildCount(); i++) {
                Casella c = (Casella) getChildAt(i).getLayoutParams();
                getChildAt(i).measure(MeasureSpec.makeMeasureSpec((larga - 2 * fianco) * c.l / Casa.COLONNE, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(alta(alta) * c.a / Casa.RIGHE, MeasureSpec.EXACTLY));
            }
        }

        @Override protected void onLayout(boolean cambiato, int sx, int su, int dx, int giu) {
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                Casella c = (Casella) v.getLayoutParams();
                int x = fianco + (dx - sx - 2 * fianco) * c.x / Casa.COLONNE, y = sopra + alta(giu - su) * c.y / Casa.RIGHE;
                v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
            }
        }
    }

    private final OverScroller scorri;
    private final int soglia;
    private float inizioX, inizioY, ultimoX;
    private boolean inCorso;
    int pagina;
    int spazio;                     // fra una pagina e l'altra

    private int passo() {
        return getWidth() + spazio;
    }
    Runnable cambiata = () -> { };

    Pagine(Context c) {
        super(c);
        scorri = new OverScroller(c);
        soglia = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    void vai(int p, boolean animata) {
        if (getChildCount() == 0) {   // pagine non ancora pronte: ci si va quando arrivano
            pagina = Math.max(0, p);
            return;
        }
        pagina = Math.max(0, Math.min(getChildCount() - 1, p));
        int meta = pagina * passo();
        if (animata) scorri.startScroll(getScrollX(), 0, meta - getScrollX(), 0, 280);
        else {
            scorri.abortAnimation();
            scrollTo(meta, 0);
        }
        cambiata.run();
        postInvalidateOnAnimation();
    }

    @Override public void computeScroll() {
        if (scorri.computeScrollOffset()) {
            scrollTo(scorri.getCurrX(), 0);
            postInvalidateOnAnimation();
        }
    }

    @Override protected void onScrollChanged(int l, int t, int vl, int vt) {
        super.onScrollChanged(l, t, vl, vt);
        ridisegna(this);   // il vetro mostra quello che ha dietro: va rifatto mentre ci si muove
    }

    private static void ridisegna(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) ridisegna(((ViewGroup) v).getChildAt(i));
    }

    @Override protected void onMeasure(int l, int a) {
        setMeasuredDimension(MeasureSpec.getSize(l), MeasureSpec.getSize(a));
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(l, a);
    }

    @Override protected void onLayout(boolean cambiato, int sx, int su, int dx, int giu) {
        int larga = dx - sx;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * (larga + spazio), 0, i * (larga + spazio) + larga, giu - su);
        if (scorri.isFinished()) scrollTo(pagina * (larga + spazio), 0);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                inizioX = ultimoX = e.getX();
                inizioY = e.getY();
                inCorso = false;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(e.getX() - inizioX);
                if (dx > soglia && dx > 1.5f * Math.abs(e.getY() - inizioY)) {
                    inCorso = true;
                    ultimoX = e.getX();
                }
                break;
            default:
        }
        return inCorso;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (!inCorso && Math.abs(e.getX() - inizioX) > soglia) inCorso = true;
                if (inCorso) {
                    int massimo = (getChildCount() - 1) * passo();
                    scrollTo(Math.max(0, Math.min(massimo, getScrollX() + Math.round(ultimoX - e.getX()))), 0);
                }
                ultimoX = e.getX();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float fatto = e.getX() - inizioX;
                vai(fatto < -getWidth() / 6f ? pagina + 1 : fatto > getWidth() / 6f ? pagina - 1 : pagina, true);
                inCorso = false;
                break;
            default:
        }
        return true;
    }
}
