// Riepilogo dell'anno e domande per l'agenzia. Funzioni pure, provate in tests/.
import { Giorno, Paga, stima, totali } from "./ore";
import { mancanti } from "./conferme";
import { MESI, type Busta } from "./busta";

export interface Mese { mese: string; ord: number; str: number; turni: boolean; netto?: number; vero: boolean; inCorso: boolean }

/** I mesi dell'anno fino a quello in corso che hanno turni o busta. Il netto è quello della busta, altrimenti la stima. */
export function riepilogo(anno: number, oggi: string, giorni: (m: string) => Giorno[], buste: Busta[], paga: Paga): Mese[] {
  const out: Mese[] = [];
  for (let i = 1; i <= 12; i++) {
    const mese = `${anno}-${String(i).padStart(2, "0")}`;
    if (mese > oggi) break;
    const g = giorni(mese), t = totali(g), b = buste.find((x) => x.mese === mese);
    const turni = t.ignoti < g.length / 3 && t.lavorate > 0;       // con troppi giorni mancanti le ore non dicono niente
    if (!turni && !b) continue;
    out.push({
      mese, turni, vero: b?.netto !== undefined, inCorso: mese === oggi,
      ord: turni ? t.ord : 0, str: turni ? Math.round((t.str + t.fest) * 100) / 100 : 0,
      netto: b?.netto ?? (turni && paga.oraria ? stima(g, paga).netto : undefined),
    });
  }
  return out;
}

const n = (x: number) => String(Math.round(x * 100) / 100).replace(".", ",");

export interface Domanda { mese: string; mancano: number; euro: number; messaggio: string }
/** Un messaggio pronto per ogni busta che paga meno straordinari di quelli segnati nell'app. */
export function domande(buste: Busta[], giorni: (m: string) => Giorno[], paga: Paga, nome: string): Domanda[] {
  return buste.slice().sort((a, b) => b.mese.localeCompare(a.mese)).flatMap((b) => {
    const g = giorni(b.mese), c = mancanti(g, b.suppl, paga);
    if (!c || c.ore <= 0) return [];
    const quando = `${MESI[Number(b.mese.slice(5)) - 1]} ${b.mese.slice(0, 4)}`;
    const elenco = g.filter((x) => x.str + x.fest > 0).map((x) => `${Number(x.day.slice(8))}/${Number(x.day.slice(5, 7))}: ${n(x.str + x.fest)} h`).join(", ");
    const messaggio = `Buongiorno,\nnella busta paga di ${quando} vedo ${n(b.suppl!)} ore di straordinario, mentre a me ne risultano ${n(c.nostre)}: ${n(c.ore)} in più.\n`
      + `I miei giorni con straordinario: ${elenco}.\nPotete controllare? Grazie.${nome ? "\n" + nome : ""}`;
    return [{ mese: b.mese, mancano: c.ore, euro: c.euro, messaggio }];
  });
}

/** Le buste che non si possono confrontare, con il motivo: meglio dirlo che far credere che torni tutto. */
export function nonControllate(buste: Busta[], giorni: (m: string) => Giorno[], paga: Paga): { mese: string; perche: string }[] {
  return buste.slice().sort((a, b) => b.mese.localeCompare(a.mese)).flatMap((b) =>
    mancanti(giorni(b.mese), b.suppl, paga) ? [] : [{ mese: b.mese, perche: b.suppl === undefined ? "in busta non leggo straordinari" : "mancano i turni" }]);
}
