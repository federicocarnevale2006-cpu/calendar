package app.trofeo.scorciatoie;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** I veli sopra lo schermo: bordo luminoso, schermo più scuro, blocco dei tocchi. Se ne vanno sempre da soli o a comando. */
final class Schermi {
    private Schermi() { }
    private static final Handler filo = new Handler(Looper.getMainLooper());
    private static View scuro, blocco;

    private static WindowManager.LayoutParams intero(int flag) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flag | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return p;
    }

    private static void via(Context c, View v) {
        if (v != null && v.isAttachedToWindow()) c.getSystemService(WindowManager.class).removeView(v);
    }

    static void bordo(Context c, String colore, int secondi) {
        int tinta = colore.equals("rosso") ? 0xFFFF4D5E : colore.equals("verde") ? 0xFF3DDC84 : colore.equals("blu") ? 0xFF4C8DFF
                : colore.equals("bianco") ? 0xFFFFFFFF : 0xFF9B7BFF;
        filo.post(() -> {
            View v = new View(c);
            GradientDrawable g = new GradientDrawable();
            g.setStroke((int) (7 * c.getResources().getDisplayMetrics().density), tinta);
            g.setCornerRadius(28 * c.getResources().getDisplayMetrics().density);
            v.setBackground(g);
            WindowManager.LayoutParams p = intero(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            p.alpha = 0.8f;       // oltre, Android non lascia passare i tocchi
            try { c.getSystemService(WindowManager.class).addView(v, p); }
            catch (RuntimeException x) { App.nota("Non riesco a mostrare la luce"); return; }
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ALPHA, 1f, 0.15f);
            a.setDuration(600); a.setRepeatMode(ValueAnimator.REVERSE); a.setRepeatCount(ValueAnimator.INFINITE); a.start();
            filo.postDelayed(() -> { a.cancel(); via(c, v); }, secondi * 1000L);
        });
    }

    /** percento 0 = togli. Al massimo 80: si deve sempre vedere abbastanza da spegnerlo. */
    static void oscura(Context c, int percento) {
        filo.post(() -> {
            via(c, scuro); scuro = null;
            if (percento <= 0) return;
            View v = new View(c);
            v.setBackgroundColor(0xFF000000);
            WindowManager.LayoutParams p = intero(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            p.alpha = Math.min(80, percento) / 100f;
            try { c.getSystemService(WindowManager.class).addView(v, p); scuro = v; }
            catch (RuntimeException x) { App.nota("Non riesco a oscurare lo schermo"); }
        });
    }

    static void blocca(Context c, int secondi) {
        filo.post(() -> {
            via(c, blocco);
            Stile s = new Stile(c);
            FrameLayout f = new FrameLayout(c);
            TextView t = s.scritta("Tocchi bloccati\nTieni premuto 3 secondi per sbloccare", 15, Stile.TESTO, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(s.forma(0xE01D1D25, 18));
            t.setPadding(s.dp(18), s.dp(12), s.dp(18), s.dp(12));
            FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            l.bottomMargin = s.dp(96);
            f.addView(t, l);
            Runnable sblocca = () -> { via(c, f); if (blocco == f) blocco = null; };
            f.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { t.setVisibility(View.VISIBLE); filo.postDelayed(sblocca, 3000); }
                else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) filo.removeCallbacks(sblocca);
                return true;
            });
            try { c.getSystemService(WindowManager.class).addView(f, intero(0)); blocco = f; }
            catch (RuntimeException x) { App.nota("Non riesco a bloccare i tocchi"); return; }
            filo.postDelayed(sblocca, secondi * 1000L);
        });
    }
}
