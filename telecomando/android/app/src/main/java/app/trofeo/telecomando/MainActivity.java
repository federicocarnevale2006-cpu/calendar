package app.trofeo.telecomando;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int BIANCO = 0xFFF2F4FA, GRIGIO = 0xFFAAB3CC, VERDE = 0xFF8FF0BD, SCURO = 0xFF0B2A1E,
            SCHEDA = 0xFF1A2138, TASTO = 0xFF252D4A, ROSSO = 0xFFE5484D, ARANCIO = 0xFFF2B84B;
    /** Carattere finto in testa al campo: se lo si cancella, si cancella sul PC cio' che c'era gia'. */
    private static final String FONDO = " ";

    private final ExecutorService rete = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Collegamento collegamento;            // usato solo dal filo della rete
    private Abbinamento abbinamento;
    private Aggiornamento aggiornamento;
    private Lettore lettore;
    private AlertDialog finestraAggiorna;

    private LinearLayout principale, abbina, bassa;
    private FrameLayout riquadroCamera;
    private TextView stato, etichettaVolume, banner;
    private LinearLayout tastiPanel, clic;
    private EditText campo;
    private SeekBar volume;
    private boolean davanti, volumeInMano, tastieraVista, inCorrezione;
    private boolean inAbbinamento, invioMouse, statoInCorso;
    private String scritto = FONDO;
    private volatile int risposta = -1;           // millisecondi per andare e tornare dal PC
    private float restoX, restoY;
    private int daMuovereX, daMuovereY, daScorrere;
    private long ultimoControllo, ultimoTocco;
    /** Tiene sveglio il Wi-Fi mentre l'app e' davanti: in risparmio energia il mouse va a scatti. */
    private WifiManager.WifiLock wifiSveglio;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String codice = Segreto.leggi(this);
        abbinamento = codice == null ? null : Abbinamento.leggi(codice);

        LinearLayout radice = colonna();
        radice.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF1F2A4A, 0xFF0B0D1A}));
        // margini per barre di sistema e tastiera, uguali su tutte le versioni di Android
        getWindow().setDecorFitsSystemWindows(false);
        radice.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(i.left + dp(18), i.top + dp(10), i.right + dp(18), i.bottom + dp(12));
            boolean tastiera = insets.isVisible(WindowInsets.Type.ime());
            // chiusa la tastiera col tasto «indietro», torna la schermata normale
            if (tastieraVista && !tastiera) v.post(this::chiudiTastiera);
            tastieraVista = tastiera;
            return WindowInsets.CONSUMED;
        });
        principale = colonna();
        abbina = colonna();
        radice.addView(principale, new LinearLayout.LayoutParams(-1, -1));
        radice.addView(abbina, new LinearLayout.LayoutParams(-1, -1));
        WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wifi != null) {
            wifiSveglio = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "telecomando");
            wifiSveglio.setReferenceCounted(false);
        }
        costruisci();
        setContentView(radice);

        aggiornamento = new Aggiornamento(this, new Aggiornamento.Ascolto() {
            @Override public void stato(String s, int build) { suAggiornamento(s, build); }
            @Override public void percento(int p) {
                if (finestraAggiorna != null && p >= 0) finestraAggiorna.setMessage("Scaricamento " + p + "%");
            }
        });
        if (abbinamento == null) mostraAbbinamento(); else mostraPrincipale();
    }

    @Override protected void onResume() {
        super.onResume();
        davanti = true;
        if (wifiSveglio != null) wifiSveglio.acquire();
        if (inAbbinamento) mostraAbbinamento();
        ultimoControllo = 0;
        ui.post(ogniTanto);
    }

    @Override protected void onPause() {
        davanti = false;
        if (wifiSveglio != null) wifiSveglio.release();
        ui.removeCallbacks(ogniTanto);
        if (lettore != null) lettore.chiudi();
        chiudiTastiera();
        rete.execute(this::scollega);
        super.onPause();
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        aggiornamento.chiudi();
        rete.shutdown();
        super.onDestroy();
    }

    private final Runnable ogniTanto = new Runnable() {
        @Override public void run() {
            if (!davanti) return;
            // mentre il dito e' sul trackpad non si chiede lo stato: la risposta fermerebbe il mouse
            if (abbinamento != null && android.os.SystemClock.uptimeMillis() - ultimoTocco > 1500) manda("stato");
            // il nuovo aggiornamento deve comparire anche ad app gia' aperta
            long adesso = android.os.SystemClock.elapsedRealtime();
            if (ultimoControllo == 0 || adesso - ultimoControllo > 5 * 60 * 1000) { ultimoControllo = adesso; aggiornamento.controlla(); }
            ui.postDelayed(this, 3000);
        }
    };

    // ---- rete ----

    private void scollega() {
        if (collegamento != null) collegamento.close();
        collegamento = null;
    }

    /** Manda un comando; `mouse` e `scorri` non hanno risposta. Gira sul filo della rete. */
    private void invia(Abbinamento a, String riga) {
        boolean muto = riga.startsWith("mouse ") || riga.startsWith("scorri ");
        for (int tentativo = 0; tentativo < 2; tentativo++) {
            boolean nuovo = collegamento == null;
            try {
                if (nuovo) collegamento = Collegamento.apri(a);
                long partito = System.nanoTime();
                collegamento.scrivi(riga);
                String r = muto ? null : collegamento.leggi();
                if (r != null && riga.equals("stato") && !nuovo) risposta = (int) ((System.nanoTime() - partito) / 1_000_000);
                if (r != null) ui.post(() -> suRisposta(r));
                return;
            } catch (Exception e) {
                scollega();
                // si ritenta solo se il collegamento era vecchio: un comando non parte mai due volte su uno nuovo
                if (nuovo || !riga.equals("stato")) break;
            }
        }
        ui.post(() -> { stato.setText("● PC non raggiungibile"); stato.setTextColor(ARANCIO); });
    }

    private void manda(String riga) {
        Abbinamento a = abbinamento;
        if (a == null) { mostraAbbinamento(); return; }
        if (riga.equals("stato")) {
            if (statoInCorso) return;          // col PC spento le richieste non si accodano
            statoInCorso = true;
            rete.execute(() -> { invia(a, riga); ui.post(() -> statoInCorso = false); });
        } else rete.execute(() -> invia(a, riga));
    }

    private void suRisposta(String r) {
        String[] p = r.split("\t", -1);
        if (p.length != 5 || !p[0].equals("ok")) return;
        try {
            int vol = Integer.parseInt(p[1]), resta = Integer.parseInt(p[3]);
            stato.setText("● Collegato" + (risposta < 0 ? "" : " " + risposta + " ms") + " · " + (p[4].isEmpty() ? "Desktop" : p[4]));
            stato.setTextColor(VERDE);
            if (!volumeInMano) {
                volume.setProgress(vol);
                etichettaVolume.setText(p[2].equals("1") ? "muto" : vol + "%");
            }
            banner.setVisibility(resta < 0 ? View.GONE : View.VISIBLE);
            banner.setText("Il PC si spegne tra " + ((resta + 59) / 60) + " min · tocca per annullare");
        } catch (NumberFormatException ignorato) { }
    }

    // ---- aggiornamento ----

    private void suAggiornamento(String s, int build) {
        if (isFinishing()) return;
        if (s.equals("nuova") && (finestraAggiorna == null || !finestraAggiorna.isShowing())) {
            finestraAggiorna = new AlertDialog.Builder(this).setTitle("Nuovo aggiornamento").setMessage("Versione 1.0." + build)
                    .setPositiveButton("Aggiorna", null).setNegativeButton("Dopo", null).create();
            finestraAggiorna.show();
            finestraAggiorna.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> aggiornamento.installa());
        } else if (finestraAggiorna != null && finestraAggiorna.isShowing()) {
            if (s.equals("errore")) finestraAggiorna.setMessage("Non riuscito. Riprova.");
            if (s.equals("rifiutato")) finestraAggiorna.setMessage("File non valido: non installato.");
            if (s.equals("permesso")) finestraAggiorna.setMessage("Consenti l'installazione, poi tocca di nuovo «Aggiorna».");
            if (s.equals("aperto")) finestraAggiorna.dismiss();
        }
    }

    // ---- schermata unica ----

    private void costruisci() {
        LinearLayout testa = riga();
        LinearLayout nomi = colonna();
        nomi.addView(testo("Telecomando", 22, BIANCO, true));
        stato = testo("", 13, GRIGIO, false);
        stato.setSingleLine(true);
        stato.setEllipsize(TextUtils.TruncateAt.END);
        nomi.addView(stato);
        testa.addView(nomi, peso());
        testa.addView(icona(R.drawable.ic_collega, TASTO, BIANCO, 46, "Collega un PC", v -> mostraAbbinamento()));
        testa.addView(icona(R.drawable.ic_spegni, ROSSO, BIANCO, 46, "Spegni, sospendi o riavvia", v -> menuSpegni()));
        principale.addView(testa);

        banner = testo("", 14, BIANCO, true);
        banner.setBackground(sfondo(0xFF123D33, 16));
        banner.setPadding(dp(14), dp(10), dp(14), dp(10));
        banner.setVisibility(View.GONE);
        banner.setOnClickListener(v -> manda("timer 0"));
        principale.addView(banner, margine(8));

        TextView tappeto = testo("Un dito: muovi e tocca · Due dita: scorri", 13, 0xFF77809C, false);
        tappeto.setGravity(Gravity.CENTER);
        tappeto.setBackground(sfondo(SCHEDA, 24));
        tappeto.setOnTouchListener(new Tappeto());
        tappeto.setTag("tappeto");
        LinearLayout.LayoutParams grande = new LinearLayout.LayoutParams(-1, 0, 1);
        grande.topMargin = dp(10);
        principale.addView(tappeto, grande);

        clic = due(tasto("Clic sinistro", TASTO, v -> manda("clic sx")), tasto("Clic destro", TASTO, v -> manda("clic dx")));
        principale.addView(clic, margine(10));

        bassa = colonna();
        principale.addView(bassa);

        LinearLayout musica = scheda();
        LinearLayout r = riga();
        r.setGravity(Gravity.CENTER);
        r.addView(icona(R.drawable.ic_indietro, TASTO, BIANCO, 58, "Indietro", v -> manda("tasto indietro")));
        r.addView(icona(R.drawable.ic_play, VERDE, SCURO, 76, "Riproduci o pausa", v -> manda("tasto playpausa")));
        r.addView(icona(R.drawable.ic_avanti, TASTO, BIANCO, 58, "Avanti", v -> manda("tasto avanti")));
        musica.addView(r);
        LinearLayout v = riga();
        v.addView(icona(R.drawable.ic_muto, TASTO, BIANCO, 46, "Muto", x -> manda("tasto muto")));
        volume = new SeekBar(this);
        volume.setMax(100);
        volume.setContentDescription("Volume del PC");
        volume.setPadding(dp(14), dp(12), dp(10), dp(12));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean utente) {
                if (utente) etichettaVolume.setText(p + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar b) { volumeInMano = true; }
            @Override public void onStopTrackingTouch(SeekBar b) { volumeInMano = false; manda("vol " + b.getProgress()); }
        });
        v.addView(volume, peso());
        etichettaVolume = testo("—", 13, GRIGIO, false);
        etichettaVolume.setMinWidth(dp(42));
        etichettaVolume.setGravity(Gravity.END);
        v.addView(etichettaVolume);
        musica.addView(v, margine(8));
        bassa.addView(musica, margine(10));
        bassa.addView(tasto("Tastiera e tasti", TASTO, x -> apriTastiera()), margine(10));

        tastiPanel = colonna();
        campo = new EditText(this);
        campo.setHint("Scrivi: compare subito sul PC");
        campo.setTextColor(BIANCO);
        campo.setHintTextColor(GRIGIO);
        campo.setContentDescription("Scrivi sul PC");
        // cio' che si scrive (anche password) non viene imparato ne' suggerito dalla tastiera
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        campo.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        campo.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        campo.setSaveEnabled(false);
        campo.setText(FONDO);
        campo.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { suTesto(e); }
        });
        campo.setOnEditorActionListener((t, azione, evento) -> {
            if (evento == null || evento.getAction() == KeyEvent.ACTION_DOWN) { manda("tasto invio"); azzeraCampo(); }
            return true;                                      // la tastiera resta aperta
        });
        tastiPanel.addView(campo, margine(6));
        tastiPanel.addView(in(tasto("Esc", TASTO, x -> manda("tasto esc")),
                tasto("Invio", TASTO, x -> { manda("tasto invio"); azzeraCampo(); }),
                tasto("Schermo intero", TASTO, x -> manda("tasto schermo")),
                tasto("Chiudi finestra", TASTO, x -> conferma("Chiudere la finestra aperta sul PC?", "tasto chiudi"))), margine(6));
        tastiPanel.addView(tasto("Nascondi tastiera", TASTO, x -> chiudiTastiera()), margine(8));
        tastiPanel.setVisibility(View.GONE);
        principale.addView(tastiPanel, margine(4));
    }

    void mostraPrincipale() {
        inAbbinamento = false;
        if (lettore != null) { lettore.chiudi(); lettore = null; }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        abbina.removeAllViews();
        abbina.setVisibility(View.GONE);
        principale.setVisibility(View.VISIBLE);
        if (abbinamento != null && davanti) manda("stato");
    }

    void apriTastiera() {
        clic.setVisibility(View.GONE);
        bassa.setVisibility(View.GONE);
        tastiPanel.setVisibility(View.VISIBLE);
        azzeraCampo();
        campo.requestFocus();
        campo.post(() -> getWindow().getInsetsController().show(WindowInsets.Type.ime()));
    }

    private void chiudiTastiera() {
        if (tastiPanel.getVisibility() != View.VISIBLE) return;
        getWindow().getInsetsController().hide(WindowInsets.Type.ime());
        campo.clearFocus();
        azzeraCampo();
        tastiPanel.setVisibility(View.GONE);
        clic.setVisibility(View.VISIBLE);
        bassa.setVisibility(View.VISIBLE);
    }

    private void azzeraCampo() {
        inCorrezione = true;
        campo.setText(FONDO);
        campo.setSelection(FONDO.length());
        scritto = FONDO;
        inCorrezione = false;
    }

    /** Ogni modifica del campo parte subito verso il PC. */
    private void suTesto(Editable e) {
        if (inCorrezione) return;
        String ora = e.toString();
        for (String comando : Gesti.differenza(scritto, ora)) manda(comando);
        scritto = ora;
        if (ora.isEmpty() || ora.length() > 400) azzeraCampo();
    }

    private void menuSpegni() {
        String[] voci = {"Spegni", "Sospendi", "Riavvia", "Blocca", "Spegni tra 30 minuti", "Spegni tra 1 ora", "Spegni tra 2 ore"};
        String[] domande = {"Spegnere il PC?", "Sospendere il PC?", "Riavviare il PC?", "Bloccare il PC?",
                "Spegnere il PC tra 30 minuti?", "Spegnere il PC tra 1 ora?", "Spegnere il PC tra 2 ore?"};
        String[] comandi = {"spegni", "sospendi", "riavvia", "blocca", "timer 30", "timer 60", "timer 120"};
        new AlertDialog.Builder(this).setTitle("PC").setItems(voci, (d, i) -> conferma(domande[i], comandi[i]))
                .setNegativeButton("Annulla", null).show();
    }

    private final class Tappeto implements View.OnTouchListener {
        float x, y, partenzaX, partenzaY, scorso;
        long giu, prima;
        boolean mosso, due;

        @Override public boolean onTouch(View v, MotionEvent e) {
            float nx = e.getX(), ny = e.getY();
            ultimoTocco = android.os.SystemClock.uptimeMillis();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    x = partenzaX = nx; y = partenzaY = ny; giu = prima = e.getEventTime();
                    mosso = due = false; scorso = 0; restoX = restoY = 0;
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    due = true;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(nx - partenzaX, ny - partenzaY) > dp(8)) mosso = true;
                    if (due) {
                        scorso += ny - y;
                        int passi = (int) (scorso / dp(30));
                        if (passi != 0) { daScorrere += passi; scorso -= passi * dp(30); }
                    } else {
                        float densita = getResources().getDisplayMetrics().density;
                        float sx = (nx - x) / densita, sy = (ny - y) / densita;
                        // la velocita' si misura sul telefono: i ritardi della rete non contano
                        float k = Gesti.guadagno((float) Math.hypot(sx, sy), e.getEventTime() - prima);
                        restoX += sx * k; restoY += sy * k;
                        daMuovereX += (int) restoX; restoX -= (int) restoX;
                        daMuovereY += (int) restoY; restoY -= (int) restoY;
                    }
                    x = nx; y = ny; prima = e.getEventTime();
                    spedisciMouse();
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    // il dito che resta diventa il riferimento, senza salti
                    int resta = e.getActionIndex() == 0 ? 1 : 0;
                    x = e.getX(resta); y = e.getY(resta);
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!mosso && e.getEventTime() - giu < 250) manda(due ? "clic dx" : "clic sx");
                    return true;
                default:
                    return true;
            }
        }
    }

    /** I movimenti si sommano mentre la rete e' occupata, cosi' il puntatore non resta indietro. */
    private void spedisciMouse() {
        Abbinamento a = abbinamento;
        if (a == null || invioMouse || (daMuovereX == 0 && daMuovereY == 0 && daScorrere == 0)) return;
        invioMouse = true;
        int x = limita(daMuovereX, 2000), y = limita(daMuovereY, 2000), s = limita(daScorrere, 20);
        daMuovereX = daMuovereY = daScorrere = 0;
        rete.execute(() -> {
            if (x != 0 || y != 0) invia(a, "mouse " + x + " " + y);
            if (s != 0) invia(a, "scorri " + s);
            ui.postDelayed(() -> { invioMouse = false; spedisciMouse(); }, 12);
        });
    }

    private static int limita(int v, int m) { return Math.max(-m, Math.min(m, v)); }

    // ---- collegamento col PC ----

    private void mostraAbbinamento() {
        chiudiTastiera();
        inAbbinamento = true;
        if (lettore != null) { lettore.chiudi(); lettore = null; }
        principale.setVisibility(View.GONE);
        abbina.setVisibility(View.VISIBLE);
        abbina.removeAllViews();
        abbina.addView(testo("Collega il PC", 22, BIANCO, true));
        abbina.addView(testo("Apri «Telecomando PC» sul computer e inquadra il codice. Telefono e PC devono stare sullo stesso Wi-Fi.",
                15, GRIGIO, false), margine(12));
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            abbina.addView(tasto("Consenti la fotocamera", TASTO, v -> requestPermissions(new String[]{Manifest.permission.CAMERA}, 1)), margine(16));
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            lettore = new Lettore(this, this::suCodice);
            FrameLayout riquadro = new FrameLayout(this);
            riquadro.addView(lettore, new FrameLayout.LayoutParams(dp(270), dp(360), Gravity.CENTER));
            abbina.addView(riquadro, margine(16));
        }
        if (abbinamento != null) {
            abbina.addView(testo("Un PC è già collegato. Inquadrando un altro codice lo sostituisci.", 13, VERDE, false), margine(12));
            abbina.addView(tasto("Torna al telecomando", TASTO, v -> mostraPrincipale()), margine(12));
        }
    }

    @Override public void onBackPressed() {
        if (inAbbinamento && abbinamento != null) mostraPrincipale(); else super.onBackPressed();
    }

    private void suCodice(String testo) {
        Abbinamento a = Abbinamento.leggi(testo);
        if (a == null || !inAbbinamento) return;
        try { Segreto.salva(this, testo); }
        catch (Exception e) { stato.setText("Codice non salvato"); return; }
        abbinamento = a;
        rete.execute(this::scollega);
        mostraPrincipale();
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 1 && inAbbinamento) mostraAbbinamento();
    }

    private void conferma(String domanda, String comando) {
        new AlertDialog.Builder(this).setMessage(domanda).setPositiveButton("Sì", (d, w) -> manda(comando))
                .setNegativeButton("No", null).show();
    }

    // ---- mattoncini ----

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout colonna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout riga() { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private static LinearLayout.LayoutParams peso() { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1); }
    private LinearLayout.LayoutParams margine(int sopra) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(sopra); return p;
    }
    private TextView testo(String s, int sp, int colore, boolean grassetto) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(colore);
        if (grassetto) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private GradientDrawable sfondo(int colore, int raggio) {
        GradientDrawable g = new GradientDrawable(); g.setColor(colore); g.setCornerRadius(dp(raggio)); return g;
    }
    private LinearLayout scheda() {
        LinearLayout l = colonna(); l.setBackground(sfondo(SCHEDA, 24)); l.setPadding(dp(16), dp(16), dp(16), dp(16)); return l;
    }
    private Button tasto(String nome, int colore, View.OnClickListener azione) {
        Button b = new Button(this);
        b.setText(nome); b.setAllCaps(false); b.setTextColor(Color.WHITE); b.setPadding(dp(4), 0, dp(4), 0);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setBackground(sfondo(colore, 18));
        b.setStateListAnimator(null);
        b.setMinimumHeight(dp(48)); b.setMinHeight(dp(48));
        b.setOnClickListener(v -> { v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); azione.onClick(v); });
        return b;
    }
    private ImageButton icona(int disegno, int colore, int tinta, int lato, String descrizione, View.OnClickListener azione) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(disegno);
        b.setImageTintList(ColorStateList.valueOf(tinta));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int m = dp(lato * 0.28f);
        b.setPadding(m, m, m, m);
        GradientDrawable g = sfondo(colore, 0); g.setShape(GradientDrawable.OVAL); b.setBackground(g);
        b.setContentDescription(descrizione);
        b.setOnClickListener(v -> { v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); azione.onClick(v); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(lato), dp(lato));
        p.setMargins(dp(lato > 50 ? 11 : 4), 0, dp(lato > 50 ? 11 : 4), 0);
        b.setLayoutParams(p);
        return b;
    }
    private LinearLayout due(View a, View b) { return in(a, b); }
    private LinearLayout in(View... v) {
        LinearLayout r = riga();
        for (int i = 0; i < v.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) p.leftMargin = dp(10);
            r.addView(v[i], p);
        }
        return r;
    }
}
