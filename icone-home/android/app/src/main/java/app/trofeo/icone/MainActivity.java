package app.trofeo.icone;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.role.RoleManager;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** La home: pagine con app, cartelle e widget da spostare col dito, «Cerca», barra in basso, effetto vetro. */
public class MainActivity extends Activity {
    private static final class Voce {
        String id, nome;
        ComponentName dove;
        UserHandle utente;
        Drawable originale;
        Drawable pulita;   // l'icona com'e' nell'app, prima che il telefono la rivesta
        Bitmap icona;      // ridisegnata quando serve, con l'aspetto di adesso
        Tinta.Strati strati;   // disegno staccato dal fondo: si calcola una volta sola
    }

    private static final int CHIEDI_WIDGET = 1, CONFIGURA_WIDGET = 2, SCEGLI_FOTO = 3, SCEGLI_FILE = 4;
    private static final long OGNI = 60 * 60_000L;          // un controllo all'ora al massimo
    private static final long RIPROPONI = 6 * 60 * 60_000L; // dopo «Più tardi»

    private final ExecutorService dietro = Executors.newSingleThreadExecutor();
    private final Handler davanti = new Handler(Looper.getMainLooper());
    private final List<Voce> voci = new ArrayList<>();
    private final List<Voce> trovate = new ArrayList<>();
    private LauncherApps app;
    private AppWidgetManager widget;
    private Ospite ospite;
    private Casa casa;
    private View alone;                  // il riquadro che dice «qui nasce una cartella»
    private Casa.Cosa sottoAlDito;       // l'app o la cartella che l'alone sta segnando
    private static final android.animation.TimeInterpolator MORBIDO = new android.view.animation.PathInterpolator(0.2f, 0.8f, 0.2f, 1);
    private Colore colore;
    private boolean grandi, scurisci;
    private int grandezza = 40;          // quanto sono grandi le icone (cursore in Impostazioni)
    private View ombra;                                        // lo sfondo scurito a richiesta
    private boolean daRidipingere;

    private FrameLayout radice;
    private LinearLayout pagina, barra, cassetto;
    private Pagine pagine;
    private TextView puntini, pillola, cestino, tastoNuova;
    private ImageView sfondo, fantasma;
    private FrameLayout velo;                                  // la cartella aperta
    private EditText cerca;
    private Cornice cornice;
    private boolean toccando, daMostrare;
    private Pannello aperto;                                   // il menu o la finestra a video
    private int altoSicuro, bassoSicuro;                       // le fasce di sistema (e la tastiera)

    // la modifica della home
    private boolean modifica;
    private FrameLayout palco;                                 // dove stanno le pagine
    private TextView nuovaPagina;
    private int sopraScheda, grigliaAlta, altaScheda;          // la home in piccolo dentro la scheda
    private int altaNormale;                                   // quanto e' alta la griglia sulla home
    private int extra;                                         // pagine vuote aggiunte mentre si modifica
    private int presaPagina = -1;
    private final Set<Casa.Cosa> scelte = new LinkedHashSet<>();
    private LinearLayout testata, azioni;
    private ImageView casetta;
    private int giro, nuova, inArrivo = -1;
    private long controllato, proposto;
    private boolean inCorso, letto;
    private float partenzaX, partenzaY, ditoX, ditoY;
    private Aggiornamento aggiornamento;
    private final Vetro vetro = new Vetro();
    private int trasparenza;

    // il trascinamento in corso
    private Casa.Cosa presa;
    private String daCartella;                                 // app presa da una cartella o dall'elenco
    private View vistaPresa;
    private boolean mosso;
    private float scartoX, scartoY;
    private int versoPagina;
    private final Runnable volta = this::voltaPagina;
    private final Runnable voltaScheda = this::scambia;

