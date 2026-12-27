package app.trofeo.icone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Home di prova: tutte le app in griglia, con le icone di un solo colore. */
public class MainActivity extends Activity {
    private static final class Voce {
        String nome;
        ComponentName dove;
        UserHandle utente;
        Drawable originale;
        Bitmap icona;      // ridisegnata quando serve, col colore di adesso
    }

    private final ExecutorService dietro = Executors.newSingleThreadExecutor();
    private final Handler davanti = new Handler(Looper.getMainLooper());
    private final List<Voce> voci = new ArrayList<>();
    private LauncherApps app;
    private Colore colore;
    private GridView griglia;
    private LinearLayout pagina;
    private int giro;
    private static final long OGNI = 60 * 60_000L;          // un controllo all'ora al massimo
    private static final long RIPROPONI = 6 * 60 * 60_000L; // dopo «Più tardi»
    private Aggiornamento aggiornamento;
    private TextView tastoNuova;
    private AlertDialog avviso;
    private int nuova;
    private long controllato, proposto;
    private boolean inCorso;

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
        aggiornamento = new Aggiornamento(this);
        colore = Colore.da(getSharedPreferences("home", MODE_PRIVATE).getInt("tinta", Colore.DI_PARTENZA));

        pagina = new LinearLayout(this);
        pagina.setOrientation(LinearLayout.VERTICAL);

        LinearLayout barra = new LinearLayout(this);
        barra.addView(tasto("Colore", v -> scegliColore()), new LinearLayout.LayoutParams(0, dp(48), 1));
        barra.addView(tasto("Cambia home", v -> cambiaHome()), new LinearLayout.LayoutParams(0, dp(48), 1));

        griglia = new GridView(this);
        griglia.setNumColumns(4);
        griglia.setVerticalSpacing(dp(18));
        griglia.setPadding(dp(8), dp(12), dp(8), dp(12));
        griglia.setClipToPadding(false);
        griglia.setAdapter(adattatore);
        griglia.setOnItemClickListener((g, v, i, id) -> apri(voci.get(i)));
        griglia.setOnItemLongClickListener((g, v, i, id) -> {
            scheda(voci.get(i));
            return true;
        });

