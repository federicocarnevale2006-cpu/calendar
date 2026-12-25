package app.trofeo.lavoro;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.TimeZone;

/** Promemoria di fine mese e domanda giornaliera sull'orario: una sveglia non esatta sul telefono, nessun servizio esterno e nessun dato nel testo. */
public final class Promemoria extends BroadcastReceiver {
    private static final String AVVISA = "app.trofeo.lavoro.AVVISA";
    private static final String GIORNO = "app.trofeo.lavoro.GIORNO";
    private static final String COINCIDE = "app.trofeo.lavoro.COINCIDE";
    private static final String CANALE = "promemoria";

    static void imposta(Context c, boolean si) {
        c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).edit().putBoolean("si", si).apply();
        programma(c);
    }

    private static void programma(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Promemoria.class).setAction(AVVISA),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        if (c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).getBoolean("si", false))
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Regole.prossimoPromemoria(System.currentTimeMillis(), TimeZone.getDefault()), p);
    }

    static void giornate(Context c, String voci, boolean mostraOre) {
        c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).edit().putString("giorni", voci).putBoolean("ore", mostraOre).apply();
        programmaGiorno(c);
    }

    private static void programmaGiorno(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent i = new Intent(c, Promemoria.class).setAction(GIORNO);
        String voce = Regole.prossima(Regole.voci(c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).getString("giorni", "")), System.currentTimeMillis());
        if (voce != null) i.putExtra("voce", voce.substring(voce.indexOf(':') + 1));
        PendingIntent p = PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        if (voce != null) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Regole.istante(voce), p);
    }

    static synchronized String presi(Context c) {
        SharedPreferences p = c.getSharedPreferences(CANALE, Context.MODE_PRIVATE);
        String s = p.getString("confermati", "");
        if (!s.isEmpty()) p.edit().remove("confermati").apply();
        return s;
    }

    private static synchronized void segna(Context c, String giornata) {
        SharedPreferences p = c.getSharedPreferences(CANALE, Context.MODE_PRIVATE);
        String s = p.getString("confermati", "");
        if (s.length() < 4000) p.edit().putString("confermati", s.isEmpty() ? giornata : s + "," + giornata).apply();
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String azione = i.getAction();
        boolean avvisa = AVVISA.equals(azione);
        if (GIORNO.equals(azione)) {
            String voce = i.getStringExtra("voce");
            programmaGiorno(c);
            domanda(c, voce);
            return;
        }
        if (COINCIDE.equals(azione)) {
            String voce = i.getStringExtra("voce");
            if (Regole.giornataValida(voce)) { segna(c, voce); Toast.makeText(c, "Confermato", Toast.LENGTH_SHORT).show(); }
            NotificationManagerCompat.from(c).cancel(2);
            return;
        }
        if (!avvisa && !Intent.ACTION_BOOT_COMPLETED.equals(azione) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(azione)) return;
        programma(c);
        if (!avvisa) { programmaGiorno(c); return; }      // dopo un riavvio o un aggiornamento
        mostra(c, 1, base(c, "Fine mese", "Controlla le ore e manda il rapportino.",
                PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)));
    }

    /** La domanda sull'orario. `giornata` null = prova: il tasto chiude soltanto. */
    static void domanda(Context c, String giornata) {
        boolean prova = giornata == null, buona = Regole.giornataValida(giornata);
        boolean riposo = buona && giornata.contains(":riposo:"), ignoto = buona && giornata.contains(":ignoto:");
        Intent apri = new Intent(c, MainActivity.class).putExtra("oggi", true);
        PendingIntent tocco = PendingIntent.getActivity(c, 2, apri, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String generico = "Tocca per vedere il turno e rispondere.";
        NotificationCompat.Builder b = base(c, "Che orario hai fatto?", generico, tocco);
        if (buona && c.getSharedPreferences(CANALE, Context.MODE_PRIVATE).getBoolean("ore", false)) {
            String ore = Regole.orari(giornata);
            if (!ore.isEmpty() || riposo) {
                b.setPublicVersion(base(c, "Che orario hai fatto?", generico, tocco).build()).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setContentText(riposo ? "Risulti a riposo." : ore);
            }
        }
        if (prova || (buona && !ignoto)) {
            Intent si = new Intent(c, Promemoria.class).setAction(COINCIDE).putExtra("voce", prova ? "" : giornata);
            // a telefono bloccato Android chiede prima di sbloccare
            b.addAction(new NotificationCompat.Action.Builder(0, riposo ? "Sì, riposo" : "Coincide",
                    PendingIntent.getBroadcast(c, 3, si, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                    .setAuthenticationRequired(true).build());
        }
        mostra(c, 2, b);
    }

    private static NotificationCompat.Builder base(Context c, String titolo, String testo, PendingIntent tocco) {
        return new NotificationCompat.Builder(c, CANALE)
                .setSmallIcon(R.drawable.ic_notifica)
                .setContentTitle(titolo)
                .setContentText(testo)
                .setContentIntent(tocco)
                .setAutoCancel(true);
    }

    private static void mostra(Context c, int id, NotificationCompat.Builder b) {
        if (!NotificationManagerCompat.from(c).areNotificationsEnabled()) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CANALE, "Promemoria", NotificationManager.IMPORTANCE_DEFAULT));
        try { nm.notify(id, b.build()); } catch (SecurityException ignored) { /* permesso tolto */ }
    }
}
