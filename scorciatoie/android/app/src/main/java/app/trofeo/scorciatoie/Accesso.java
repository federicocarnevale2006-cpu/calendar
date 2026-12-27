package app.trofeo.scorciatoie;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.ComponentName;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Accessibilità. Guarda lo schermo SOLO nel momento in cui un'automazione accesa lo chiede (cercare, toccare
 * o scrivere una cosa). Non salva e non manda niente; i campi password non si toccano.
 */
public final class Accesso extends AccessibilityService {
    private static volatile Accesso vivo;
    private static volatile String davanti = "";

    static String davanti() { return vivo == null ? "" : davanti; }

    /** False se l'accesso non è attivo o il telefono rifiuta. */
    static boolean premi(String quale) {
        Accesso a = vivo;
        if (a == null) return false;
        int g;
        switch (quale) {
            case "indietro": g = GLOBAL_ACTION_BACK; break;
            case "home": g = GLOBAL_ACTION_HOME; break;
            case "app recenti": g = GLOBAL_ACTION_RECENTS; break;
            case "tendina notifiche": g = GLOBAL_ACTION_NOTIFICATIONS; break;
            case "impostazioni rapide": g = GLOBAL_ACTION_QUICK_SETTINGS; break;
            case "menù spegnimento": g = GLOBAL_ACTION_POWER_DIALOG; break;
            case "blocca schermo": g = GLOBAL_ACTION_LOCK_SCREEN; break;
            case "schermata (screenshot)": g = GLOBAL_ACTION_TAKE_SCREENSHOT; break;
            default: return false;
        }
        return a.performGlobalAction(g);
    }

    /** Il primo elemento visibile (non password) con quel testo o descrizione. */
    private AccessibilityNodeInfo trova(String testo) {
        AccessibilityNodeInfo radice = getRootInActiveWindow();
        if (radice == null || testo.isEmpty()) return null;
        for (AccessibilityNodeInfo n : radice.findAccessibilityNodeInfosByText(testo))
            if (n.isVisibleToUser() && !n.isPassword()) return n;
        return null;
    }

    /** «sì» / «no»; "" se l'accesso non è attivo. */
    static String vede(String testo) {
        Accesso a = vivo;
        return a == null ? "" : a.trova(testo) != null ? "sì" : "no";
    }

