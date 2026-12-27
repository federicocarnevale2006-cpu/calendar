package app.trofeo.icone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

/** La ruota dei colori: si tocca o si trascina il dito. */
final class Ruota extends View {
    private final Paint toni = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centro = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint segno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final IntConsumer scelto;
    private float segnoX = Float.NaN, segnoY;

    Ruota(Context c, IntConsumer scelto) {
        super(c);
        this.scelto = scelto;
        setContentDescription("Ruota dei colori");
        segno.setStyle(Paint.Style.STROKE);
        segno.setStrokeWidth(3 * getResources().getDisplayMetrics().density);
        segno.setColor(0xFFFFFFFF);
    }

    private float raggio() {
        return Math.min(getWidth(), getHeight()) / 2f - 14 * getResources().getDisplayMetrics().density;
    }

    @Override protected void onMeasure(int l, int a) {
        int lato = Math.min(MeasureSpec.getSize(l), Math.round(260 * getResources().getDisplayMetrics().density));
        setMeasuredDimension(MeasureSpec.getSize(l), lato);
    }

    @Override protected void onSizeChanged(int l, int a, int pl, int pa) {
        float x = l / 2f, y = a / 2f, r = raggio();
        int[] colori = new int[7];
        for (int i = 0; i < 7; i++) colori[i] = Colore.hsv(i * 60 % 360, 1, 1);
        toni.setShader(new SweepGradient(x, y, colori, null));
        centro.setShader(new RadialGradient(x, y, Math.max(1, r), 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas tela) {
        float x = getWidth() / 2f, y = getHeight() / 2f, r = raggio();
        tela.drawCircle(x, y, r, toni);
        tela.drawCircle(x, y, r, centro);
        if (!Float.isNaN(segnoX)) tela.drawCircle(x + segnoX * r, y + segnoY * r, r / 12, segno);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_CANCEL) return true;
        float r = raggio();
        float x = (e.getX() - getWidth() / 2f) / r, y = (e.getY() - getHeight() / 2f) / r;
        float fuori = (float) Math.hypot(x, y);
        if (fuori > 1) {
            x /= fuori;
            y /= fuori;
        }
        segnoX = x;
        segnoY = y;
        getParent().requestDisallowInterceptTouchEvent(true);
        invalidate();
        scelto.accept(Colore.dallaRuota(x, y));
        return true;
    }
}
