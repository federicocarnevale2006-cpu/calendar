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
import android.content.pm.LauncherApps;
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
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** La home: sfondo del telefono, widget, righe di app e cartelle, «Cerca», barra in basso. */
public class MainActivity extends Activity {
    private static final class Voce {
        String id, nome;
        ComponentName dove;
        UserHandle utente;
        Drawable originale;
        Bitmap icona;      // ridisegnata quando serve, col colore di adesso
    }

    private static final int CHIEDI_WIDGET = 1, CONFIGURA_WIDGET = 2;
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
    private LinearLayout pagina, zonaWidget, righe, barra, cassetto;
    private EditText cerca;
    private TextView tastoNuova;
    private AlertDialog avviso;
    private int giro, nuova, daSpostare = -1, inArrivo = -1;
    private long controllato, proposto;
    private boolean inCorso, sistema;
    private float partenzaX, partenzaY;
    private Aggiornamento aggiornamento;

    private final LauncherApps.Callback cambi = new LauncherApps.Callback() {
        @Override public void onPackageAdded(String p, UserHandle u) { ricarica(); }
        @Override public void onPackageRemoved(String p, UserHandle u) { ricarica(); }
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
        if (stato != null) inArrivo = stato.getInt("inArrivo", -1);
        costruisci();
        app.registerCallback(cambi, davanti);
        mostraWidget();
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
        chiudiCassetto();   // tasto Home: si torna alla pagina
        daSpostare = -1;
        if (sistema) {
            sistema = false;
            mostraPosti();
        }
    }

    @Override public void onBackPressed() {
        if (cassetto.getVisibility() == View.VISIBLE) chiudiCassetto();
        else if (sistema || daSpostare >= 0) {
            sistema = false;
            daSpostare = -1;
            mostraPosti();
        } else if (!predefinita()) finishAndRemoveTask();
        // come home predefinita e' il fondo
    }