        pagina.addView(griglia, new LinearLayout.LayoutParams(-1, 0, 1));
        tastoNuova = tasto("", v -> installa());
        tastoNuova.setTextColor(0xFFFFD166);
        tastoNuova.setVisibility(View.GONE);
        pagina.addView(tastoNuova, new LinearLayout.LayoutParams(-1, dp(44)));
        pagina.addView(barra);
        pagina.setOnApplyWindowInsetsListener((v, i) -> {
            android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(s.left, s.top, s.right, s.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(pagina);
        app.registerCallback(cambi, davanti);
        pagina.setBackgroundColor(colore.sfondo);
        carica();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        griglia.smoothScrollToPosition(0);   // tasto Home: si torna in cima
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

    private void dillo(String testo) {
        Toast.makeText(this, testo, Toast.LENGTH_LONG).show();
    }

    @Override public void onBackPressed() {
        // come home predefinita e' il fondo; aperta come una normale app, «indietro» la chiude
        if (!predefinita()) finishAndRemoveTask();
    }

    private boolean predefinita() {
        ResolveInfo r = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
    }

    /** Android puo' segnalare tanti cambi di fila: si rilegge l'elenco una volta sola, alla fine. */
    private void ricarica() {
        davanti.removeCallbacks(leggiApp);
        davanti.postDelayed(leggiApp, 500);
    }

    private final Runnable leggiApp = this::carica;

    @Override protected void onDestroy() {
        app.unregisterCallback(cambi);
        davanti.removeCallbacks(leggiApp);
        dietro.shutdownNow();
        super.onDestroy();
    }

    /** Legge l'elenco delle app in disparte, per non bloccare lo schermo. */
    private void carica() {
        final int mio = ++giro;
        dietro.execute(() -> {
            List<Voce> nuove = new ArrayList<>();
            // anche le app del profilo di lavoro o dello spazio privato/clonato, se ci sono
            for (UserHandle u : getSystemService(UserManager.class).getUserProfiles()) {
                for (LauncherActivityInfo a : app.getActivityList(null, u)) {
                    if (a.getComponentName().getPackageName().equals(getPackageName())) continue;
                    Voce v = new Voce();
                    v.nome = a.getLabel().toString();
                    v.dove = a.getComponentName();
                    v.utente = u;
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
                adattatore.notifyDataSetChanged();
            });
        });
    }

    /** Il colore cambia subito: si buttano le icone gia' disegnate e la griglia le rifa'. */
    private void applicaColore() {
        pagina.setBackgroundColor(colore.sfondo);
        for (Voce v : voci) v.icona = null;
        griglia.setAdapter(adattatore);
    }

    private Bitmap disegna(Voce v) {
        try {
            return Disegno.icona(v.originale, colore, dp(56));
        } catch (RuntimeException e) {
            // un'icona rotta non deve far cadere la home
            return Disegno.icona(getPackageManager().getDefaultActivityIcon(), colore, dp(56));
        }
    }

    private void apri(Voce v) {
        try {
            app.startMainActivity(v.dove, v.utente, null, null);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Non riesco ad aprire " + v.nome, Toast.LENGTH_SHORT).show();
        }
    }

    private void scheda(Voce v) {
        try {
            app.startAppDetailsActivity(v.dove, v.utente, null, null);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Non riesco ad aprire la scheda", Toast.LENGTH_SHORT).show();
        }
    }

    /** Ruota dei colori con anteprima: il colore si applica con «Applica». */
    private void scegliColore() {
        final int[] tinta = {colore.tinta == 0 ? Colore.DI_PARTENZA : colore.tinta};
        LinearLayout corpo = new LinearLayout(this);
        corpo.setOrientation(LinearLayout.VERTICAL);
        corpo.setPadding(dp(16), dp(8), dp(16), 0);

        ImageView anteprima = new ImageView(this);
        Voce prova = voci.isEmpty() ? null : voci.get(0);
        Runnable mostra = () -> {
            if (prova != null) anteprima.setImageBitmap(Disegno.icona(prova.originale, Colore.da(tinta[0]), dp(56)));
        };
        mostra.run();
        corpo.addView(anteprima, new LinearLayout.LayoutParams(-1, dp(56)));
        corpo.addView(new Ruota(this, c -> {
            tinta[0] = c;
            mostra.run();
        }));
        TextView cerca = tasto("Cerca aggiornamenti · versione " + versione(), v -> controlla(true));
        cerca.setTextSize(13);
        corpo.addView(cerca, new LinearLayout.LayoutParams(-1, dp(44)));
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
        applicaColore();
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

    private TextView tasto(String testo, View.OnClickListener azione) {
        TextView t = new TextView(this);
        t.setText(testo);
        t.setTextColor(0xFFE8EAF2);
        t.setTextSize(15);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(azione);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private final BaseAdapter adattatore = new BaseAdapter() {
        @Override public int getCount() { return voci.size(); }
        @Override public Object getItem(int i) { return voci.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View vecchia, ViewGroup dentro) {
            LinearLayout cella = (LinearLayout) vecchia;
            if (cella == null) {
                cella = new LinearLayout(MainActivity.this);
                cella.setOrientation(LinearLayout.VERTICAL);
                cella.setGravity(Gravity.CENTER_HORIZONTAL);
                cella.addView(new ImageView(MainActivity.this), new LinearLayout.LayoutParams(dp(56), dp(56)));
                TextView t = new TextView(MainActivity.this);
                t.setTextColor(0xFFE8EAF2);
                t.setTextSize(12);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setGravity(Gravity.CENTER);
                t.setPadding(dp(2), dp(6), dp(2), 0);
                cella.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            Voce v = voci.get(i);
            if (v.icona == null) v.icona = disegna(v);
            ((ImageView) cella.getChildAt(0)).setImageBitmap(v.icona);
            ((TextView) cella.getChildAt(1)).setText(v.nome);
            return cella;
        }
    };
}
