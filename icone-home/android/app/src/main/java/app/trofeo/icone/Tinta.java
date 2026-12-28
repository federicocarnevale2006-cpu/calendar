package app.trofeo.icone;

/** Calcoli sui colori delle icone, senza Android: cosi' si provano in automatico. Pixel in formato ARGB. */
final class Tinta {
    private Tinta() {}

    /** Luminosita' percepita, da 0 (nero) a 1 (bianco). */
    static float luce(int c) {
        return (0.2126f * ((c >> 16) & 255) + 0.7152f * ((c >> 8) & 255) + 0.0722f * (c & 255)) / 255f;
    }

    /** Luminosita' media dei pixel visibili. */
    static float media(int[] px) {
        float somma = 0, peso = 0;
        for (int c : px) {
            float a = (c >>> 24) / 255f;
            somma += luce(c) * a;
            peso += a;
        }
        return peso == 0 ? 0 : somma / peso;
    }

    /** Quanta parte del riquadro e' coperta dal disegno, da 0 a 1. */
    static float copertura(int[] px) {
        if (px.length == 0) return 0;
        float peso = 0;
        for (int c : px) peso += (c >>> 24) / 255f;
        return peso / px.length;
    }

    static int mescola(int sotto, int sopra, float q) {
        q = Math.max(0, Math.min(1, q));
        int r = Math.round(((sotto >> 16) & 255) * (1 - q) + ((sopra >> 16) & 255) * q);
        int g = Math.round(((sotto >> 8) & 255) * (1 - q) + ((sopra >> 8) & 255) * q);
        int b = Math.round((sotto & 255) * (1 - q) + (sopra & 255) * q);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * Prepara il simbolo come fa Apple con le icone colorate: bianco, e la forza di ogni punto (trasparenza) dice
     * quanto si accendera' col colore scelto. Un disegno a tinta unita diventa pieno; uno con ombre le tiene; uno
     * scuro (nato su fondo chiaro) si inverte, per vederlo sul riquadro scuro.
     */
    static void maschera(int[] px, boolean invertibile) {
        float min = 1, max = 0, somma = 0, peso = 0;
        for (int c : px) {
            int a = c >>> 24;
            if (a < 128) continue;
            float l = luce(c);
            min = Math.min(min, l);
            max = Math.max(max, l);
            somma += l;
            peso++;
        }
        boolean unita = max - min < 0.2f;
        boolean scuro = invertibile && peso > 0 && somma / peso < 0.45f;
        for (int i = 0; i < px.length; i++) {
            int a = px[i] >>> 24;
            if (a == 0) continue;
            float t = 1;
            if (!unita) {
                t = Math.max(0, Math.min(1, (luce(px[i]) - min) / (max - min)));
                if (scuro) t = 1 - t;
                t = 0.38f + 0.62f * t;
            }
            px[i] = (Math.round(a * t) << 24) | 0x00FFFFFF;
        }
    }

    /**
     * Separa il simbolo dal fondo in un'icona tutta d'un pezzo (quadrata, lato x lato). Il fondo si stima dal
     * bordo, anche sfumato dall'alto in basso; cio' che gli somiglia diventa trasparente, e il margine si butta.
     * Falso se il bordo non e' uniforme (un disegno o una foto): allora non si tocca niente.
     */
    static boolean scontorna(int[] px, int lato) {
        int dentro = Math.max(1, lato / 10), da = lato / 4, a = lato - lato / 4;
        int sopra = mediana(px, da, a, dentro * lato, 1), sotto = mediana(px, da, a, (lato - 1 - dentro) * lato, 1);
        int vicini = 0, tutti = 0;
        for (int i = da; i < a; i++) {
            int[] punti = {dentro * lato + i, (lato - 1 - dentro) * lato + i, i * lato + dentro, i * lato + lato - 1 - dentro};
            for (int k : punti) {
                float q = (k / lato - dentro) / (float) Math.max(1, lato - 1 - 2 * dentro);
                if (distanza(px[k], mescola(sopra, sotto, q)) < 0.16f) vicini++;
                tutti++;
            }
        }
        if (tutti == 0 || vicini < tutti * 0.8f) return false;
        int margine = lato * 8 / 100;
        for (int y = 0; y < lato; y++) {
            int fondo = mescola(sopra, sotto, (y - dentro) / (float) Math.max(1, lato - 1 - 2 * dentro));
            for (int x = 0; x < lato; x++) {
                int i = y * lato + x;
                if (x < margine || y < margine || x >= lato - margine || y >= lato - margine) {
                    px[i] = 0;
                    continue;
                }
                float q = Math.max(0, Math.min(1, (distanza(px[i], fondo) - 0.08f) / 0.14f));
                px[i] = (Math.round((px[i] >>> 24) * q) << 24) | (px[i] & 0x00FFFFFF);
            }
        }
        return true;
    }

    /** Quanto due colori sono diversi, da 0 a 1. */
    static float distanza(int a, int b) {
        int r = ((a >> 16) & 255) - ((b >> 16) & 255);
        int g = ((a >> 8) & 255) - ((b >> 8) & 255);
        int bl = (a & 255) - (b & 255);
        return (float) Math.sqrt((r * r + g * g + bl * bl) / (3f * 255 * 255));
    }

    /** Il colore di mezzo di una fila di pixel, canale per canale. */
    private static int mediana(int[] px, int da, int a, int inizio, int passo) {
        int n = Math.max(1, a - da);
        int[] r = new int[n], g = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            int c = px[inizio + (da + i) * passo];
            r[i] = (c >> 16) & 255;
            g[i] = (c >> 8) & 255;
            b[i] = c & 255;
        }
        java.util.Arrays.sort(r);
        java.util.Arrays.sort(g);
        java.util.Arrays.sort(b);
        return 0xFF000000 | (r[n / 2] << 16) | (g[n / 2] << 8) | b[n / 2];
    }
}
