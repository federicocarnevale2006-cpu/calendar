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

    /** Gli elementi di «Per ogni voce»: da dove vengono e dove si mettono, uno per giro. */
    interface Elenco { List<String> voci(Blocco b); void metti(Blocco b, String voce); }

    private static final class Giro {
        final int da;
        int restano, fatto;
        List<String> voci;
        Giro(int da, int restano) { this.da = da; this.restano = restano; }
    }

    static void esegui(List<Blocco> fai, Condizione c, Azione a) throws InterruptedException { esegui(fai, c, a, null); }

    static void esegui(List<Blocco> fai, Condizione c, Azione a, Elenco el) throws InterruptedException {
        Deque<Giro> cicli = new ArrayDeque<>();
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
                    if (volte <= 0) i = chiusura(fai, i);
                    else cicli.push(new Giro(i, volte));
                    break;
                }
                case "PER_OGNI": {
                    List<String> voci = el == null ? null : el.voci(b);
                    if (voci == null || voci.isEmpty()) { i = chiusura(fai, i); break; }
                    Giro g = new Giro(i, Math.min(MAX_RIPETIZIONI, voci.size()));
                    g.voci = voci;
                    cicli.push(g);
                    el.metti(b, voci.get(0));
                    break;
                }
                case "FINE_RIPETI": case "FINE_PER": {
                    Giro g = cicli.peek();
                    if (g == null) break;
                    if (--g.restano > 0) {
                        i = g.da;
                        if (g.voci != null) el.metti(fai.get(g.da), g.voci.get(++g.fatto));
                    } else cicli.pop();
                    break;
                }
                case "CONTINUA":            // salta alla fine del giro, che decide se ripartire
                    if (!cicli.isEmpty()) i = chiusura(fai, cicli.peek().da) - 1;
                    break;
                case "INTERROMPI":
                    if (!cicli.isEmpty()) i = chiusura(fai, cicli.pop().da);
                    break;
                case "ETICHETTA": break;
                case "VAI_A": {
                    int dove = etichetta(fai, b.s("nome"));
                    if (dove < 0) break;
                    cicli.removeIf(g -> dove <= g.da || dove > chiusura(fai, g.da));   // i giri che si lasciano si chiudono
                    i = dove;
                    break;
                }
                case "ESCI": return;
                default: a.fai(b);
            }
        }
    }

    private static int etichetta(List<Blocco> l, String nome) {
        for (int i = 0; i < l.size(); i++)
            if (l.get(i).tipo.equals("ETICHETTA") && l.get(i).s("nome").trim().equalsIgnoreCase(nome.trim())) return i;
        return -1;
    }

    private static int chiusura(List<Blocco> l, int da) {
        String apre = l.get(da).tipo;
        return fine(l, da, apre, apre.equals("PER_OGNI") ? "FINE_PER" : "FINE_RIPETI", null);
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
            if (t.equals("FINE_SE") || t.equals("FINE_RIPETI") || t.equals("FINE_PER")) livello = Math.max(0, livello - 1);
            r[i] = t.equals("ALTRIMENTI") ? Math.max(0, livello - 1) : livello;
            if (t.equals("SE") || t.equals("RIPETI") || t.equals("PER_OGNI")) livello++;
        }
        return r;
    }
}