    /** Scorrendo verso l'alto nella parte bassa si apre l'elenco delle app. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            partenzaX = e.getRawX();
            partenzaY = e.getRawY();
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP && cassetto.getVisibility() != View.VISIBLE) {
            float su = partenzaY - e.getRawY();
            if (partenzaY > radice.getHeight() * 0.55f && su > dp(90) && su > 2 * Math.abs(e.getRawX() - partenzaX)) {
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
        pagina = colonna();

        ScrollView scorri = new ScrollView(this);
        scorri.setFillViewport(true);
        scorri.setVerticalScrollBarEnabled(false);
        zonaWidget = colonna();
        zonaWidget.setPadding(dp(10), dp(12), dp(10), dp(12));
        zonaWidget.setOnLongClickListener(v -> menu());
        scorri.addView(zonaWidget);
        pagina.addView(scorri, new LinearLayout.LayoutParams(-1, 0, 1));

        tastoNuova = testo("", 14);
        tastoNuova.setTextColor(0xFFFFD166);
        tastoNuova.setOnClickListener(v -> installa());
        tastoNuova.setVisibility(View.GONE);
        pagina.addView(tastoNuova, new LinearLayout.LayoutParams(-1, dp(36)));

        righe = colonna();
        righe.setOnLongClickListener(v -> menu());
        pagina.addView(righe);

        TextView pillola = testo("⌕  Cerca", 14);
        pillola.setBackground(forma(0x55202024, 20));
        pillola.setPadding(dp(20), 0, dp(20), 0);
        pillola.setOnClickListener(v -> apriCassetto());
        pillola.setOnLongClickListener(v -> menu());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(36));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.setMargins(0, dp(10), 0, dp(10));
        pagina.addView(pillola, p);

        barra = new LinearLayout(this);
        barra.setBackground(forma(0x4DFFFFFF, 30));
        barra.setPadding(dp(4), dp(10), dp(4), dp(10));
        barra.setOnLongClickListener(v -> menu());
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(-1, -2);
        b.setMargins(dp(10), 0, dp(10), dp(8));
        pagina.addView(barra, b);
        radice.addView(pagina);

        cassetto = colonna();
        cassetto.setBackgroundColor(0xFF101014);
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
            menuElenco(trovate.get(i));
            return true;
        });
        cassetto.addView(griglia, new LinearLayout.LayoutParams(-1, 0, 1));
        radice.addView(cassetto);

        radice.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime());
            pagina.setPadding(s.left, s.top, s.right, s.bottom);
            cassetto.setPadding(s.left + dp(8), s.top, s.right + dp(8), s.bottom);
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
                if (!getSharedPreferences("home", MODE_PRIVATE).contains("casa")) primaVolta();
                filtra();
                mostraPosti();
            });
        });
    }

    /** La prima volta si mettono al loro posto telefono, messaggi, foto, fotocamera e Play Store. */
    private void primaVolta() {
        metti(Casa.GRIGLIA, new Intent(Intent.ACTION_DIAL));
        metti(Casa.GRIGLIA + 1, new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")));
        metti(Casa.GRIGLIA + 3, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY));
        metti(Casa.GRIGLIA + 4, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        for (Voce v : voci) if (v.dove.getPackageName().equals("com.android.vending")) casa.posti[8] = Casa.singola(v.id);
        salva();
    }

    private void metti(int posto, Intent cosa) {
        ResolveInfo r = getPackageManager().resolveActivity(cosa, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null || r.activityInfo == null) return;
        for (Voce v : voci) {
            if (v.dove.getPackageName().equals(r.activityInfo.packageName) && v.utente.equals(Process.myUserHandle())) {
                casa.posti[posto] = Casa.singola(v.id);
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
                v.icona = Disegno.icona(v.originale, colore, latoIcona());
            } catch (RuntimeException e) {
                // un'icona rotta non deve far cadere la home
                v.icona = Disegno.icona(getPackageManager().getDefaultActivityIcon(), colore, latoIcona());
            }
        }
        return v.icona;
    }

    /** L'anteprima della cartella: fino a nove icone piccole, come sulla home Honor. */
    private Bitmap iconaCartella(Casa.Posto p) {
        int lato = latoIcona();
        Bitmap b = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888);
        Canvas tela = new Canvas(b);
        Paint pennello = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        pennello.setColor(0x66B0B0B8);
        tela.drawRoundRect(0, 0, lato, lato, lato * 0.26f, lato * 0.26f, pennello);
        pennello.setColor(0xFF000000);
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

    private void mostraPosti() {
        righe.removeAllViews();
        barra.removeAllViews();
        boolean occupata = false;
        for (int i = 0; i < Casa.GRIGLIA; i++) occupata |= casa.posti[i] != null;
        for (int r = 0; r < Casa.GRIGLIA / Casa.COLONNE; r++) {
            // una riga vuota si nasconde (se l'altra ha qualcosa), cosi' le icone stanno in basso come su Honor
            boolean vuota = true;
            for (int c = 0; c < Casa.COLONNE; c++) vuota &= casa.posti[r * Casa.COLONNE + c] == null;
            if (vuota && occupata && !sistema && daSpostare < 0) continue;
            LinearLayout riga = new LinearLayout(this);
            riga.setPadding(dp(8), dp(8), dp(8), 0);
            for (int c = 0; c < Casa.COLONNE; c++)
                riga.addView(posto(r * Casa.COLONNE + c, true), new LinearLayout.LayoutParams(0, -2, 1));
            righe.addView(riga);
        }
        for (int i = Casa.GRIGLIA; i < Casa.POSTI; i++) barra.addView(posto(i, false), new LinearLayout.LayoutParams(0, -2, 1));
    }

    private View posto(int i, boolean conNome) {
        Casa.Posto p = casa.posti[i];
        LinearLayout cella = colonna();
        cella.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView figura = new ImageView(this);
        String nome = "";
        Voce v = p != null && !p.cartella() ? cercaVoce(p.app.get(0)) : null;
        if (v != null) {
            figura.setImageBitmap(icona(v));
            nome = v.nome;
        } else if (p != null && p.cartella()) {
            figura.setImageBitmap(iconaCartella(p));
            nome = p.nome;
        } else if (sistema || daSpostare >= 0) {
            figura.setBackground(forma(0x33FFFFFF, 14));
        }
        cella.addView(figura, new LinearLayout.LayoutParams(latoIcona(), latoIcona()));
        if (conNome) {
            TextView t = testo(nome, 12);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            cella.addView(t, new LinearLayout.LayoutParams(-1, dp(22)));
        }
        cella.setContentDescription(p == null ? "Posto " + i : nome);
        cella.setOnClickListener(x -> tocco(i));
        cella.setOnLongClickListener(x -> {
            if (casa.posti[i] == null) scegliContenuto(i);
            else menuPosto(i);
            return true;
        });
        return cella;
    }

    private void tocco(int i) {
        if (daSpostare >= 0) {
            casa.scambia(daSpostare, i);
            daSpostare = -1;
            salva();
            mostraPosti();
            return;
        }
        Casa.Posto p = casa.posti[i];
        if (p == null) {
            if (sistema) scegliContenuto(i);
        } else if (p.cartella()) {
            apriCartella(p);
        } else {
            Voce v = cercaVoce(p.app.get(0));
            if (v != null) apri(v);
        }
    }

    private void scegliContenuto(int i) {
        String[] cosa = {"Un'app", "Una cartella"};
        new AlertDialog.Builder(this).setTitle("Metti qui").setItems(cosa, (d, n) -> {
            if (n == 0) scegliApp(i);
            else nomeCartella("", nome -> scegliContenutoCartella(i, new Casa.Posto(nome)));
        }).show();
    }

    private String[] nomiApp() {
        String[] nomi = new String[voci.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = voci.get(i).nome;
        return nomi;
    }

    private void scegliApp(int posto) {
        List<Voce> elenco = new ArrayList<>(voci);
        new AlertDialog.Builder(this).setTitle("Quale app?").setItems(nomiApp(), (d, n) -> {
            casa.posti[posto] = Casa.singola(elenco.get(n).id);
            salva();
            mostraPosti();
        }).show();
    }

    private void nomeCartella(String prima, java.util.function.Consumer<String> poi) {
        EditText campo = new EditText(this);
        campo.setSingleLine(true);
        campo.setHint("Nome della cartella");
        campo.setText(prima);
        new AlertDialog.Builder(this).setTitle("Cartella").setView(campo)
                .setPositiveButton("Avanti", (d, n) -> poi.accept(campo.getText().toString()))
                .setNegativeButton("Annulla", null).show();
    }

    private void scegliContenutoCartella(int posto, Casa.Posto cartella) {
        List<Voce> elenco = new ArrayList<>(voci);
        boolean[] dentro = new boolean[elenco.size()];
        for (int i = 0; i < dentro.length; i++) dentro[i] = cartella.app.contains(elenco.get(i).id);
        new AlertDialog.Builder(this).setTitle("App nella cartella")
                .setMultiChoiceItems(nomiApp(), dentro, (d, n, si) -> dentro[n] = si)
                .setPositiveButton("Fatto", (d, x) -> {
                    cartella.app.clear();
                    for (int i = 0; i < dentro.length; i++) if (dentro[i]) cartella.app.add(elenco.get(i).id);
                    casa.posti[posto] = cartella;
                    salva();
                    mostraPosti();
                })
                .setNegativeButton("Annulla", null).show();
    }

    private void apriCartella(Casa.Posto p) {
        LinearLayout corpo = colonna();
        corpo.setPadding(dp(8), dp(12), dp(8), dp(12));
        ScrollView scorri = new ScrollView(this);
        scorri.addView(corpo);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(p.nome).setView(scorri).create();
        LinearLayout riga = null;
        int n = 0;
        for (String id : p.app) {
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
                d.dismiss();
                apri(v);
            });
            riga.addView(cella, new LinearLayout.LayoutParams(0, -2, 1));
            n++;
        }
        while (riga != null && riga.getChildCount() < 3) riga.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        d.show();
    }