    private final LauncherApps.Callback cambi = new LauncherApps.Callback() {
        @Override public void onPackageAdded(String p, UserHandle u) { ricarica(); }
        @Override public void onPackageRemoved(String p, UserHandle u) {
            dimentica(p, u);
            ricarica();
        }
        @Override public void onPackageChanged(String p, UserHandle u) { ricarica(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { ricarica(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { ricarica(); }
    };

    @Override protected void onCreate(Bundle stato) {
        super.onCreate(stato);
        app = getSystemService(LauncherApps.class);
        widget = AppWidgetManager.getInstance(this);
        ospite = new Ospite(getApplicationContext());
        aggiornamento = new Aggiornamento(this);
        leggiAspetto();
        casa = Casa.leggi(getSharedPreferences("home", MODE_PRIVATE).getString("casa", null));
        vetro.sfoca = getSharedPreferences("home", MODE_PRIVATE).getInt("vetro_sfoca", 55);
        vetro.chiaro = getSharedPreferences("home", MODE_PRIVATE).getInt("vetro_chiaro", 20);
        trasparenza = getSharedPreferences("home", MODE_PRIVATE).getInt("vetro_icone", 20);
        if (stato != null) inArrivo = stato.getInt("inArrivo", -1);
        costruisci();
        pagine.pagina = casa.principale;
        app.registerCallback(cambi, davanti);
        caricaSfondo();
        carica();
    }

    @Override protected void onSaveInstanceState(Bundle stato) {
        super.onSaveInstanceState(stato);
        stato.putInt("inArrivo", inArrivo);
    }

    @Override protected void onStart() {
        super.onStart();
        try {
            ospite.startListening();
        } catch (RuntimeException e) {
            // un widget guasto di un'altra app non deve far cadere la home
        }
    }

    @Override protected void onStop() {
        super.onStop();
        try {
            ospite.stopListening();
        } catch (RuntimeException e) {
            // come sopra
        }
    }

    @Override protected void onDestroy() {
        app.unregisterCallback(cambi);
        davanti.removeCallbacksAndMessages(null);
        dietro.shutdownNow();
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // tasto Home: si chiude tutto e si torna alla pagina principale
        if (aperto != null || cornice != null || cassetto.getVisibility() == View.VISIBLE || velo != null) {
            chiudiCornice();
            chiudiPannello();
            chiudiCassetto();
            chiudiCartella();
        } else if (modifica) esciModifica();
        else pagine.vai(casa.principale, true);
    }

    @Override public void onBackPressed() {
        if (aperto != null) chiudiPannello();
        else if (cornice != null) chiudiCornice();
        else if (cassetto.getVisibility() == View.VISIBLE) chiudiCassetto();
        else if (velo != null) chiudiCartella();
        else if (modifica) esciModifica();
        else if (!predefinita()) finishAndRemoveTask();
        // come home predefinita e' il fondo
    }

    /** Qui passano tutti i tocchi: il trascinamento e lo scorrimento verso l'alto. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        ditoX = e.getRawX();
        ditoY = e.getRawY();
        int cosa = e.getActionMasked();
        if (cosa == MotionEvent.ACTION_DOWN) toccando = true;
        else if (cosa == MotionEvent.ACTION_UP || cosa == MotionEvent.ACTION_CANCEL) {
            toccando = false;
            if (daMostrare) davanti.post(() -> {
                if (!daMostrare || toccando || presa != null) return;
                daMostrare = false;
                mostra();
            });
        }
        if (presaPagina >= 0) {
            if (cosa == MotionEvent.ACTION_MOVE) trascinaPagina();
            else if (cosa == MotionEvent.ACTION_UP || cosa == MotionEvent.ACTION_CANCEL) lasciaPagina();
            return true;
        }
        if (presa != null) {
            if (cosa == MotionEvent.ACTION_MOVE) trascina();
            else if (cosa == MotionEvent.ACTION_UP) lascia();
            else if (cosa == MotionEvent.ACTION_CANCEL) annullaPresa();
            return true;
        }
        if (cosa == MotionEvent.ACTION_DOWN) {
            partenzaX = ditoX;
            partenzaY = ditoY;
        } else if (cosa == MotionEvent.ACTION_UP && cassetto.getVisibility() != View.VISIBLE && velo == null
                && aperto == null && cornice == null
                && !modifica) {
            float su = partenzaY - ditoY;
            if (partenzaY > radice.getHeight() * 0.55f && su > dp(90) && su > 2 * Math.abs(ditoX - partenzaX)) {
                e.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(e);
                apriCassetto();
                return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }

    // ---------------------------------------------------------------- schermata

    private void costruisci() {
        radice = new FrameLayout(this);
        sfondo = new ImageView(this);
        sfondo.setScaleType(ImageView.ScaleType.MATRIX);
        radice.addView(sfondo, new FrameLayout.LayoutParams(-1, -1));
        ombra = new View(this);
        ombra.setBackgroundColor(0x70000000);
        ombra.setVisibility(scurisci ? View.VISIBLE : View.GONE);
        radice.addView(ombra, new FrameLayout.LayoutParams(-1, -1));
        pagina = colonna();

        testata = colonna();
        testata.setGravity(Gravity.CENTER_HORIZONTAL);
        testata.addView(testo("Trascina per cambiare l'ordine delle schermate.", 14));
        casetta = tondo(Simbolo.CASA, "Pagina principale", 30);
        casetta.setOnClickListener(v -> {
            if (pagine.pagina >= casa.pagine()) {
                dillo("La pagina e' vuota: mettici prima qualcosa");
                return;
            }
            casa.principale = pagine.pagina;
            salva();
            puntini();
        });
        nuovaPagina = testo("+", 20);
        nuovaPagina.setContentDescription("Aggiungi una pagina");
        nuovaPagina.setOnClickListener(v -> {
            if (totale() > casa.pagine()) return;   // ce n'e' gia' una vuota
            extra = 1;
            mostra();
            pagine.post(() -> pagine.vai(totale() - 1, true));
        });
        nuovaPagina.setVisibility(View.GONE);
        testata.setVisibility(View.GONE);
        pagina.addView(testata);

        pagine = new Pagine(this);
        pagine.setClipChildren(false);             // in modifica si intravedono le pagine accanto
        pagine.setClipToPadding(false);
        pagina.setClipChildren(false);
        pagina.setClipToPadding(false);
        radice.setClipChildren(false);
        pagine.cambiata = this::puntini;
        pagine.addOnLayoutChangeListener((v, sx, su, dx, giu, a, b, c2, d2) -> {
            if (!modifica) altaNormale = giu - su;
        });
        palco = new FrameLayout(this);
        palco.setClipChildren(false);
        palco.setClipToPadding(false);
        palco.addView(pagine, new FrameLayout.LayoutParams(-1, -1));
        casetta.setVisibility(View.GONE);
        palco.addView(casetta, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        pagina.addView(palco, new LinearLayout.LayoutParams(-1, 0, 1));
        puntini = testo("", 12);
        LinearLayout.LayoutParams sotto = new LinearLayout.LayoutParams(-1, dp(18));
        sotto.topMargin = Math.round(getResources().getDisplayMetrics().widthPixels * 0.046f);
        puntini.setGravity(Gravity.CENTER);
        LinearLayout riga = new LinearLayout(this);
        riga.setGravity(Gravity.CENTER);
        riga.addView(puntini, new LinearLayout.LayoutParams(-2, -1));
        riga.addView(nuovaPagina, new LinearLayout.LayoutParams(dp(36), -1));
        pagina.addView(riga, sotto);

        tastoNuova = testo("", 14);
        tastoNuova.setTextColor(0xFFFFD166);
        tastoNuova.setOnClickListener(v -> installa());
        tastoNuova.setVisibility(View.GONE);
        pagina.addView(tastoNuova, new LinearLayout.LayoutParams(-1, dp(32)));

        // misure prese dalla home di Honor, in rapporto alla larghezza dello schermo
        int largo = getResources().getDisplayMetrics().widthPixels;
        pillola = testo("⌕  Cerca", 12);
        pillola.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, largo * 0.031f);
        pillola.setIncludeFontPadding(false);
        pillola.setBackground(vetro.lastra(pillola, largo * 0.031f));
        pillola.setOnClickListener(v -> apriCassetto());
        pillola.setOnLongClickListener(v -> entraModifica());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(largo * 0.18f), Math.round(largo * 0.062f));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.setMargins(0, dp(4), 0, Math.round(largo * 0.02f));
        pagina.addView(pillola, p);

        barra = new LinearLayout(this);
        barra.setBackground(vetro.lastra(barra, largo * 0.09f));
        barra.setOnLongClickListener(v -> entraModifica());
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(-2, -2);
        b.gravity = Gravity.CENTER_HORIZONTAL;
        b.setMargins(Math.round(largo * 0.03f), 0, Math.round(largo * 0.03f), 0);
        pagina.addView(barra, b);
        azioni = new LinearLayout(this);
        azioni.setVisibility(View.GONE);
        LinearLayout.LayoutParams az = new LinearLayout.LayoutParams(-1, -2);
        az.setMargins(Math.round(largo * 0.064f), dp(12), Math.round(largo * 0.064f), dp(20));
        pagina.addView(azioni, az);
        radice.addView(pagina);

        cestino = testo("✕  Togli dalla home", 15);
        cestino.setBackground(forma(0xE6B3261E, 24));
        cestino.setVisibility(View.GONE);

        cassetto = colonna();
        cassetto.setBackgroundColor(0xF2101014);
        cassetto.setClickable(true);
        cassetto.setVisibility(View.GONE);
        cerca = new EditText(this);
        cerca.setHint("Cerca un'app");
        cerca.setSingleLine(true);
        cerca.setTextColor(0xFFFFFFFF);
        cerca.setHintTextColor(0x99FFFFFF);
        cerca.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) { filtra(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        cassetto.addView(cerca, new LinearLayout.LayoutParams(-1, dp(56)));
        GridView griglia = new GridView(this);
        griglia.setNumColumns(4);
        griglia.setVerticalSpacing(dp(18));
        griglia.setPadding(dp(8), dp(12), dp(8), dp(12));
        griglia.setClipToPadding(false);
        griglia.setAdapter(adattatore);
        griglia.setOnItemClickListener((g, v, i, id) -> {
            Voce scelta = trovate.get(i);
            chiudiCassetto();
            apri(scelta);
        });
        griglia.setOnItemLongClickListener((g, v, i, id) -> {
            // si prende l'app dall'elenco e si porta dove si vuole
            Voce scelta = trovate.get(i);
            chiudiCassetto();
            prendi(Casa.Cosa.app(scelta.id), scelta.id, v);
            return true;
        });
        cassetto.addView(griglia, new LinearLayout.LayoutParams(-1, 0, 1));
        radice.addView(cassetto);
        FrameLayout.LayoutParams sopra = new FrameLayout.LayoutParams(-2, dp(48), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        sopra.topMargin = dp(36);
        cestino.setPadding(dp(28), 0, dp(28), 0);
        radice.addView(cestino, sopra);
        fantasma = new ImageView(this);
        fantasma.setVisibility(View.GONE);
        radice.addView(fantasma, new FrameLayout.LayoutParams(-2, -2));

        // tutto lo schermo, barre comprese: lo sfondo e i pezzi sfocati dei vetri partono dallo stesso punto
        getWindow().setDecorFitsSystemWindows(false);
        radice.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime());
            pagina.setPadding(s.left, s.top, s.right, s.bottom);
            LinearLayout.LayoutParams misure = (LinearLayout.LayoutParams) palco.getLayoutParams();
            misure.topMargin = Math.max(0, Math.round(getResources().getDisplayMetrics().widthPixels * 0.198f) - s.top);
            palco.setLayoutParams(misure);
            cassetto.setPadding(s.left + dp(8), s.top, s.right + dp(8), s.bottom);
            altoSicuro = s.top;
            bassoSicuro = s.bottom;
            if (aperto != null) aperto.setPadding(0, altoSicuro, 0, bassoSicuro);
            return WindowInsets.CONSUMED;
        });
        setContentView(radice);
    }

    private void apriCassetto() {
        cerca.setText("");
        filtra();
        cassetto.animate().cancel();
        cassetto.setVisibility(View.VISIBLE);
        cassetto.setAlpha(0);
        cassetto.setTranslationY(radice.getHeight() * 0.12f);
        cassetto.animate().alpha(1).translationY(0).setDuration(300).setInterpolator(MORBIDO);
        pagina.setVisibility(View.INVISIBLE);   // sotto l'elenco non si tocca niente
    }

    private void chiudiCassetto() {
        if (cassetto.getVisibility() != View.VISIBLE) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(cerca.getWindowToken(), 0);
        pagina.setVisibility(View.VISIBLE);
        pagina.setAlpha(0);
        pagina.animate().alpha(1).setDuration(220);
        cassetto.animate().cancel();
        cassetto.animate().alpha(0).translationY(radice.getHeight() * 0.12f).setDuration(200)
                .withEndAction(() -> cassetto.setVisibility(View.GONE));
    }

    private void filtra() {
        String q = cerca.getText().toString().trim().toLowerCase(Locale.getDefault());
        trovate.clear();
        for (Voce v : voci) if (v.nome.toLowerCase(Locale.getDefault()).contains(q)) trovate.add(v);
        adattatore.notifyDataSetChanged();
    }

    // ---------------------------------------------------------------- app e posti

    private void ricarica() {
        davanti.removeCallbacks(leggiApp);
        davanti.postDelayed(leggiApp, 500);
    }

    private final Runnable leggiApp = this::carica;

    /** Legge l'elenco delle app in disparte, per non bloccare lo schermo. */
    private void carica() {
        if (dietro.isShutdown()) return;   // la schermata e' gia' stata chiusa
        final int mio = ++giro;
        final Colore tinta = colore;
        final int lato = latoIcona(), vetrosita = trasparenza, fine = latoStrati(), modo = modo();
        dietro.execute(() -> {
            List<Voce> nuove = new ArrayList<>();
            UserManager utenti = getSystemService(UserManager.class);
            // anche le app del profilo di lavoro o dello spazio clonato, se ci sono
            for (UserHandle u : utenti.getUserProfiles()) {
                long numero = utenti.getSerialNumberForUser(u);
                for (LauncherActivityInfo a : app.getActivityList(null, u)) {
                    if (a.getComponentName().getPackageName().equals(getPackageName())) continue;
                    Voce v = new Voce();
                    v.nome = a.getLabel().toString();
                    v.dove = a.getComponentName();
                    v.utente = u;
                    v.id = v.dove.flattenToShortString() + "#" + numero;
                    if (!u.equals(Process.myUserHandle())) v.nome += " (2)";
                    v.originale = a.getIcon(0);
                    v.pulita = pulita(a);
                    try {
                        v.strati = Disegno.strati(v.pulita, fine);
                        v.icona = disegna(v, modo, tinta.tinta(), lato, vetrosita);
                    } catch (RuntimeException e) {
                        v.icona = null;   // si riprova quando serve
                    }
                    nuove.add(v);
                }
            }
            Collator ordine = Collator.getInstance();
            nuove.sort((x, y) -> ordine.compare(x.nome, y.nome));
            davanti.post(() -> {
                if (mio != giro) return;
                if (tinta != colore || vetrosita != trasparenza) for (Voce v : nuove) v.icona = null;   // cambiati intanto
                voci.clear();
                voci.addAll(nuove);
                letto = true;
                List<String> ids = new ArrayList<>();
                for (Voce v : voci) ids.add(v.id);
                boolean primo = !getSharedPreferences("home", MODE_PRIVATE).contains("casa");
                if (primo) primaVolta();
                // tutte le app sulle pagine, anche quelle appena installate
                if (casa.completa(ids) || primo) salva();
                filtra();
                traccia("app lette");
                // col dito sullo schermo non si ridisegna: si perderebbe quello che sta facendo
                if (presa == null && !toccando) mostra();
                else daMostrare = true;
            });
        });
    }

    /**
     * I telefoni (Honor compreso) avvolgono le icone nel loro riquadro. Per colorare bene serve quella originale,
     * presa dall'app; se non si riesce si usa quella del telefono.
     */
    private Drawable pulita(LauncherActivityInfo a) {
        try {
            PackageManager pm = getPackageManager();
            android.content.pm.ActivityInfo info = Build.VERSION.SDK_INT >= 31 ? a.getActivityInfo()
                    : pm.getActivityInfo(a.getComponentName(), 0);
            int quale = info.getIconResource();
            if (quale != 0) {
                Drawable d = pm.getResourcesForApplication(info.applicationInfo)
                        .getDrawableForDensity(quale, android.util.DisplayMetrics.DENSITY_XXXHIGH, null);
                if (d != null) return d;
            }
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            // si usa quella del telefono
        }
        return a.getIcon(0);
    }

    /** Un'app disinstallata lascia libero il suo posto. */
    private void dimentica(String pacchetto, UserHandle utente) {
        String fine = "#" + getSystemService(UserManager.class).getSerialNumberForUser(utente);
        List<String> via = new ArrayList<>();
        for (Casa.Cosa c : casa.cose)
            for (String id : c.app) if (id.startsWith(pacchetto + "/") && id.endsWith(fine)) via.add(id);
        via.addAll(casa.nascoste);
        for (String id : via) {
            if (!id.startsWith(pacchetto + "/") || !id.endsWith(fine)) continue;
            casa.stacca(id);
            casa.nascoste.remove(id);
        }
        casa.compatta();
        salva();
    }

    /** La prima volta telefono, messaggi, foto e fotocamera vanno nella barra in basso. */
    private void primaVolta() {
        metti(0, new Intent(Intent.ACTION_DIAL));
        metti(1, new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));
        metti(3, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY));
        metti(4, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
    }

    private void metti(int posto, Intent cosa) {
        ResolveInfo r = getPackageManager().resolveActivity(cosa, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null || r.activityInfo == null) return;
        for (Voce v : voci) {
            if (v.dove.getPackageName().equals(r.activityInfo.packageName) && v.utente.equals(Process.myUserHandle())
                    && casa.trova(v.id) == null) {
                casa.lascia(Casa.Cosa.app(v.id), Casa.BARRA, posto, 0, false);
                return;
            }
        }
    }

    private void salva() {
        getSharedPreferences("home", MODE_PRIVATE).edit().putString("casa", casa.scrivi()).apply();
    }

    private Voce cercaVoce(String id) {
        for (Voce v : voci) if (v.id.equals(id)) return v;
        return null;   // app tolta o non disponibile ora: il posto resta com'e'
    }

    private int latoIcona() {
        // 40 = la misura di Honor; il cursore va dall'80 al 130 per cento
        float scelta = 1 + (grandezza - 40) * 0.005f;
        return Math.round(getResources().getDisplayMetrics().widthPixels * Math.min(0.175f, (grandi ? 0.17f : 0.135f) * scelta));
    }

    /** La misura a cui si prepara il disegno: quella delle icone grandi, cosi' non si rifa' cambiando misura. */
    private int latoStrati() {
        return Math.round(getResources().getDisplayMetrics().widthPixels * 0.17f);
    }

    private int modo() {
        return colore.effettivo(notte());
    }

    private boolean notte() {
        int tema = getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return tema == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private static Bitmap disegna(Voce v, int modo, int tinta, int lato, int vetrosita) {
        return Disegno.icona(modo == Colore.CHIARE ? v.originale : v.pulita, v.strati, modo, tinta, lato, vetrosita);
    }

    private Bitmap icona(Voce v) {
        if (v.icona == null) {
            try {
                if (v.strati == null) v.strati = Disegno.strati(v.pulita, latoStrati());
                v.icona = disegna(v, modo(), colore.tinta(), latoIcona(), trasparenza);
            } catch (RuntimeException e) {
                // un'icona rotta non deve far cadere la home
                v.icona = Disegno.icona(getPackageManager().getDefaultActivityIcon(), null, Colore.CHIARE, 0, latoIcona(), 0);
            }
        }
        return v.icona;
    }

    /** L'anteprima della cartella: fino a nove icone piccole, come sulla home Honor. Il fondo e' di vetro. */
    private Bitmap iconaCartella(Casa.Cosa p) {
        int lato = latoIcona();
        Bitmap b = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888);
        Canvas tela = new Canvas(b);
        Paint pennello = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float margine = lato * 0.11f, passo = (lato - 2 * margine) / 3, piccola = passo * 0.86f;
        int n = 0;
        for (String id : p.app) {
            Voce v = cercaVoce(id);
            if (v == null) continue;
            float x = margine + (n % 3) * passo, y = margine + (n / 3) * passo;
            tela.drawBitmap(icona(v), null, new android.graphics.RectF(x, y, x + piccola, y + piccola), pennello);
            if (++n == 9) break;
        }
        return b;
    }

    /** Larghezza di un'icona nella barra in basso (con cinque la barra riempie lo schermo). */
    private int postoBarra() {
        return (getResources().getDisplayMetrics().widthPixels - dp(28)) / Casa.COLONNE;
    }

    private int totale() {
        return casa.pagine() + extra;
    }

    /** Ridisegna pagine e barra in basso. */
    private void mostra() {
        int dove = pagine.pagina;
        pagine.removeAllViews();
        for (int n = 0; n < totale(); n++) pagine.addView(foglio(n));
        pagine.pagina = Casa.tra(dove, 0, totale() - 1);
        puntini();
        barra.removeAllViews();
        ariaBarra();
        for (Casa.Cosa c : casa.barra()) {
            View v = vista(c, false);
            if (v != null) barra.addView(v, new LinearLayout.LayoutParams(postoBarra(), latoIcona()));
        }
        if (barra.getChildCount() == 0) {   // vuota: non si vede, ma ci si puo' lasciare un'app
            barra.addView(new View(this), new LinearLayout.LayoutParams(postoBarra(), latoIcona()));
        }
        if (!modifica) barra.setVisibility(casa.barra().isEmpty() ? View.INVISIBLE : View.VISIBLE);
        if (modifica) azioni();
    }

    private Pagine.Foglio foglio(int n) {
        Pagine.Foglio f = new Pagine.Foglio(this);
        f.setClipChildren(false);
        f.fianco = fiancoGriglia();
        if (modifica) {   // ogni pagina diventa una scheda di vetro
            GradientDrawable scheda = forma(0x1CFFFFFF, 0);
            scheda.setCornerRadius(getResources().getDisplayMetrics().widthPixels * 0.135f);
            scheda.setStroke(dp(1), 0x55FFFFFF);
            f.setBackground(scheda);
            f.sopra = sopraScheda;
            f.grigliaAlta = grigliaAlta;
            f.setContentDescription("Pagina " + (n + 1));
            f.setOnClickListener(v -> {
                pagine.pagina = n;
                esciModifica();
            });
            f.setOnLongClickListener(v -> prendiPagina(n, f));
        } else f.setOnLongClickListener(v -> entraModifica());
        for (Casa.Cosa c : casa.cose) {
            if (c.pagina != n) continue;
            View v = c.tipo == Casa.WIDGET ? vistaWidget(c) : vista(c, true);
            if (v != null) f.addView(v, new Pagine.Foglio.Casella(c.x, c.y, c.l, c.a));
        }
        return f;
    }

    private void puntini() {
        StringBuilder s = new StringBuilder();
        if (pagine.getChildCount() > 1)
            for (int i = 0; i < pagine.getChildCount(); i++) s.append(i == pagine.pagina ? " ● " : " ○ ");
        puntini.setText(s);
        casetta.setAlpha(pagine.pagina == casa.principale ? 1f : 0.45f);
    }

    // ---------------------------------------------------------------- modifica

    /** Le pagine si rimpiccioliscono; sopra la casetta, sotto i pulsanti. */
    private boolean entraModifica() {
        if (modifica || presa != null) return true;
        int[] dove = new int[2];
        pagine.getLocationOnScreen(dove);
        int largo = getResources().getDisplayMetrics().widthPixels;
        // la scheda e' la home intera: la griglia resta dov'era, poi tutto si rimpicciolisce
        sopraScheda = dove[1];
        grigliaAlta = altaGriglia();
        if (grigliaAlta > 0) {
            altaScheda = Math.max(Math.round(largo * 1.835f), sopraScheda + grigliaAlta);
            pagine.getLayoutParams().height = altaScheda;
        }
        pagine.spazio = Math.round(largo * 0.061f);
        modifica = true;
        ombra.setBackgroundColor(0x40000000);
        ombra.setVisibility(View.VISIBLE);
        casetta.setVisibility(View.VISIBLE);
        nuovaPagina.setVisibility(View.VISIBLE);
        pagine.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        testata.setVisibility(View.VISIBLE);
        azioni.setVisibility(View.VISIBLE);
        pillola.setVisibility(View.GONE);
        barra.setVisibility(View.GONE);
        tastoNuova.setVisibility(View.GONE);
        mostra();
        pagine.requestLayout();
        palco.post(() -> palco.post(this::posaSchede));
        return true;
    }

    private void esciModifica() {
        modifica = false;
        extra = 0;
        scelte.clear();
        casa.compatta();
        salva();
        testata.setVisibility(View.GONE);
        azioni.setVisibility(View.GONE);
        pillola.setVisibility(View.VISIBLE);
        tastoNuova.setVisibility(nuova > 0 ? View.VISIBLE : View.GONE);
        grigliaAlta = 0;
        sopraScheda = 0;
        pagine.spazio = 0;
        pagine.getLayoutParams().height = -1;
        ombra.setBackgroundColor(0x70000000);
        ombra.setVisibility(scurisci ? View.VISIBLE : View.GONE);
        casetta.setVisibility(View.GONE);
        nuovaPagina.setVisibility(View.GONE);
        pagine.animate().scaleX(1).scaleY(1).translationY(0).setDuration(180);
        mostra();
        pagine.post(() -> pagine.vai(pagine.pagina, false));
    }

    /** Mette le schede come su Honor: larghe poco piu' di due terzi dello schermo, alte e strette. */
    private void posaSchede() {
        if (!modifica || grigliaAlta <= 0) return;
        int largo = getResources().getDisplayMetrics().widthPixels;
        int[] dove = new int[2];
        palco.getLocationOnScreen(dove);
        int cima = Math.max(Math.round(largo * 0.254f), dove[1]);
        float scala = Math.min(0.726f, (dove[1] + palco.getHeight() - cima) / (float) altaScheda);
        pagine.setPivotX(largo / 2f);
        pagine.setPivotY(0);
        pagine.animate().scaleX(scala).scaleY(scala).translationY(cima - dove[1]).setDuration(180);
        casetta.setTranslationY(cima - dove[1] + largo * 0.069f - dp(15));
        pagine.vai(pagine.pagina, false);
    }

    /** I pulsanti in basso: quelli della modifica, oppure cosa fare con le app scelte. */
    private void azioni() {
        azioni.removeAllViews();
        if (scelte.isEmpty()) {
            azione("Widget", Simbolo.WIDGET, this::aggiungiWidget);
            azione("Sfondo e stile", Simbolo.PENNELLO, this::sfondoEStile);
            azione("Trasparenza", Simbolo.TRASPARENZA, this::regolaVetro);
            azione("Impostazioni", Simbolo.IMPOSTAZIONI, this::impostazioni);
            return;
        }
        azione("Togli dalla home", Simbolo.TOGLI, () -> {
            for (Casa.Cosa c : scelte) casa.togliDallaHome(c.app.get(0));
            fatte();
        });
        if (scelte.size() > 1) azione("Crea cartella", Simbolo.CARTELLA, () -> {
            java.util.Iterator<Casa.Cosa> i = scelte.iterator();
            Casa.Cosa prima = i.next();
            int pag = prima.pagina, x = prima.x, y = prima.y;
            String nata = prima.app.isEmpty() ? null : prima.app.get(0);
            while (i.hasNext()) casa.lascia(i.next(), pag, x, y, true);
            fatte();
            if (nata != null) festeggia(nata);
        });
        azione("Annulla", Simbolo.CHIUDI, this::fatte);
    }

    private void fatte() {
        scelte.clear();
        casa.compatta();
        salva();
        mostra();
    }

    private void azione(String nome, int simbolo, Runnable cosa) {
        LinearLayout colonna = colonna();
        colonna.setGravity(Gravity.CENTER_HORIZONTAL);
        int largo = getResources().getDisplayMetrics().widthPixels;
        int diametro = Math.round(largo * 0.117f);
        ImageView bottone = tondo(simbolo, null, 62);
        bottone.setPadding(diametro * 28 / 100, diametro * 28 / 100, diametro * 28 / 100, diametro * 28 / 100);
        bottone.setBackground(forma(0x99101014, 62));
        colonna.addView(bottone, new LinearLayout.LayoutParams(diametro, diametro));
        TextView t = testo(nome, 12);
        colonna.addView(t, new LinearLayout.LayoutParams(-1, dp(40)));
        colonna.setContentDescription(nome);
        colonna.setOnClickListener(v -> cosa.run());
        azioni.addView(colonna, new LinearLayout.LayoutParams(0, -2, 1));
    }

    /** Un pulsante rotondo scuro col suo disegno. */
    private ImageView tondo(int simbolo, String nome, int lato) {
        ImageView v = new ImageView(this);
        v.setImageDrawable(new Simbolo(simbolo));
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        int margine = dp(lato) * 28 / 100;
        v.setPadding(margine, margine, margine, margine);
        v.setBackground(forma(0x99101014, lato / 2));
        v.setContentDescription(nome);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(lato), dp(lato)));
        return v;
    }

    private boolean prendiPagina(int n, View foglio) {
        if (presa != null || presaPagina >= 0 || foglio.getWidth() == 0) return true;
        presaPagina = n;
        Bitmap foto = Bitmap.createBitmap(foglio.getWidth(), foglio.getHeight(), Bitmap.Config.ARGB_8888);
        foglio.draw(new Canvas(foto));
        scartoX = foglio.getWidth() * 0.3f;
        scartoY = foglio.getHeight() * 0.3f;
        fantasma.setImageBitmap(foto);
        fantasma.setAlpha(0.85f);
        fantasma.setPivotX(0);
        fantasma.setPivotY(0);
        fantasma.setScaleX(0.6f);
        fantasma.setScaleY(0.6f);
        fantasma.setVisibility(View.VISIBLE);
        muoviFantasma();
        foglio.setAlpha(0.3f);
        foglio.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        togliTocco();
        return true;
    }

    private void trascinaPagina() {
        muoviFantasma();
        int verso = ditoX < radice.getWidth() * 0.18f ? -1 : ditoX > radice.getWidth() * 0.82f ? 1 : 0;
        if (verso != versoPagina) {
            versoPagina = verso;
            davanti.removeCallbacks(voltaScheda);
            if (verso != 0) davanti.postDelayed(voltaScheda, 500);
        }
    }

    /** La pagina presa si scambia con quella accanto, verso il bordo dove si tiene il dito. */
    private void scambia() {
        int altra = presaPagina + versoPagina;
        if (presaPagina < 0 || versoPagina == 0 || altra < 0 || altra >= totale()) return;
        casa.scambiaPagine(presaPagina, altra);
        presaPagina = altra;
        salva();
        mostra();
        pagine.getChildAt(altra).setAlpha(0.3f);
        pagine.post(() -> pagine.vai(altra, true));
        davanti.postDelayed(voltaScheda, 900);
    }

    private void lasciaPagina() {
        davanti.removeCallbacks(voltaScheda);
        versoPagina = 0;
        presaPagina = -1;
        fantasma.setVisibility(View.GONE);
        extra = 0;
        casa.compatta();
        salva();
        mostra();
    }

    /** Un'app o una cartella. Null se l'app ora non c'e'. */
    private View vista(Casa.Cosa c, boolean conNome) {
        Voce v = c.tipo == Casa.APP ? cercaVoce(c.app.get(0)) : null;
        if (c.tipo == Casa.APP && v == null) return null;
        LinearLayout cella = colonna();
        cella.setGravity(Gravity.CENTER);
        ImageView figura = new ImageView(this);
        String nome;
        if (v != null) {
            figura.setImageBitmap(icona(v));
            figura.setTag(v);
            nome = v.nome;
        } else {
            figura.setBackground(vetro.lastra(figura, latoIcona() * 0.26f));
            figura.setImageBitmap(iconaCartella(c));
            figura.setTag(c);
            nome = c.nome;
        }
        FrameLayout quadro = new FrameLayout(this);
        quadro.addView(figura, new FrameLayout.LayoutParams(latoIcona(), latoIcona(), Gravity.CENTER));
        boolean scegliibile = modifica && c.tipo == Casa.APP && conNome;
        TextView pallino = testo("", 12);
        if (scegliibile) {
            segna(pallino, scelte.contains(c));
            // nell'angolo in alto a destra dell'icona
            FrameLayout.LayoutParams angolo = new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            angolo.leftMargin = latoIcona() / 2 - dp(5);
            quadro.addView(pallino, angolo);
        }
        cella.addView(quadro, new LinearLayout.LayoutParams(-1, latoIcona()));
        if (conNome && !grandi) {   // le icone grandi, come su iPhone, stanno senza nome
            // come su Honor: l'icona sta in mezzo alla casella e il nome sotto, anche su due righe
            int casella = Math.round(getResources().getDisplayMetrics().widthPixels * 0.2588f);
            cella.setGravity(Gravity.CENTER_HORIZONTAL);
            cella.setPadding(0, Math.max(0, (casella - latoIcona()) / 2), 0, 0);
            cella.setClipChildren(false);   // la seconda riga di un nome lungo puo' sporgere sotto, come su Honor
            cella.setClipToPadding(false);
            TextView t = testo(nome, 12);
            t.setMaxLines(2);
            t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NORMAL);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setIncludeFontPadding(false);
            t.setPadding(0, dp(5), 0, 0);
            t.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            cella.addView(t, new LinearLayout.LayoutParams(-1, 2 * t.getLineHeight() + dp(6)));
        }
        cella.setContentDescription(nome);
        cella.setOnClickListener(x -> {
            if (scegliibile) {
                if (!scelte.remove(c)) scelte.add(c);
                segna(pallino, scelte.contains(c));
                azioni();
            } else if (c.tipo == Casa.CARTELLA) apriCartella(c, cella);
            else apri(v);
        });
        cella.setOnLongClickListener(x -> {
            prendi(c, null, cella);
            return true;
        });
        return cella;
    }

