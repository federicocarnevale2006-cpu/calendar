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
     * Simbolo (primo piano di un'icona) nel colore scelto, trasparenza invariata.
     * Se il disegno e' scuro (nasceva su fondo chiaro) le luci si invertono, per vederlo sul fondo scuro.
     */
    static void simbolo(int[] px, int tinta) {
        boolean scuro = media(px) < 0.45f;
        for (int i = 0; i < px.length; i++) {
            int a = px[i] >>> 24;
            if (a == 0) continue;
            float l = luce(px[i]);
            if (scuro) l = 1 - l;
            px[i] = (a << 24) | (mescola(0xFF000000, tinta, 0.45f + 0.55f * l) & 0x00FFFFFF);
        }
    }

    /**
     * Icona intera in due toni: dal colore del fondo al colore scelto.
     * Se l'icona e' chiara si inverte, cosi' tutti i riquadri restano scuri.
     */
    static void dueToni(int[] px, int fondo, int tinta) {
        boolean chiara = media(px) > 0.55f;
        // si allarga il contrasto: anche un disegno tono su tono deve leggersi
        float min = 1, max = 0;
        for (int c : px) {
            if (c >>> 24 < 128) continue;
            float l = luce(c);
            min = Math.min(min, l);
            max = Math.max(max, l);
        }
        float campo = Math.max(0.25f, max - min);
        for (int i = 0; i < px.length; i++) {
            int a = px[i] >>> 24;
            if (a == 0) continue;
            float l = luce(px[i]);
            float q = chiara ? (max - l) / campo : (l - min) / campo;
            px[i] = (a << 24) | (mescola(fondo, tinta, q) & 0x00FFFFFF);
        }
    }
}
