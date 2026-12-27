package app.trofeo.scorciatoie;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Esegue le azioni in ordine, con «Se / Altrimenti», «Ripeti» ed «Esci». Senza parti di Android: si prova sul computer. */
final class Flusso {
    private Flusso() { }
    static final int MAX_RIPETIZIONI = 100, MAX_PASSI = 2000;

    interface Condizione { boolean vale(Blocco se); }
    interface Azione { void fai(Blocco b) throws InterruptedException; }

    static void esegui(List<Blocco> fai, Condizione c, Azione a) throws InterruptedException {
        Deque<int[]> cicli = new ArrayDeque<>();   // {dove comincia, quanti giri restano}
        int passi = 0;
        for (int i = 0; i < fai.size(); i++) {
            if (++passi > MAX_PASSI) return;      // mai all'infinito
            Blocco b = fai.get(i);
            switch (b.tipo) {
                case "SE": if (!c.vale(b)) i = fine(fai, i, "SE", "FINE_SE", "ALTRIMENTI"); break;
                case "ALTRIMENTI": i = fine(fai, i, "SE", "FINE_SE", null); break;   // il ramo «sì» è finito
                case "FINE_SE": break;
                case "RIPETI": {
                    int volte = Math.min(MAX_RIPETIZIONI, b.n("volte", 0));
                    if (volte <= 0) i = fine(fai, i, "RIPETI", "FINE_RIPETI", null);
                    else cicli.push(new int[]{i, volte});
                    break;
                }
                case "FINE_RIPETI":
                    if (cicli.isEmpty()) break;
                    if (--cicli.peek()[1] > 0) i = cicli.peek()[0];
                    else cicli.pop();
                    break;
                case "CONTINUA":            // salta alla fine del giro, che decide se ripartire
                    if (!cicli.isEmpty()) i = fine(fai, cicli.peek()[0], "RIPETI", "FINE_RIPETI", null) - 1;
                    break;
                case "INTERROMPI":
                    if (!cicli.isEmpty()) i = fine(fai, cicli.pop()[0], "RIPETI", "FINE_RIPETI", null);
                    break;
                case "ESCI": return;
                default: a.fai(b);
            }
        }
    }

    /** Dove finisce il pezzo aperto in «da», contando quelli annidati. Se manca la chiusura: in fondo. */
    private static int fine(List<Blocco> l, int da, String apre, String chiude, String oppure) {
        int dentro = 0;
        for (int i = da + 1; i < l.size(); i++) {
            String t = l.get(i).tipo;
            if (t.equals(apre)) dentro++;
            else if (t.equals(chiude)) { if (dentro == 0) return i; dentro--; }
            else if (t.equals(oppure) && dentro == 0) return i;
        }
        return l.size();
    }

    /** Di quanto rientrare ogni riga quando si mostra l'elenco. */
    static int[] rientri(List<Blocco> l) {
        int[] r = new int[l.size()];
        int livello = 0;
        for (int i = 0; i < r.length; i++) {
            String t = l.get(i).tipo;
            if (t.equals("FINE_SE") || t.equals("FINE_RIPETI")) livello = Math.max(0, livello - 1);
            r[i] = t.equals("ALTRIMENTI") ? Math.max(0, livello - 1) : livello;
            if (t.equals("SE") || t.equals("RIPETI")) livello++;
        }
        return r;
    }
}
