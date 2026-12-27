package app.trofeo.scorciatoie;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.view.accessibility.AccessibilityEvent;

/**
 * Accessibilità, al minimo: sa solo QUALE app è davanti (non può leggere lo schermo né quello che scrivi)
 * e preme i tasti di sistema quando un'automazione lo chiede. Non salva e non manda niente.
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

    @Override protected void onServiceConnected() { vivo = this; }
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
