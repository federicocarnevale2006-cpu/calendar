package app.trofeo.lavoro;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Mostra le schermate contenute nell'APK, dopo l'impronta (o il blocco schermo). Nessuna pagina esterna si apre qui. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int MAX_PDF = 3 * 1024 * 1024;
    private static final long PAUSA_LIBERA = 60_000, PAUSA_SCELTA = 300_000;
    private WebView web;
    private Button sblocca;
    private Aggiornamento aggiornamento;
    private boolean sbloccato, caricata, chiedendo;
    private long uscito;
    private String scelta;                              // "busta" o "modulo" mentre si sceglie un file

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) scelta = state.getString("scelta");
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
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return loader.shouldInterceptRequest(r.getUrl()); }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !HOST.equals(r.getUrl().getHost()); }
        });
        aggiornamento = new Aggiornamento(this, web);
        web.addJavascriptInterface(aggiornamento, "Aggiorna");
        web.addJavascriptInterface(new Telefono(this), "Telefono");
        web.setVisibility(View.INVISIBLE);
        sblocca = new Button(this);
        sblocca.setText("Sblocca Lavoro");
        sblocca.setOnClickListener(v -> chiedi());

        // nell'elenco delle app recenti non si vede il contenuto
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);

        FrameLayout root = new FrameLayout(this);
        root.addView(web);
        root.addView(sblocca, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);
    }

    private void mostra() {
        sbloccato = true;
        sblocca.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        if (!caricata) { caricata = true; web.loadUrl("https://" + HOST + "/index.html"); }
    }

    private void chiedi() {
        if (sbloccato || chiedendo) return;
        if (!getSystemService(KeyguardManager.class).isDeviceSecure()) {
            Toast.makeText(this, "Metti un blocco schermo al telefono per proteggere Lavoro", Toast.LENGTH_LONG).show();
            mostra();
            return;
        }
        chiedendo = true;
        new BiometricPrompt.Builder(this)
                .setTitle("Lavoro")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(new CancellationSignal(), getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { chiedendo = false; mostra(); consegnaRimasta(); }
                    @Override
                    public void onAuthenticationError(int codice, CharSequence testo) { chiedendo = false; }
                });
    }

    @Override
    protected void onStart() {
        super.onStart();
        long limite = scelta != null ? PAUSA_SCELTA : PAUSA_LIBERA;
        if (sbloccato && uscito > 0 && SystemClock.elapsedRealtime() - uscito > limite) {
            sbloccato = false;
            web.setVisibility(View.INVISIBLE);
            sblocca.setVisibility(View.VISIBLE);
        }
        uscito = 0;
        chiedi();
    }

    @Override
    protected void onStop() {
        uscito = SystemClock.elapsedRealtime();
        super.onStop();
    }

    void scegli(String tipo) {
        if (!sbloccato) return;
        scelta = tipo;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf"), Telefono.SCEGLI);
    }

    private String rimasta;                             // file scelto mentre l'app era di nuovo bloccata
    private void consegnaRimasta() { if (rimasta != null) { pagina(rimasta); rimasta = null; } }

    @Override
    protected void onActivityResult(int richiesta, int esito, Intent dati) {
        super.onActivityResult(richiesta, esito, dati);
        String tipo = scelta;
        scelta = null;
        if (richiesta != Telefono.SCEGLI || tipo == null || esito != RESULT_OK || dati == null || dati.getData() == null) return;
        String b64 = "";
        try (InputStream in = getContentResolver().openInputStream(dati.getData()); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0 && out.size() <= MAX_PDF) out.write(buf, 0, n);
            if (out.size() <= MAX_PDF) b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) { b64 = ""; }
        String js = "window.__pdf&&window.__pdf('" + tipo + "','" + b64 + "')";
        if (sbloccato) pagina(js); else rimasta = js;
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("scelta", scelta);
    }

    void pagina(String js) { runOnUiThread(() -> web.evaluateJavascript(js, null)); }

    @Override
    protected void onDestroy() {
        aggiornamento.chiudi();
        super.onDestroy();
    }

    @Override
    protected void onPause() { web.onPause(); super.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); }
}
