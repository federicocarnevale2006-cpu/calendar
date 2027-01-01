package app.trofeo.icone;

import java.util.Arrays;

/**
 * Le icone «colorate», come su iPhone: il riquadro prende il colore scelto e il logo diventa bianco. Vale per
 * qualunque icona, senza elenchi di app: se c'e' un fondo (di qualsiasi colore) sparisce e quello che ci sta sopra
 * diventa bianco; se e' una foto o un disegno pieno di dettagli (un gioco), prende lo stesso colore con tutte le sue
 * ombre e luci, e i contorni rinforzati per non impastarsi.
 * Senza Android, cosi' si prova in automatico. Pixel in formato ARGB.
 */
final class Colorate {
    private Colorate() {}

    /**
     * «intera» e' l'icona completa e quadrata; «disegno» il suo primo piano se l'app lo tiene separato, o null.
     * Il risultato va posato sul riquadro di colore Tinta.fondoColorato(tinta).
     */
    static int[] disegna(int[] intera, int[] disegno, int lato, int tinta) {
        if (Tinta.copertura(intera) < 0.72f) return sagoma(intera, lato, tinta);
        if (piena(intera, lato)) return monocroma(intera, lato, tinta);
        int[] fondo = Tinta.fondo(intera, lato);
        if (fondo == null) {
            int[] piatto = dueColori(intera, lato);
            if (piatto != null) return simbolo(intera, piatto, lato, tinta);
            fondo = dominante(intera, lato);
        }
        if (fondo == null) fondo = sfumato(intera, lato);
        if (fondo != null && !foto(intera, fondo, lato)) return simbolo(intera, fondo, lato, tinta);
        int[] piatto = dueColori(intera, lato);                   // un logo a tinte piatte non e' mai una foto
        if (piatto != null) return simbolo(intera, piatto, lato, tinta);
        if (fondo == null && disegno != null) {
            float quanto = Tinta.copertura(disegno);
            if (quanto > 0.03f && quanto < 0.45f) return pieno(disegno);
        }
        return monocroma(intera, lato, tinta);
    }

    /** Il disegno e' gia' una sagoma: bianca. Se invece e' un bollo col suo fondo, il fondo sparisce. */
    private static int[] sagoma(int[] intera, int lato, int tinta) {
        int[] colore = piuFrequente(intera, 0, 1, 0.55f);
        if (colore != null) {
            int[] fondo = new int[intera.length];
            Arrays.fill(fondo, colore[0]);
            int diversi = 0, pieni = 0;
            for (int p : intera)
                if ((p >>> 24) > 200) {
                    pieni++;
                    if (Tinta.distanza(p, colore[0]) > 0.2f) diversi++;
                }
            if (diversi > pieni * 0.05f) return simbolo(intera, fondo, lato, tinta);
        }
        return pieno(intera);
    }

    /** Tutto quello che c'e', in bianco. */
    private static int[] pieno(int[] px) {
        int[] esito = new int[px.length];
        for (int i = 0; i < px.length; i++) esito[i] = (px[i] & 0xFF000000) | 0xFFFFFF;
        return esito;
    }

    /**
     * L'icona fatta quasi solo di due tinte (logo e fondo), anche col logo che arriva fino ai lati: il fondo e'
     * quella delle due che sta di piu' lungo il bordo. Null se i colori sono di piu'.
     */
    private static int[] dueColori(int[] px, int lato) {
        int[] primo = piuFrequente(px, 0, 1, 0.3f);
        if (primo == null) return null;
        int[] resto = new int[px.length];
        int n = 0;
        for (int p : px)
            if (Tinta.distanza(p, primo[0]) >= 0.14f) resto[n++] = p;
        int[] secondo = n == 0 ? null : piuFrequente(Arrays.copyOf(resto, n), 0, 1, 0.5f);
        if (secondo == null) return null;
        int coperti = 0;
        for (int p : px)
            if (Tinta.distanza(p, primo[0]) < 0.14f || Tinta.distanza(p, secondo[0]) < 0.14f) coperti++;
        if (coperti < px.length * 0.78f) return null;
        int bordoPrimo = 0, bordoSecondo = 0, d = lato / 20;
        for (int i = d; i < lato - d; i++)
            for (int k : new int[]{d * lato + i, (lato - 1 - d) * lato + i, i * lato + d, i * lato + lato - 1 - d}) {
                if (Tinta.distanza(px[k], primo[0]) < 0.14f) bordoPrimo++;
                else if (Tinta.distanza(px[k], secondo[0]) < 0.14f) bordoSecondo++;
            }
        int[] fondo = new int[px.length];
        Arrays.fill(fondo, bordoPrimo >= bordoSecondo ? primo[0] : secondo[0]);
        return fondo;
    }

