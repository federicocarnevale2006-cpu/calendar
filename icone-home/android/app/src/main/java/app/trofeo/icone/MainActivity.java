package app.trofeo.icone;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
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
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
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
        Bitmap icona;      // ridisegnata quando serve, col colore di adesso
    }

    private static final int CHIEDI_WIDGET = 1, CONFIGURA_WIDGET = 2, SCEGLI_FOTO = 3;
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
    private Colore colore;

    private FrameLayout radice;
    private LinearLayout pagina, barra, cassetto;
    private Pagine pagine;
    private TextView puntini, pillola, cestino, tastoNuova;
    private ImageView sfondo, fantasma;
    private FrameLayout velo;                                  // la cartella aperta
    private EditText cerca;
    private AlertDialog avviso;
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
        colore = Colore.da(getSharedPreferences("home", MODE_PRIVATE).getInt("tinta", Colore.DI_PARTENZA));
        casa = Casa.leggi(getSharedPreferences("home", MODE_PRIVATE).getString("casa", null));
        vetro.sfoca = getSharedPreferences("home", MODE_PRIVATE).getInt("vetro_sfoca", 55);
        vetro.chiaro = getSharedPreferences("home", MODE_PRIVATE).getInt("vetro_chiaro", 20);
        trasparenza = getSharedPreferences("home", MODE_PRIVATE).getInt("vetro_icone", 20);
        if (stato != null) inArrivo = stato.getInt("inArrivo", -1);
        costruisci();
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
        // tasto Home: si chiude tutto e si torna alla prima pagina
        if (cassetto.getVisibility() == View.VISIBLE || velo != null) {
            chiudiCassetto();
            chiudiCartella();
        } else pagine.vai(0, true);
    }

    @Override public void onBackPressed() {
        if (cassetto.getVisibility() == View.VISIBLE) chiudiCassetto();
        else if (velo != null) chiudiCartella();
        else if (!predefinita()) finishAndRemoveTask();
        // come home predefinita e' il fondo
    }

    /** Qui passano tutti i tocchi: il trascinamento e lo scorrimento verso l'alto. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        ditoX = e.getRawX();
        ditoY = e.getRawY();
        int cosa = e.getActionMasked();
        if (presa != null) {
            if (cosa == MotionEvent.ACTION_MOVE) trascina();
            else if (cosa == MotionEvent.ACTION_UP) lascia();
            else if (cosa == MotionEvent.ACTION_CANCEL) annullaPresa();
            return true;
        }
        if (cosa == MotionEvent.ACTION_DOWN) {
            partenzaX = ditoX;
            partenzaY = ditoY;
        } else if (cosa == MotionEvent.ACTION_UP && cassetto.getVisibility() != View.VISIBLE && velo == null) {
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
        pagina = colonna();

        pagine = new Pagine(this);
        pagine.cambiata = this::puntini;
        pagina.addView(pagine, new LinearLayout.LayoutParams(-1, 0, 1));
        puntini = testo("", 12);
        pagina.addView(puntini, new LinearLayout.LayoutParams(-1, dp(18)));

        tastoNuova = testo("", 14);
        tastoNuova.setTextColor(0xFFFFD166);
        tastoNuova.setOnClickListener(v -> installa());
        tastoNuova.setVisibility(View.GONE);
        pagina.addView(tastoNuova, new LinearLayout.LayoutParams(-1, dp(32)));

        pillola = testo("⌕  Cerca", 14);
        pillola.setPadding(dp(20), 0, dp(20), 0);
        pillola.setBackground(vetro.lastra(pillola, dp(18)));
        pillola.setOnClickListener(v -> apriCassetto());
        pillola.setOnLongClickListener(v -> menu());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(36));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.setMargins(0, dp(4), 0, dp(8));
        pagina.addView(pillola, p);

        barra = new LinearLayout(this);
        barra.setBackground(vetro.lastra(barra, dp(30)));
        barra.setPadding(dp(4), dp(10), dp(4), dp(10));
        barra.setOnLongClickListener(v -> menu());
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(-1, -2);
        b.setMargins(dp(10), 0, dp(10), dp(8));
        pagina.addView(barra, b);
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
        sopra.topMargin = dp(48);
        cestino.setPadding(dp(28), 0, dp(28), 0);
        radice.addView(cestino, sopra);
        fantasma = new ImageView(this);
        fantasma.setVisibility(View.GONE);
        radice.addView(fantasma, new FrameLayout.LayoutParams(-2, -2));

        radice.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime());
            pagina.setPadding(s.left, s.top, s.right, s.bottom);
            cassetto.setPadding(s.left + dp(8), s.top, s.right + dp(8), s.bottom);
            ((FrameLayout.LayoutParams) cestino.getLayoutParams()).topMargin = s.top + dp(8);
            return WindowInsets.CONSUMED;
        });
        setContentView(radice);
    }

    private void apriCassetto() {
        cerca.setText("");
        filtra();
        cassetto.setVisibility(View.VISIBLE);
    }

    private void chiudiCassetto() {
        if (cassetto.getVisibility() != View.VISIBLE) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(cerca.getWindowToken(), 0);
        cassetto.setVisibility(View.GONE);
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
        final int mio = ++giro;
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
                    nuove.add(v);
                }
            }
            Collator ordine = Collator.getInstance();
            nuove.sort((x, y) -> ordine.compare(x.nome, y.nome));
            davanti.post(() -> {
                if (mio != giro) return;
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
                if (presa == null) mostra();
            });
        });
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
        return Math.round(getResources().getDisplayMetrics().widthPixels * 0.135f);
    }

    private Bitmap icona(Voce v) {
        if (v.icona == null) {
            try {
                v.icona = Disegno.icona(v.originale, colore, latoIcona(), trasparenza);
            } catch (RuntimeException e) {
                // un'icona rotta non deve far cadere la home
                v.icona = Disegno.icona(getPackageManager().getDefaultActivityIcon(), colore, latoIcona(), trasparenza);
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

    /** Ridisegna pagine e barra in basso. */
    private void mostra() {
        int dove = pagine.pagina;
        pagine.removeAllViews();
        for (int n = 0; n < casa.pagine(); n++) pagine.addView(foglio(n));
        pagine.pagina = Math.min(dove, casa.pagine() - 1);
        puntini();
        barra.removeAllViews();
        for (int i = 0; i < Casa.COLONNE; i++) {
            Casa.Cosa c = casa.in(Casa.BARRA, i, 0);
            View v = c == null ? null : vista(c, false);
            if (v == null) {
                v = new View(this);
                v.setOnLongClickListener(x -> menu());
            }
            barra.addView(v, new LinearLayout.LayoutParams(0, latoIcona(), 1));
        }
    }

    private Pagine.Foglio foglio(int n) {
        Pagine.Foglio f = new Pagine.Foglio(this);
        f.setPadding(0, 0, 0, 0);
        f.setOnLongClickListener(v -> menu());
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
            nome = v.nome;
        } else {
            figura.setBackground(vetro.lastra(figura, latoIcona() * 0.26f));
            figura.setImageBitmap(iconaCartella(c));
            nome = c.nome;
        }
        cella.addView(figura, new LinearLayout.LayoutParams(latoIcona(), latoIcona()));
        if (conNome) {
            TextView t = testo(nome, 12);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            cella.addView(t, new LinearLayout.LayoutParams(-1, dp(20)));
        }
        cella.setContentDescription(nome);
        cella.setOnClickListener(x -> {
            if (c.tipo == Casa.CARTELLA) apriCartella(c);
            else apri(v);
        });
        cella.setOnLongClickListener(x -> {
            prendi(c, null, cella);
            return true;
        });
        return cella;
    }

    private void apriCartella(Casa.Cosa c) {
        chiudiCartella();
        velo = new FrameLayout(this);
        velo.setBackgroundColor(0x99000000);
        velo.setOnClickListener(v -> chiudiCartella());
        LinearLayout scheda = colonna();
        scheda.setClickable(true);
        scheda.setPadding(dp(12), dp(12), dp(12), dp(16));
        scheda.setBackground(vetro.lastra(scheda, dp(28)));
        TextView titolo = testo(c.nome, 20);
        titolo.setOnClickListener(v -> rinomina(c));
        scheda.addView(titolo, new LinearLayout.LayoutParams(-1, dp(44)));
        LinearLayout corpo = colonna();
        LinearLayout riga = null;
        int n = 0;
        for (String id : c.app) {
            Voce v = cercaVoce(id);
            if (v == null) continue;
            if (n % 3 == 0) {
                riga = new LinearLayout(this);
                riga.setPadding(0, dp(8), 0, dp(8));
                corpo.addView(riga);
            }
            LinearLayout cella = colonna();
            cella.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView figura = new ImageView(this);
            figura.setImageBitmap(icona(v));
            cella.addView(figura, new LinearLayout.LayoutParams(latoIcona(), latoIcona()));
            TextView t = testo(v.nome, 12);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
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
        scorri.addView(corpo);
        scheda.addView(scorri, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        p.setMargins(dp(28), dp(80), dp(28), dp(80));
        velo.addView(scheda, p);
        radice.addView(velo, radice.indexOfChild(cestino));
    }

    private void chiudiCartella() {
        if (velo == null) return;
        radice.removeView(velo);
        velo = null;
    }

    private void rinomina(Casa.Cosa c) {
        EditText campo = new EditText(this);
        campo.setSingleLine(true);
        campo.setText(c.nome);
        new AlertDialog.Builder(this).setTitle("Nome della cartella").setView(campo)
                .setPositiveButton("Salva", (d, n) -> {
                    c.nome = Casa.pulito(campo.getText().toString());
                    salva();
                    chiudiCartella();
                    mostra();
                })
                .setNegativeButton("Annulla", null).show();
    }

    // ---------------------------------------------------------------- trascinare

    /** Tenendo premuto si «prende» in mano: si trascina, oppure si lascia li' per avere il menu. */
    private void prendi(Casa.Cosa c, String id, View da) {
        if (presa != null || da.getWidth() == 0) return;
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
        fantasma.setScaleX(1.08f);
        fantasma.setScaleY(1.08f);
        fantasma.setVisibility(View.VISIBLE);
        muoviFantasma();
        da.setAlpha(0.25f);
        da.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        // si toglie il tocco a chi lo aveva, cosi' non scorre e non apre niente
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
            if (pagine.getChildCount() > casa.pagine()) return;
            pagine.addView(new Pagine.Foglio(this));
            pagine.post(() -> pagine.vai(pagine.getChildCount() - 1, true));
        } else pagine.vai(pagine.pagina + versoPagina, true);
        davanti.postDelayed(volta, 900);
    }

    private void lascia() {
        Casa.Cosa c = presa;
        String id = daCartella;
        View da = vistaPresa;
        boolean spostato = mosso;
        fineTrascinamento();
        if (!spostato) {
            if (id == null) menuCosa(c, da);
            return;
        }
        String prima = casa.scrivi();
        if (suVista(cestino)) {
            togli(c, id);
        } else {
            if (id != null) {                       // viene da una cartella o dall'elenco
                casa.stacca(id);
                casa.nascoste.remove(id);
            }
            if (!posa(c)) {
                casa = Casa.leggi(prima);
                dillo("Li' non ci sta");
            }
        }
        casa.compatta();
        salva();
        cestino.setVisibility(View.GONE);
        mostra();
    }

    private boolean posa(Casa.Cosa c) {
        if (suVista(barra)) {
            int[] dove = new int[2];
            barra.getLocationOnScreen(dove);
            int x = Casa.tra((int) ((ditoX - dove[0]) * Casa.COLONNE / barra.getWidth()), 0, Casa.COLONNE - 1);
            return casa.lascia(c, Casa.BARRA, x, 0, centro((ditoX - dove[0]) * Casa.COLONNE / barra.getWidth() - x));
        }
        int[] dove = new int[2];
        pagine.getLocationOnScreen(dove);
        float cellaL = pagine.getWidth() / (float) Casa.COLONNE, cellaA = pagine.getHeight() / (float) Casa.RIGHE;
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

    private boolean suVista(View v) {
        if (v.getVisibility() != View.VISIBLE) return false;
        int[] dove = new int[2];
        v.getLocationOnScreen(dove);
        return ditoX >= dove[0] && ditoX <= dove[0] + v.getWidth() && ditoY >= dove[1] - dp(12) && ditoY <= dove[1] + v.getHeight() + dp(12);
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

    /** Il menu che compare tenendo premuto e lasciando. */
    private void menuCosa(Casa.Cosa c, View da) {
        cestino.setVisibility(View.GONE);
        PopupMenu m = new PopupMenu(this, da);
        List<Runnable> fai = new ArrayList<>();
        BiConsumer<String, Runnable> voce = (scritta, azione) -> {
            m.getMenu().add(0, fai.size(), fai.size(), scritta);
            fai.add(azione);
        };
        if (c.tipo == Casa.APP) {
            Voce v = cercaVoce(c.app.get(0));
            if (v == null) return;
            for (ShortcutInfo s : scorciatoie(v)) voce.accept(String.valueOf(s.getShortLabel()), () -> {
                try {
                    app.startShortcut(s, null, null);
                } catch (RuntimeException e) {
                    dillo("Non riesco ad aprirlo");
                }
            });
            voce.accept("Informazioni app", () -> scheda(v));
            voce.accept("Togli dalla home", () -> cambia(() -> casa.togliDallaHome(v.id)));
            if (disinstallabile(v)) voce.accept("Disinstalla", () -> startActivity(
                    new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + v.dove.getPackageName()))));
        } else if (c.tipo == Casa.CARTELLA) {
            voce.accept("Cambia nome", () -> rinomina(c));
            voce.accept("Sciogli la cartella", () -> cambia(() -> casa.sciogli(c)));
        } else {
            voce.accept("Piu' largo", () -> misura(c, 1, 0));
            voce.accept("Piu' stretto", () -> misura(c, -1, 0));
            voce.accept("Piu' alto", () -> misura(c, 0, 1));
            voce.accept("Piu' basso", () -> misura(c, 0, -1));
            voce.accept("Togli il widget", () -> cambia(() -> togli(c, null)));
        }
        m.setOnMenuItemClickListener(i -> {
            fai.get(i.getItemId()).run();
            return true;
        });
        m.show();
    }

    private void cambia(Runnable cosa) {
        cosa.run();
        casa.compatta();
        salva();
        mostra();
    }

    private void misura(Casa.Cosa c, int dl, int da) {
        int l = Casa.tra(c.l + dl, 1, Casa.COLONNE), a = Casa.tra(c.a + da, 1, Casa.RIGHE);
        int x = Math.min(c.x, Casa.COLONNE - l), y = Math.min(c.y, Casa.RIGHE - a);
        if (!casa.libero(c.pagina, x, y, l, a, c)) {
            dillo("Non c'e' posto: sposta prima le icone vicine");
            return;
        }
        cambia(() -> {
            c.x = x;
            c.y = y;
            c.l = l;
            c.a = a;
        });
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
        float d = getResources().getDisplayMetrics().density;
        int largo = Math.round(getResources().getDisplayMetrics().widthPixels * c.l / (Casa.COLONNE * d));
        int alto = Math.round(c.a * 90f);
        vista.updateAppWidgetSize(new Bundle(), largo, alto, largo, alto);
        vista.setOnLongClickListener(x -> {
            prendi(c, null, vista);
            return true;
        });
        return vista;
    }

    private void aggiungiWidget() {
        List<AppWidgetProviderInfo> elenco = new ArrayList<>(widget.getInstalledProviders());
        PackageManager pm = getPackageManager();
        List<String[]> nomi = new ArrayList<>();
        for (AppWidgetProviderInfo i : elenco) {
            String di;
            try {
                di = pm.getApplicationLabel(pm.getApplicationInfo(i.provider.getPackageName(), 0)).toString();
            } catch (PackageManager.NameNotFoundException e) {
                di = i.provider.getPackageName();
            }
            nomi.add(new String[]{di + " · " + i.loadLabel(pm), String.valueOf(nomi.size())});
        }
        Collator ordine = Collator.getInstance();
        nomi.sort((a, b) -> ordine.compare(a[0], b[0]));
        String[] scritte = new String[nomi.size()];
        for (int i = 0; i < scritte.length; i++) scritte[i] = nomi.get(i)[0];
        new AlertDialog.Builder(this).setTitle("Quale widget?")
                .setItems(scritte, (d, n) -> lega(elenco.get(Integer.parseInt(nomi.get(n)[1])))).show();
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
            float cellaL = getResources().getDisplayMetrics().widthPixels / (float) Casa.COLONNE;
            float cellaA = pagine.getHeight() > 0 ? pagine.getHeight() / (float) Casa.RIGHE : dp(90);
            Casa.Cosa c = Casa.Cosa.widget(inArrivo, (int) Math.ceil(info.minWidth / cellaL), (int) Math.ceil(info.minHeight / cellaA));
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
        if (richiesta != CHIEDI_WIDGET && richiesta != CONFIGURA_WIDGET) return;
        traccia("risposta " + richiesta + " " + esito);
        if (esito != RESULT_OK) annullaWidget();
        else if (richiesta == CHIEDI_WIDGET) configura();
        else tieni();
    }

    // ---------------------------------------------------------------- menu, colore, sfondo, vetro, aggiornamenti

    private boolean menu() {
        if (presa != null) return true;
        String[] cosa = {"Colore delle icone", "Effetto vetro", "Sfondo", "Aggiungi un widget", "Cambia home (torna a Honor)",
                "Cerca aggiornamenti · " + versione()};
        new AlertDialog.Builder(this).setTitle("Icone Home").setItems(cosa, (d, n) -> {
            if (n == 0) scegliColore();
            else if (n == 1) regolaVetro();
            else if (n == 2) scegliSfondo();
            else if (n == 3) aggiungiWidget();
            else if (n == 4) cambiaHome();
            else controlla(true);
        }).show();
        return true;
    }

    private void scegliSfondo() {
        String[] cosa = {"Scegli una foto (vetro sfocato)", "Usa lo sfondo del telefono"};
        new AlertDialog.Builder(this).setTitle("Sfondo").setItems(cosa, (d, n) -> {
            if (n == 0) {
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("image/*"), SCEGLI_FOTO);
                } catch (RuntimeException e) {
                    dillo("Non trovo da dove scegliere la foto");
                }
            } else {
                // e' la copia dentro l'app, non la foto originale
                if (Vetro.file(this).isFile() && !Vetro.file(this).delete()) dillo("Non riesco a cambiarlo");
                caricaSfondo();
            }
        }).show();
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
        LinearLayout corpo = colonna();
        corpo.setPadding(dp(20), dp(8), dp(20), dp(8));
        cursore(corpo, "Sfocatura" + (vetro.foto == null ? " (serve una foto scelta in Sfondo)" : ""), vetro.sfoca, v -> {
            vetro.sfoca = v;
            vetro.rifai();
            rinfresca(radice);
        });
        cursore(corpo, "Pannelli piu' chiari", vetro.chiaro, v -> {
            vetro.chiaro = v;
            rinfresca(radice);
        });
        cursore(corpo, "Icone di vetro (trasparenza)", trasparenza, v -> trasparenza = v);
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Effetto vetro").setView(corpo)
                .setPositiveButton("Fatto", null).create();
        d.setOnDismissListener(x -> {
            getSharedPreferences("home", MODE_PRIVATE).edit().putInt("vetro_sfoca", vetro.sfoca)
                    .putInt("vetro_chiaro", vetro.chiaro).putInt("vetro_icone", trasparenza).apply();
            for (Voce v : voci) v.icona = null;
            mostra();
            adattatore.notifyDataSetChanged();
        });
        if (d.getWindow() != null) d.getWindow().setDimAmount(0.1f);   // per vedere l'effetto dietro
        d.show();
    }

    private void cursore(LinearLayout dentro, String nome, int valore, java.util.function.IntConsumer scelto) {
        TextView t = testo(nome, 14);
        t.setGravity(Gravity.START);
        dentro.addView(t);
        SeekBar s = new SeekBar(this);
        s.setMax(100);
        s.setProgress(valore);
        s.setContentDescription(nome);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int v, boolean utente) { scelto.accept(v); }
            @Override public void onStartTrackingTouch(SeekBar b) { }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
        dentro.addView(s, new LinearLayout.LayoutParams(-1, dp(44)));
    }

    /** Ruota dei colori con anteprima: il colore si applica con «Applica». */
    private void scegliColore() {
        final int[] tinta = {colore.tinta == 0 ? Colore.DI_PARTENZA : colore.tinta};
        LinearLayout corpo = colonna();
        corpo.setPadding(dp(16), dp(8), dp(16), 0);

        ImageView anteprima = new ImageView(this);
        Voce prova = voci.isEmpty() ? null : voci.get(0);
        Runnable mostra = () -> {
            if (prova != null) anteprima.setImageBitmap(Disegno.icona(prova.originale, Colore.da(tinta[0]), latoIcona(), trasparenza));
        };
        mostra.run();
        corpo.addView(anteprima, new LinearLayout.LayoutParams(-1, latoIcona()));
        corpo.addView(new Ruota(this, c -> {
            tinta[0] = c;
            mostra.run();
        }));
        ScrollView scorri = new ScrollView(this);   // in orizzontale la ruota non ci sta tutta
        scorri.addView(corpo);

        new AlertDialog.Builder(this).setTitle("Colore delle icone").setView(scorri)
                .setPositiveButton("Applica", (d, i) -> usa(tinta[0]))
                .setNeutralButton("Originali", (d, i) -> usa(0))
                .setNegativeButton("Annulla", null).show();
    }

    private void usa(int tinta) {
        colore = Colore.da(tinta);
        getSharedPreferences("home", MODE_PRIVATE).edit().putInt("tinta", tinta).apply();
        for (Voce v : voci) v.icona = null;
        mostra();
        adattatore.notifyDataSetChanged();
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
        if (isFinishing() || (avviso != null && avviso.isShowing()) || (proposto != 0 && ora - proposto < RIPROPONI)) return;
        proposto = ora;
        avviso = new AlertDialog.Builder(this).setTitle("Nuova versione 0.1." + nuova)
                .setMessage("Vuoi installarla adesso?")
                .setPositiveButton("Installa", (d, i) -> installa())
                .setNegativeButton("Più tardi", null).show();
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
