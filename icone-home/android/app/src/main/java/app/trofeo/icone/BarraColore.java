package app.trofeo.icone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

/** Una barra sfumata con il pallino, da 0 a 100: le due barre del colore di iPhone. */
final class BarraColore extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final IntConsumer scelto;
    private int[] colori;
    private int valore;

    BarraColore(Context c, int[] colori, int valore, IntConsumer scelto) {
        super(c);
        this.colori = colori;
        this.valore = valore;
        this.scelto = scelto;
    }

    void colori(int[] nuovi) {
        colori = nuovi;
        invalidate();
    }

    void valore(int v) {
        valore = v;
        invalidate();
    }

    @Override protected void onDraw(Canvas tela) {
        float alto = getHeight() * 0.72f, su = (getHeight() - alto) / 2, r = alto / 2, d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(r, 0, getWidth() - r, 0, colori, null, Shader.TileMode.CLAMP));
        tela.drawRoundRect(0, su, getWidth(), su + alto, r, r, p);
        p.setShader(null);
        float x = r + (getWidth() - alto) * valore / 100f, y = getHeight() / 2f;
        p.setColor(colori[Math.round(valore * (colori.length - 1) / 100f)]);
        tela.drawCircle(x, y, r - 2 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3 * d);
        p.setColor(0xFFFFFFFF);
        tela.drawCircle(x, y, r - 1.5f * d, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float alto = getHeight() * 0.72f;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        int v = Casa.tra(Math.round((e.getX() - alto / 2) * 100 / Math.max(1, getWidth() - alto)), 0, 100);
        if (v != valore) {
            valore = v;
            invalidate();
            scelto.accept(v);
        }
        return true;
    }
}
