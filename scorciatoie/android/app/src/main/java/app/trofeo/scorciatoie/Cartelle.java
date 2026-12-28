package app.trofeo.scorciatoie;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Capisce quali file di una cartella sono nuovi o cambiati. Un file conta solo quando per due controlli di fila
 * è uguale: così uno scaricamento a metà non fa partire niente. Nessuna parte di Android: si prova sul computer.
 */
final class Cartelle {
    private Map<String, String> noti, visti = new HashMap<>();

    /** «adesso» è id del file → firma (data e grandezza). Il primo controllo prende solo nota. */
    List<String> controlla(Map<String, String> adesso) {
        List<String> nuovi = new ArrayList<>();
        if (noti == null) noti = new HashMap<>(adesso);
        else for (Map.Entry<String, String> f : adesso.entrySet())
            if (!f.getValue().equals(noti.get(f.getKey())) && f.getValue().equals(visti.get(f.getKey()))) {
                noti.put(f.getKey(), f.getValue());
                nuovi.add(f.getKey());
            }
        noti.keySet().retainAll(adesso.keySet());
        visti = new HashMap<>(adesso);
        return nuovi;
    }
}
