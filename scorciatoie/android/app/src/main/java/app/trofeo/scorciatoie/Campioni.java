package app.trofeo.scorciatoie;

/**
 * Porta l'audio a 16.000 campioni al secondo, un solo canale, come lo vuole Whisper, un pezzo alla volta.
 * Ogni campione in uscita è la media di quelli che copre. Nessuna parte di Android: si prova sul computer.
 */
final class Campioni {
    interface Pieno { void pezzo(float[] audio, int quanti) throws Exception; }

    static final int USCITA = 16000;
    private final float[] buf;
    private final Pieno pieno;
    private int n;
    private double posto, somma, peso;

    Campioni(int campioniPerPezzo, Pieno pieno) { this.buf = new float[campioniPerPezzo]; this.pieno = pieno; }

    /** Un campione mono in ingresso, fra -1 e 1, con la sua frequenza. */
    void dai(float v, int hz) throws Exception {
        double resta = (double) USCITA / hz;     // quanti campioni in uscita vale questo
        while (resta > 1e-9) {
            double preso = Math.min(resta, 1 - posto);
            somma += v * preso; peso += preso; posto += preso; resta -= preso;
            if (posto >= 1 - 1e-9) {
                buf[n++] = (float) (somma / peso);
                posto = 0; somma = 0; peso = 0;
                if (n == buf.length) { pieno.pezzo(buf, n); n = 0; }
            }
        }
    }

    void fine() throws Exception {
        if (n > 0) pieno.pezzo(buf, n);
        n = 0;
    }
}
