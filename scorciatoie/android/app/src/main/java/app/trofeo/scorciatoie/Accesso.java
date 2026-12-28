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

    private static volatile boolean vuoleClic, vuoleTesto, vuolePopup;

    /** Tocchi, testi e pop-up si ascoltano solo se un'automazione accesa li usa. */
    static void ascoltaSchermo(boolean clic, boolean testo, boolean popup) {
        vuoleClic = clic; vuoleTesto = testo; vuolePopup = popup;
        Accesso a = vivo;
        if (a != null) a.applica();
    }

    private static volatile boolean vuoleTastiera;
    private boolean tastieraAperta;

    static void ascoltaTastiera(boolean si) {
        vuoleTastiera = si;
        Accesso a = vivo;
        if (a != null) a.applica();
    }

    /** «visibile» / «nascosta»; "" se l'accesso non è attivo. */
    static String tastiera() {
        Accesso a = vivo;
        return a == null || !vuoleTastiera ? "" : a.tastieraVisibile() ? "visibile" : "nascosta";
    }

    private boolean tastieraVisibile() {
        for (android.view.accessibility.AccessibilityWindowInfo w : getWindows())
            if (w.getType() == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD) return true;
        return false;
    }

    /** Il testo che si vede (mai i campi password), al massimo 500 caratteri. */
    static String leggiSchermo() throws Exception {
        AccessibilityNodeInfo radice = attivo().getRootInActiveWindow();
        if (radice == null) throw new Exception("non riesco a leggere lo schermo");
        StringBuilder b = new StringBuilder();
        java.util.ArrayDeque<AccessibilityNodeInfo> coda = new java.util.ArrayDeque<>();
        coda.add(radice);
        for (int visti = 0; !coda.isEmpty() && visti < 2000 && b.length() < 500; visti++) {
            AccessibilityNodeInfo n = coda.removeFirst();
            if (n.isPassword()) continue;
            CharSequence t = n.getText() != null ? n.getText() : n.getContentDescription();
            if (t != null && t.length() > 0 && n.isVisibleToUser()) b.append(t).append('\n');
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo x = n.getChild(i);
                if (x != null) coda.add(x);
            }
        }
        String s = b.toString().trim();
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    private void applica() {
        android.accessibilityservice.AccessibilityServiceInfo i = getServiceInfo();
        if (i == null) return;
        i.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                | (vuoleClic ? AccessibilityEvent.TYPE_VIEW_CLICKED : 0)
                | (vuoleTesto ? AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED : 0)
                | (vuolePopup ? AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED : 0)
                | (vuoleTastiera ? AccessibilityEvent.TYPE_WINDOWS_CHANGED : 0);
        int f = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        i.flags = vuoleVolume || vuoleCuffie ? i.flags | f : i.flags & ~f;
        int w = android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        i.flags = vuoleTastiera ? i.flags | w : i.flags & ~w;
        setServiceInfo(i);
    }

    private final Runnable conta = () -> {
        Motore.manda(this, new Regole.Evento("TASTO_VOLUME", "quale", quale, "volte", String.valueOf(premute)));
        premute = 0;
    };

    /** Guarda solo i due tasti del volume e non li blocca: il volume cambia come sempre. */
    @Override protected boolean onKeyEvent(android.view.KeyEvent k) {
        int c = k.getKeyCode();
        if (vuoleCuffie && k.getAction() == android.view.KeyEvent.ACTION_DOWN && k.getRepeatCount() == 0) {
            String tasto = c == android.view.KeyEvent.KEYCODE_HEADSETHOOK || c == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ? "play/pausa"
                    : c == android.view.KeyEvent.KEYCODE_MEDIA_NEXT ? "avanti" : c == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS ? "indietro" : null;
            if (tasto != null) Motore.manda(this, new Regole.Evento("TASTO_CUFFIE", "quale", tasto));
        }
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

    /** Una foto dello schermo, solo in memoria. Le finestre protette (banca ecc.) vengono nere. */
    static android.graphics.Bitmap scatta() throws Exception {
        Accesso a = attivo();
        java.util.concurrent.ArrayBlockingQueue<Object> q = new java.util.concurrent.ArrayBlockingQueue<>(1);
        a.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, a.getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult r) {
                android.hardware.HardwareBuffer h = r.getHardwareBuffer();
                android.graphics.Bitmap b = android.graphics.Bitmap.wrapHardwareBuffer(h, r.getColorSpace());
                q.offer(b == null ? "vuota" : b.copy(android.graphics.Bitmap.Config.ARGB_8888, false));
                h.close();
            }
            @Override public void onFailure(int codice) { q.offer("rifiutata"); }
        });
        Object x = q.poll(5, java.util.concurrent.TimeUnit.SECONDS);
        if (x instanceof android.graphics.Bitmap) return (android.graphics.Bitmap) x;
        throw new Exception("non riesco a guardare lo schermo: spegni e riaccendi l'accessibilità di Scorciatoie");
    }

    private static volatile boolean vuoleCuffie;
    static void ascoltaCuffie(boolean si) {
        if (si == vuoleCuffie) return;
        vuoleCuffie = si;
        if (vivo != null) vivo.applica();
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

    private String schermata = "", appSchermata = "";
    private final java.util.Set<String> presenti = new java.util.HashSet<>();
    private final Runnable cercaTesti = this::testiComparsi;
    private boolean inAttesa;

    private boolean serve(String... tipi) {
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.quando)
            for (String t : tipi) if (b.tipo.equals(t)) return true;
        return false;
    }

    /** I testi aspettati: parte solo quando passano da «non c'è» a «c'è». */
    private void testiComparsi() {
        inAttesa = false;
        AccessibilityNodeInfo radice = getRootInActiveWindow();
        if (radice == null || radice.getPackageName() == null) return;
        String app = radice.getPackageName().toString();
        if (app.equals(getPackageName())) return;
        java.util.Set<String> ora = new java.util.HashSet<>();
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.quando) {
            if (!b.tipo.equals("TESTO_COMPARE") || b.s("contiene").isEmpty()) continue;
            if (!b.s("app").isEmpty() && !b.s("app").equals(app)) continue;
            String k = app + "|" + b.s("contiene");
            if (!ora.contains(k) && trova(b.s("contiene")) != null) {
                ora.add(k);
                if (!presenti.contains(k)) Motore.manda(this, new Regole.Evento("TESTO_COMPARE", "app", app, "cercato", b.s("contiene"), "testo", b.s("contiene")));
            }
        }
        presenti.clear();
        presenti.addAll(ora);
    }

    private static String scritte(AccessibilityEvent e) {
        StringBuilder b = new StringBuilder();
        for (CharSequence x : e.getText()) if (x != null) b.append(x).append(' ');
        if (e.getContentDescription() != null) b.append(e.getContentDescription());
        String s = b.toString().trim();
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (vuoleTastiera) {
            boolean ora = tastieraVisibile();
            if (ora != tastieraAperta) {
                tastieraAperta = ora;
                Motore.manda(this, new Regole.Evento(ora ? "TASTIERA_ON" : "TASTIERA_OFF"));
            }
            if (e.getEventType() == AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;
        }
        CharSequence p = e.getPackageName(), k = e.getClassName();
        if (p == null) return;
        String app = p.toString();
        int tipo = e.getEventType();
        if (vuoleTesto && !inAttesa && (tipo == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED || tipo == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)) {
            inAttesa = true;
            dopo.postDelayed(cercaTesti, 700);
        }
        if (tipo == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (vuoleClic && !e.isPassword() && !app.equals(getPackageName())) Motore.manda(this, new Regole.Evento("CLIC", "app", app, "testo", scritte(e)));
            return;
        }
        if (tipo == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            if (vuolePopup && k != null && k.toString().contains("Toast") && !app.equals(getPackageName()))
                Motore.manda(this, new Regole.Evento("POPUP", "app", app, "testo", scritte(e)));
            return;
        }
        if (tipo != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || k == null) return;
        // conta solo le schermate vere: non tastiera, avvisi o finestrelle
        try { getPackageManager().getActivityInfo(new ComponentName(app, k.toString()), 0); }
        catch (Exception x) { return; }
        String nome = k.toString();
        if (!nome.equals(schermata) || !app.equals(appSchermata)) {
            if (serve("ATTIVITA_APERTA", "ATTIVITA_CHIUSA")) {
                if (!schermata.isEmpty()) Motore.manda(this, new Regole.Evento("ATTIVITA_CHIUSA", "app", appSchermata, "schermata", schermata));
                Motore.manda(this, new Regole.Evento("ATTIVITA_APERTA", "app", app, "schermata", nome));
            }
            schermata = nome;
            appSchermata = app;
        }
        if (app.equals(davanti)) return;
        String prima = davanti;
        davanti = app;
        if (!serve("APP_APERTA", "APP_CHIUSA")) return;
        if (!prima.isEmpty()) Motore.manda(this, new Regole.Evento("APP_CHIUSA", "app", prima));
        Motore.manda(this, new Regole.Evento("APP_APERTA", "app", app));
    }
}
