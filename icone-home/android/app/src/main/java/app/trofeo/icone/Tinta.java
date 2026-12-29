package app.trofeo.icone;

import java.util.Arrays;

/**
 * Il modo di ridisegnare le icone come fa iPhone, senza Android: cosi' si prova in automatico.
 * Si separa il disegno dal fondo; il disegno tiene forma e sfumature; sotto va un riquadro scuro. «Scure» tiene i
 * colori dell'app, «Colorate» passa tutto in grigio e moltiplica per il colore scelto. Pixel in formato ARGB.
 */
final class Tinta {
    private Tinta() {}

    /** Il disegno staccato dal fondo: quanto copre ogni punto, il suo colore vero e il suo tono di grigio. */
    /**
     * Quanto bordo vuoto ha intorno un'icona quadrata (alcuni telefoni la rimpiccioliscono dentro il suo riquadro).
     * Zero se non e' quadrata o se il bordo e' cosi' largo da essere voluto: allora si lascia com'e'.
     */
    static int margine(int[] px, int lato) {
        int sx = lato, su = lato, dx = -1, giu = -1;
        for (int y = 0; y < lato; y++)
            for (int x = 0; x < lato; x++)
                if ((px[y * lato + x] >>> 24) > 128) {
                    sx = Math.min(sx, x);
                    dx = Math.max(dx, x);
                    su = Math.min(su, y);
                    giu = Math.max(giu, y);
                }
        if (dx < 0 || Math.abs((dx - sx) - (giu - su)) > lato * 0.04f) return 0;
        int m = Math.max(0, Math.min(Math.min(sx, su), Math.min(lato - 1 - dx, lato - 1 - giu)));
        if (m > lato * 0.15f) return 0;
        // solo i quadrati, anche stondati: un'icona tonda ingrandita diventerebbe tutta «fondo» e perderebbe il disegno
        int dentro = Math.round((dx - sx) * 0.1f);
        for (int y : new int[]{su + dentro, giu - dentro})
            for (int x : new int[]{sx + dentro, dx - dentro})
                if ((px[y * lato + x] >>> 24) <= 128) return 0;
        return m;
    }

    static final class Strati {
        final int lato;
        final float[] copre, tono;
        final int[] rgb, scuro;   // colore originale, e colore per le icone «scure»

        Strati(int lato) {
            this.lato = lato;
            copre = new float[lato * lato];
            tono = new float[lato * lato];
            rgb = new int[lato * lato];
            scuro = new int[lato * lato];
        }
    }

