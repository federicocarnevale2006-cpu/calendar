package app.trofeo.scorciatoie;

/** Cerca un'immagine piccola dentro una grande (toni di grigio). Nessuna parte di Android: si prova sul computer. */
final class Cerca {
    private Cerca() { }

    /** {x, y} del centro, oppure null se niente somiglia abbastanza. «soglia» è la differenza media ammessa (0-255). */
    static int[] trova(int[] grande, int gl, int ga, int[] piccola, int pl, int pa, int soglia) {
        if (pl < 2 || pa < 2 || pl > gl || pa > ga) return null;
        long migliore = (long) soglia * pl * pa + 1;
        int[] dove = null;
        for (int y = 0; y <= ga - pa; y++)
            for (int x = 0; x <= gl - pl; x++) {
                long diversi = 0;
                for (int j = 0; j < pa && diversi < migliore; j++)
                    for (int i = 0, g = (y + j) * gl + x, p = j * pl; i < pl; i++) diversi += Math.abs(grande[g + i] - piccola[p + i]);
                if (diversi < migliore) { migliore = diversi; dove = new int[]{x + pl / 2, y + pa / 2}; }
            }
        return dove;
    }

    /** I numeri di un elenco («3, 5; 8» o uno per riga). */
    static double[] numeri(String elenco) {
        java.util.List<Double> r = new java.util.ArrayList<>();
        for (String v : elenco.split("[,;\\s]+")) {
            try { double d = Double.parseDouble(v.trim()); if (!Double.isNaN(d) && !Double.isInfinite(d) && r.size() < 40) r.add(d); }
            catch (NumberFormatException ignorato) { }
        }
        return r.stream().mapToDouble(Double::doubleValue).toArray();
    }
}
