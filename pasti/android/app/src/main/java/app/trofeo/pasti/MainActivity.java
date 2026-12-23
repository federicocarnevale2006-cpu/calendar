package app.trofeo.pasti;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

/** Mostra le schermate contenute nell'APK. Nessuna pagina esterna si puo' aprire qui dentro. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private WebView web;
    private Aggiornamento aggiornamento;
    private Voce voce;
    private Ascolto ascolto;
    /** Pasti e' davanti: il timer lo suona la pagina, non serve la notifica. */
    static volatile boolean davanti;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOST.equals(r.getUrl().getHost());
            }
        });

        aggiornamento = new Aggiornamento(this, web);
        // edizione «Ricette»: nessun collegamento per scaricare o installare aggiornamenti
        if (!getResources().getBoolean(R.bool.solo_ricette)) web.addJavascriptInterface(aggiornamento, "Aggiorna");
        ascolto = new Ascolto(this,
                stato -> pagina("window.__ascolto&&window.__ascolto(" + JSONObject.quote(stato) + ")"),
                frasi -> pagina("window.__sentito&&window.__sentito(" + JSONObject.quote(frasi) + ")"));
        voce = new Voce(this, ok -> pagina("window.__voce&&window.__voce(" + ok + ")"), ascolto::sospendi);
        web.addJavascriptInterface(new Telefono(this, voce, ascolto), "Telefono");

        // Android 15 disegna sotto le barre di sistema: si lascia lo spazio (anche per la tastiera)
        FrameLayout root = new FrameLayout(this);
        root.addView(web);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);
        web.loadUrl("https://" + HOST + "/index.html");
    }

    private void pagina(String js) { runOnUiThread(() -> web.evaluateJavascript(js, null)); }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override
    public void onRequestPermissionsResult(int richiesta, String[] permessi, int[] esiti) {
        super.onRequestPermissionsResult(richiesta, permessi, esiti);
        if (richiesta == Ascolto.RICHIESTA) ascolto.permesso(esiti.length > 0 && esiti[0] == android.content.pm.PackageManager.PERMISSION_GRANTED);
        if (richiesta == Telefono.RICHIESTA) {
            boolean ok = esiti.length > 0 && esiti[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
            web.evaluateJavascript("window.__notifiche&&window.__notifiche(" + ok + ")", null);
        }
    }

    @Override
    protected void onDestroy() {
        aggiornamento.chiudi();
        voce.chiudi();
        ascolto.chiudi();
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        davanti = false;
        voce.taci();
        ascolto.pausa(true);
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        davanti = true;
        ascolto.pausa(false);
        web.onResume();
    }
}