    /** Il colore che occupa almeno «minimo» dei punti presi ogni «passo», o null. */
    private static int[] piuFrequente(int[] punti, int da, int passo, float minimo) {
        int quanti = 0;
        int[] pieni = new int[punti.length];
        for (int i = da; i < punti.length; i += passo)
            if ((punti[i] >>> 24) > 200) pieni[quanti++] = punti[i];
        if (quanti == 0) return null;
        int salto = Math.max(1, quanti / 200), migliore = 0, voti = -1, visti = 0;
        for (int i = 0; i < quanti; i += salto) {
            int v = 0;
            for (int k = 0; k < quanti; k += salto)
                if (Tinta.distanza(pieni[i], pieni[k]) < 0.11f) v++;
            visti++;
            if (v > voti) {
                voti = v;
                migliore = pieni[i];
            }
        }
        return voti >= visti * minimo ? new int[]{migliore} : null;
    }

    /** Il fondo quando il disegno arriva fino ai lati: il colore che domina due cornici vicino al bordo. */
    private static int[] dominante(int[] px, int lato) {
        int[] cornice = new int[lato * 8];
        int n = 0;
        for (int dentro : new int[]{lato / 20, lato / 9})
            for (int i = lato / 8; i < lato - lato / 8; i++) {
                cornice[n++] = px[dentro * lato + i];
                cornice[n++] = px[(lato - 1 - dentro) * lato + i];
                cornice[n++] = px[i * lato + dentro];
                cornice[n++] = px[i * lato + lato - 1 - dentro];
            }
        int[] colore = piuFrequente(Arrays.copyOf(cornice, n), 0, 1, 0.45f);
        if (colore == null) return null;
        int[] fondo = new int[px.length];
        Arrays.fill(fondo, colore[0]);
        return fondo;
    }

    /**
     * Un fondo sfumato in qualunque direzione: il bordo cambia piano piano, e l'interno si ricava dai quattro lati.
     * Null se lungo il bordo ci sono salti (li' c'e' un disegno).
     */
    private static int[] sfumato(int[] px, int lato) {
        int d = Math.max(1, lato / 12), f = lato - 1 - d, salti = 0, tutti = 0;
        for (int i = d + 2; i <= f; i += 2) {
            int[] qui = {d * lato + i, f * lato + i, i * lato + d, i * lato + f};
            int[] prima = {d * lato + i - 2, f * lato + i - 2, (i - 2) * lato + d, (i - 2) * lato + f};
            for (int k = 0; k < 4; k++, tutti++)
                if (Tinta.distanza(px[qui[k]], px[prima[k]]) > 0.07f) salti++;
        }
        if (salti > tutti * 0.03f) return null;
        int[] fondo = new int[px.length];
        for (int y = 0; y < lato; y++)
            for (int x = 0; x < lato; x++) {
                int cx = Math.max(d, Math.min(f, x)), cy = Math.max(d, Math.min(f, y));
                float u = (cx - d) / (float) (f - d), v = (cy - d) / (float) (f - d);
                int colore = 0xFF000000;
                for (int s = 0; s <= 16; s += 8) {
                    float lati = (1 - v) * c(px[d * lato + cx], s) + v * c(px[f * lato + cx], s)
                            + (1 - u) * c(px[cy * lato + d], s) + u * c(px[cy * lato + f], s);
                    float angoli = (1 - u) * (1 - v) * c(px[d * lato + d], s) + u * (1 - v) * c(px[d * lato + f], s)
                            + (1 - u) * v * c(px[f * lato + d], s) + u * v * c(px[f * lato + f], s);
                    colore |= Math.max(0, Math.min(255, Math.round(lati - angoli))) << s;
                }
                fondo[y * lato + x] = colore;
            }
        return fondo;
    }

