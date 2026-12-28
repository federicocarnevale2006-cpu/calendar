package app.trofeo.icone;

/** L'aspetto delle icone, come su iPhone: chiare (originali), scure, automatiche o colorate. */
final class Colore {
    static final int CHIARE = 0, SCURE = 1, AUTOMATICHE = 2, COLORATE = 3;
    static final int TONO_DI_PARTENZA = 62, INTENSITA_DI_PARTENZA = 40;   // il blu delle altre app

    final int modo, tono, intensita;   // tono e intensita': le due barre, da 0 a 100

    Colore(int modo, int tono, int intensita) {
        this.modo = Casa.tra(modo, CHIARE, COLORATE);
        this.tono = Casa.tra(tono, 0, 100);
        this.intensita = Casa.tra(intensita, 0, 100);
    }

    /** Quello che si vede davvero: «automatiche» segue il tema chiaro o scuro del telefono. */
    int effettivo(boolean notte) {
        return modo == AUTOMATICHE ? (notte ? SCURE : CHIARE) : modo;
    }

    int tinta() { return dalleBarre(tono, intensita); }

    /** Prima barra: il colore, sull'arcobaleno. Seconda: da pieno a quasi bianco. */
    static int dalleBarre(int tono, int intensita) {
        float gradi = tono * 3.6f % 360, pieno = 0.82f * (100 - intensita) / 100f + 0.04f;
        int c = hsv(gradi, pieno, 1);
        float luce = Tinta.luce(c);   // il blu e il viola puri sul nero non si leggono
        return luce >= 0.38f ? c : Tinta.mescola(c, 0xFFFFFFFF, (0.38f - luce) / (1 - luce));
    }

    /** La posizione sulla prima barra del colore dato (per il contagocce). */
    static int tonoDi(int c) {
        float r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
        if (d == 0) return TONO_DI_PARTENZA;
        float gradi = max == r ? 60 * ((g - b) / d) : max == g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4);
        return Math.round((gradi + 360) % 360 / 3.6f);
    }

    static int hsv(float tono, float pieno, float valore) {
        return 0xFF000000 | (canale(5, tono, pieno, valore) << 16) | (canale(3, tono, pieno, valore) << 8)
                | canale(1, tono, pieno, valore);
    }

    private static int canale(int n, float tono, float pieno, float valore) {
        float k = (n + tono / 60f) % 6;
        return Math.round(255 * valore * (1 - pieno * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
    }
}
