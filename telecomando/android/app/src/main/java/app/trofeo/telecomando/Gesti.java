package app.trofeo.telecomando;

import java.util.ArrayList;
import java.util.List;

/** Mouse e tastiera senza parti di Android: cosi' si possono provare. */
final class Gesti {
    private Gesti() { }

    /** Pixel del PC per ogni dp percorso dal dito: piano = preciso, veloce = lontano. */
    static float guadagno(float dp, long ms) {
        float velocita = dp / Math.max(8, ms);               // dp al millisecondo
        return Math.min(4.5f, 1.3f + 1.8f * velocita);
    }

    /** I comandi che portano il testo sul PC da `prima` a `dopo` (il cursore del PC e' in fondo). */
    static List<String> differenza(String prima, String dopo) {
        int uguali = 0;
        while (uguali < prima.length() && uguali < dopo.length() && prima.charAt(uguali) == dopo.charAt(uguali)) uguali++;
        // un'emoji occupa due posti: non si taglia a meta'
        if (uguali > 0 && Character.isHighSurrogate(prima.charAt(uguali - 1))) uguali--;
        List<String> comandi = new ArrayList<>();
        for (int i = prima.codePointCount(uguali, prima.length()); i > 0; i--) comandi.add("tasto cancella");
        String[] righe = dopo.substring(uguali).split("\n", -1);
        for (int i = 0; i < righe.length; i++) {
            if (i > 0) comandi.add("tasto invio");
            StringBuilder pezzo = new StringBuilder();
            int lunghi = 0;
            for (int j = 0; j < righe[i].length(); ) {
                int c = righe[i].codePointAt(j);
                j += Character.charCount(c);
                int tipo = Character.getType(c);
                // il PC rifiuta i caratteri di controllo e invisibili
                if (tipo == Character.LINE_SEPARATOR || tipo == Character.PARAGRAPH_SEPARATOR || (tipo == Character.FORMAT && c != 0x200D)) continue;
                pezzo.appendCodePoint(Character.isISOControl(c) ? ' ' : c);
                if (++lunghi == 500) { comandi.add("testo " + pezzo); pezzo.setLength(0); lunghi = 0; }
            }
            if (lunghi > 0) comandi.add("testo " + pezzo);
        }
        return comandi;
    }
}