    private static int c(int colore, int sposta) {
        return (colore >> sposta) & 255;
    }

    /** Una foto o un'illustrazione: tanta superficie diversa dal fondo e con molte luci diverse. */
    private static boolean foto(int[] px, int[] fondo, int lato) {
        int[] fasce = new int[10];
        int sopra = 0, tutti = 0;
        for (int y = lato / 10; y < lato - lato / 10; y++)
            for (int x = lato / 10; x < lato - lato / 10; x++) {
                int i = y * lato + x;
                tutti++;
                if (Tinta.distanza(px[i], fondo[i]) < 0.12f) continue;
                sopra++;
                fasce[Math.min(9, (int) (Tinta.luce(px[i]) * 10))]++;
            }
        int piene = 0;
        for (int f : fasce)
            if (f > sopra * 0.05f) piene++;
        return sopra > tutti * 0.45f && piene >= 6;
    }

    /**
     * Il logo bianco. Quanto e' diverso dal fondo decide quanto e' pieno (le sfumature restano); un nero o un bianco
     * che va «al contrario» del resto del logo (la scritta su una tessera chiara) lascia vedere il colore sotto.
     */
    private static int[] simbolo(int[] px, int[] fondo, int lato, int tinta) {
        float[] stacco = new float[px.length], luci = new float[px.length], l = new float[px.length];
        for (int i = 0; i < px.length; i++) l[i] = Tinta.luce(px[i]);
        float[] intorno = media(l, lato, Math.max(1, lato / 40));
        float chiari = 0, scuri = 0;
        int q = 0;
        for (int i = 0; i < px.length; i++) {
            float d = Tinta.distanza(px[i], fondo[i]);
            if ((px[i] >>> 24) < 200 || d < 0.2f) continue;
            luci[q] = l[i];
            stacco[q++] = d;
            if (Tinta.luce(px[i]) > Tinta.luce(fondo[i])) chiari++;
            else scuri++;
        }
        Arrays.sort(stacco, 0, q);
        Arrays.sort(luci, 0, q);
        float buio = q == 0 ? 0 : luci[q / 25], luminoso = q == 0 ? 1 : luci[q - 1 - q / 25];
        float ampio = Math.max(0.22f, luminoso - buio);        // un logo di una tinta sola resta tutto bianco
        int ombra = Tinta.mescola(Tinta.fondoColorato(tinta), 0xFFFFFFFF, 0.3f);
        float forte = q == 0 ? 0.3f : Math.max(0.2f, stacco[q * 3 / 4]);
        boolean logoChiaro = chiari > scuri, netto = Math.max(chiari, scuri) > q * 0.6f;
        // la tinta principale del logo resta bianca piena: almeno un quarto del disegno arriva al bianco
        float marcato = q == 0 ? 0.5f : luci[logoChiaro ? q * 2 / 3 : q / 3];
        int[] esito = new int[px.length];
        int margine = Math.max(1, lato * 3 / 100);
        for (int y = margine; y < lato - margine; y++)
            for (int x = margine; x < lato - margine; x++) {
                int i = y * lato + x, c = px[i];
                float d = Tinta.distanza(c, fondo[i]);
                float bordo = Math.max(0, Math.min(1, (d - 0.05f) / 0.15f));
                float a = bordo * (0.7f + 0.3f * Math.min(1, d / forte));
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                int alto = Math.max(r, Math.max(g, b)), basso = Math.min(r, Math.min(g, b));
                boolean contrario = logoChiaro
                        ? alto < 70 && Tinta.luce(c) < Tinta.luce(fondo[i])
                        : basso > 205 && Tinta.luce(c) > Tinta.luce(fondo[i]);
                if (netto && contrario) a = 0;
                // le sfumature e i dettagli dentro il logo: la parte piu' marcata e' bianca, le altre prendono un po'
                // del colore; i contorni interni sono rinforzati
                float luce = l[i] + 0.8f * (l[i] - intorno[i]);
                float forza = 1 - (logoChiaro ? marcato - luce : luce - marcato) / ampio;
                int tono = Tinta.mescola(ombra, 0xFFFFFFFF, Math.max(0, Math.min(1, forza)));
                esito[i] = Math.round(a * (c >>> 24)) << 24 | (tono & 0xFFFFFF);
            }
        senzaCornice(esito, lato);
        return esito;
    }

