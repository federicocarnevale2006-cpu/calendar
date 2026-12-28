package app.trofeo.icone;

/** La tinta scelta sulla ruota e i fondi scuri che le stanno bene. «tinta» 0 = icone originali. */
final class Colore {
    final int tinta, fondo, sfondo;

    private Colore(int tinta, int fondo, int sfondo) {
        this.tinta = tinta;
        this.fondo = fondo;
        this.sfondo = sfondo;
    }

    static final int DI_PARTENZA = 0xFFA9BCFF;   // il blu notte delle altre app
    static final Colore ORIGINALI = new Colore(0, 0, 0xFF0B0D1A);

    static Colore da(int tinta) {
        if (tinta == 0) return ORIGINALI;
        int piena = 0xFF000000 | tinta;
        // riquadro quasi nero, appena velato dal colore: e' il simbolo a doversi accendere
        return new Colore(piena, Tinta.mescola(0xFF2B2B2F, piena, 0.05f), Tinta.mescola(0xFF0F0F11, piena, 0.02f));
    }

    /** La tinta del simbolo: anche un colore scuro scelto sulla ruota si accende abbastanza da leggersi. */
    int luminosa() {
        float luce = Tinta.luce(tinta);
        return luce >= 0.62f ? tinta : Tinta.mescola(tinta, 0xFFFFFFFF, (0.62f - luce) / (1 - luce));
    }

    /**
     * Colore di un punto della ruota: x e y dal centro, in raggi (da -1 a 1). L'angolo da' il colore, la distanza
     * quanto e' acceso. I colori troppo scuri si schiariscono, altrimenti sul fondo scuro non si vedrebbero.
     */
    static int dallaRuota(float x, float y) {
        float tono = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
        float pieno = (float) Math.min(1, Math.hypot(x, y));
        int c = hsv(tono, pieno, 1);
        float luce = Tinta.luce(c);
        return luce >= 0.5f ? c : Tinta.mescola(c, 0xFFFFFFFF, (0.5f - luce) / (1 - luce));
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
