package app.trofeo.scorciatoie;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Mostra una schermata disegnata dall'utente. Non richiamabile da altre app. */
public final class Scena extends Activity {
    @Override protected void onCreate(Bundle stato) {
        super.onCreate(stato);
        Scene.Una u = Scene.trova(this, String.valueOf(getIntent().getStringExtra("id")));
        if (u == null) { finish(); return; }
        Stile s = new Stile(this);
        LinearLayout l = s.colonna();
        l.setPadding(s.dp(20), s.dp(48), s.dp(20), s.dp(24));
        Esecutore esecutore = new Esecutore(this);
        Regole.Evento evento = new Regole.Evento("MANUALE");
        for (Blocco b : u.pezzi) {
            String testo = esecutore.riempi(b.s("testo"), evento), var = b.s("var");
            View v;
            switch (b.tipo) {
                case "titolo": v = s.scritta(testo, 26, Stile.TESTO, true); break;
                case "testo": v = s.scritta(testo, 16, Stile.GRIGIO, false); break;
                case "pulsante": v = s.pulsante(testo, true, 0, x -> {
                    Motore.avvia(this, new Intent(this, Motore.class).setAction(Motore.ESEGUI)
                            .putExtra("id", b.s("azione")).putExtra("nome", b.s("azione_nome")));
                    if ("sì".equals(b.s("chiudi"))) finish();
                }); break;
                case "campo": {
                    EditText e = s.campo(testo, Variabili.leggi(this, var), InputType.TYPE_CLASS_TEXT);
                    e.setOnFocusChangeListener((x, dentro) -> { if (!dentro) scrivi(var, e.getText().toString()); });
                    campi.add(() -> scrivi(var, e.getText().toString()));
                    v = e; break;
                }
                case "interruttore": {
                    Switch i = new Switch(this);
                    i.setText(testo);
                    i.setTextColor(Stile.TESTO);
                    i.setTextSize(16);
                    i.setChecked("sì".equals(Variabili.leggi(this, var)));
                    i.setOnCheckedChangeListener((x, si) -> scrivi(var, si ? "sì" : "no"));
                    v = i; break;
                }
                case "cursore": {
                    LinearLayout c = s.colonna();
                    TextView nome = s.scritta(testo, 16, Stile.TESTO, false);
                    SeekBar k = new SeekBar(this);
                    k.setMax(100);
                    try { k.setProgress(Integer.parseInt(Variabili.leggi(this, var))); } catch (NumberFormatException ignorato) { }
                    k.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                        @Override public void onProgressChanged(SeekBar x, int n, boolean utente) { }
                        @Override public void onStartTrackingTouch(SeekBar x) { }
                        @Override public void onStopTrackingTouch(SeekBar x) { scrivi(var, String.valueOf(x.getProgress())); }
                    });
                    c.addView(nome);
                    c.addView(k);
                    v = c; break;
                }
                default: continue;
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = s.dp(14);
            l.addView(v, p);
        }
        l.addView(s.pulsante("Chiudi", false, Stile.TESTO, x -> finish()));
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Stile.FOGLIO);
        sc.addView(l);
        setContentView(sc);
    }

    private final java.util.List<Runnable> campi = new java.util.ArrayList<>();

    @Override protected void onPause() {
        super.onPause();
        for (Runnable r : campi) r.run();
    }

    private void scrivi(String var, String valore) {
        try { Variabili.scrivi(this, var, valore); }
        catch (Exception e) { App.nota("✖ Schermata: " + e.getMessage()); }
    }
}