    /** Tanti colori diversi e nessuno che domina: i cinque piu' presenti non arrivano a quattro punti su dieci. */
    private static boolean piena(int[] px, int lato) {
        int[] quanti = new int[512];
        int tutti = 0;
        for (int y = lato / 10; y < lato - lato / 10; y++)
            for (int x = lato / 10; x < lato - lato / 10; x++) {
                int p = px[y * lato + x];
                quanti[((p >> 21) & 7) * 64 + ((p >> 13) & 7) * 8 + ((p >> 5) & 7)]++;
                tutti++;
            }
        Arrays.sort(quanti);
        int primi = 0;
        for (int i = 511; i > 506; i--) primi += quanti[i];
        return primi < tutti * 0.4f;
    }

    /**
     * L'immagine nel colore scelto: ombre scure, mezzi toni del colore, luci chiare. Due colori diversi ma ugualmente
     * luminosi diventerebbero uguali: per questo ogni punto si stacca un po' dai suoi vicini (nitidezza).
     */
    private static int[] monocroma(int[] px, int lato, int tinta) {
        int medio = Tinta.fondoColorato(tinta);
        int ombra = Tinta.mescola(medio, 0xFF000000, 0.72f), chiaro = Tinta.mescola(medio, 0xFFFFFFFF, 0.88f);
        float[] l = new float[px.length];
        for (int i = 0; i < px.length; i++) l[i] = Tinta.luce(px[i]);
        float[] ordinate = l.clone();
        Arrays.sort(ordinate);
        float basso = ordinate[px.length / 50], ampio = Math.max(0.5f, ordinate[px.length - 1 - px.length / 50] - basso);
        float[] intorno = media(l, lato, Math.max(1, lato / 40));
        // col fondo chiaro il fondo prende il colore scelto. Se l'icona e' senza colori (una fotocamera argento) il
        // disegno scuro diventa chiaro; se e' un disegno colorato cambia solo il fondo, e il soggetto tiene le sue
        // ombre (al contrario si slaverebbe)
        float fondo = bordoChiaro(l, lato, basso, ampio);
        boolean neutra = neutra(px);
        boolean[] dietro = fondo > 0 && !neutra ? sfondoChiaro(l, lato, basso, ampio, fondo) : null;
        int[] esito = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            float t = Math.max(0, Math.min(1, (l[i] + 0.8f * (l[i] - intorno[i]) - basso) / ampio));
            if (dietro != null && dietro[i]) t = 0.5f + 0.3f * (t - fondo);
            else if (neutra && fondo > 0) t = 0.5f + 0.5f * Math.max(0, fondo - t) / fondo;
            // mai un bordo bianco: vicino al bordo non si va oltre il colore scelto
            int x = i % lato, y = i / lato;
            float dentro = Math.min(Math.min(x, lato - 1 - x), Math.min(y, lato - 1 - y)) / (float) lato;
            float libero = Math.max(0, Math.min(1, (dentro - 0.06f) / 0.07f));
            if (t > 0.5f) t = 0.5f + (t - 0.5f) * libero;
            int c = t < 0.5f ? Tinta.mescola(ombra, medio, t * 2) : Tinta.mescola(medio, chiaro, t * 2 - 1);
            esito[i] = (px[i] & 0xFF000000) | (c & 0xFFFFFF);
        }
        return esito;
    }

    /** Quanto e' chiaro il fondo, se quasi tutto il giro vicino al bordo e' chiaro; altrimenti 0. */
    private static float bordoChiaro(float[] l, int lato, float basso, float ampio) {
        int d = lato / 16, n = 0, chiari = 0;
        float[] giro = new float[lato * 4];
        for (int i = lato / 5; i < lato - lato / 5; i++)
            for (int k : new int[]{d * lato + i, (lato - 1 - d) * lato + i, i * lato + d, i * lato + lato - 1 - d}) {
                float t = Math.max(0, Math.min(1, (l[k] - basso) / ampio));
                giro[n++] = t;
                if (t > 0.66f) chiari++;
            }
        if (chiari < n * 0.7f) return 0;
        Arrays.sort(giro, 0, n);
        return giro[n / 2];
    }

    /** Quasi senza colori: grigi, bianco, nero. */
    private static boolean neutra(int[] px) {
        long somma = 0;
        for (int p : px) {
            int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
            somma += Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        }
        return somma < 0.14f * 255 * px.length;
    }

    /** Lo sfondo chiaro: si parte dai lati e ci si allarga sui punti chiari, fermandosi ai contorni. */
    private static boolean[] sfondoChiaro(float[] l, int lato, float basso, float ampio, float fondo) {
        float soglia = basso + (fondo - 0.25f) * ampio;
        boolean[] si = new boolean[l.length];
        int[] coda = new int[l.length];
        int a = 0;
        for (int i = 0; i < l.length; i++) {
            int x = i % lato, y = i / lato;
            if ((x == 0 || y == 0 || x == lato - 1 || y == lato - 1) && l[i] > soglia) {
                si[i] = true;
                coda[a++] = i;
            }
        }
        for (int da = 0; da < a; da++) {
            int i = coda[da], x = i % lato, y = i / lato;
            for (int v : new int[]{x > 0 ? i - 1 : i, x < lato - 1 ? i + 1 : i,
                    y > 0 ? i - lato : i, y < lato - 1 ? i + lato : i})
                if (!si[v] && l[v] > soglia && Math.abs(l[v] - l[i]) < 0.12f) {
                    si[v] = true;
                    coda[a++] = v;
                }
        }
        return si;
    }

    /**
     * Toglie le cornici: le macchie che toccano il bordo e stanno quasi tutte nella fascia esterna (un riflesso, un
     * orlo lucido). Un logo che arriva ai lati ha il grosso piu' all'interno, e resta.
     */
    private static void senzaCornice(int[] esito, int lato) {
        int fascia = lato * 15 / 100, vicino = lato * 6 / 100;
        boolean[] visto = new boolean[esito.length];
        int[] coda = new int[esito.length];
        for (int inizio = 0; inizio < esito.length; inizio++) {
            if (visto[inizio] || (esito[inizio] >>> 24) < 40) continue;
            int da = 0, a = 0, fuori = 0;
            boolean tocca = false;
            coda[a++] = inizio;
            visto[inizio] = true;
            while (da < a) {
                int i = coda[da++], x = i % lato, y = i / lato;
                int dentro = Math.min(Math.min(x, lato - 1 - x), Math.min(y, lato - 1 - y));
                if (dentro < fascia) fuori++;
                if (dentro <= vicino) tocca = true;
                for (int v : new int[]{x > 0 ? i - 1 : i, x < lato - 1 ? i + 1 : i,
                        y > 0 ? i - lato : i, y < lato - 1 ? i + lato : i})
                    if (!visto[v] && (esito[v] >>> 24) >= 40) {
                        visto[v] = true;
                        coda[a++] = v;
                    }
            }
            if (tocca && fuori > a * 0.75f)
                for (int k = 0; k < a; k++) esito[coda[k]] = 0;
        }
    }

    /** La media di ogni punto coi vicini entro «raggio»: prima per righe, poi per colonne. */
    private static float[] media(float[] l, int lato, int raggio) {
        float[] righe = new float[l.length], esito = new float[l.length];
        for (int giro = 0; giro < 2; giro++) {
            float[] da = giro == 0 ? l : righe, a = giro == 0 ? righe : esito;
            for (int y = 0; y < lato; y++)
                for (int x = 0; x < lato; x++) {
                    float somma = 0;
                    for (int k = -raggio; k <= raggio; k++) {
                        int u = giro == 0 ? Math.max(0, Math.min(lato - 1, x + k)) : x;
                        int v = giro == 0 ? y : Math.max(0, Math.min(lato - 1, y + k));
                        somma += da[v * lato + u];
                    }
                    a[y * lato + x] = somma / (2 * raggio + 1);
                }
        }
        return esito;
    }
}
