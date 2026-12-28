package app.trofeo.icone;

/** Sfocatura di un'immagine (media di un quadrato, fatta per righe e poi per colonne). Senza Android. */
final class Sfocatura {
    private Sfocatura() {}

    static void sfoca(int[] px, int larghezza, int altezza, int raggio) {
        if (raggio < 1) return;
        int[] appoggio = new int[px.length];
        for (int giro = 0; giro < 2; giro++) {
            passa(px, appoggio, larghezza, altezza, raggio, 1, larghezza);
            passa(appoggio, px, altezza, larghezza, raggio, larghezza, 1);
        }
    }

    private static void passa(int[] da, int[] a, int lungo, int righe, int raggio, int passo, int salto) {
        int quanti = 2 * raggio + 1;
        for (int riga = 0; riga < righe; riga++) {
            int inizio = riga * salto, r = 0, g = 0, b = 0;
            for (int i = -raggio; i <= raggio; i++) {
                int c = da[inizio + Math.max(0, Math.min(lungo - 1, i)) * passo];
                r += (c >> 16) & 255;
                g += (c >> 8) & 255;
                b += c & 255;
            }
            for (int i = 0; i < lungo; i++) {
                a[inizio + i * passo] = 0xFF000000 | (r / quanti << 16) | (g / quanti << 8) | (b / quanti);
                int entra = da[inizio + Math.min(lungo - 1, i + raggio + 1) * passo];
                int esce = da[inizio + Math.max(0, i - raggio) * passo];
                r += ((entra >> 16) & 255) - ((esce >> 16) & 255);
                g += ((entra >> 8) & 255) - ((esce >> 8) & 255);
                b += (entra & 255) - (esce & 255);
            }
        }
    }
}
