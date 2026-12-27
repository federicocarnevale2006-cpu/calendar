package app.trofeo.scorciatoie;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/** Un carattere del font dei simboli, disegnato grande quanto lo spazio. */
final class Simbolo extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String carattere;

    Simbolo(Typeface font, String carattere) {
        this.carattere = carattere;
        p.setTypeface(font);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFFFFF);
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        p.setTextSize(Math.min(b.width(), b.height()) * 1.1f);
        Paint.FontMetrics m = p.getFontMetrics();
        c.drawText(carattere, b.exactCenterX(), b.exactCenterY() - (m.ascent + m.descent) / 2, p);
    }

    @Override public void setTintList(ColorStateList t) { if (t != null) { p.setColor(t.getDefaultColor()); invalidateSelf(); } }
    @Override public void setTintMode(PorterDuff.Mode m) { }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
