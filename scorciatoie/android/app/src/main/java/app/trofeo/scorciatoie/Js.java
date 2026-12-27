package app.trofeo.scorciatoie;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebSettings;
import android.webkit.WebView;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/**
 * Esegue un pezzetto di JavaScript chiuso in una scatola: niente rete, niente file, nessun collegamento con l'app.
 * Il codice vede solo «testo» e le variabili «v», e restituisce un valore con «return».
 */
final class Js {
    private Js() { }

    @SuppressWarnings("SetJavaScriptEnabled")
    static String esegui(Context c, String codice, String testo, java.util.Map<String, String> variabili) throws Exception {
        String prova = "(function(){var testo=" + org.json.JSONObject.quote(testo) + ",v=" + new org.json.JSONObject(variabili) + ";\n" + codice + "\n})()";
        SynchronousQueue<String> esito = new SynchronousQueue<>();
        WebView[] w = new WebView[1];
        Handler qui = new Handler(Looper.getMainLooper());
        qui.post(() -> {
            try {
                w[0] = new WebView(c);
                WebSettings s = w[0].getSettings();
                s.setJavaScriptEnabled(true);
                s.setBlockNetworkLoads(true);
                s.setAllowFileAccess(false);
                s.setAllowContentAccess(false);
                w[0].evaluateJavascript(prova, r -> esito.offer(r == null ? "null" : r));
            } catch (RuntimeException e) { esito.offer("errore"); }
        });
        try {
            String r = esito.poll(5, TimeUnit.SECONDS);
            if (r == null) throw new Exception("il codice non finisce");
            if (r.equals("errore")) throw new Exception("JavaScript non disponibile");
            if (r.equals("null")) return "";
            Object o = new org.json.JSONTokener(r).nextValue();
            return String.valueOf(o);
        } finally { qui.post(() -> { if (w[0] != null) w[0].destroy(); }); }
    }
}
