package app.trofeo.icone;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/**
 * L'anteprima di un widget: il contenuto si disegna alla sua misura vera e poi si rimpicciolisce per starci.
 * I tocchi non arrivano dentro (nell'anteprima non si preme niente): li prende la scheda che la contiene.
 */
final class Miniatura extends FrameLayout {
    private int largo, alto;

    Miniatura(Context c) {
        super(c);
    }

    void metti(View contenuto, int largo, int alto) {
        this.largo = largo;
        this.alto = alto;
        removeAllViews();
        addView(contenuto);
    }

    @Override protected void onMeasure(int l, int a) {
        setMeasuredDimension(MeasureSpec.getSize(l), MeasureSpec.getSize(a));
        if (getChildCount() > 0)
            getChildAt(0).measure(MeasureSpec.makeMeasureSpec(largo, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(alto, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean cambiato, int sx, int su, int dx, int giu) {
        if (getChildCount() == 0) return;
        View v = getChildAt(0);
        float scala = Math.min(1f, Math.min((dx - sx) / (float) largo, (giu - su) / (float) alto));
        v.layout(0, 0, largo, alto);
        v.setPivotX(0);
        v.setPivotY(0);
        v.setScaleX(scala);
        v.setScaleY(scala);
        v.setTranslationX((dx - sx - largo * scala) / 2);
        v.setTranslationY((giu - su - alto * scala) / 2);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        return false;
    }
}
