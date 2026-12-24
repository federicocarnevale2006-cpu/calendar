// Promemoria la sera prima di un pasto al lavoro. Calcolati qui, mostrati dal telefono: non passa niente da internet.
import { avanzo, perId, Piano, Quale } from "./plan";
import { piu } from "./shifts";
import { avvisoDel, PRESTO } from "./freezer";
import { avvisaIl } from "./scadenze";

const alle = (d: string, ora: number) => new Date(`${d}T${String(ora).padStart(2, "0")}:00:00`).getTime();

/** «prima» giorni prima di un giorno di cucina: comprare gli ingredienti (0 = spento). */
export function promemoria(piano: Piano, giorni: string[], ora: number, adesso: number, sera = true, prima = 0, freezer: { nome: string; il: string }[] = [], scadono: { nome: string; il: string }[] = []): string {
  const righe: string[] = [];
  const cucine = new Set(Object.values(piano).flatMap((m) => [m.pranzo?.pronto?.il, m.cena?.pronto?.il]));
  if (prima > 0) for (const il of [...cucine].sort()) {
    const quando = il ? alle(piu(il, -prima), ora) : 0;
    if (quando > adesso) righe.push(`${quando}\tFra ${prima} giorni cucini: compra gli ingredienti per la settimana. La lista è in Settimana → Cucino una volta.`);
  }
  if (sera) for (const d of giorni) {
    const quando = alle(d, ora), dom = piu(d, 1);
    if (!(quando > adesso)) continue;
    const prepara: string[] = [], porta: string[] = [], scongela: string[] = [];
    for (const q of ["pranzo", "cena"] as Quale[]) {
      const p = piano[dom]?.[q], r = p && perId(p.id);
      if (p?.w && r) (p.pronto?.dove === "freezer" ? scongela : p.pronto || avanzo(piano, dom, q) ? porta : prepara).push(r.nome);
    }
    const parti = [scongela.length ? "sposta dal freezer al frigo " + scongela.join(" e ") : "", prepara.length ? "prepara " + prepara.join(" e ") : "", porta.length ? "porta " + porta.join(" e ") + " (già pronto)" : ""].filter(Boolean);
    if (parti.length) righe.push(`${quando}\tDomani mangi al lavoro: ${parti.join(", ")}`.slice(0, 180) + ". Prendi le posate.");
  }
  // nel freezer da troppo: un avviso per giorno (il telefono tiene solo quelli dei prossimi 15 giorni)
  const vecchi = new Map<number, string[]>();
  for (const x of freezer) {
    const quando = alle(avvisoDel(x.il), ora);
    if (quando > adesso && quando - adesso < 15 * 86400000) vecchi.set(quando, [...(vecchi.get(quando) || []), x.nome]);
  }
  for (const [quando, nomi] of [...vecchi].sort((a, b) => a[0] - b[0])) righe.push(`${quando}\t${("Nel freezer da " + PRESTO + " giorni: " + nomi.join(", ")).slice(0, 170)}. Da mangiare presto.`);
  // scadenze in frigo: il giorno prima, un avviso per giorno
  const domani = new Map<number, string[]>();
  for (const x of scadono) {
    const quando = alle(avvisaIl(x.il), ora);
    if (quando > adesso) domani.set(quando, [...(domani.get(quando) || []), x.nome]);
  }
  for (const [quando, nomi] of domani) righe.push(`${quando}\t${("Domani scade: " + nomi.join(", ")).slice(0, 180)}. Usalo stasera.`);
  // il telefono ne tiene 14: prima i piu' vicini
  return righe.sort((a, b) => parseInt(a) - parseInt(b)).slice(0, 14).join("\n");
}