    /** Preme «Invia» solo se davanti c'è WhatsApp, e solo il pulsante che si chiama esattamente così. */
    static void inviaWhatsapp() throws Exception {
        Accesso a = attivo();
        for (int prova = 0; prova < 10; prova++) {
            Thread.sleep(500);
            AccessibilityNodeInfo radice = a.getRootInActiveWindow();
            if (radice == null || !"com.whatsapp".contentEquals(String.valueOf(radice.getPackageName()))) continue;
            for (AccessibilityNodeInfo n : radice.findAccessibilityNodeInfosByText("Invia"))
                if (n.isVisibleToUser() && n.getContentDescription() != null && "Invia".equalsIgnoreCase(n.getContentDescription().toString())
                        && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        }
        throw new Exception("non trovo il pulsante Invia di WhatsApp: premilo tu");
    }

    // ---- tasti del volume ----

    private static volatile boolean vuoleVolume;
    private int premute;
    private String quale = "";
    private final android.os.Handler dopo = new android.os.Handler(android.os.Looper.getMainLooper());

    /** I tasti si ascoltano solo se un'automazione accesa li usa. */
    static void ascoltaVolume(boolean si) {
        vuoleVolume = si;
        Accesso a = vivo;
        if (a != null) a.applica();
    }

    private void applica() {
        android.accessibilityservice.AccessibilityServiceInfo i = getServiceInfo();
        if (i == null) return;
        int f = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        i.flags = vuoleVolume ? i.flags | f : i.flags & ~f;
        setServiceInfo(i);
    }

    private final Runnable conta = () -> {
        Motore.manda(this, new Regole.Evento("TASTO_VOLUME", "quale", quale, "volte", String.valueOf(premute)));
        premute = 0;
    };

    /** Guarda solo i due tasti del volume e non li blocca: il volume cambia come sempre. */
    @Override protected boolean onKeyEvent(android.view.KeyEvent k) {
        int c = k.getKeyCode();
        if (!vuoleVolume || (c != android.view.KeyEvent.KEYCODE_VOLUME_UP && c != android.view.KeyEvent.KEYCODE_VOLUME_DOWN)) return false;
        if (k.getAction() == android.view.KeyEvent.ACTION_DOWN && k.getRepeatCount() == 0) {
            String q = c == android.view.KeyEvent.KEYCODE_VOLUME_UP ? "su" : "giù";
            dopo.removeCallbacks(conta);
            if (!q.equals(quale)) premute = 0;
            quale = q;
            premute++;
            dopo.postDelayed(conta, 600);
        }
        return false;
    }

    static void toccaTesto(String testo) throws Exception {
        Accesso a = attivo();
        AccessibilityNodeInfo n = a.trova(testo);
        if (n == null) throw new Exception("non vedo «" + testo + "»");
        for (AccessibilityNodeInfo x = n; x != null; x = x.getParent())
            if (x.isClickable() && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        a.gesto(r.centerX(), r.centerY(), r.centerX(), r.centerY(), 60);
    }

    static void toccaPunto(int x, int y) throws Exception {
        Accesso a = attivo();
        DisplayMetrics m = a.misure();
        int px = Math.max(1, Math.min(m.widthPixels - 1, m.widthPixels * x / 100)), py = Math.max(1, Math.min(m.heightPixels - 1, m.heightPixels * y / 100));
        a.gesto(px, py, px, py, 60);
    }

    static void scorri(String verso) throws Exception {
        Accesso a = attivo();
        DisplayMetrics m = a.misure();
        int x = m.widthPixels / 2, y = m.heightPixels / 2, dx = m.widthPixels / 3, dy = m.heightPixels / 4;
        // «giù» = vedere cosa c'è più sotto: il dito va verso l'alto
        switch (verso) {
            case "giù": a.gesto(x, y + dy, x, y - dy, 300); break;
            case "su": a.gesto(x, y - dy, x, y + dy, 300); break;
            case "destra": a.gesto(x + dx, y, x - dx, y, 300); break;
            default: a.gesto(x - dx, y, x + dx, y, 300);
        }
    }

    static void scrivi(String testo) throws Exception {
        AccessibilityNodeInfo radice = attivo().getRootInActiveWindow();
        AccessibilityNodeInfo n = radice == null ? null : radice.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (n == null || !n.isEditable()) throw new Exception("nessun campo selezionato");
        if (n.isPassword()) throw new Exception("nei campi password non scrivo");
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, testo);
        if (!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) throw new Exception("il campo non accetta il testo");
    }

    private static Accesso attivo() throws Exception {
        Accesso a = vivo;
        if (a == null) throw new Exception("manca il permesso: Accessibilità");
        return a;
    }

    @SuppressWarnings("deprecation")
    private DisplayMetrics misure() {
        DisplayMetrics m = new DisplayMetrics();
        getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(m);
        return m;
    }

    private void gesto(int x0, int y0, int x1, int y1, int ms) throws Exception {
        Path p = new Path();
        p.moveTo(x0, y0);
        if (x0 != x1 || y0 != y1) p.lineTo(x1, y1);
        if (!dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null))
            throw new Exception("il telefono rifiuta il tocco");
    }

    @Override protected void onServiceConnected() {
        getMainExecutor().execute(this::applica); vivo = this; }
    @Override public void onDestroy() { vivo = null; super.onDestroy(); }
    @Override public void onInterrupt() { }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName(), k = e.getClassName();
        if (p == null || k == null) return;
        String app = p.toString();
        if (app.equals(davanti)) return;
        // conta solo le schermate vere: non tastiera, avvisi o finestrelle
        try { getPackageManager().getActivityInfo(new ComponentName(app, k.toString()), 0); }
        catch (Exception x) { return; }
        String prima = davanti;
        davanti = app;
        boolean serve = false;
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.quando)
            serve |= b.tipo.equals("APP_APERTA") || b.tipo.equals("APP_CHIUSA");
        if (!serve) return;
        if (!prima.isEmpty()) Motore.manda(this, new Regole.Evento("APP_CHIUSA", "app", prima));
        Motore.manda(this, new Regole.Evento("APP_APERTA", "app", app));
    }
}
