package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** I comandi per Shizuku. Senza parti di Android: si prova sul computer. */
final class Comandi {
    private Comandi() { }

    /** Il comando pronto per un interruttore del telefono. */
    static String interruttore(String cosa, boolean acceso) throws Exception {
        String su = acceso ? "enable" : "disable";
        switch (cosa) {
            case "Wi-Fi": return "svc wifi " + su;
            case "Bluetooth": return "svc bluetooth " + su;
            case "dati mobili": return "svc data " + su;
            case "modalità aereo": return "cmd connectivity airplane-mode " + su;
            case "NFC": return "svc nfc " + su;
            case "posizione": return "cmd location set-location-enabled " + acceso;
            case "risparmio batteria": return "cmd power set-mode " + (acceso ? 1 : 0);
            case "tema scuro": return "cmd uimode night " + (acceso ? "yes" : "no");
            default: throw new Exception("interruttore sconosciuto");
        }
    }

    /** Accende o spegne l'hotspot. Nome e password stanno tra apici e non possono contenerne. */
    static String hotspot(boolean acceso, String nome, String password) throws Exception {
        if (!acceso) return "cmd wifi stop-softap";
        if (!nome.matches("[^'\\p{Cntrl}]{1,32}")) throw new Exception("nome dell'hotspot: da 1 a 32 caratteri, senza apostrofi");
        if (!password.matches("[\\x20-\\x26\\x28-\\x7e]{8,63}")) throw new Exception("password: da 8 a 63 caratteri, senza apostrofi");
        return "cmd wifi start-softap '" + nome + "' wpa2 '" + password + "'";
    }

    /** Disattiva o riattiva un'app. Mai le parti del telefono che servono a usarlo, mai Scorciatoie stessa. */
    static String app(String pacchetto, boolean attiva, String io) throws Exception {
        if (!pacchetto.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) throw new Exception("scegli l'app");
        if (!attiva && (pacchetto.equals(io) || pacchetto.equals("android") || pacchetto.equals("com.android.systemui")
                || pacchetto.equals("com.android.settings") || pacchetto.equals("moe.shizuku.privileged.api")))
            throw new Exception("questa app non si può disattivare");
        return (attiva ? "pm enable " : "pm disable-user --user 0 ") + pacchetto;
    }

    static String densita(String cosa, int dpi) {
        return cosa.startsWith("torna") ? "wm density reset" : "wm density " + Math.max(240, Math.min(640, dpi));
    }

    static String carattere(String quanto) {
        return "settings put system font_scale " + (quanto.startsWith("piccolo") ? "0.85" : quanto.startsWith("molto") ? "1.3" : quanto.startsWith("grande") ? "1.15" : "1.0");
    }

    /** Cambia un'impostazione di Android. Quelle che proteggono il telefono non si toccano. */
    static String impostazione(String tabella, String nome, String valore) throws Exception {
        if (!tabella.matches("system|secure|global")) throw new Exception("scegli la tabella");
        if (!nome.matches("[A-Za-z0-9_.]{1,120}")) throw new Exception("nome dell'impostazione non valido");
        if (nome.matches("(?i).*(adb|accessibility|install|verifier|lock|password|notification_listener|device_provisioned|user_setup|develop|usb).*"))
            throw new Exception("questa impostazione protegge il telefono: non la tocco");
        if (!valore.matches("[A-Za-z0-9_.,:/ -]{1,200}")) throw new Exception("valore non valido");
        return "settings put " + tabella + " " + nome + " '" + valore + "'";
    }

    static String tastiera(String id) throws Exception {
        if (!id.matches("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")) throw new Exception("scegli la tastiera");
        return "ime set '" + id + "'";
    }

    /** Cancella i dati di un'app. Le parti del telefono e Scorciatoie non si toccano. */
    static String cancellaDati(String pacchetto, String io) throws Exception {
        app(pacchetto, false, io);      // stesse esclusioni di «disattiva»
        if (pacchetto.startsWith("com.android.") || pacchetto.equals("com.google.android.gms")) throw new Exception("questa app non si tocca");
        return "pm clear " + pacchetto;
    }

    /**
     * I testi che arrivano da fuori (SMS, notifiche, rete) NON finiscono mai dentro il comando: il comando li legge
     * come variabili ($TESTO, $V_nome), così non possono trasformarsi in altri comandi.
     */
    static String[] ambiente(String testo, Map<String, String> variabili) {
        List<String> a = new ArrayList<>();
        a.add("TESTO=" + pulito(testo));
        for (Map.Entry<String, String> v : variabili.entrySet()) a.add("V_" + v.getKey().replaceAll("[^A-Za-z0-9_]", "_") + "=" + pulito(v.getValue()));
        return a.toArray(new String[0]);
    }

    private static String pulito(String s) { return s.replace("\0", ""); }
}
