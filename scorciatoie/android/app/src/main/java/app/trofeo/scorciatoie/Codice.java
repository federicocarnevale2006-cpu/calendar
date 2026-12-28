package app.trofeo.scorciatoie;

import android.content.Context;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Il codice Java scritto dall'utente, eseguito da BeanShell dentro l'app (con i permessi dell'app).
 * Non arriva mai da un file importato: l'importazione lo toglie.
 */
public final class Codice {
    private final Context c;
    private Codice(Context c) { this.c = c; }
    private static final AtomicBoolean occupato = new AtomicBoolean();

    // le funzioni che il codice può usare come «s.»
    public String leggi(String nome) { return Variabili.leggi(c, nome); }
    public void scrivi(String nome, Object valore) throws Exception { Variabili.scrivi(c, nome, String.valueOf(valore)); }
    public void diario(Object testo) { App.nota("✎ " + testo); }

    static String esegui(Context c, String programma) throws Exception {
        if (programma.trim().isEmpty()) throw new Exception("scrivi il codice");
        if (!occupato.compareAndSet(false, true)) throw new Exception("c'è già un codice che sta girando");
        AtomicReference<Object> esito = new AtomicReference<>();
        AtomicReference<Throwable> errore = new AtomicReference<>();
        Thread t = new Thread(() -> {
            try {
                bsh.Interpreter i = new bsh.Interpreter();
                i.set("contesto", c.getApplicationContext());
                i.set("s", new Codice(c.getApplicationContext()));
                esito.set(i.eval(programma));
            } catch (Throwable x) { errore.set(x); }
            finally { occupato.set(false); }
        }, "codice-java");
        t.setDaemon(true);
        t.start();
        t.join(10_000);
        if (t.isAlive()) { t.interrupt(); throw new Exception("ci mette più di 10 secondi"); }
        if (errore.get() != null) {
            String m = String.valueOf(errore.get().getMessage());
            throw new Exception("errore nel codice: " + (m.length() > 150 ? m.substring(0, 150) : m));
        }
        return esito.get() == null ? "" : String.valueOf(esito.get());
    }
}
