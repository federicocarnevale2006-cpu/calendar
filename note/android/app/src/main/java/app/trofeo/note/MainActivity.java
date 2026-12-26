package app.trofeo.note;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.provider.MediaStore;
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

import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.security.SecureRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mostra le schermate contenute nell'APK. Finche' non c'e' l'impronta (o il blocco schermo) si vedono solo sfocate e non
 * si possono toccare ne' leggere (nemmeno dai servizi di accessibilita'). Nessuna pagina esterna si apre qui.
 */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int MAX_COPIA = 40 * 1024 * 1024, LATO_FOTO = 1280;
    private static final long PAUSA_LIBERA = 60_000, PAUSA_SCELTA = 300_000;
    private WebView web;
    private TextView velo;                              // sta sopra le schermate mentre sono bloccate
    private Aggiornamento aggiornamento;
    private boolean sbloccato, daChiedere;              // daChiedere: chiedi l'impronta appena l'app e' davvero davanti
    private CancellationSignal richiestaInCorso;
    private long uscito;
    private String scelta;                              // "foto", "scatto" o "copia" mentre si sceglie qualcosa
    private Detta detta;
    private String daAprire = "";                       // la nota della notifica toccata
    private final ExecutorService lavoro = Executors.newSingleThreadExecutor();

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) scelta = state.getString("scelta");
        else leggiNota(getIntent());
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/foto/", id -> {                 // le foto, decifrate al momento
                    try { return new WebResourceResponse("image/jpeg", null, new ByteArrayInputStream(Archivio.leggiFoto(this, id))); }
                    catch (Exception e) { return new WebResourceResponse("text/plain", "utf-8", 404, "Non trovata", null, new ByteArrayInputStream(new byte[0])); }
                })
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
        detta = new Detta(this, st -> pagina("window.__voceStato&&window.__voceStato('" + st + "')"),
                t -> pagina("window.__voce&&window.__voce(" + org.json.JSONObject.quote(t) + ")"));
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
            Toast.makeText(this, "Metti un blocco schermo al telefono per proteggere le Note", Toast.LENGTH_LONG).show();
            mostra();
            return;
        }
        annulla();
        final CancellationSignal questa = new CancellationSignal();
        richiestaInCorso = questa;
        new BiometricPrompt.Builder(this)
                .setTitle("Note")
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
        detta.ferma();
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

    private File scatto() {
        File dir = new File(getCacheDir(), "scatto");
        if (!dir.isDirectory() && !dir.mkdirs()) return null;
        return new File(dir, "scatto.jpg");
    }

    /** Galleria, fotocamera o file della copia: l'app riceve solo cio' che scegli tu. */
    void scegli(String tipo) {
        if (!sbloccato) return;
        Intent i;
        if ("scatto".equals(tipo)) {
            File f = scatto();
            if (f == null) return;
            if (f.exists()) f.delete();                 // il file di passaggio dello scatto precedente
            Uri u = FileProvider.getUriForFile(this, getPackageName() + ".aggiornamento", f);
            i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, u)
                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(android.content.ClipData.newRawUri("", u));
        } else if ("foto".equals(tipo)) {
            i = Build.VERSION.SDK_INT >= 33 ? new Intent(MediaStore.ACTION_PICK_IMAGES)
                    : new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        } else i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        scelta = tipo;
        try { startActivityForResult(i, Telefono.SCEGLI); }
        catch (Exception e) { scelta = null; Toast.makeText(this, "Sul telefono manca un'app per farlo", Toast.LENGTH_LONG).show(); }
    }

    private String rimasta;                             // risultato arrivato mentre l'app era di nuovo bloccata
    private void consegnaRimasta() { if (rimasta != null) { pagina(rimasta); rimasta = null; } }
    private void consegna(String js) { runOnUiThread(() -> { if (sbloccato) pagina(js); else rimasta = js; }); }

    @Override
    protected void onActivityResult(int richiesta, int esito, Intent dati) {
        super.onActivityResult(richiesta, esito, dati);
        String tipo = scelta;
        scelta = null;
        if (richiesta != Telefono.SCEGLI || tipo == null) return;
        boolean ok = esito == RESULT_OK;
        if ("copia".equals(tipo)) {
            Uri u = ok && dati != null ? dati.getData() : null;
            if (u != null) lavoro.execute(() -> consegna("window.__copia&&window.__copia('" + leggiCopia(u) + "')"));
            return;
        }
        File f = "scatto".equals(tipo) ? scatto() : null;
        Uri u = dati == null ? null : dati.getData();
        if (!ok || (f == null && u == null)) { if (f != null && f.exists()) f.delete(); return; }
        lavoro.execute(() -> {
            String id = salvaFoto(f != null ? ImageDecoder.createSource(f) : ImageDecoder.createSource(getContentResolver(), u));
            if (f != null && f.exists()) f.delete();     // lo scatto in chiaro non resta in giro
            consegna("window.__foto&&window.__foto('" + id + "')");
        });
    }

    private String leggiCopia(Uri u) {
        try (InputStream in = getContentResolver().openInputStream(u); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0 && out.size() <= MAX_COPIA) out.write(buf, 0, n);
            return out.size() <= MAX_COPIA ? Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) : "";
        } catch (Exception | OutOfMemoryError e) { return ""; }
    }

    /** Ridisegna la foto piu' piccola (cosi' spariscono anche posizione e altri dati nascosti) e la salva cifrata. */
    private String salvaFoto(ImageDecoder.Source da) {
        try {
            Bitmap b = ImageDecoder.decodeBitmap(da, (dec, info, src) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight(), lato = Math.max(w, h);
                if (lato > LATO_FOTO) dec.setTargetSize(Math.max(1, w * LATO_FOTO / lato), Math.max(1, h * LATO_FOTO / lato));
                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 82, out);
            byte[] caso = new byte[12];
            new SecureRandom().nextBytes(caso);
            StringBuilder id = new StringBuilder();
            for (byte x : caso) id.append(String.format("%02x", x & 255));
            Archivio.scriviFoto(this, id.toString(), out.toByteArray());
            return id.toString();
        } catch (Exception | OutOfMemoryError e) { return ""; }
    }

    private void leggiNota(Intent i) {
        String id = i == null ? null : i.getStringExtra("nota");
        if (Regole.idValido(id)) daAprire = id;
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        leggiNota(i);
        if (!daAprire.isEmpty()) pagina("window.__apri&&window.__apri()");
    }

    synchronized String daAprire() { String id = daAprire; daAprire = ""; return id; }

    void detta(boolean si) { if (sbloccato || !si) detta.ascolta(si); }

    @Override
    public void onRequestPermissionsResult(int richiesta, String[] permessi, int[] esiti) {
        super.onRequestPermissionsResult(richiesta, permessi, esiti);
        if (richiesta == Detta.RICHIESTA) detta.permesso(esiti.length > 0 && esiti[0] == PackageManager.PERMISSION_GRANTED);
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
        detta.chiudi();
        lavoro.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onPause() { web.onPause(); super.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); chiediSeTocca(); }
}
