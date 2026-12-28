package app.trofeo.icone;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** I disegni dei pulsanti della modifica (fatti a mano, su una griglia di 24). */
final class Simbolo extends Drawable {
    static final int WIDGET = 0, PENNELLO = 1, TRASPARENZA = 2, IMPOSTAZIONI = 3, CASA = 4, TOGLI = 5, CARTELLA = 6, CHIUDI = 7, SOLE = 8, CONTAGOCCE = 9;

    private final int quale;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Simbolo(int quale) {
        this(quale, 0xFFFFFFFF);
    }

    Simbolo(int quale, int colore) {
        this.quale = quale;
        p.setColor(colore);
        p.setStrokeWidth(2);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas tela) {
        tela.save();
        tela.translate(getBounds().left, getBounds().top);
        tela.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
        Path f = new Path();
        switch (quale) {
            case WIDGET:
                tela.drawRoundRect(3, 3, 11, 11, 2, 2, p);
                tela.drawRoundRect(13, 3, 21, 11, 4, 4, p);
                tela.drawRoundRect(3, 13, 21, 21, 2, 2, p);
                break;
            case PENNELLO:
                tela.drawRoundRect(5, 3, 19, 11, 1.5f, 1.5f, p);
                tela.drawRect(5, 12.5f, 19, 14, p);
                tela.drawRoundRect(10, 13, 14, 22, 2, 2, p);
                break;
            case TRASPARENZA:
                tela.drawRoundRect(3, 3, 15, 15, 3, 3, p);
                p.setAlpha(130);
                tela.drawRoundRect(9, 9, 21, 21, 3, 3, p);
                break;
            case IMPOSTAZIONI:
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 3 * i + Math.PI / 2;
                    float x = 12 + 10 * (float) Math.cos(a), y = 12 + 10 * (float) Math.sin(a);
                    if (i == 0) f.moveTo(x, y);
                    else f.lineTo(x, y);
                }
                f.close();
                p.setStyle(Paint.Style.STROKE);
                tela.drawPath(f, p);
                tela.drawCircle(12, 12, 3, p);
                break;
            case CASA:
                f.moveTo(4, 11);
                f.lineTo(12, 4);
                f.lineTo(20, 11);
                f.lineTo(20, 20);
                f.lineTo(4, 20);
                f.close();
                p.setStyle(Paint.Style.STROKE);
                tela.drawPath(f, p);
                tela.drawLine(12, 15, 12, 17, p);
                break;
            case CARTELLA:
                for (int i = 0; i < 4; i++) tela.drawRoundRect(4 + i % 2 * 9, 4 + i / 2 * 9, 11 + i % 2 * 9, 11 + i / 2 * 9, 2, 2, p);
                break;
            case SOLE:
                tela.drawCircle(12, 12, 4.5f, p);
                for (int i = 0; i < 8; i++) {
                    float c = (float) Math.cos(Math.PI / 4 * i), s = (float) Math.sin(Math.PI / 4 * i);
                    tela.drawLine(12 + 7.5f * c, 12 + 7.5f * s, 12 + 10 * c, 12 + 10 * s, p);
                }
                break;
            case CONTAGOCCE:
                tela.save();
                tela.rotate(45, 12, 12);
                tela.drawRoundRect(9, 1, 15, 8, 3, 3, p);
                tela.drawRoundRect(7, 7.5f, 17, 10, 1, 1, p);
                p.setStyle(Paint.Style.STROKE);
                tela.drawRoundRect(10, 10, 14, 21, 2, 2, p);
                tela.restore();
                break;
            default:   // TOGLI e CHIUDI: una croce
                p.setStyle(Paint.Style.STROKE);
                tela.drawLine(6, 6, 18, 18, p);
                tela.drawLine(18, 6, 6, 18, p);
        }
        tela.restore();
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