    private void menuPosto(int i) {
        Casa.Posto p = casa.posti[i];
        String[] cosa = p.cartella()
                ? new String[]{"Sposta", "Scegli le app", "Cambia nome", "Togli dalla home"}
                : new String[]{"Sposta", "Cambia app", "Informazioni app", "Togli dalla home"};
        new AlertDialog.Builder(this).setItems(cosa, (d, n) -> {
            if (n == 0) {
                daSpostare = i;
                dillo("Tocca il posto dove spostarla");
                mostraPosti();
            } else if (n == 1) {
                if (p.cartella()) scegliContenutoCartella(i, p);
                else scegliApp(i);
            } else if (n == 2) {
                if (p.cartella()) nomeCartella(p.nome, nome -> {
                    Casa.Posto altro = new Casa.Posto(nome);
                    altro.app.addAll(p.app);
                    casa.posti[i] = altro;
                    salva();
                    mostraPosti();
                });
                else {
                    Voce v = cercaVoce(p.app.get(0));
                    if (v != null) scheda(v);
                }
            } else {
                casa.posti[i] = null;
                salva();
                mostraPosti();
            }
        }).show();
    }

    private void menuElenco(Voce v) {
        new AlertDialog.Builder(this).setTitle(v.nome)
                .setItems(new String[]{"Aggiungi alla home", "Informazioni app"}, (d, n) -> {
                    if (n == 1) {
                        scheda(v);
                        return;
                    }
                    int libero = casa.primoLibero();
                    if (libero < 0) {
                        dillo("La home e' piena: mettila in una cartella");
                        return;
                    }
                    casa.posti[libero] = Casa.singola(v.id);
                    salva();
                    mostraPosti();
                    chiudiCassetto();
                }).show();
    }

