package app.trofeo.scorciatoie;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;
import java.util.TreeMap;

/** Valori con un nome, tenuti nella memoria privata dell'app. */
final class Variabili {
    private Variabili() { }
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("variabili", Context.MODE_PRIVATE); }

    static String leggi(Context c, String nome) { return p(c).getString(nome, ""); }

    static Map<String, String> tutte(Context c) {
        Map<String, String> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, ?> e : p(c).getAll().entrySet()) m.put(e.getKey(), String.valueOf(e.getValue()));
        return m;
    }

    /** Salva e, se è cambiata, avvisa le automazioni che la aspettano. */
    static synchronized void scrivi(Context c, String nome, String valore) throws Exception {
        nome = nome.trim();
        if (nome.isEmpty() || nome.length() > 60) throw new Exception("scrivi il nome della variabile");
        if (valore.length() > 500) valore = valore.substring(0, 500);
        SharedPreferences s = p(c);
        if (s.contains(nome) && s.getString(nome, "").equals(valore)) return;
        if (!s.contains(nome) && s.getAll().size() >= 200) throw new Exception("troppe variabili");
        s.edit().putString(nome, valore).apply();
        Motore.manda(c, new Regole.Evento("VAR_CAMBIATA", "nome", nome));
    }

    static void togli(Context c, String nome) { p(c).edit().remove(nome).apply(); }
}
