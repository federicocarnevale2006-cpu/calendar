package app.trofeo.telecomando;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int BIANCO = 0xFFF2F4FA, GRIGIO = 0xFFAAB3CC, VERDE = 0xFF8FF0BD, SCURO = 0xFF0B2A1E,
            SCHEDA = 0xFF1A2138, TASTO = 0xFF252D4A, ROSSO = 0xFF4A2630;
    private static final String[] PAGINE = {"Media", "Mouse", "Spegni", "Collega"};

    private final ExecutorService rete = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Collegamento collegamento;            // usato solo dal filo della rete
    private Abbinamento abbinamento;
    private Aggiornamento aggiornamento;
    private Lettore lettore;
    private AlertDialog finestraAggiorna;

    private LinearLayout corpo, menu;
    private TextView stato, finestraPc, etichettaVolume, banner;
    private SeekBar volume;
    private int pagina;
    private boolean davanti, volumeInMano;
    private float restoX, restoY;
    private int daMuovereX, daMuovereY, daScorrere;
    private boolean invioMouse, statoInCorso;
    private long ultimoControllo;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String codice = Segreto.leggi(this);
        abbinamento = codice == null ? null : Abbinamento.leggi(codice);

        LinearLayout radice = colonna();
        radice.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF1F2A4A, 0xFF0B0D1A}));
        radice.setFitsSystemWindows(true);
        radice.setPadding(dp(20), dp(12), dp(20), dp(8));
        LinearLayout testa = riga();
        testa.addView(testo("Telecomando", 24, BIANCO, true), peso());
        stato = testo("", 13, GRIGIO, false);
        testa.addView(stato);
        radice.addView(testa);
        corpo = colonna();
        radice.addView(corpo, new LinearLayout.LayoutParams(-1, 0, 1));
        menu = riga();
        radice.addView(menu);
        setContentView(radice);

        aggiornamento = new Aggiornamento(this, new Aggiornamento.Ascolto() {
            @Override public void stato(String s, int build) { suAggiornamento(s, build); }
            @Override public void percento(int p) {
                if (finestraAggiorna != null && p >= 0) finestraAggiorna.setMessage("Scaricamento " + p + "%");
            }
        });
        mostra(abbinamento == null ? 3 : 0);
    }

    @Override protected void onResume() {
        super.onResume();
        davanti = true;
        if (pagina == 3) mostra(3);
        ultimoControllo = 0;
        ui.post(ogniTanto);
    }

    @Override protected void onPause() {
        davanti = false;
        ui.removeCallbacks(ogniTanto);
        if (lettore != null) lettore.chiudi();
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
            if (abbinamento != null) manda("stato");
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
                String r;
                collegamento.scrivi(riga);
                r = muto ? null : collegamento.leggi();
                if (r != null) ui.post(() -> suRisposta(r));
                return;
            } catch (Exception e) {
                scollega();
                // si ritenta solo se il collegamento era vecchio: un comando non parte mai due volte su uno nuovo
                if (nuovo || !riga.equals("stato")) break;
            }
        }
        ui.post(() -> { stato.setText("● PC non raggiungibile"); stato.setTextColor(0xFFF2B84B); });
    }

    private void manda(String riga) {
        Abbinamento a = abbinamento;
        if (a == null) { mostra(3); return; }
        if (riga.equals("stato")) {
            if (statoInCorso) return;          // col PC spento le richieste non si accodano
            statoInCorso = true;
            rete.execute(() -> { invia(a, riga); ui.post(() -> statoInCorso = false); });
        } else rete.execute(() -> invia(a, riga));
    }

    private void suRisposta(String r) {
        String[] p = r.split("\t", -1);
        if (p.length != 5 || !p[0].equals("ok")) return;
        stato.setText("● Collegato");
        stato.setTextColor(VERDE);
        try {
            int vol = Integer.parseInt(p[1]), resta = Integer.parseInt(p[3]);
            if (volume != null && !volumeInMano) {
                volume.setProgress(vol);
                etichettaVolume.setText(p[2].equals("1") ? "Volume (muto)" : "Volume " + vol + "%");
            }
            if (finestraPc != null) finestraPc.setText(p[4].isEmpty() ? "Desktop" : p[4]);
            if (banner != null) {
                banner.setVisibility(resta < 0 ? View.GONE : View.VISIBLE);
                banner.setText("Il PC si spegne tra " + ((resta + 59) / 60) + " min · tocca per annullare");
            }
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

    // ---- pagine ----

    private void mostra(int n) {
        pagina = n;
        if (lettore != null) { lettore.chiudi(); lettore = null; }
        corpo.removeAllViews();
        finestraPc = etichettaVolume = banner = null;
        volume = null;
        volumeInMano = false;
        if (n == 0) media(); else if (n == 1) mouse(); else if (n == 2) spegni(); else collega();
        menu.removeAllViews();
        for (int i = 0; i < PAGINE.length; i++) {
            final int quale = i;
            TextView t = testo(PAGINE[i], 14, i == n ? VERDE : GRIGIO, i == n);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(14), 0, dp(14));
            t.setOnClickListener(v -> mostra(quale));
            menu.addView(t, peso());
        }
        if (abbinamento != null && davanti) manda("stato");
    }

    private void media() {
        LinearLayout s = scheda();
        s.addView(centro(testo("Sul PC ora", 13, GRIGIO, false)));
        finestraPc = testo("—", 17, BIANCO, true);
        finestraPc.setMaxLines(2);
        s.addView(centro(finestraPc));
        LinearLayout r = riga();
        r.setGravity(Gravity.CENTER);
        r.addView(tondo("◀", TASTO, BIANCO, 68, v -> manda("tasto indietro"), "Indietro"));
        r.addView(tondo("▶ ❚❚", VERDE, SCURO, 96, v -> manda("tasto playpausa"), "Riproduci o pausa"));
        r.addView(tondo("▶", TASTO, BIANCO, 68, v -> manda("tasto avanti"), "Avanti"));
        s.addView(r);
        corpo.addView(s, margine(16));

        LinearLayout v = scheda();
        etichettaVolume = testo("Volume", 15, BIANCO, true);
        v.addView(etichettaVolume);
        volume = new SeekBar(this);
        volume.setMax(100);
        volume.setContentDescription("Volume del PC");
        volume.setPadding(dp(12), dp(16), dp(12), dp(8));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean utente) {
                if (utente) etichettaVolume.setText("Volume " + p + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar b) { volumeInMano = true; }
            @Override public void onStopTrackingTouch(SeekBar b) { volumeInMano = false; manda("vol " + b.getProgress()); }
        });
        v.addView(volume);
        corpo.addView(v, margine(12));

        corpo.addView(tre(tasto("Muto", TASTO, x -> manda("tasto muto")),
                tasto("Schermo intero", TASTO, x -> manda("tasto schermo")),
                tasto("Chiudi", TASTO, x -> conferma("Chiudere la finestra aperta sul PC?", "tasto chiudi"))), margine(12));
    }

    private void mouse() {
        TextView tappeto = testo("Un dito: muovi e tocca\nDue dita: scorri", 14, GRIGIO, false);
        tappeto.setGravity(Gravity.CENTER);
        tappeto.setBackground(sfondo(SCHEDA, 24));
        tappeto.setOnTouchListener(new View.OnTouchListener() {
            float x, y, partenzaX, partenzaY, scorso;
            long giu;
            boolean mosso, due;
            @Override public boolean onTouch(View v, MotionEvent e) {
                float nx = e.getX(), ny = e.getY();
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        x = partenzaX = nx; y = partenzaY = ny; giu = e.getEventTime(); mosso = due = false; scorso = 0;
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
                            float scala = 1.6f / getResources().getDisplayMetrics().density;
                            restoX += (nx - x) * scala * 1.5f; restoY += (ny - y) * scala * 1.5f;
                            daMuovereX += (int) restoX; restoX -= (int) restoX;
                            daMuovereY += (int) restoY; restoY -= (int) restoY;
                        }
                        x = nx; y = ny;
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
        });
        LinearLayout.LayoutParams grande = new LinearLayout.LayoutParams(-1, 0, 1);
        grande.topMargin = dp(12);
        corpo.addView(tappeto, grande);
        corpo.addView(due(tasto("Clic sinistro", TASTO, v -> manda("clic sx")), tasto("Clic destro", TASTO, v -> manda("clic dx"))), margine(10));

        LinearLayout r = riga();
        EditText campo = new EditText(this);
        campo.setHint("Scrivi sul PC…");
        campo.setTextColor(BIANCO);
        campo.setHintTextColor(GRIGIO);
        campo.setSingleLine(true);
        campo.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        r.addView(campo, peso());
        r.addView(tasto("Invia", TASTO, v -> {
            String t = campo.getText().toString().replaceAll("\\p{Cc}", " ");
            if (t.isEmpty()) return;
            manda("testo " + t);
            campo.setText("");
        }));
        corpo.addView(r, margine(8));
        corpo.addView(tre(tasto("Cancella", TASTO, v -> manda("tasto cancella")), tasto("Invio", TASTO, v -> manda("tasto invio")),
                tasto("Esc", TASTO, v -> manda("tasto esc"))), margine(6));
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

    private void spegni() {
        corpo.addView(testo("Chiede sempre conferma", 14, GRIGIO, false), margine(8));
        corpo.addView(due(grande("Spegni", ROSSO, v -> conferma("Spegnere il PC?", "spegni")),
                grande("Sospendi", TASTO, v -> conferma("Sospendere il PC?", "sospendi"))), margine(12));
        corpo.addView(due(grande("Riavvia", TASTO, v -> conferma("Riavviare il PC?", "riavvia")),
                grande("Blocca", TASTO, v -> conferma("Bloccare il PC?", "blocca"))), margine(12));
        corpo.addView(testo("Spegni tra", 16, BIANCO, true), margine(20));
        corpo.addView(tre(tasto("30 min", TASTO, v -> conferma("Spegnere il PC tra 30 minuti?", "timer 30")),
                tasto("1 ora", TASTO, v -> conferma("Spegnere il PC tra 1 ora?", "timer 60")),
                tasto("2 ore", TASTO, v -> conferma("Spegnere il PC tra 2 ore?", "timer 120"))), margine(8));
        banner = testo("", 14, BIANCO, true);
        banner.setBackground(sfondo(0xFF123D33, 18));
        banner.setPadding(dp(16), dp(16), dp(16), dp(16));
        banner.setVisibility(View.GONE);
        banner.setOnClickListener(v -> manda("timer 0"));
        corpo.addView(banner, margine(16));
    }

    private void collega() {
        corpo.addView(testo("Apri «Telecomando PC» sul computer e inquadra il codice. Telefono e PC devono stare sullo stesso Wi-Fi.",
                15, GRIGIO, false), margine(12));
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            corpo.addView(tasto("Consenti la fotocamera", TASTO, v -> requestPermissions(new String[]{Manifest.permission.CAMERA}, 1)), margine(16));
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            lettore = new Lettore(this, this::suCodice);
            FrameLayout riquadro = new FrameLayout(this);
            riquadro.addView(lettore, new FrameLayout.LayoutParams(dp(270), dp(360), Gravity.CENTER));
            corpo.addView(riquadro, margine(16));
        }
        if (abbinamento != null)
            corpo.addView(testo("Un PC è già collegato. Inquadrando un altro codice lo sostituisci.", 13, VERDE, false), margine(12));
    }

    private void suCodice(String testo) {
        Abbinamento a = Abbinamento.leggi(testo);
        if (a == null || pagina != 3) return;
        try { Segreto.salva(this, testo); }
        catch (Exception e) { stato.setText("Codice non salvato"); return; }
        abbinamento = a;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        rete.execute(this::scollega);
        mostra(0);
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 1 && pagina == 3) mostra(3);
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
    private static TextView centro(TextView t) { t.setGravity(Gravity.CENTER); t.setWidth(10000); return t; }
    private GradientDrawable sfondo(int colore, int raggio) {
        GradientDrawable g = new GradientDrawable(); g.setColor(colore); g.setCornerRadius(dp(raggio)); return g;
    }
    private LinearLayout scheda() {
        LinearLayout l = colonna(); l.setBackground(sfondo(SCHEDA, 24)); l.setPadding(dp(16), dp(16), dp(16), dp(16)); return l;
    }
    private Button tasto(String nome, int colore, View.OnClickListener azione) {
        Button b = new Button(this);
        b.setText(nome); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackground(sfondo(colore, 18));
        b.setStateListAnimator(null);
        b.setMinimumHeight(dp(56)); b.setMinHeight(dp(56));
        b.setOnClickListener(v -> { v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); azione.onClick(v); });
        return b;
    }
    private Button grande(String nome, int colore, View.OnClickListener azione) {
        Button b = tasto(nome, colore, azione); b.setMinHeight(dp(110)); b.setTextSize(17); return b;
    }
    private Button tondo(String segno, int colore, int scritta, int lato, View.OnClickListener azione, String descrizione) {
        Button b = tasto(segno, colore, azione);
        b.setTextColor(scritta); b.setContentDescription(descrizione);
        GradientDrawable g = sfondo(colore, 0); g.setShape(GradientDrawable.OVAL); b.setBackground(g);
        b.setPadding(0, 0, 0, 0); b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(lato), dp(lato));
        p.setMargins(dp(10), dp(14), dp(10), 0);
        b.setLayoutParams(p);
        return b;
    }
    private LinearLayout due(View a, View b) { return in(a, b); }
    private LinearLayout tre(View a, View b, View c) { return in(a, b, c); }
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
