package app.trofeo.scorciatoie;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Le schermate: elenco, modelli pronti, modifica (Quando / Solo se / Fai), permessi, diario. */
public final class MainActivity extends Activity {
    private static final int SFONDO = 0xFF101014, CARTA = 0xFF1C1C23, TESTO = 0xFFF2F2F5, GRIGIO = 0xFF9A9AA8,
            VIOLA = 0xFF8B7CFF, BLU = 0xFF4DA3FF, GIALLO = 0xFFFFC145, VERDE = 0xFF45D483, ROSSO = 0xFFFF6B6B;
    private static final int APRI = 1, ESPORTA = 2;

    private interface Fatto { void con(String valore, String nome); }

    private LinearLayout pagina, barra;
    private ScrollView scorri;
    private Automazione bozza;            // quella che si sta modificando
    private String dove = "casa";
    private Aggiornamento aggiornamento;
    private int nuovaBuild;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        aggiornamento = new Aggiornamento(this);
        LinearLayout radice = new LinearLayout(this);
        radice.setOrientation(LinearLayout.VERTICAL);
        radice.setBackgroundColor(SFONDO);
        scorri = new ScrollView(this);
        pagina = colonna();
        pagina.setPadding(dp(16), dp(12), dp(16), dp(24));
        scorri.addView(pagina);
        radice.addView(scorri, new LinearLayout.LayoutParams(-1, 0, 1));
        barra = colonna();
        barra.setPadding(dp(16), dp(8), dp(16), dp(12));
        radice.addView(barra);
        radice.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            }
            return in;
        });
        setContentView(radice);
        Motore.avvia(this, null);
        aggiornamento.controlla(false, (s, build) -> { if (s.equals("nuova")) { nuovaBuild = build; if (dove.equals("casa")) casa(); } });
    }

    @Override protected void onResume() {
        super.onResume();
        if (dove.equals("casa")) casa(); else if (dove.equals("permessi")) permessi();
    }

    @Override @SuppressWarnings("deprecation") public void onBackPressed() {
        if (dove.equals("casa")) super.onBackPressed(); else casa();
    }

    // ---------------------------------------------------------------- schermate

    private void apri(String nome, String titolo, String sotto) {
        dove = nome;
        pagina.removeAllViews();
        barra.removeAllViews();
        if (!nome.equals("casa")) pagina.addView(piatto("‹ Indietro", VIOLA, v -> casa()));
        pagina.addView(scritta(titolo, 28, TESTO, true));
        if (sotto != null) pagina.addView(scritta(sotto, 14, GRIGIO, false));
        spazio(12);
    }

    private void casa() {
        bozza = null;
        apri("casa", "Scorciatoie", "Il telefono fa le cose da solo");
        if (nuovaBuild > 0) carta("⬆️", "Nuova versione 1.0." + nuovaBuild, "Tocca per installare", VERDE, v -> aggiorna());
        int mancano = 0;
        for (String p : serviti()) if (!ha(p)) mancano++;
        if (!ha("batteria")) mancano++;
        if (mancano > 0) carta("⚠️", "Manca qualche permesso (" + mancano + ")", "Tocca per sistemare", GIALLO, v -> permessi());
        List<Automazione> tutte = App.tutte(this);
        if (tutte.isEmpty()) carta("✨", "Inizia da qui", "Scegli un'automazione già pronta", VIOLA, v -> modelli());
        for (Automazione a : tutte) riga(a);
        spazio(8);
        LinearLayout sotto = new LinearLayout(this);
        sotto.addView(piatto("Permessi", GRIGIO, v -> permessi()));
        sotto.addView(piatto("Diario", GRIGIO, v -> diario()));
        sotto.addView(piatto("Altro", GRIGIO, v -> altro()));
        pagina.addView(sotto);
        barra.addView(pieno("＋  Nuova automazione", VIOLA, v -> scegli("Come vuoi iniziare?",
                new String[]{"✨  Da un modello pronto", "🧩  Da zero"}, i -> {
                    if (i == 0) modelli(); else { Automazione a = new Automazione(); modifica(a); }
                })));
    }

    private void riga(Automazione a) {
        LinearLayout c = riquadro(CARTA);
        LinearLayout alto = new LinearLayout(this);
        alto.setGravity(Gravity.CENTER_VERTICAL);
        String icona = a.quando.isEmpty() ? "⚡" : Catalogo.tipo(Catalogo.QUANDO, a.quando.get(0).tipo).icona;
        alto.addView(scritta(icona + "  ", 24, TESTO, false));
        alto.addView(scritta(a.nome, 18, a.attiva ? TESTO : GRIGIO, true), new LinearLayout.LayoutParams(0, -2, 1));
        Switch s = new Switch(this);
        s.setChecked(a.attiva);
        s.setOnCheckedChangeListener((v, on) -> { a.attiva = on; salva(a); casa(); });
        alto.addView(s);
        c.addView(alto);
        StringBuilder q = new StringBuilder(), f = new StringBuilder();
        for (Blocco b : a.quando) q.append(q.length() > 0 ? " · " : "").append(Catalogo.frase(Catalogo.QUANDO, b));
        for (Blocco b : a.fai) f.append(f.length() > 0 ? " → " : "").append(Catalogo.frase(Catalogo.FAI, b));
        c.addView(scritta(q.toString(), 13, BLU, false));
        c.addView(scritta(f.toString(), 13, VERDE, false));
        c.setOnClickListener(v -> modifica(Automazione.leggiTutte(Automazione.scriviTutte(java.util.Collections.singletonList(a))).get(0)));
    }

    private void modelli() {
        apri("modelli", "Già pronte", "Tocca, poi ritocca quello che vuoi");
        for (Modelli.Modello m : Modelli.tutti()) carta(m.icona, m.nome, m.spiega, VIOLA, v -> {
            for (Automazione a : m.cose) { a.id = ""; App.salva(this, a); }
            Motore.programma(this);
            Tasti.aggiorna(this);
            Toast.makeText(this, m.cose.size() == 1 ? "Aggiunta" : "Aggiunte " + m.cose.size(), Toast.LENGTH_SHORT).show();
            casa();
            if (m.nome.equals("Cuffie Bluetooth")) spiega("Ora scegli le cuffie e l'app", "Apri «Cuffie collegate»: tocca il blocco blu per scegliere le tue cuffie e l'ultimo blocco verde per l'app da aprire. Fai lo stesso con «Cuffie scollegate».");
            if (m.nome.equals("Tasto VPN")) spiega("Ancora due passi", "1. In «Permessi» accetta la VPN locale.\n2. Trascina il riquadro «Tasto 1» accanto al Wi-Fi (matita nelle impostazioni rapide).\n\nIl «DNS privato» del telefono lascialo su Automatico. Puoi cambiare l'indirizzo del DNS dentro le due automazioni.");
        });
    }

    private void modifica(Automazione a) {
        bozza = a;
        apri("modifica", a.id.isEmpty() ? "Nuova" : "Modifica", null);
        EditText nome = campo("Nome", a.nome, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        nome.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int i, int c, int d) { }
            public void onTextChanged(CharSequence s, int i, int c, int d) { a.nome = s.toString(); }
            public void afterTextChanged(android.text.Editable s) { }
        });
        pagina.addView(nome);
        sezione(a, a.quando, Catalogo.QUANDO, "QUANDO", "Ne basta una", BLU);
        sezione(a, a.se, Catalogo.SE, "SOLO SE", "Facoltativo, devono valere tutte", GIALLO);
        sezione(a, a.fai, Catalogo.FAI, "FAI", "Nell'ordine in cui sono scritte", VERDE);
        if (!a.id.isEmpty()) {
            spazio(16);
            pagina.addView(piatto("▶  Prova adesso", VIOLA, v -> {
                if (!conserva(a)) return;
                Motore.avvia(this, new Intent(this, Motore.class).setAction(Motore.ESEGUI).putExtra("id", a.id));
            }));
            pagina.addView(piatto("Elimina", ROSSO, v -> new AlertDialog.Builder(this).setTitle("Eliminare «" + a.nome + "»?")
                    .setPositiveButton("Elimina", (d, w) -> { App.togli(this, a.id); Motore.programma(this); casa(); })
                    .setNegativeButton("Annulla", null).show()));
        }
        barra.addView(pieno("Salva", VIOLA, v -> { if (conserva(a)) casa(); }));
    }

    private boolean conserva(Automazione a) {
        if (a.quando.isEmpty() || a.fai.isEmpty()) { Toast.makeText(this, "Serve almeno un «Quando» e un «Fai»", Toast.LENGTH_LONG).show(); return false; }
        if (a.nome.trim().isEmpty()) a.nome = Catalogo.tipo(Catalogo.QUANDO, a.quando.get(0).tipo).nome;
        if (a.nome.length() > 100) a.nome = a.nome.substring(0, 100);
        salva(a);
        for (String p : serviti()) if (!ha(p)) { Toast.makeText(this, "Ricorda i permessi", Toast.LENGTH_SHORT).show(); break; }
        return true;
    }

    private void salva(Automazione a) {
        App.salva(this, a);
        Motore.programma(this);
        Tasti.aggiorna(this);
        Motore.avvia(this, null);
    }

    private void sezione(Automazione a, List<Blocco> blocchi, int genere, String titolo, String aiuto, int colore) {
        spazio(18);
        pagina.addView(scritta(titolo, 16, colore, true));
        pagina.addView(scritta(aiuto, 12, GRIGIO, false));
        for (Blocco b : blocchi) {
            Catalogo.Tipo t = Catalogo.tipo(genere, b.tipo);
            LinearLayout c = riquadro(CARTA);
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.addView(scritta(t.icona + "  ", 22, colore, false));
            r.addView(scritta(Catalogo.frase(genere, b), 15, TESTO, false), new LinearLayout.LayoutParams(0, -2, 1));
            TextView x = scritta("  ✕  ", 18, GRIGIO, false);
            x.setOnClickListener(v -> { blocchi.remove(b); modifica(a); });
            r.addView(x);
            c.addView(r);
            c.setOnClickListener(v -> impostazioni(t, b, 0, () -> modifica(a)));
        }
        pagina.addView(piatto("＋ Aggiungi", colore, v -> catalogo(genere, t -> {
            Blocco b = t.nuovo();
            blocchi.add(b);
            modifica(a);
            impostazioni(t, b, 0, () -> modifica(a));
        })));
    }

    private interface Scelto { void tipo(Catalogo.Tipo t); }

    /** Prima il gruppo, poi la voce: pochi nomi per volta. */
    private void catalogo(int genere, Scelto s) {
        Set<String> gruppi = new LinkedHashSet<>();
        for (Catalogo.Tipo t : Catalogo.TUTTI) if (t.genere == genere) gruppi.add(t.gruppo);
        String[] g = gruppi.toArray(new String[0]);
        String[] menu = new String[g.length + 1];
        menu[0] = "🔎  Cerca";
        System.arraycopy(g, 0, menu, 1, g.length);
        scegli("Di che tipo?", menu, x -> {
            if (x == 0) { cerca(genere, s); return; }
            int i = x - 1;
            List<Catalogo.Tipo> voci = new ArrayList<>();
            for (Catalogo.Tipo t : Catalogo.TUTTI) if (t.genere == genere && t.gruppo.equals(g[i])) voci.add(t);
            String[] nomi = new String[voci.size()];
            for (int k = 0; k < nomi.length; k++) nomi[k] = voci.get(k).icona + "  " + voci.get(k).nome;
            scegli(g[i], nomi, k -> s.tipo(voci.get(k)));
        });
    }

    private void cerca(int genere, Scelto s) {
        EditText e = campo("Scrivi una parola (es. musica)", "", InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Cerca").setView(e).setPositiveButton("Cerca", (d, w) -> {
            List<Catalogo.Tipo> voci = Catalogo.cerca(genere, e.getText().toString());
            if (voci.isEmpty()) { Toast.makeText(this, "Niente trovato", Toast.LENGTH_SHORT).show(); return; }
            String[] nomi = new String[voci.size()];
            for (int k = 0; k < nomi.length; k++) nomi[k] = voci.get(k).icona + "  " + voci.get(k).nome;
            scegli("Trovate", nomi, k -> s.tipo(voci.get(k)));
        }).show();
    }

    private void automazioni(Catalogo.Campo c, Fatto f) {
        List<Automazione> l = new ArrayList<>(App.tutte(this));
        if (bozza != null) l.removeIf(a -> a.id.equals(bozza.id));
        if (l.isEmpty()) { Toast.makeText(this, "Prima salva un'altra automazione", Toast.LENGTH_LONG).show(); return; }
        String[] nomi = new String[l.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = l.get(i).nome;
        scegli(c.nome, nomi, i -> f.con(l.get(i).id, l.get(i).nome));
    }

    /** Chiede i valori del blocco, uno dopo l'altro. */
    private void impostazioni(Catalogo.Tipo t, Blocco b, int n, Runnable fine) {
        if (n >= t.campi.length) { fine.run(); return; }
        Catalogo.Campo c = t.campi[n];
        Fatto avanti = (valore, nome) -> {
            b.p.put(c.chiave, valore);
            if (nome != null) b.p.put(c.chiave + "_nome", nome);
            fine.run();
            impostazioni(t, b, n + 1, fine);
        };
        switch (c.come) {
            case SCELTA: scegli(c.nome, c.scelte, i -> avanti.con(c.scelte[i], null)); break;
            case ORA: {
                int m = Math.max(0, Regole.minutiDi(b.s(c.chiave)));
                new TimePickerDialog(this, (v, h, min) -> avanti.con(String.format(java.util.Locale.ROOT, "%02d:%02d", h, min), null), m / 60, m % 60, true).show();
                break;
            }
            case GIORNI: {
                boolean[] si = new boolean[7];
                for (int i = 0; i < 7; i++) si[i] = Regole.attivoIl(b.s(c.chiave), i);
                new AlertDialog.Builder(this).setTitle(c.nome)
                        .setMultiChoiceItems(Catalogo.GIORNI, si, (d, i, on) -> si[i] = on)
                        .setPositiveButton("Ok", (d, w) -> {
                            StringBuilder s = new StringBuilder();
                            for (boolean x : si) s.append(x ? '1' : '0');
                            avanti.con(s.toString(), null);
                        }).show();
                break;
            }
            case NUMERO: case TESTO: {
                EditText e = campo(c.nome, b.s(c.chiave), c.come == Catalogo.Come.NUMERO ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT);
                new AlertDialog.Builder(this).setTitle(c.nome).setView(e).setPositiveButton("Ok", (d, w) -> {
                    String v = e.getText().toString().trim();
                    if (c.come == Catalogo.Come.NUMERO) {
                        int x;
                        try { x = Integer.parseInt(v); } catch (NumberFormatException ex) { x = Integer.parseInt(c.iniziale); }
                        v = String.valueOf(Math.max(c.min, Math.min(c.max, x)));
                    }
                    avanti.con(v.length() > 500 ? v.substring(0, 500) : v, null);
                }).show();
                break;
            }
            case BLUETOOTH: dispositivi(c, avanti); break;
            case AUTOMAZIONE: automazioni(c, avanti); break;
            default: app(c, avanti);
        }
    }

    private void dispositivi(Catalogo.Campo c, Fatto f) {
        if (!ha("bt")) { chiedi("bt"); Toast.makeText(this, "Consenti, poi tocca di nuovo il blocco", Toast.LENGTH_LONG).show(); return; }
        List<String> nomi = new ArrayList<>(), indirizzi = new ArrayList<>();
        nomi.add("Qualsiasi dispositivo"); indirizzi.add("");
        try {
            for (BluetoothDevice d : getSystemService(BluetoothManager.class).getAdapter().getBondedDevices()) {
                nomi.add(String.valueOf(d.getName())); indirizzi.add(d.getAddress());
            }
        } catch (SecurityException | NullPointerException e) { Toast.makeText(this, "Bluetooth non disponibile", Toast.LENGTH_SHORT).show(); }
        scegli(c.nome, nomi.toArray(new String[0]), i -> f.con(indirizzi.get(i), nomi.get(i)));
    }

    private void app(Catalogo.Campo c, Fatto f) {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        List<String[]> voci = new ArrayList<>();
        for (ResolveInfo r : l) voci.add(new String[]{r.loadLabel(pm).toString(), r.activityInfo.packageName});
        voci.sort((x, y) -> x[0].compareToIgnoreCase(y[0]));
        if (c.come == Catalogo.Come.APP_O_TUTTE) voci.add(0, new String[]{"Qualsiasi app", ""});
        String[] nomi = new String[voci.size()];
        for (int i = 0; i < nomi.length; i++) nomi[i] = voci.get(i)[0];
        scegli(c.nome, nomi, i -> f.con(voci.get(i)[1], voci.get(i)[0]));
    }

    // ---------------------------------------------------------------- permessi

    /** I permessi che servono alle automazioni accese. */
    private Set<String> serviti() {
        Set<String> s = new LinkedHashSet<>();
        s.add("notifiche");
        for (Automazione a : App.tutte(this)) {
            if (!a.attiva) continue;
            List<Blocco>[] parti = new List[]{a.quando, a.se, a.fai};
            for (int g = 0; g < 3; g++) for (Blocco b : parti[g]) {
                String p = Catalogo.tipo(g, b.tipo).permesso;
                if (!p.isEmpty()) s.add(p);
            }
        }
        return s;
    }

    private boolean ha(String p) {
        switch (p) {
            case "bt": return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == 0;
            case "notifiche": return Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == 0;
            case "batteria": return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
            case "sopra": return Settings.canDrawOverlays(this);
            case "dnd": return getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
            case "scrivi": return Settings.System.canWrite(this);
            case "vpn": return VpnService.prepare(this) == null;
            case "ascolto": return getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this, Notifiche.class));
            default: return true;
        }
    }

    private void chiedi(String p) {
        Uri mio = Uri.parse("package:" + getPackageName());
        try {
            switch (p) {
                case "bt": requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 1); break;
                case "notifiche": requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1); break;
                case "batteria": startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, mio)); break;
                case "sopra": startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, mio)); break;
                case "dnd": startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); break;
                case "scrivi": startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, mio)); break;
                case "vpn": { Intent i = VpnService.prepare(this); if (i != null) startActivityForResult(i, 3); break; }
                case "ascolto": startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); break;
                default:
            }
        } catch (Exception e) { Toast.makeText(this, "Apri le impostazioni del telefono e cerca Scorciatoie", Toast.LENGTH_LONG).show(); }
    }

    private void permessi() {
        apri("permessi", "Permessi", "Solo quelli che servono alle tue automazioni");
        Set<String> s = serviti();
        s.add("batteria");
        for (String p : s) {
            String[] n;
            switch (p) {
                case "bt": n = new String[]{"Dispositivi vicini", "Per sapere quando colleghi le cuffie"}; break;
                case "notifiche": n = new String[]{"Notifiche", "Per gli avvisi e l'icona «attive»"}; break;
                case "batteria": n = new String[]{"Nessun risparmio batteria", "Perché il telefono non chiuda l'app. Su Honor controlla anche: Batteria → Avvio app → Gestisci a mano"}; break;
                case "sopra": n = new String[]{"Mostra sopra le altre app", "Per aprire app e siti da solo"}; break;
                case "dnd": n = new String[]{"Non disturbare", "Per silenzioso e non disturbare"}; break;
                case "scrivi": n = new String[]{"Modifica impostazioni", "Per luminosità e spegnimento schermo"}; break;
                case "vpn": n = new String[]{"VPN locale", "Per il tasto VPN. Passano da qui solo le richieste DNS, cifrate"}; break;
                default: n = new String[]{"Accesso alle notifiche", "Per reagire alle notifiche. Il testo non viene salvato"};
            }
            boolean ok = ha(p);
            carta(ok ? "✅" : "⬜", n[0], n[1], ok ? VERDE : GIALLO, v -> chiedi(p));
        }
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (dove.equals("permessi")) permessi(); else if (dove.equals("casa")) casa(); }

    // ---------------------------------------------------------------- diario e altro

    private void diario() {
        apri("diario", "Diario", "Cosa è successo da quando l'app è accesa");
        List<String> d = App.diario();
        if (d.isEmpty()) pagina.addView(scritta("Ancora niente.", 15, GRIGIO, false));
        for (String r : d) pagina.addView(scritta(r, 13, TESTO, false));
    }

    private void altro() {
        scegli("Altro", new String[]{"Cerca aggiornamenti", "Salva una copia delle automazioni", "Importa automazioni"}, i -> {
            if (i == 0) aggiornamento.controlla(false, (s, b) -> {
                if (s.equals("nuova")) { nuovaBuild = b; casa(); }
                else Toast.makeText(this, s.equals("aggiornata") ? "Hai l'ultima versione" : "Controllo non riuscito", Toast.LENGTH_LONG).show();
            });
            else if (i == 1) startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "Scorciatoie.json"), ESPORTA);
            else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), APRI);
        });
    }

    private void aggiorna() {
        Toast.makeText(this, "Scarico…", Toast.LENGTH_SHORT).show();
        aggiornamento.controlla(true, (s, b) -> {
            if (s.equals("permesso")) Toast.makeText(this, "Consenti l'installazione, poi riprova", Toast.LENGTH_LONG).show();
            if (s.equals("errore")) Toast.makeText(this, "Aggiornamento non riuscito", Toast.LENGTH_LONG).show();
        });
    }

    @Override protected void onActivityResult(int che, int esito, Intent dati) {
        if (esito != RESULT_OK || dati == null || dati.getData() == null) return;
        try {
            if (che == ESPORTA) {
                try (OutputStream out = getContentResolver().openOutputStream(dati.getData(), "wt")) {
                    out.write(Automazione.scriviTutte(App.tutte(this)).getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Copia salvata", Toast.LENGTH_SHORT).show();
            } else if (che == APRI) {
                byte[] b;
                try (InputStream in = getContentResolver().openInputStream(dati.getData())) { b = App.leggi(in, 1_000_000); }
                List<Automazione> nuove = Automazione.leggiTutte(new String(b, StandardCharsets.UTF_8));
                new AlertDialog.Builder(this).setTitle("Aggiungere " + nuove.size() + " automazioni?")
                        .setMessage("Arrivano spente: controllale e accendile.")
                        .setPositiveButton("Aggiungi", (d, w) -> {
                            for (Automazione a : nuove) { a.id = ""; a.attiva = false; App.salva(this, a); }
                            casa();
                        }).setNegativeButton("Annulla", null).show();
            }
        } catch (Exception e) { Toast.makeText(this, "File non valido", Toast.LENGTH_LONG).show(); }
    }

    // ---------------------------------------------------------------- pezzi grafici

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout colonna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private void spazio(int h) { pagina.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(h))); }

    private TextView scritta(String t, int grande, int colore, boolean grassetto) {
        TextView v = new TextView(this);
        v.setText(t); v.setTextSize(grande); v.setTextColor(colore);
        v.setPadding(0, dp(2), 0, dp(2));
        if (grassetto) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private GradientDrawable forma(int colore, int raggio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore); g.setCornerRadius(dp(raggio));
        return g;
    }

    private LinearLayout riquadro(int colore) {
        LinearLayout c = colonna();
        c.setBackground(forma(colore, 18));
        c.setPadding(dp(16), dp(14), dp(12), dp(14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        pagina.addView(c, p);
        return c;
    }

    private void carta(String icona, String titolo, String sotto, int colore, View.OnClickListener tocco) {
        LinearLayout c = riquadro(CARTA);
        c.addView(scritta(icona + "  " + titolo, 17, TESTO, true));
        c.addView(scritta(sotto, 13, colore, false));
        c.setOnClickListener(tocco);
    }

    private TextView pieno(String t, int colore, View.OnClickListener tocco) {
        TextView v = scritta(t, 17, Color.WHITE, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(16), dp(16), dp(16), dp(16));
        v.setBackground(forma(colore, 28));
        v.setOnClickListener(tocco);
        return v;
    }

    private TextView piatto(String t, int colore, View.OnClickListener tocco) {
        TextView v = scritta(t, 15, colore, true);
        v.setPadding(dp(4), dp(12), dp(16), dp(12));
        v.setOnClickListener(tocco);
        return v;
    }

    private EditText campo(String suggerimento, String valore, int tipo) {
        EditText e = new EditText(this);
        e.setHint(suggerimento); e.setText(valore); e.setInputType(tipo);
        e.setTextColor(TESTO); e.setHintTextColor(GRIGIO);
        return e;
    }

    private interface Indice { void preso(int i); }
    private void scegli(String titolo, String[] voci, Indice f) {
        new AlertDialog.Builder(this).setTitle(titolo).setItems(voci, (d, i) -> f.preso(i)).show();
    }
    private void spiega(String titolo, String testo) {
        new AlertDialog.Builder(this).setTitle(titolo).setMessage(testo).setPositiveButton("Ho capito", null).show();
    }
}
