package app.trofeo.scorciatoie;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** Grafico a barre, scelta di un punto col dito, confronto fra immagini. */
final class Strumenti {
    private Strumenti() { }
    private static final Handler filo = new Handler(Looper.getMainLooper());

    private static final java.util.Map<String, View> bolle = new java.util.HashMap<>();    // solo sul filo principale

    static void bolla(Context c, String nome, String testo) {
        filo.post(() -> {
            togli(c, nome);
            if (bolle.size() >= 5) { App.nota("Troppe bolle: togline una"); return; }
            Stile s = new Stile(c);
            WindowManager w = c.getSystemService(WindowManager.class);
            TextView t = s.scritta(testo.length() > 6 ? testo.substring(0, 6) : testo, 20, Stile.TESTO, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(s.forma(0xF07B5CE0, 32));
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(s.dp(64), s.dp(64), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.START;
            p.x = s.dp(16);
            p.y = s.dp(160) + bolle.size() * s.dp(76);
            float[] da = new float[4];
            boolean[] mosso = new boolean[1];
            t.setOnTouchListener((v, e) -> {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN: da[0] = e.getRawX(); da[1] = e.getRawY(); da[2] = p.x; da[3] = p.y; mosso[0] = false; break;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(e.getRawX() - da[0]) + Math.abs(e.getRawY() - da[1]) > s.dp(12)) mosso[0] = true;
                        if (mosso[0]) { p.x = (int) (da[2] + e.getRawX() - da[0]); p.y = (int) (da[3] + e.getRawY() - da[1]); w.updateViewLayout(t, p); }
                        break;
                    case MotionEvent.ACTION_UP: if (!mosso[0]) Motore.manda(c, new Regole.Evento("BOLLA_TOCCATA", "nome", nome)); break;
                    default: break;
                }
                return true;
            });
            try { w.addView(t, p); bolle.put(nome, t); } catch (RuntimeException x) { App.nota("Non riesco a mostrare la bolla"); }
        });
    }

    private static void togli(Context c, String nome) {
        View v = bolle.remove(nome);
        if (v != null && v.isAttachedToWindow()) c.getSystemService(WindowManager.class).removeView(v);
    }

    static void togliBolla(Context c, String nome) { filo.post(() -> togli(c, nome)); }

    static void grafico(Context c, String titolo, double[] v) {
        filo.post(() -> {
            Stile s = new Stile(c);
            WindowManager w = c.getSystemService(WindowManager.class);
            View vista = new View(c) {
                private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                @Override protected void onDraw(Canvas k) {
                    double min = 0, max = 0;
                    for (double x : v) { min = Math.min(min, x); max = Math.max(max, x); }
                    double campo = max - min <= 0 ? 1 : max - min;
                    float su = s.dp(48), giu = getHeight() - s.dp(16), lato = s.dp(16), passo = (getWidth() - 2f * lato) / v.length;
                    p.setColor(0xFFFFFFFF);
                    p.setTextSize(s.dp(15));
                    k.drawText(titolo, lato, s.dp(28), p);
                    float zero = (float) (giu - (0 - min) / campo * (giu - su));
                    p.setColor(0xFF9B7BFF);
                    for (int i = 0; i < v.length; i++) {
                        float y = (float) (giu - (v[i] - min) / campo * (giu - su));
                        k.drawRoundRect(lato + i * passo + passo * 0.15f, Math.min(y, zero), lato + (i + 1) * passo - passo * 0.15f, Math.max(y, zero) + 2, s.dp(4), s.dp(4), p);
                    }
                }
            };
            vista.setBackground(s.forma(0xF71D1D25, 24));
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(s.dp(320), s.dp(240), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.CENTER;
            Runnable via = () -> { if (vista.isAttachedToWindow()) w.removeView(vista); };
            vista.setOnClickListener(x -> via.run());
            try { w.addView(vista, p); } catch (RuntimeException x) { App.nota("Non riesco a mostrare il grafico"); return; }
            filo.postDelayed(via, 30_000);
        });
    }

    /** {x%, y%} del primo tocco, oppure null dopo 20 secondi. */
    static int[] punto(Context c) throws InterruptedException {
        SynchronousQueue<int[]> q = new SynchronousQueue<>();
        View[] velo = new View[1];
        WindowManager w = c.getSystemService(WindowManager.class);
        filo.post(() -> {
            Stile s = new Stile(c);
            TextView t = s.scritta("Tocca il punto", 18, Stile.TESTO, true);
            t.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            t.setPadding(0, s.dp(90), 0, 0);
            t.setBackgroundColor(0x66000000);
            t.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    android.graphics.Point g = new android.graphics.Point();
                    w.getDefaultDisplay().getRealSize(g);
                    q.offer(new int[]{Math.round(e.getRawX() * 100 / g.x), Math.round(e.getRawY() * 100 / g.y)});
                }
                return true;
            });
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
            try { w.addView(t, p); velo[0] = t; } catch (RuntimeException x) { App.nota("Non riesco a chiedere il punto"); }
        });
        try { return q.poll(20, TimeUnit.SECONDS); }
        finally { filo.post(() -> { if (velo[0] != null && velo[0].isAttachedToWindow()) w.removeView(velo[0]); }); }
    }

    private static int[] grigi(Bitmap b) {
        int[] p = new int[b.getWidth() * b.getHeight()];
        b.getPixels(p, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        for (int i = 0; i < p.length; i++) p[i] = (Color.red(p[i]) * 3 + Color.green(p[i]) * 6 + Color.blue(p[i])) / 10;
        return p;
    }

    /** Il centro del ritaglio dentro la schermata, in percentuale, o null. Si confronta a un quarto della grandezza. */
    static int[] cerca(Bitmap schermata, Bitmap ritaglio) {
        Bitmap g = Bitmap.createScaledBitmap(schermata, schermata.getWidth() / 4, schermata.getHeight() / 4, true);
        Bitmap p = Bitmap.createScaledBitmap(ritaglio, Math.max(2, ritaglio.getWidth() / 4), Math.max(2, ritaglio.getHeight() / 4), true);
        int[] r = Cerca.trova(grigi(g), g.getWidth(), g.getHeight(), grigi(p), p.getWidth(), p.getHeight(), 18);
        return r == null ? null : new int[]{r[0] * 100 / g.getWidth(), r[1] * 100 / g.getHeight()};
    }
}
