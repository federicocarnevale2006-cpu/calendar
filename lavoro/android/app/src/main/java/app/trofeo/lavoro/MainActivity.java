package app.trofeo.lavoro;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Mostra le schermate contenute nell'APK. Finche' non c'e' l'impronta (o il blocco schermo) si vedono solo sfocate e non
 * si possono toccare ne' leggere (nemmeno dai servizi di accessibilita'). Nessuna pagina esterna si apre qui.
 */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int MAX_PDF = 3 * 1024 * 1024;
    private static final long PAUSA_LIBERA = 60_000, PAUSA_SCELTA = 300_000;
    private WebView web;
    private TextView velo;                              // sta sopra le schermate mentre sono bloccate
    private Aggiornamento aggiornamento;
    private boolean sbloccato, daChiedere;              // daChiedere: chiedi l'impronta appena l'app e' davvero davanti
    private CancellationSignal richiestaInCorso;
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
        velo = new TextView(this);
        velo.setGravity(Gravity.CENTER);
        velo.setTextSize(17);
        velo.setTextColor(Color.WHITE);
        velo.setShadowLayer(12, 0, 0, Color.BLACK);
        velo.setBackgroundColor(0x40000000);
        velo.setClickable(true);                        // i tocchi si fermano qui
        velo.setFocusable(true);
        velo.setOnClickListener(v -> chiedi());        // il tocco rifa' sempre la richiesta, anche se una si era persa

        // nell'elenco delle app recenti non si vede il contenuto
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);

        FrameLayout root = new FrameLayout(this);
        root.addView(web);
        root.addView(velo);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets i = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        setContentView(root);
        blocca();
        web.loadUrl("https://" + HOST + "/index.html");
    }

    private void blocca() {
        sbloccato = false;
        // da Android 12 si vede l'app sfocata; prima non si puo' sfocare, quindi resta nascosta
        if (Build.VERSION.SDK_INT >= 31) web.setRenderEffect(RenderEffect.createBlurEffect(90, 90, Shader.TileMode.CLAMP));
        else web.setVisibility(View.INVISIBLE);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        InputMethodManager tastiera = getSystemService(InputMethodManager.class);
        if (tastiera != null) tastiera.hideSoftInputFromWindow(web.getWindowToken(), 0);
        web.clearFocus();
        velo.setText("Tocca per sbloccare");
        velo.setVisibility(View.VISIBLE);
        velo.requestFocus();
    }

    private void mostra() {
        sbloccato = true;
        velo.setVisibility(View.GONE);
        if (Build.VERSION.SDK_INT >= 31) web.setRenderEffect(null);
        web.setVisibility(View.VISIBLE);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    private void annulla() {
        CancellationSignal c = richiestaInCorso;
        richiestaInCorso = null;                        // le risposte della richiesta vecchia non contano piu'
        if (c != null) c.cancel();
    }

    private void chiedi() {
        if (sbloccato) return;
        if (!getSystemService(KeyguardManager.class).isDeviceSecure()) {
            Toast.makeText(this, "Metti un blocco schermo al telefono per proteggere Lavoro", Toast.LENGTH_LONG).show();
            mostra();
            return;
        }
        annulla();
        final CancellationSignal questa = new CancellationSignal();
        richiestaInCorso = questa;
        new BiometricPrompt.Builder(this)
                .setTitle("Lavoro")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(questa, getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        if (richiestaInCorso != questa) return;
                        richiestaInCorso = null;
                        mostra();
                        consegnaRimasta();
                    }
                    @Override
                    public void onAuthenticationError(int codice, CharSequence testo) {
                        if (richiestaInCorso == questa) richiestaInCorso = null;
                    }
                });
    }

    /** Chiede da sola una volta per ogni rientro, e solo quando il telefono e' sbloccato e l'app e' davanti. */
    private void chiediSeTocca() {
        if (!daChiedere || sbloccato || !hasWindowFocus() || getSystemService(KeyguardManager.class).isKeyguardLocked()) return;
        daChiedere = false;
        chiedi();
    }

    @Override
    protected void onStart() {
        super.onStart();
        long limite = scelta != null ? PAUSA_SCELTA : PAUSA_LIBERA;
        if (sbloccato && uscito > 0 && SystemClock.elapsedRealtime() - uscito > limite) {
            blocca();
        }
        uscito = 0;
        daChiedere = true;
    }

    @Override
    public void onWindowFocusChanged(boolean davanti) {
        super.onWindowFocusChanged(davanti);
        if (davanti) chiediSeTocca();
    }

    @Override
    protected void onStop() {
        uscito = SystemClock.elapsedRealtime();
        // schermo spento: la richiesta aperta andrebbe persa (con lo schermo acceso puo' essere la finestra del PIN)
        PowerManager schermo = getSystemService(PowerManager.class);
        if (schermo != null && !schermo.isInteractive()) annulla();
        super.onStop();
    }

    /** «Indietro»: prima chiude le finestre dell'app e torna alla schermata principale, poi esce come sempre. */
    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (!sbloccato) { super.onBackPressed(); return; }
        web.evaluateJavascript("!!(window.__indietro&&window.__indietro())", chiusa -> { if (!"true".equals(chiusa)) MainActivity.super.onBackPressed(); });
    }

    void scegli(String tipo) {
        if (!sbloccato) return;
        scelta = tipo;
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("copia".equals(tipo) ? "*/*" : "application/pdf"), Telefono.SCEGLI);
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
    protected void onResume() { super.onResume(); web.onResume(); chiediSeTocca(); }
}