    // ---------------------------------------------------------------- widget

    private void mostraWidget() {
        zonaWidget.removeAllViews();
        int larga = getResources().getDisplayMetrics().widthPixels - dp(20);
        LinearLayout coppia = null;
        for (Casa.Riquadro r : casa.riquadri) {
            AppWidgetProviderInfo info = widget.getAppWidgetInfo(r.id);
            if (info == null) continue;
            AppWidgetHostView vista;
            try {
                vista = ospite.createView(getApplicationContext(), r.id, info);
            } catch (RuntimeException e) {
                continue;
            }
            vista.setOnLongClickListener(x -> {
                menuWidget(r);
                return true;
            });
            int largo = r.meta ? larga / 2 : larga;
            float d = getResources().getDisplayMetrics().density;
            vista.updateAppWidgetSize(new Bundle(), Math.round(largo / d), r.alto, Math.round(largo / d), r.alto);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(largo, dp(r.alto));
            if (r.meta) {
                if (coppia == null || coppia.getChildCount() == 2) {
                    coppia = new LinearLayout(this);
                    zonaWidget.addView(coppia);
                }
                coppia.addView(vista, p);
            } else {
                coppia = null;
                zonaWidget.addView(vista, p);
            }
        }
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
            int alto = Math.round(info.minHeight / getResources().getDisplayMetrics().density);
            casa.riquadri.add(new Casa.Riquadro(inArrivo, Math.max(110, alto), false));
            salva();
            mostraWidget();
            traccia("aggiunto, alto " + alto);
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
        if (richiesta != CHIEDI_WIDGET && richiesta != CONFIGURA_WIDGET) return;
        traccia("risposta " + richiesta + " " + esito);
        if (esito != RESULT_OK) annullaWidget();
        else if (richiesta == CHIEDI_WIDGET) configura();
        else tieni();
    }

    private void menuWidget(Casa.Riquadro r) {
        String[] cosa = {"Piu' alto", "Piu' basso", r.meta ? "Largo tutto" : "Largo la meta'", "Sposta in su", "Togli il widget",
                "Menu della home"};
        new AlertDialog.Builder(this).setItems(cosa, (d, n) -> {
            int dove = casa.riquadri.indexOf(r);
            if (dove < 0) return;
            if (n == 0) r.alto = Casa.altezza(r.alto + 30);
            else if (n == 1) r.alto = Casa.altezza(r.alto - 30);
            else if (n == 2) r.meta = !r.meta;
            else if (n == 3) {
                if (dove > 0) java.util.Collections.swap(casa.riquadri, dove, dove - 1);
            } else if (n == 4) {
                casa.riquadri.remove(dove);
                ospite.deleteAppWidgetId(r.id);
            } else {
                menu();
                return;
            }
            salva();
            mostraWidget();
        }).show();
    }

    // ---------------------------------------------------------------- menu, colore, aggiornamenti

    private boolean menu() {
        String[] cosa = {"Colore delle icone", "Aggiungi un widget", sistema ? "Fine sistemazione" : "Sistema le icone",
                "Cambia home (torna a Honor)", "Cerca aggiornamenti · " + versione()};
        new AlertDialog.Builder(this).setTitle("Icone Home").setItems(cosa, (d, n) -> {
            if (n == 0) scegliColore();
            else if (n == 1) aggiungiWidget();
            else if (n == 2) {
                sistema = !sistema;
                if (sistema) dillo("Tocca un riquadro vuoto per riempirlo, tieni premuto per spostare");
                mostraPosti();
            } else if (n == 3) cambiaHome();
            else controlla(true);
        }).show();
        return true;
    }

    /** Ruota dei colori con anteprima: il colore si applica con «Applica». */
    private void scegliColore() {
        final int[] tinta = {colore.tinta == 0 ? Colore.DI_PARTENZA : colore.tinta};
        LinearLayout corpo = colonna();
        corpo.setPadding(dp(16), dp(8), dp(16), 0);

        ImageView anteprima = new ImageView(this);
        Voce prova = voci.isEmpty() ? null : voci.get(0);
        Runnable mostra = () -> {
            if (prova != null) anteprima.setImageBitmap(Disegno.icona(prova.originale, Colore.da(tinta[0]), latoIcona()));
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
        mostraPosti();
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
