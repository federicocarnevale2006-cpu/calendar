package app.trofeo.icone;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.LinkedHashSet;

/**
 * Mette la home come dice un file di testo, con le app chiamate per nome. Il file sta solo nel telefono.
 * Prima riga: l'intestazione. Poi: «a|pagina|x|y|Nome», «c|pagina|x|y|Cartella|Nome|Nome…», «p|pagina».
 * «Nome@pezzo» sceglie, tra due app con lo stesso nome, quella il cui identificativo contiene «pezzo».
 * Pagina -1 e' la barra in basso. Senza parti di Android, cosi' si prova in automatico.
 */
final class Importa {
    static final String INTESTAZIONE = "icone-home-disposizione 1";
    private static final int MASSIMO = 64 * 1024;

    static final class Esito {
        Casa casa;
        int messe;
        final List<String> mancanti = new ArrayList<>();
    }

    private Importa() {}

    /** Il file, fino a 64 KB: di piu' non e' una disposizione. */
    static String testo(InputStream in) throws IOException {
        if (in == null) throw new IOException("vuoto");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] pezzo = new byte[4096];
        for (int n; (n = in.read(pezzo)) > 0; ) {
            out.write(pezzo, 0, n);
            if (out.size() > MASSIMO) throw new IOException("troppo grande");
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String chiave(String nome) {
        return nome.replace('’', '\'').trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String cerca(String voluta, List<String[]> app, Set<String> usate) {
        int chiocciola = voluta.lastIndexOf('@');
        String nome = chiave(chiocciola < 0 ? voluta : voluta.substring(0, chiocciola));
        String pezzo = chiocciola < 0 ? "" : voluta.substring(chiocciola + 1).trim().toLowerCase(Locale.ROOT);
        String primo = null;
        for (String[] a : app) {
            if (usate.contains(a[0]) || !chiave(a[1]).equals(nome)) continue;
            if (pezzo.isEmpty() || a[0].toLowerCase(Locale.ROOT).contains(pezzo)) return a[0];
            if (primo == null) primo = a[0];
        }
        return primo;
    }

    /** «app» sono coppie {identificativo, nome}. Null se il file non va bene o non trova nessuna app. */
    static Esito leggi(String file, List<String[]> app, Casa prima) {
        String[] righe = file.replace("\uFEFF", "").split("\r?\n");
        if (righe.length == 0 || !righe[0].trim().equals(INTESTAZIONE)) return null;
        Esito esito = new Esito();
        Set<String> usate = new LinkedHashSet<>();
        StringBuilder s = new StringBuilder("v2\n");
        for (int i = 1; i < righe.length; i++) {
            String[] v = righe[i].split("\\|", -1);
            if (v[0].equals("p") && v.length == 2) s.append(righe[i].trim()).append('\n');
            boolean cartella = v[0].equals("c") && v.length >= 6;
            if (!cartella && !(v[0].equals("a") && v.length == 5)) continue;
            List<String> trovate = new ArrayList<>();
            for (int n = cartella ? 5 : 4; n < v.length; n++) {
                if (v[n].trim().isEmpty()) continue;
                String id = cerca(v[n], app, usate);
                if (id == null) esito.mancanti.add(v[n].split("@")[0].trim());
                else {
                    usate.add(id);
                    trovate.add(id);
                }
            }
            if (trovate.isEmpty()) continue;
            boolean gruppo = trovate.size() > 1;
            s.append(gruppo ? "c" : "a").append('|').append(v[1].trim()).append('|').append(v[2].trim()).append('|')
                    .append(v[3].trim());
            if (gruppo) s.append('|').append(Casa.pulito(v[4]));
            for (String id : trovate) s.append('|').append(id);
            s.append('\n');
        }
        esito.messe = usate.size();
        if (usate.isEmpty()) return null;
        Casa casa = Casa.leggi(s.toString());
        // i widget che ci sono gia' restano
        for (Casa.Cosa w : prima.cose) {
            if (w.tipo != Casa.WIDGET) continue;
            casa.sistema(Casa.Cosa.widget(w.widget, w.l, w.a), 0);
        }
        for (String id : prima.nascoste) if (!usate.contains(id)) casa.nascoste.add(id);
        // le app che il file non nomina vanno in fondo, senza occupare i posti lasciati liberi per i widget
        int fondo = casa.pagine();
        for (String[] a : app)
            if (!usate.contains(a[0]) && !casa.nascoste.contains(a[0])) casa.sistema(Casa.Cosa.app(a[0]), fondo);
        esito.casa = casa;
        return esito;
    }
}
