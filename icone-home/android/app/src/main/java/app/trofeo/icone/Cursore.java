package app.trofeo.icone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

/** Un cursore da 0 a 100 disegnato a mano: una barra piena fino al punto scelto. */
final class Cursore extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final IntConsumer scelto;
    private int valore;

    Cursore(Context c, int valore, IntConsumer scelto) {
        super(c);
        this.valore = valore;
        this.scelto = scelto;
    }

    @Override protected void onDraw(Canvas tela) {
        float alto = getHeight() * 0.62f, su = (getHeight() - alto) / 2, r = alto / 2;
        p.setColor(0x33FFFFFF);
        tela.drawRoundRect(0, su, getWidth(), su + alto, r, r, p);
        p.setColor(0xE6FFFFFF);
        float fino = alto + (getWidth() - alto) * valore / 100f;
        tela.drawRoundRect(0, su, fino, su + alto, r, r, p);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float alto = getHeight() * 0.62f;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        int v = Casa.tra(Math.round((e.getX() - alto / 2) * 100 / (getWidth() - alto)), 0, 100);
        if (v != valore) {
            valore = v;
            invalidate();
            scelto.accept(v);
        }
        return true;
    }
}