    private void segna(TextView pallino, boolean si) {
        GradientDrawable g = forma(si ? 0xFFFFFFFF : 0x55101014, 11);
        g.setStroke(dp(2), 0xCCFFFFFF);
        pallino.setBackground(g);
        pallino.setText(si ? "✓" : "");
        pallino.setTextColor(0xFF15151A);
        pallino.setShadowLayer(0, 0, 0, 0);
    }

    /** La cartella aperta come su Honor: niente riquadro, tutto lo sfondo sfocato e le app sopra. */
    private void apriCartella(Casa.Cosa c, View da) {
        chiudiCartella();
        int largo = getResources().getDisplayMetrics().widthPixels;
        velo = new FrameLayout(this);
        pagina.animate().alpha(0).setDuration(160);   // le icone si nascondono, resta lo sfondo
        ImageView dietroVelo = new ImageView(this);
        dietroVelo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        dietroVelo.setImageBitmap(vetro.sfocata());
        velo.addView(dietroVelo, new FrameLayout.LayoutParams(-1, -1));
        View scuro = new View(this);
        scuro.setBackgroundColor(0x4D000000);
        velo.addView(scuro, new FrameLayout.LayoutParams(-1, -1));
        sfocaDietro(vetro.sfocata() == null);
        velo.setOnClickListener(v -> chiudiCartella());

        LinearLayout scheda = colonna();
        scheda.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView titolo = testo(c.nome, 30);
        titolo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titolo.setOnClickListener(v -> rinomina(c));
        scheda.addView(titolo, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout corpo = colonna();
        corpo.setClickable(false);
        LinearLayout riga = null;
        int n = 0;
        for (String id : c.app) {
            Voce v = cercaVoce(id);
            if (v == null) continue;
            if (n % 3 == 0) {
                riga = new LinearLayout(this);
                riga.setPadding(0, Math.round(largo * 0.045f), 0, 0);
                corpo.addView(riga);
            }
            LinearLayout cella = colonna();
            cella.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView figura = new ImageView(this);
            figura.setImageBitmap(icona(v));
            figura.setTag(v);
            cella.addView(figura, new LinearLayout.LayoutParams(latoIcona(), latoIcona()));
            TextView t = testo(v.nome, 12);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(0, dp(6), 0, 0);
            cella.addView(t);
            cella.setOnClickListener(x -> {
                chiudiCartella();
                apri(v);
            });
            cella.setOnLongClickListener(x -> {
                prendi(Casa.Cosa.app(v.id), v.id, cella);
                chiudiCartella();
                return true;
            });
            riga.addView(cella, new LinearLayout.LayoutParams(0, -2, 1));
            n++;
        }
        while (riga != null && riga.getChildCount() < 3) riga.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        ScrollView scorri = new ScrollView(this);
        scorri.setVerticalScrollBarEnabled(false);
        scorri.addView(corpo);
        scheda.addView(scorri, new LinearLayout.LayoutParams(Math.round(largo * 0.78f), -2));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        p.setMargins(0, dp(72), 0, dp(56));
        velo.addView(scheda, p);
        radice.addView(velo, radice.indexOfChild(cestino));

        // il contenuto cresce partendo dall'icona della cartella, lo sfondo si scurisce insieme
        int[] icona = new int[2], base = new int[2];
        da.getLocationOnScreen(icona);
        radice.getLocationOnScreen(base);
        float dx = icona[0] - base[0] + da.getWidth() / 2f - radice.getWidth() / 2f;
        float dy = icona[1] - base[1] + da.getHeight() / 2f - radice.getHeight() / 2f;
        velo.setAlpha(0);
        velo.animate().alpha(1).setDuration(200);
        scheda.setScaleX(0.35f);
        scheda.setScaleY(0.35f);
        scheda.setTranslationX(dx);
        scheda.setTranslationY(dy);
        scheda.animate().scaleX(1).scaleY(1).translationX(0).translationY(0).setDuration(320).setInterpolator(MORBIDO);
    }

    /** Con lo sfondo del telefono la sfocatura la puo' fare solo Android, e non tutti i telefoni la permettono. */
    private void sfocaDietro(boolean si) {
        if (android.os.Build.VERSION.SDK_INT < 31) return;
        android.view.WindowManager.LayoutParams w = getWindow().getAttributes();
        if (si) w.flags |= android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        else w.flags &= ~android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        w.setBlurBehindRadius(si ? dp(30) : 0);
        getWindow().setAttributes(w);
    }

    private void chiudiCartella() {
        if (velo == null) return;
        sfocaDietro(false);
        FrameLayout vecchio = velo;
        velo = null;
        vecchio.setOnClickListener(null);
        vecchio.setClickable(false);
        View scheda = vecchio.getChildAt(vecchio.getChildCount() - 1);
        scheda.animate().scaleX(0.8f).scaleY(0.8f).setDuration(170);
        vecchio.animate().alpha(0).setDuration(170).withEndAction(() -> radice.removeView(vecchio));
        pagina.animate().alpha(1).setDuration(220);
    }

    private void rinomina(Casa.Cosa c) {
        EditText campo = new EditText(this);
        campo.setSingleLine(true);
        campo.setText(c.nome);
        campo.setTextColor(0xFFFFFFFF);
        campo.setSelectAllOnFocus(true);
        campo.setPadding(dp(16), dp(12), dp(16), dp(12));
        campo.setBackground(forma(0x1AFFFFFF, 18));
        Pannello p = pannello().titolo("Nome della cartella");
        p.corpo.addView(campo);
        p.pulsante("Salva", () -> {
            c.nome = Casa.pulito(campo.getText().toString());
            salva();
            chiudiCartella();
            mostra();
        });
        p.mostraInAlto(radice);
        campo.requestFocus();
        campo.postDelayed(() -> getSystemService(InputMethodManager.class).showSoftInput(campo, 0), 100);
    }

    // ---------------------------------------------------------------- trascinare

    /** Tenendo premuto si «prende» in mano: si trascina, oppure si lascia li' per avere il menu. */
    private void prendi(Casa.Cosa c, String id, View da) {
        if (presa != null || da.getWidth() == 0) return;
        traccia("preso");
        presa = c;
        daCartella = id;
        vistaPresa = da;
        mosso = false;
        Bitmap foto = Bitmap.createBitmap(da.getWidth(), da.getHeight(), Bitmap.Config.ARGB_8888);
        da.draw(new Canvas(foto));
        int[] dove = new int[2];
        da.getLocationOnScreen(dove);
        scartoX = Math.max(0, Math.min(da.getWidth(), ditoX - dove[0]));
        scartoY = Math.max(0, Math.min(da.getHeight(), ditoY - dove[1]));
        partenzaX = ditoX;
        partenzaY = ditoY;
        fantasma.setImageBitmap(foto);
        fantasma.setAlpha(0.9f);
        float scala = modifica ? 0.73f : 1.05f;
        fantasma.setPivotX(0);
        fantasma.setPivotY(0);
        fantasma.setScaleX(scala);
        fantasma.setScaleY(scala);
        fantasma.setVisibility(View.VISIBLE);
        muoviFantasma();
        da.setAlpha(0.25f);
        da.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        togliTocco();
    }

    /** Si toglie il tocco a chi lo aveva, cosi' non scorre e non apre niente. */
    private void togliTocco() {
        long ora = SystemClock.uptimeMillis();
        MotionEvent via = MotionEvent.obtain(ora, ora, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        super.dispatchTouchEvent(via);
        via.recycle();
    }

    private void muoviFantasma() {
        int[] base = new int[2];
        radice.getLocationOnScreen(base);
        fantasma.setTranslationX(ditoX - scartoX - base[0]);
        fantasma.setTranslationY(ditoY - scartoY - base[1]);
    }

    private void trascina() {
        muoviFantasma();
        if (!mosso && Math.hypot(ditoX - partenzaX, ditoY - partenzaY) > dp(14)) {
            mosso = true;
            cestino.setText(presa.tipo == Casa.CARTELLA ? "Sciogli la cartella"
                    : presa.tipo == Casa.WIDGET ? "✕  Togli il widget" : "✕  Togli dalla home");
            cestino.setVisibility(View.VISIBLE);
        }
        segnala(mosso && presa.tipo == Casa.APP ? bersaglio() : null);
        float grande = mosso && inAlto() ? 1.15f : 1;   // si vede che lasciando qui si toglie
        cestino.setScaleX(grande);
        cestino.setScaleY(grande);
        int verso = ditoX < dp(28) ? -1 : ditoX > radice.getWidth() - dp(28) ? 1 : 0;
        if (verso != versoPagina) {
            versoPagina = verso;
            davanti.removeCallbacks(volta);
            if (verso != 0 && mosso) davanti.postDelayed(volta, 600);
        }
    }

    /** Fermandosi sul bordo si passa alla pagina accanto; oltre l'ultima se ne apre una nuova. */
    private void voltaPagina() {
        if (presa == null || versoPagina == 0) return;
        if (versoPagina > 0 && pagine.pagina == pagine.getChildCount() - 1) {
            if (totale() > casa.pagine()) return;
            extra = 1;
            pagine.addView(foglio(totale() - 1));
            pagine.post(() -> pagine.vai(pagine.getChildCount() - 1, true));
        } else pagine.vai(pagine.pagina + versoPagina, true);
        davanti.postDelayed(volta, 900);
    }

    private void lascia() {
        Casa.Cosa c = presa;
        String id = daCartella;
        View da = vistaPresa;
        boolean spostato = mosso;
        // si guarda subito: dopo non si sa piu' che cosa si aveva in mano
        Casa.Cosa sotto = spostato && c.tipo == Casa.APP ? bersaglio() : null;
        fineTrascinamento();
        if (!spostato) {
            cestino.setVisibility(View.GONE);
            if (id != null) return;
            if (c.tipo == Casa.WIDGET) cornice(c, da);
            else menuCosa(c, da);
            return;
        }
        String prima = casa.scrivi();
        String nata = sotto == null ? null : c.app.get(0);
        boolean via = inAlto();
        traccia("lasciato a " + (int) ditoY + (via ? " (tolto)" : ""));
        if (via) {
            togli(c, id);
        } else {
            if (id != null) {                       // viene da una cartella o dall'elenco
                casa.stacca(id);
                casa.nascoste.remove(id);
            }
            if (!posa(c)) {
                nata = null;
                casa = Casa.leggi(prima);
                dillo("Li' non ci sta");
            }
        }
        extra = 0;
        scelte.clear();
        casa.compatta();
        salva();
        cestino.setVisibility(View.GONE);
        mostra();
        if (nata != null && !via) festeggia(nata);
    }

    /** La cartella o l'app che, lasciando ora, farebbe una cartella con quella in mano; null se non succede. */
    private Casa.Cosa bersaglio() {
        if (presa == null || inAlto()) return null;
        int[] dove = new int[2];
        Casa.Cosa sotto = null;
        if (barra.getVisibility() != View.GONE) {
            barra.getLocationOnScreen(dove);
            if (ditoY >= dove[1] - dp(12)) {
                float posto = (ditoX - dove[0] - barra.getPaddingLeft()) / postoBarra();
                int i = (int) Math.floor(posto);
                List<Casa.Cosa> fila = casa.barra();
                if (i >= 0 && i < fila.size() && centro(posto - i)) sotto = fila.get(i);
                return sotto == presa || (daCartella != null && sotto != null && sotto.app.contains(daCartella)) ? null : sotto;
            }
        }
        pagine.getLocationOnScreen(dove);
        float cellaL = pagine.getWidth() * pagine.getScaleX() / Casa.COLONNE;
        float cellaA = pagine.getHeight() * pagine.getScaleX() / Casa.RIGHE;
        float px = (ditoX - dove[0]) / cellaL, py = (ditoY - dove[1]) / cellaA;
        if (px < 0 || py < 0 || px >= Casa.COLONNE || py >= Casa.RIGHE || !centro(px - (int) px) || !centro(py - (int) py))
            return null;
        sotto = casa.in(pagine.pagina, (int) px, (int) py);
        if (sotto == null || sotto == presa || sotto.tipo == Casa.WIDGET) return null;
        return daCartella != null && sotto.app.contains(daCartella) ? null : sotto;
    }

    /** L'icona (l'immagine) di una app o cartella nella pagina davanti o nella barra. */
    private View iconaDi(Casa.Cosa cosa) {
        Object segno = cosa.tipo == Casa.CARTELLA ? cosa : cercaVoce(cosa.app.get(0));
        if (segno == null) return null;
        View v = cosa.pagina == Casa.BARRA ? barra.findViewWithTag(segno) : null;
        if (v == null && pagine.pagina < pagine.getChildCount()) v = pagine.getChildAt(pagine.pagina).findViewWithTag(segno);
        return v;
    }

    private void segnala(Casa.Cosa sotto) {
        if (sotto == sottoAlDito) return;
        sottoAlDito = sotto;
        if (alone != null) {
            View vecchio = alone;
            alone = null;
            vecchio.animate().alpha(0).scaleX(0.7f).scaleY(0.7f).setDuration(130).withEndAction(() -> radice.removeView(vecchio));
        }
        View icona = sotto == null ? null : iconaDi(sotto);
        if (icona == null) return;
        int lato = Math.round(latoIcona() * 1.36f);
        android.graphics.drawable.GradientDrawable g = forma(0x59FFFFFF, 1);
        g.setCornerRadius(lato * 0.28f);
        g.setStroke(dp(1), 0xB3FFFFFF);
        alone = new View(this);
        alone.setBackground(g);
        int[] dove = new int[2], base = new int[2];
        icona.getLocationOnScreen(dove);
        radice.getLocationOnScreen(base);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(lato, lato);
        radice.addView(alone, radice.indexOfChild(fantasma), p);
        float scala = pagine.getScaleX();
        alone.setTranslationX(dove[0] - base[0] + icona.getWidth() * scala / 2 - lato / 2f - radice.getPaddingLeft());
        alone.setTranslationY(dove[1] - base[1] + icona.getHeight() * scala / 2 - lato / 2f - radice.getPaddingTop());
        alone.setAlpha(0);
        alone.setScaleX(0.7f);
        alone.setScaleY(0.7f);
        alone.animate().alpha(1).scaleX(1).scaleY(1).setDuration(220).setInterpolator(MORBIDO);
        icona.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
    }

    /** La cartella appena fatta (o appena riempita) fa un piccolo balzo. */
    private void festeggia(String id) {
        radice.post(() -> {
            Casa.Cosa cartella = casa.trova(id);
            if (cartella == null || cartella.tipo != Casa.CARTELLA) return;
            View icona = iconaDi(cartella);
            if (icona == null) return;
            icona.setScaleX(0.5f);
            icona.setScaleY(0.5f);
            icona.animate().scaleX(1).scaleY(1).setDuration(420)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.6f));
            icona.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK);
        });
    }

    private boolean posa(Casa.Cosa c) {
        if (barra.getVisibility() != View.GONE) {
            int[] dove = new int[2];
            barra.getLocationOnScreen(dove);
            if (ditoY >= dove[1] - dp(12)) {   // in basso: conta solo l'altezza, la barra puo' essere corta
                return casa.nellaBarra(c, (ditoX - dove[0] - barra.getPaddingLeft()) / postoBarra());
            }
        }
        int[] dove = new int[2];
        pagine.getLocationOnScreen(dove);
        float scala = pagine.getScaleX();   // in modifica le pagine sono rimpicciolite
        float cellaL = (pagine.getWidth() - 2 * fiancoGriglia()) * scala / Casa.COLONNE, cellaA = altaGriglia() * scala / Casa.RIGHE;
        dove[1] += Math.round(sopraScheda * scala);
        dove[0] += Math.round(fiancoGriglia() * scala);
        float px = (ditoX - dove[0]) / cellaL, py = (ditoY - dove[1]) / cellaA;
        int x, y;
        if (c.tipo == Casa.WIDGET) {       // per i widget conta l'angolo in alto a sinistra
            x = Casa.tra(Math.round((ditoX - scartoX - dove[0]) / cellaL), 0, Casa.COLONNE - c.l);
            y = Casa.tra(Math.round((ditoY - scartoY - dove[1]) / cellaA), 0, Casa.RIGHE - c.a);
        } else {
            x = Casa.tra((int) px, 0, Casa.COLONNE - 1);
            y = Casa.tra((int) py, 0, Casa.RIGHE - 1);
        }
        return casa.lascia(c, pagine.pagina, x, y, centro(px - x) && centro(py - y));
    }

    private static boolean centro(float parte) {
        return parte > 0.22f && parte < 0.78f;
    }

    /** Portata in cima allo schermo, sopra la prima riga: si toglie. */
    private boolean inAlto() {
        int[] dove = new int[2];
        pagine.getLocationOnScreen(dove);
        float cella = altaGriglia() * pagine.getScaleY() / Casa.RIGHE;
        return ditoY < dove[1] + cella * 0.3f;
    }

    private void togli(Casa.Cosa c, String id) {
        if (id != null) casa.togliDallaHome(id);
        else if (c.tipo == Casa.APP) casa.togliDallaHome(c.app.get(0));
        else if (c.tipo == Casa.CARTELLA) casa.sciogli(c);
        else {
            casa.cose.remove(c);
            ospite.deleteAppWidgetId(c.widget);
        }
    }

    private void fineTrascinamento() {
        davanti.removeCallbacks(volta);
        segnala(null);
        versoPagina = 0;
        fantasma.setVisibility(View.GONE);
        if (vistaPresa != null) vistaPresa.setAlpha(1);
        presa = null;
        daCartella = null;
        vistaPresa = null;
    }

    private void annullaPresa() {
        fineTrascinamento();
        cestino.setVisibility(View.GONE);
        mostra();
    }

    /** Il fumetto che compare tenendo premuto e lasciando. */
    private void menuCosa(Casa.Cosa c, View da) {
        Pannello m = pannello();
        if (c.tipo == Casa.APP) {
            Voce v = cercaVoce(c.app.get(0));
            if (v == null) return;
            m.titolo(v.nome);
            for (ShortcutInfo s : scorciatoie(v)) {
                m.riga(String.valueOf(s.getShortLabel()), figura(s), () -> {
                    try {
                        app.startShortcut(s, null, null);
                    } catch (RuntimeException e) {
                        dillo("Non riesco ad aprirlo");
                    }
                });
            }
            m.riga("Informazioni app", null, () -> scheda(v));
            m.riga("Togli dalla home", null, () -> cambia(() -> casa.togliDallaHome(v.id)));
            if (disinstallabile(v)) m.riga("Disinstalla", null, () -> startActivity(
                    new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + v.dove.getPackageName()))));
        } else if (c.tipo == Casa.CARTELLA) {
            m.titolo(c.nome);
            m.riga("Cambia nome", null, () -> rinomina(c));
            m.riga("Sciogli la cartella", null, () -> cambia(() -> casa.sciogli(c)));
        }
        m.fumetto(radice, da);
    }

    private android.graphics.drawable.Drawable figura(ShortcutInfo s) {
        try {
            return app.getShortcutIconDrawable(s, getResources().getDisplayMetrics().densityDpi);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Pannello pannello() {
        chiudiPannello();
        Pannello p = new Pannello(this, vetro);
        p.setPadding(0, altoSicuro, 0, bassoSicuro);
        p.allaChiusura = () -> {
            if (aperto == p) aperto = null;
        };
        aperto = p;
        return p;
    }

    private void chiudiPannello() {
        if (aperto != null) aperto.chiudi();
    }

    private void cambia(Runnable cosa) {
        cosa.run();
        casa.compatta();
        salva();
        mostra();
    }

    /** La cornice con le maniglie attorno a un widget. */
    private void cornice(Casa.Cosa c, View vista) {
        chiudiCornice();
        String scelta = modo() != Colore.COLORATE ? null
                : originale(c.widget) ? "Colora come le icone" : "Lascia i suoi colori";
        cornice = new Cornice(this, scelta, new Cornice.Azioni() {
            @Override public void misura(android.graphics.RectF r) { nuovaMisura(c, r); }

            @Override public void togli() {
                chiudiCornice();
                cambia(() -> MainActivity.this.togli(c, null));
            }

            @Override public void chiudi() { chiudiCornice(); }

            @Override public void colore() {
                java.util.Set<String> lista = new java.util.HashSet<>(originali());
                String id = String.valueOf(c.widget);
                if (!lista.remove(id)) lista.add(id);
                preferenze().edit().putStringSet("widget_originali", lista).apply();
                chiudiCornice();
                ridipingi(radice);
            }
        });
        radice.addView(cornice, new FrameLayout.LayoutParams(-1, -1));
        attorno(cornice, c);
    }

    /** Dove stanno le caselle sullo schermo, rispetto alla cornice: sinistra, sopra, larghezza e altezza di una. */
    /** Come su Honor: le colonne stanno un filo piu' strette dello schermo. */
    private int fiancoGriglia() {
        return Math.round(getResources().getDisplayMetrics().widthPixels * 0.016f);
    }

    private int altaGriglia() {
        return altaNormale > 0 ? altaNormale : pagine.getHeight();
    }

    private float[] griglia(View rispetto) {
        int[] p = new int[2], qui = new int[2];
        pagine.getLocationOnScreen(p);
        rispetto.getLocationOnScreen(qui);
        float l = (pagine.getWidth() - 2 * fiancoGriglia()) * pagine.getScaleX() / Casa.COLONNE, a = altaGriglia() * pagine.getScaleY() / Casa.RIGHE;
        return new float[]{p[0] - qui[0] + fiancoGriglia() * pagine.getScaleX(), p[1] - qui[1] + sopraScheda * pagine.getScaleY(), l, a};
    }

    private void attorno(Cornice k, Casa.Cosa c) {
        k.post(() -> {
            float[] g = griglia(k);
            k.su(g[0] + c.x * g[2], g[1] + c.y * g[3], g[0] + (c.x + c.l) * g[2], g[1] + (c.y + c.a) * g[3]);
        });
    }

    /** Il rettangolo lasciato dal dito si arrotonda alle caselle. */
    private void nuovaMisura(Casa.Cosa c, android.graphics.RectF r) {
        float[] g = griglia(cornice);
        int x = Math.round((r.left - g[0]) / g[2]), y = Math.round((r.top - g[1]) / g[3]);
        int l = Math.max(1, Math.round((r.right - g[0]) / g[2]) - x), a = Math.max(1, Math.round((r.bottom - g[1]) / g[3]) - y);
        if (casa.ridimensiona(c, x, y, l, a)) {
            casa.compatta();
            salva();
            mostra();
            traccia("misura " + c.l + "x" + c.a);
        } else {
            dillo("Li' c'e' un altro widget");
        }
        attorno(cornice, c);
    }

    private void chiudiCornice() {
        if (cornice == null) return;
        radice.removeView(cornice);
        cornice = null;
    }

    /** Le azioni rapide dell'app (quelle che si vedono tenendo premuto sulla home normale). */
    private List<ShortcutInfo> scorciatoie(Voce v) {
        List<ShortcutInfo> esito = new ArrayList<>();
        try {
            if (!app.hasShortcutHostPermission()) return esito;   // Android le da' solo alla home predefinita
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
            q.setPackage(v.dove.getPackageName());
            q.setActivity(v.dove);
            q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
            List<ShortcutInfo> trovati = app.getShortcuts(q, v.utente);
            if (trovati != null) for (ShortcutInfo s : trovati) if (s.isEnabled() && esito.size() < 4) esito.add(s);
        } catch (RuntimeException e) {
            // senza scorciatoie il menu funziona lo stesso
        }
        return esito;
    }

    private boolean disinstallabile(Voce v) {
        if (!v.utente.equals(Process.myUserHandle())) return false;
        try {
            return (getPackageManager().getApplicationInfo(v.dove.getPackageName(), 0).flags & ApplicationInfo.FLAG_SYSTEM) == 0;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- widget

    private View vistaWidget(Casa.Cosa c) {
        AppWidgetProviderInfo info = widget.getAppWidgetInfo(c.widget);
        if (info == null) return null;
        AppWidgetHostView vista;
        try {
            vista = ospite.createView(getApplicationContext(), c.widget, info);
        } catch (RuntimeException e) {
            return null;
        }
        // al widget va detta la misura vera, quella che ha sullo schermo: se no si disegna per un'altra e si taglia
        vista.addOnLayoutChangeListener((v, sx, su, dx, giu, a, b, c2, d2) -> {
            if (dx - sx != c2 - a || giu - su != d2 - b) v.post(() -> diMisura(vista));
        });
        // come su Honor: un margine ai lati pari a quello della barra, niente sopra e sotto (se no si taglia)
        int fianco = Math.round(getResources().getDisplayMetrics().widthPixels * 0.0135f);
        vista.setPadding(fianco, 0, fianco, 0);
        tingi(vista);
        vista.setOnLongClickListener(x -> {
            prendi(c, null, vista);
            return true;
        });
        return vista;
    }

    private void diMisura(AppWidgetHostView vista) {
        float d = getResources().getDisplayMetrics().density;
        if (vista.getWidth() <= 0 || vista.getHeight() <= 0 || vista.getAppWidgetInfo() == null) return;
        // Android toglie dalla misura il suo margine di serie: qui il margine e' il nostro, quindi si compensa
        android.graphics.Rect serie = AppWidgetHostView.getDefaultPaddingForWidget(this, vista.getAppWidgetInfo().provider, null);
        float largo = (vista.getWidth() - vista.getPaddingLeft() - vista.getPaddingRight() + serie.left + serie.right) / d;
        float alto = (vista.getHeight() - vista.getPaddingTop() - vista.getPaddingBottom() + serie.top + serie.bottom) / d;
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            vista.updateAppWidgetSize(new Bundle(), java.util.Collections.singletonList(new android.util.SizeF(largo, alto)));
        } else {
            vista.updateAppWidgetSize(new Bundle(), Math.round(largo), Math.round(alto), Math.round(largo), Math.round(alto));
        }
    }

    private void aggiungiWidget() {
        List<AppWidgetProviderInfo> elenco = new ArrayList<>(widget.getInstalledProviders());
        PackageManager pm = getPackageManager();
        Collator ordine = Collator.getInstance();
        Map<AppWidgetProviderInfo, String> nomi = new HashMap<>();
        for (AppWidgetProviderInfo i : elenco) {
            String di;
            try {
                di = pm.getApplicationLabel(pm.getApplicationInfo(i.provider.getPackageName(), 0)).toString();
            } catch (PackageManager.NameNotFoundException e) {
                di = i.provider.getPackageName();
            }
            nomi.put(i, di + " · " + i.loadLabel(pm));
        }
        elenco.sort((x, y) -> ordine.compare(nomi.get(x), nomi.get(y)));
        Pannello p = pannello().titolo("Aggiungi un widget");
        int densita = getResources().getDisplayMetrics().densityDpi;
        List<Runnable> anteprime = new ArrayList<>();
        for (AppWidgetProviderInfo i : elenco) {
            Miniatura m = new Miniatura(this);
            int[] caselle = caselle(i);
            p.scheda(nomi.get(i), caselle[0] + " × " + caselle[1], m, () -> lega(i));
            anteprime.add(() -> anteprima(m, i, caselle));
        }
        p.mostra(radice);
        disegnaAnteprime(p, anteprime, 0);
    }

    /** Una per volta, cosi' l'elenco si apre subito anche con tanti widget. */
    private void disegnaAnteprime(Pannello p, List<Runnable> anteprime, int da) {
        if (aperto != p || da >= anteprime.size()) return;
        anteprime.get(da).run();
        davanti.post(() -> disegnaAnteprime(p, anteprime, da + 1));
    }

    /** Quante caselle della griglia occupa. */
    private int[] caselle(AppWidgetProviderInfo info) {
        float cellaL = getResources().getDisplayMetrics().widthPixels / (float) Casa.COLONNE;
        float cellaA = altaGriglia() > 0 ? altaGriglia() / (float) Casa.RIGHE : dp(90);
        int[] esito = {Casa.tra((int) Math.ceil(info.minWidth / cellaL), 1, Casa.COLONNE),
                Casa.tra((int) Math.ceil(info.minHeight / cellaA), 1, Casa.RIGHE)};
        if (android.os.Build.VERSION.SDK_INT >= 31) {   // la misura consigliata dal widget, se e' piu' grande
            esito[0] = Casa.tra(Math.max(esito[0], info.targetCellWidth), 1, Casa.COLONNE);
            esito[1] = Casa.tra(Math.max(esito[1], info.targetCellHeight), 1, Casa.RIGHE);
        }
        return esito;
    }

    /**
     * Il widget com'e' davvero: il disegno di anteprima che l'app fornisce (Android 12), altrimenti la sua
     * immagine di anteprima, altrimenti l'icona.
     */
    private void anteprima(Miniatura dentro, AppWidgetProviderInfo info, int[] caselle) {
        int largo = getResources().getDisplayMetrics().widthPixels * caselle[0] / Casa.COLONNE;
        int alto = Math.round((pagine.getHeight() > 0 ? pagine.getHeight() / (float) Casa.RIGHE : dp(90)) * caselle[1]);
        if (Build.VERSION.SDK_INT >= 31 && info.previewLayout != 0) {
            try {
                RemoteViews disegno = new RemoteViews(info.provider.getPackageName(), info.previewLayout);
                dentro.metti(disegno.apply(getApplicationContext(), dentro), largo, alto);
                return;
            } catch (RuntimeException e) {
                traccia("anteprima non disegnabile");   // si passa all'immagine
            }
        }
        int densita = getResources().getDisplayMetrics().densityDpi;
        ImageView figura = new ImageView(this);
        figura.setScaleType(ImageView.ScaleType.FIT_CENTER);
        android.graphics.drawable.Drawable d = null;
        try {
            d = info.loadPreviewImage(this, densita);
            if (d == null) d = info.loadIcon(this, densita);
        } catch (RuntimeException e) {
            traccia("anteprima mancante");
        }
        figura.setImageDrawable(d);
        dentro.metti(figura, largo, alto);
    }

    private void lega(AppWidgetProviderInfo info) {
        inArrivo = ospite.allocateAppWidgetId();
        traccia("scelto " + info.provider.flattenToShortString());
        if (widget.bindAppWidgetIdIfAllowed(inArrivo, info.getProfile(), info.provider, null)) {
            configura();
            return;
        }
        try {
            startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, inArrivo)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.getProfile()), CHIEDI_WIDGET);
        } catch (RuntimeException e) {
            annullaWidget();
        }
    }

    private void configura() {
        AppWidgetProviderInfo info = widget.getAppWidgetInfo(inArrivo);
        traccia("legato " + (info != null));
        if (info == null) {
            annullaWidget();
            return;
        }
        boolean facoltativa = (info.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0;
        if (info.configure != null && !facoltativa) {
            try {
                ospite.startAppWidgetConfigureActivityForResult(this, inArrivo, 0, CONFIGURA_WIDGET, permessoDiAprire());
                return;
            } catch (RuntimeException e) {
                dillo("Questo widget si imposta solo dalla sua app");
                annullaWidget();
                return;
            }
        }
        tieni();
    }

    /** Da Android 14 va detto chiaramente che la finestra di impostazione del widget si puo' aprire. */
    private Bundle permessoDiAprire() {
        if (Build.VERSION.SDK_INT < 34) return null;
        ActivityOptions o = ActivityOptions.makeBasic();
        o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        return o.toBundle();
    }

    private void tieni() {
        AppWidgetProviderInfo info = widget.getAppWidgetInfo(inArrivo);
        if (info != null) {
            int[] caselle = caselle(info);
            Casa.Cosa c = Casa.Cosa.widget(inArrivo, caselle[0], caselle[1]);
            int voluta = pagine.pagina;
            casa.sistema(c, voluta);
            salva();
            mostra();
            pagine.post(() -> pagine.vai(c.pagina, true));
            if (c.pagina != voluta) dillo("Il widget e' nella pagina " + (c.pagina + 1) + ": qui non c'era posto");
            traccia("aggiunto " + c.l + "x" + c.a);
        }
        inArrivo = -1;
    }

    private void annullaWidget() {
        traccia("annullato");
        if (inArrivo >= 0) ospite.deleteAppWidgetId(inArrivo);
        inArrivo = -1;
    }

    @Override protected void onActivityResult(int richiesta, int esito, Intent dati) {
        super.onActivityResult(richiesta, esito, dati);
        if (richiesta == SCEGLI_FOTO && esito == RESULT_OK && dati != null && dati.getData() != null) {
            try {
                Vetro.salva(this, dati.getData(), Math.max(getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels));
                caricaSfondo();
            } catch (java.io.IOException | RuntimeException e) {
                dillo("Non riesco a leggere questa foto");
            }
        }
        if (richiesta == SCEGLI_FILE && esito == RESULT_OK && dati != null && dati.getData() != null) importa(dati.getData());
        if (richiesta != CHIEDI_WIDGET && richiesta != CONFIGURA_WIDGET) return;
        traccia("risposta " + richiesta + " " + esito);
        if (esito != RESULT_OK) annullaWidget();
        else if (richiesta == CHIEDI_WIDGET) configura();
        else tieni();
    }

    // ---------------------------------------------------------------- menu, colore, sfondo, vetro, aggiornamenti

    private void sfondoEStile() {
        if (modifica) esciModifica();
        Pannello p = pannello().chiaro();
        Voce prova = prova();
        p.corpo.addView(new Personalizza(this, colore, grandi, m -> {
            if (prova == null) return null;
            int modo = new Colore(m, colore.tono, colore.intensita).effettivo(notte());
            icona(prova);
            return disegna(prova, modo, colore.tinta(), latoStrati(), 0);
        }, new Personalizza.Azioni() {
            @Override public void colore(Colore nuovo) { usa(nuovo); }

            @Override public void grandi(boolean si) {
                grandi = si;
                preferenze().edit().putBoolean("grandi", si).apply();
                for (Voce v : voci) v.icona = null;
                mostra();
                adattatore.notifyDataSetChanged();
            }

            @Override public void scurisciSfondo() {
                scurisci = !scurisci;
                preferenze().edit().putBoolean("scurisci", scurisci).apply();
                ombra.setVisibility(scurisci ? View.VISIBLE : View.GONE);
            }

            @Override public Integer coloreDelloSfondo() {
                try {
                    android.app.WallpaperColors c = android.app.WallpaperManager.getInstance(MainActivity.this)
                            .getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM);
                    if (c != null) return c.getPrimaryColor().toArgb();
                } catch (RuntimeException e) {
                    // qualche telefono non lo permette
                }
                dillo("Il telefono non dice il colore dello sfondo");
                return null;
            }

            @Override public void sfondo() {
                chiudiPannello();
                sceltaSfondo();
            }

            @Override public void vetro() {
                chiudiPannello();
                regolaVetro();
            }
        }));
        p.mostra(radice);
    }

    /** L'app usata per le anteprime: il calendario o l'orologio, se ci sono. */
    private Voce prova() {
        for (Voce v : voci) {
            String p = v.dove.getPackageName();
            if (p.contains("weather") || p.contains("calendar") || p.contains("clock")) return v;
        }
        return voci.isEmpty() ? null : voci.get(0);
    }

    private void sceltaSfondo() {
        pannello().titolo("Sfondo")
                .riga("Scegli la foto dello sfondo (per la sfocatura)", null, this::scegliFoto)
                .riga("Usa lo sfondo del telefono", null, () -> {
                    // e' la copia dentro l'app, non la foto originale
                    if (Vetro.file(this).isFile() && !Vetro.file(this).delete()) dillo("Non riesco a cambiarlo");
                    caricaSfondo();
                })
                .nota("Il vetro sfocato funziona con una foto scelta qui. La foto resta nel telefono.")
                .mostra(radice);
    }

    private android.content.SharedPreferences preferenze() {
        return getSharedPreferences("home", MODE_PRIVATE);
    }

    private void leggiAspetto() {
        android.content.SharedPreferences p = preferenze();
        // chi aveva «colori originali» nella versione prima resta con le icone chiare
        int primaModo = p.getInt("tinta", -1) == 0 ? Colore.CHIARE : Colore.COLORATE;
        colore = new Colore(p.getInt("modo", primaModo), p.getInt("tono", Colore.TONO_DI_PARTENZA),
                p.getInt("intensita", Colore.INTENSITA_DI_PARTENZA));
        grandi = p.getBoolean("grandi", false);
        grandezza = Casa.tra(p.getInt("grandezza", 40), 0, 100);
        scurisci = p.getBoolean("scurisci", false);
    }

    private void impostazioni() {
        pannello().titolo("Impostazioni")
                .riga("Cambia home (torna a Honor)", null, this::cambiaHome)
                .riga("Grandezza delle icone", null, this::regolaGrandezza)
                .riga("Importa disposizione", null, this::scegliDisposizione)
                .riga("Torna alla disposizione di prima", null, this::disposizioneDiPrima)
                .riga("Cerca aggiornamenti", null, () -> controlla(true))
                .nota("Icone Home " + versione())
                .mostra(radice);
    }

    private void regolaGrandezza() {
        Pannello p = pannello().titolo("Grandezza delle icone");
        cursore(p, "Più piccole ← → più grandi", grandezza, v -> grandezza = v);
        p.pulsante("Fatto", () -> { });
        Runnable prima = p.allaChiusura;
        p.allaChiusura = () -> {
            prima.run();
            preferenze().edit().putInt("grandezza", grandezza).apply();
            for (Voce v : voci) v.icona = null;
            mostra();
            adattatore.notifyDataSetChanged();
        };
        p.mostra(radice);
    }

    /** La barra in basso e' alta un quinto dello schermo, come su Honor, qualunque sia la misura delle icone. */
    private void ariaBarra() {
        int largo = getResources().getDisplayMetrics().widthPixels;
        int aria = Math.max(dp(4), Math.round(largo * 0.2f - latoIcona()) / 2);
        barra.setPadding(dp(4), aria, dp(4), aria);
    }

    private void scegliFoto() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/*"), SCEGLI_FOTO);
        } catch (RuntimeException e) {
            dillo("Non trovo da dove scegliere la foto");
        }
    }

    private void scegliDisposizione() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*"), SCEGLI_FILE);
        } catch (RuntimeException e) {
            dillo("Non trovo da dove scegliere il file");
        }
    }

    /** Legge il file scelto e, dopo conferma, mette le app come dice. La disposizione di adesso si tiene da parte. */
    private void importa(Uri da) {
        List<String[]> app = new ArrayList<>();
        for (Voce v : voci) app.add(new String[]{v.id, v.nome});
        Importa.Esito esito;
        try (java.io.InputStream in = getContentResolver().openInputStream(da)) {
            esito = Importa.leggi(Importa.testo(in), app, casa);
        } catch (java.io.IOException | RuntimeException e) {
            dillo("Non riesco a leggere questo file");
            return;
        }
        if (esito == null) {
            dillo("Questo file non è una disposizione per questo telefono");
            return;
        }
        Pannello p = pannello().titolo("Importare la disposizione?")
                .nota("Metto a posto " + esito.messe + " app. Quella di adesso resta salvata.");
        if (!esito.mancanti.isEmpty()) p.nota("Non trovate: " + TextUtils.join(", ", esito.mancanti));
        p.riga("Importa", null, () -> {
            preferenze().edit().putString("casa_prima", casa.scrivi()).apply();
            casa = esito.casa;
            salva();
            mostra();
        }).riga("Annulla", null, () -> { }).mostra(radice);
    }

    private void disposizioneDiPrima() {
        String prima = preferenze().getString("casa_prima", null);
        if (prima == null) {
            dillo("Non c'è una disposizione di prima");
            return;
        }
        String adesso = casa.scrivi();
        casa = Casa.leggi(prima);
        preferenze().edit().putString("casa_prima", adesso).apply();
        List<String> ids = new ArrayList<>();
        for (Voce v : voci) ids.add(v.id);
        casa.completa(ids);
        salva();
        mostra();
    }

    private void caricaSfondo() {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(m);
        vetro.carica(this, m.widthPixels, m.heightPixels);
        sfondo.setImageBitmap(vetro.foto);
        sfondo.setVisibility(vetro.foto == null ? View.GONE : View.VISIBLE);
        rinfresca(radice);
    }

    private static void rinfresca(View v) {
        v.invalidate();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) rinfresca(((ViewGroup) v).getChildAt(i));
    }

    /** Tre regolazioni, con l'effetto che cambia mentre si sposta il cursore. */
    private void regolaVetro() {
        Pannello p = pannello().titolo("Effetto vetro");
        if (vetro.foto == null) {
            p.nota("Per sfocare serve la foto dello sfondo: Android non lascia leggere quella del telefono. "
                    + "Scegli la stessa foto qui: resta solo nel telefono.");
            p.pulsante("Scegli la foto dello sfondo", this::scegliFoto);
        } else {
            cursore(p, "Sfocatura", vetro.sfoca, v -> {
                vetro.sfoca = v;
                vetro.rifai();
                rinfresca(radice);
            });
        }
        cursore(p, "Pannelli più chiari", vetro.chiaro, v -> {
            vetro.chiaro = v;
            rinfresca(radice);
        });
        cursore(p, "Icone di vetro", trasparenza, v -> trasparenza = v);
        p.pulsante("Fatto", () -> { });
        Runnable prima = p.allaChiusura;
        p.allaChiusura = () -> {
            prima.run();
            getSharedPreferences("home", MODE_PRIVATE).edit().putInt("vetro_sfoca", vetro.sfoca)
                    .putInt("vetro_chiaro", vetro.chiaro).putInt("vetro_icone", trasparenza).apply();
            for (Voce v : voci) v.icona = null;
            mostra();
            adattatore.notifyDataSetChanged();
        };
        p.mostra(radice);
    }

    private void cursore(Pannello p, String nome, int valore, java.util.function.IntConsumer scelto) {
        p.nota(nome);
        Cursore c = new Cursore(this, valore, scelto);
        c.setContentDescription(nome);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, dp(46));
        l.setMargins(dp(14), 0, dp(14), 0);
        p.corpo.addView(c, l);
    }

    /** Il nuovo aspetto si vede subito; mentre il dito scorre sulle barre si ridipinge al piu' ogni 60 ms. */
    private void usa(Colore nuovo) {
        colore = nuovo;
        preferenze().edit().putInt("modo", nuovo.modo).putInt("tono", nuovo.tono).putInt("intensita", nuovo.intensita).apply();
        if (daRidipingere) return;
        daRidipingere = true;
        davanti.postDelayed(() -> {
            daRidipingere = false;
            for (Voce v : voci) v.icona = null;
            ridipingi(radice);
            adattatore.notifyDataSetChanged();
        }, 60);
    }

    /** Cambia le figure dove sono, senza ricostruire la home. */
    private void ridipingi(View v) {
        if (v instanceof AppWidgetHostView) {
            tingi(v);
            return;
        }
        if (v instanceof ImageView && v.getTag() instanceof Voce) ((ImageView) v).setImageBitmap(icona((Voce) v.getTag()));
        else if (v instanceof ImageView && v.getTag() instanceof Casa.Cosa)
            ((ImageView) v).setImageBitmap(iconaCartella((Casa.Cosa) v.getTag()));
        if (v instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) ridipingi(((ViewGroup) v).getChildAt(i));
    }

    /**
     * Con le icone colorate anche i widget prendono il colore, come su iPhone: quelli chiari diventano scuri con le
     * scritte colorate, quelli gia' scuri si tingono soltanto.
     */
    private void tingi(View vista) {
        int id = vista instanceof AppWidgetHostView ? ((AppWidgetHostView) vista).getAppWidgetId() : -1;
        if (modo() != Colore.COLORATE || originale(id)) {
            vista.setLayerType(View.LAYER_TYPE_NONE, null);
            if (android.os.Build.VERSION.SDK_INT >= 31) vista.setRenderEffect(null);
            return;
        }
        velaDiColore(vista, false);
        // il contenuto del widget arriva un attimo dopo: allora si guarda se e' chiaro
        vista.postDelayed(() -> {
            if (modo() == Colore.COLORATE && !originale(id) && chiaro(vista)) velaDiColore(vista, true);
        }, 500);
    }

    /** I widget che l'utente vuole coi loro colori anche quando le icone sono colorate. */
    private java.util.Set<String> originali() {
        return preferenze().getStringSet("widget_originali", java.util.Collections.emptySet());
    }

    private boolean originale(int widgetId) {
        return originali().contains(String.valueOf(widgetId));
    }

    private static boolean chiaro(View vista) {
        if (vista.getWidth() <= 0 || vista.getHeight() <= 0) return false;
        try {
            Bitmap b = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.scale(48f / vista.getWidth(), 48f / vista.getHeight());
            vista.draw(c);
            float somma = 0;
            int quanti = 0;
            for (int y = 0; y < 48; y++)
                for (int x = 0; x < 48; x++) {
                    int p = b.getPixel(x, y);
                    if ((p >>> 24) < 200) continue;
                    somma += Tinta.luce(p);
                    quanti++;
                }
            return quanti > 48 * 48 * 35 / 100 && somma / quanti > 0.55f;
        } catch (RuntimeException e) {
            return false;   // widget che non si lascia disegnare: resta tinto e basta
        }
    }

    /** Si colora quello che e' disegnato sopra; il nero e i grigi scuri dei fondi restano neri. */
    private static final String VELA = "uniform shader disegno; uniform float3 tinta; uniform float inverti;"
            + "half4 main(float2 p) {"
            + "  half4 c = disegno.eval(p);"
            + "  if (c.a <= 0.0) return c;"
            + "  half3 v = c.rgb / c.a;"
            + "  float luce = dot(v, half3(0.2126, 0.7152, 0.0722));"
            + "  float alto = max(v.r, max(v.g, v.b)), basso = min(v.r, min(v.g, v.b));"
            + "  float forza = inverti > 0.5 ? 1.0 - luce : max(luce, 0.6 * (alto - basso));"
            + "  float quanto = smoothstep(0.26, 0.40, forza);"
            + "  float fondo = inverti > 0.5 ? 0.0 : luce;"
            + "  half3 esito = mix(half3(fondo), half3(tinta) * min(1.0, forza * 1.1), quanto);"
            + "  return half4(esito * c.a, c.a);"
            + "}";

    private void velaDiColore(View vista, boolean inverti) {
        int t = colore.tinta();
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            android.graphics.RuntimeShader vela = new android.graphics.RuntimeShader(VELA);
            vela.setFloatUniform("tinta", ((t >> 16) & 255) / 255f, ((t >> 8) & 255) / 255f, (t & 255) / 255f);
            vela.setFloatUniform("inverti", inverti ? 1f : 0f);
            vista.setRenderEffect(android.graphics.RenderEffect.createRuntimeShaderEffect(vela, "disegno"));
            return;
        }
        float[] m = new float[20];
        float[] luce = {.2126f, .7152f, .0722f};
        for (int canale = 0; canale < 3; canale++) {
            float acceso = ((t >> (16 - 8 * canale)) & 255) / 255f * 1.3f;
            for (int k = 0; k < 3; k++) m[canale * 5 + k] = luce[k] * (inverti ? -acceso : acceso);
            m[canale * 5 + 4] = (inverti ? acceso * 0.8f : -acceso * 0.2f) * 255;
        }
        m[18] = 1;
        Paint p = new Paint();
        p.setColorFilter(new android.graphics.ColorMatrixColorFilter(m));
        // disegnato dal processore: un widget sta fermo
        vista.setLayerType(View.LAYER_TYPE_SOFTWARE, p);
    }

    private String versione() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    /** La scelta della home la fa sempre Android: da qui si attiva e da qui si torna a quella di prima. */
    private void cambiaHome() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    /** Lo dice Android: cercando tra le altre app non si vedrebbero quelle nascoste. */
    private boolean predefinita() {
        return getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_HOME);
    }

    @Override protected void onResume() {
        super.onResume();
        long ora = SystemClock.elapsedRealtime();
        if (nuova > 0) proponi();
        else if (controllato == 0 || ora - controllato > OGNI) controlla(false);
    }

    /** Cerca una versione nuova. Senza rete non dice niente, a meno che lo abbia chiesto l'utente. */
    private void controlla(boolean aMano) {
        controllato = SystemClock.elapsedRealtime();
        aggiornamento.controlla(false, (esito, build) -> {
            if (isDestroyed()) return;
            if (esito.equals("nuova")) {
                nuova = build;
                tastoNuova.setText("Installa la versione 0.1." + build);
                tastoNuova.setVisibility(View.VISIBLE);
                if (aMano) proposto = 0;
                proponi();
            } else if (esito.equals("errore")) {
                controllato = 0;   // si riprova alla prossima occasione
                if (aMano) dillo("Controllo non riuscito");
            } else if (aMano) dillo("Hai l'ultima versione");
        });
    }

    private void proponi() {
        long ora = SystemClock.elapsedRealtime();
        if (isFinishing() || aperto != null || (proposto != 0 && ora - proposto < RIPROPONI)) return;
        proposto = ora;
        pannello().titolo("Nuova versione 0.1." + nuova)
                .nota("Vuoi installarla adesso?")
                .pulsante("Installa", this::installa)
                .riga("Più tardi", null, () -> { })
                .mostra(radice);
    }

    private void installa() {
        if (inCorso) return;
        inCorso = true;
        dillo("Scarico l'aggiornamento…");
        aggiornamento.controlla(true, (esito, build) -> {
            inCorso = false;
            if (esito.equals("errore")) dillo("Aggiornamento non riuscito, riprova");
            else if (esito.equals("permesso")) dillo("Consenti l'installazione, poi torna qui e tocca Installa");
        });
    }

    // ---------------------------------------------------------------- aiuti

    /** Solo i passaggi dei widget, per capire i problemi: nel registro non finiscono dati personali. */
    private static void traccia(String cosa) {
        Log.i("IconeHome", cosa);
    }

    private void apri(Voce v) {
        try {
            app.startMainActivity(v.dove, v.utente, null, null);
        } catch (RuntimeException e) {
            dillo("Non riesco ad aprire " + v.nome);
        }
    }

    private void scheda(Voce v) {
        try {
            app.startAppDetailsActivity(v.dove, v.utente, null, null);
        } catch (RuntimeException e) {
            dillo("Non riesco ad aprire la scheda");
        }
    }

    private void dillo(String testo) {
        Toast.makeText(this, testo, Toast.LENGTH_LONG).show();
    }

    private LinearLayout colonna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView testo(String scritta, int grande) {
        TextView t = new TextView(this);
        t.setText(scritta);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(grande);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(4, 0, 1, 0xCC000000);   // si legge su qualsiasi sfondo
        return t;
    }

    private GradientDrawable forma(int colore, int raggio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore);
        g.setCornerRadius(dp(raggio));
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private final BaseAdapter adattatore = new BaseAdapter() {
        @Override public int getCount() { return trovate.size(); }
        @Override public Object getItem(int i) { return trovate.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View vecchia, ViewGroup dentro) {
            LinearLayout cella = (LinearLayout) vecchia;
            if (cella == null) {
                cella = colonna();
                cella.setGravity(Gravity.CENTER_HORIZONTAL);
                cella.addView(new ImageView(MainActivity.this), new LinearLayout.LayoutParams(latoIcona(), latoIcona()));
                TextView t = testo("", 12);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                cella.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            Voce v = trovate.get(i);
            ((ImageView) cella.getChildAt(0)).setImageBitmap(icona(v));
            ((TextView) cella.getChildAt(1)).setText(v.nome);
            return cella;
        }
    };
}