    /** Luminosita' percepita, da 0 (nero) a 1 (bianco). */
    static float luce(int c) {
        return (0.2126f * ((c >> 16) & 255) + 0.7152f * ((c >> 8) & 255) + 0.0722f * (c & 255)) / 255f;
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

    /** Quanto due colori sono diversi, da 0 a 1. */
    static float distanza(int a, int b) {
        int r = ((a >> 16) & 255) - ((b >> 16) & 255);
        int g = ((a >> 8) & 255) - ((b >> 8) & 255);
        int bl = (a & 255) - (b & 255);
        return (float) Math.sqrt((r * r + g * g + bl * bl) / (3f * 255 * 255));
    }

    private static int massimo(int c) {
        return Math.max((c >> 16) & 255, Math.max((c >> 8) & 255, c & 255));
    }

    private static float pieno(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b))) / 255f;
    }

    /**
     * «intera» e' l'icona completa, quadrata e senza maschera; «disegno» e' il suo strato in primo piano, se l'app
     * lo tiene separato dal fondo (icone moderne), altrimenti null.
     */
    static Strati separa(int[] intera, int[] disegno, int lato) {
        Strati s = new Strati(lato);
        int n = lato * lato;
        int[] fondo = null;            // il colore di fondo sotto ogni punto, se c'e' un fondo
        float quanto = disegno == null ? 0 : copertura(disegno);
        if (quanto > 0.03f && quanto < 0.72f) {
            fondo = new int[n];
            long r = 0, g = 0, b = 0, q = 0;
            for (int i = 0; i < n; i++)
                if ((disegno[i] >>> 24) < 20) {
                    r += (intera[i] >> 16) & 255;
                    g += (intera[i] >> 8) & 255;
                    b += intera[i] & 255;
                    q++;
                }
            int medio = q == 0 ? 0xFF000000 : (int) (0xFF000000L | (r / q) << 16 | (g / q) << 8 | b / q);
            Arrays.fill(fondo, medio);
            for (int i = 0; i < n; i++) {
                s.copre[i] = (disegno[i] >>> 24) / 255f;
                s.rgb[i] = disegno[i] | 0xFF000000;
            }
        } else if (copertura(intera) < 0.72f) {   // gia' una sagoma su trasparente
            for (int i = 0; i < n; i++) {
                s.copre[i] = (intera[i] >>> 24) / 255f;
                s.rgb[i] = intera[i] | 0xFF000000;
            }
        } else if ((fondo = fondo(intera, lato)) != null) {
            int margine = Math.max(1, lato * 4 / 100);
            for (int y = margine; y < lato - margine; y++)
                for (int x = margine; x < lato - margine; x++) {
                    int i = y * lato + x;
                    float a = Math.max(0, Math.min(1, (distanza(intera[i], fondo[i]) - 0.055f) / 0.17f));
                    s.copre[i] = a * ((intera[i] >>> 24) / 255f);
                    // il colore vero anche sui bordi sfumati: si toglie la parte di fondo mescolata
                    s.rgb[i] = smescola(intera[i], fondo[i], Math.max(0.35f, a));
                }
            bordi(s);
        } else {                       // foto o illustrazione piena: resta intera
            for (int i = 0; i < n; i++) {
                s.copre[i] = (intera[i] >>> 24) / 255f;
                s.rgb[i] = intera[i] | 0xFF000000;
            }
        }
        toni(s, fondo);
        return s;
    }

    private static int smescola(int c, int fondo, float a) {
        int esito = 0xFF000000;
        for (int sposta = 0; sposta <= 16; sposta += 8) {
            float v = ((fondo >> sposta) & 255) + (((c >> sposta) & 255) - ((fondo >> sposta) & 255)) / a;
            esito |= Math.max(0, Math.min(255, Math.round(v))) << sposta;
        }
        return esito;
    }

    /** I punti di bordo prendono il colore dell'interno vicino: niente aloni. */
    private static void bordi(Strati s) {
        int l = s.lato;
        int[] prima = s.rgb.clone();
        for (int y = 0; y < l; y++)
            for (int x = 0; x < l; x++) {
                int i = y * l + x;
                if (s.copre[i] <= 0 || s.copre[i] > 0.9f) continue;
                int r = 0, g = 0, b = 0, q = 0;
                for (int dy = -2; dy <= 2; dy++)
                    for (int dx = -2; dx <= 2; dx++) {
                        int u = x + dx, v = y + dy;
                        if (u < 0 || v < 0 || u >= l || v >= l || s.copre[v * l + u] <= 0.9f) continue;
                        int c = prima[v * l + u];
                        r += (c >> 16) & 255;
                        g += (c >> 8) & 255;
                        b += c & 255;
                        q++;
                    }
                if (q > 0) s.rgb[i] = 0xFF000000 | (r / q) << 16 | (g / q) << 8 | b / q;
            }
    }

    /**
     * Il fondo di un'icona tutta d'un pezzo, stimato dai lati alto e basso (anche sfumato dall'alto in basso).
     * Null se il bordo non e' uniforme: allora e' un disegno pieno.
     */
    private static int[] fondo(int[] px, int lato) {
        int dentro = Math.max(1, lato / 10), da = lato / 4, a = lato - lato / 4;
        int sopra = mediana(px, da, a, dentro * lato), sotto = mediana(px, da, a, (lato - 1 - dentro) * lato);
        int vicini = 0, tutti = 0;
        for (int i = da; i < a; i++) {
            int[] punti = {dentro * lato + i, (lato - 1 - dentro) * lato + i, i * lato + dentro, i * lato + lato - 1 - dentro};
            for (int k : punti) {
                float q = (k / lato - dentro) / (float) Math.max(1, lato - 1 - 2 * dentro);
                if (distanza(px[k], mescola(sopra, sotto, q)) < 0.16f) vicini++;
                tutti++;
            }
        }
        if (tutti == 0 || vicini < tutti * 0.75f) return null;
        int[] f = new int[lato * lato];
        for (int y = 0; y < lato; y++)
            Arrays.fill(f, y * lato, (y + 1) * lato,
                    mescola(sopra, sotto, (y - dentro) / (float) Math.max(1, lato - 1 - 2 * dentro)));
        return f;
    }

    private static int mediana(int[] px, int da, int a, int inizio) {
        int n = Math.max(1, a - da);
        int[] r = new int[n], g = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            int c = px[inizio + da + i];
            r[i] = (c >> 16) & 255;
            g[i] = (c >> 8) & 255;
            b[i] = c & 255;
        }
        Arrays.sort(r);
        Arrays.sort(g);
        Arrays.sort(b);
        return 0xFF000000 | (r[n / 2] << 16) | (g[n / 2] << 8) | b[n / 2];
    }

    /** Sceglie i grigi per «colorate» e i colori per «scure». */
    private static void toni(Strati s, int[] fondo) {
        int n = s.copre.length, q = 0;
        float[] luci = new float[n], pieni = new float[n], stacco = new float[n];
        for (int i = 0; i < n; i++) {
            if (s.copre[i] <= 0.6f) continue;
            luci[q] = luce(s.rgb[i]);
            pieni[q] = pieno(s.rgb[i]);
            stacco[q] = fondo == null ? 0 : distanza(s.rgb[i], fondo[i]);
            q++;
        }
        Arrays.sort(luci, 0, q);
        Arrays.sort(pieni, 0, q);
        Arrays.sort(stacco, 0, q);
        float basso = q == 0 ? 0 : luci[q / 50], alto = q == 0 ? 1 : luci[q - 1 - q / 50];
        boolean grigio = q > 0 && pieni[q / 2] < 0.24f;
        boolean fondoChiaro = fondo != null && luce(fondo[n / 2]) > 0.55f;
        boolean fondoColorato = fondo != null && pieno(fondo[n / 2]) > 0.25f;
        boolean inverti = grigio && fondoChiaro;                       // disegno scuro nato su bianco
        boolean prendeFondo = grigio && fondoColorato && alto > 0.75f; // disegno bianco su fondo colorato
        int chiari = 0, neri = 0;
        for (int i = 0; i < n; i++) {
            if (s.copre[i] <= 0.6f) continue;
            if (massimo(s.rgb[i]) >= 96) chiari++;
            else if (massimo(s.rgb[i]) < 48) neri++;
        }
        // un disegno con parti nere e parti chiare (un obiettivo, una foto) non e' un simbolo da rovesciare
        boolean conNeri = chiari > q * 0.35f && neri > q * 0.1f;
        if (conNeri) inverti = false;
        boolean neroResta = !inverti && chiari > q * 0.25f && (!fondoChiaro || conNeri);
        float forte = q == 0 ? 1 : Math.max(0.05f, stacco[q * 9 / 10]);
        for (int i = 0; i < n; i++) {
            float l = luce(s.rgb[i]), t;
            if (fondo == null && q > n / 2) {                          // immagine piena: tutti i suoi toni
                t = Math.max(0, Math.min(1, (l - basso) / Math.max(0.2f, alto - basso)));
            } else if (inverti) {
                t = Math.max(0, Math.min(1, distanza(s.rgb[i], fondo[i]) / forte));
            } else {
                float ampio = alto - basso;
                t = ampio <= 0.02f ? 0.94f
                        : Math.max(0, Math.min(1, 0.52f + 0.48f * (l - basso) / Math.max(ampio, 0.35f)
                        + Math.max(0, 0.35f - ampio)));
            }
            if (neroResta) t *= Math.max(0, Math.min(1, (massimo(s.rgb[i]) - 40) / 48f));
            s.tono[i] = t;
            if (inverti) {
                int v = Math.round(60 + 185 * t);
                s.scuro[i] = 0xFF000000 | v << 16 | v << 8 | v;
            } else if (prendeFondo) {
                // come iPhone: il simbolo bianco diventa del colore del suo fondo
                s.scuro[i] = mescola(0xFF000000, mescola(fondo[i], 0xFFFFFFFF, 0.2f), 0.45f + 0.55f * t);
            } else {
                s.scuro[i] = s.rgb[i];
            }
        }
    }

    /** Il disegno per le icone «scure»: i colori dell'app, da posare sul riquadro scuro. */
    static int[] scura(Strati s) {
        int[] px = new int[s.copre.length];
        for (int i = 0; i < px.length; i++) px[i] = Math.round(255 * s.copre[i]) << 24 | (s.scuro[i] & 0xFFFFFF);
        return px;
    }

    /** Il riquadro delle «colorate»: il colore scelto, scurito quanto basta perche' il bianco sopra si legga. */
    static int fondoColorato(int tinta) {
        float l = luce(tinta);
        return l <= 0.5f ? tinta : mescola(tinta, 0xFF000000, 1 - 0.5f / l);
    }

    /**
     * Il disegno per le icone «colorate», come su iPhone: bianco sul riquadro colorato. Le sfumature restano (un po'
     * del colore del fondo) e le parti nere restano nere.
     */
    static int[] colorata(Strati s, int tinta) {
        int fondo = fondoColorato(tinta), ombra = mescola(fondo, 0xFFFFFFFF, 0.55f);
        int[] px = new int[s.copre.length];
        for (int i = 0; i < px.length; i++) {
            float t = s.tono[i];
            int c = t < 0.5f ? mescola(0xFF000000, ombra, t / 0.5f)
                    : mescola(ombra, 0xFFFFFFFF, (t - 0.52f) / 0.42f);
            px[i] = Math.round(255 * s.copre[i]) << 24 | (c & 0xFFFFFF);
        }
        return px;
    }
}
