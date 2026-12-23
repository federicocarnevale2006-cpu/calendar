// Menu: sceglie i piatti variando le fonti di proteine e rispettando quello che non si mangia.
import { RICETTE, Ricetta, Tag, Proteina, CONTORNI } from "./recipes";
import { Giorno, piu } from "./shifts";

export interface Pasto { id: string; w: boolean }                     // w = pensato per il lavoro
export interface Menu { pranzo?: Pasto; cena?: Pasto }
export type Piano = Record<string, Menu>;
export type Quale = "pranzo" | "cena";
const MAX: Record<Proteina, number> = { legumi: 4, pesce: 3, bianca: 3, rossa: 2, uova: 3, latticini: 3 };

export const perId = (id: string) => RICETTE.find((r) => r.id === id);
export const permesse = (esclusi: Tag[]) => RICETTE.filter((r) => !r.tag.some((t) => esclusi.includes(t)));
const hash = (s: string) => { let h = 2166136261; for (let k = 0; k < s.length; k++) h = Math.imul(h ^ s.charCodeAt(k), 16777619); return (h >>> 0) % 100; };

function adatte(q: Quale, g: Giorno, esclusi: Tag[]): { lista: Ricetta[]; w: boolean } {
  const w = q === "pranzo" ? g.pranzoAlLavoro : g.cenaAlLavoro;
  const tutte = permesse(esclusi);
  let lista = w ? tutte.filter((r) => r.lavoro && r.frigo >= 1)
    : g.tipo === "riposo" && q === "pranzo" ? tutte.filter((r) => r.libero)          // giorno libero: piatto piu' ricco
    : tutte.filter((r) => !r.libero);                                                // gli altri: piatti semplici
  if (!lista.length && !w) lista = tutte;
  return { lista, w };
}

function scegli(piano: Piano, day: string, lista: Ricetta[], w: boolean): Ricetta | undefined {
  const vicini: Ricetta[] = [], settimana: Ricetta[] = [];
  for (let n = -6; n <= 6; n++) {
    const m = piano[piu(day, n)];
    for (const p of [m?.pranzo, m?.cena]) { const r = p && perId(p.id); if (r) { settimana.push(r); if (Math.abs(n) <= 2) vicini.push(r); } }
  }
  const voto = (r: Ricetta) => {
    const usi = settimana.filter((x) => x.p === r.p).length;
    return usi * 100 + (usi >= MAX[r.p] ? 1000 : 0) + settimana.filter((x) => x.id === r.id).length * 300 + (vicini.some((x) => x.id === r.id) ? 2000 : 0) + (w && r.libero ? 1500 : 0) + hash(day + r.id);     // per il lavoro prima i piatti semplici
  };
  return lista.slice().sort((a, b) => voto(a) - voto(b))[0];
}

/** Completa il piano per i giorni dati; tiene le scelte ancora valide. Non modifica l'originale. */
export function completa(vecchio: Piano, giorni: string[], turno: (d: string) => Giorno, esclusi: Tag[]): Piano {
  const piano: Piano = {};
  for (const [d, m] of Object.entries(vecchio)) if (d >= piu(giorni[0], -14)) piano[d] = { ...m };
  for (const d of giorni) {
    const g = turno(d), m: Menu = (piano[d] = piano[d] || {});
    for (const q of ["pranzo", "cena"] as Quale[]) {
      const { lista, w } = adatte(q, g, esclusi);
      const c = m[q] && perId(m[q]!.id);
      const valido = c && m[q]!.w === w && !c.tag.some((t) => esclusi.includes(t)) && (!w || (c.lavoro && c.frigo >= 1));
      if (valido) continue;
      const r = scegli(piano, d, lista, w);
      if (r) m[q] = { id: r.id, w }; else delete m[q];
    }
  }
  return piano;
}

/** Un altro piatto al posto di quello proposto. */
export function cambia(piano: Piano, day: string, q: Quale, g: Giorno, esclusi: Tag[]): Piano {
  const { lista, w } = adatte(q, g, esclusi);
  const ora = piano[day]?.[q]?.id, i = lista.findIndex((r) => r.id === ora);
  const r = lista[(i + 1) % lista.length];
  return r ? { ...piano, [day]: { ...piano[day], [q]: { id: r.id, w } } } : piano;
}

export interface Voce { chiave: string; n: string; q: number; u: string; reparto: string }
export function spesa(piano: Piano, giorni: string[], persone: number): Voce[] {
  const m = new Map<string, Voce>();
  for (const d of giorni) for (const p of [piano[d]?.pranzo, piano[d]?.cena]) {
    const r = p && perId(p.id);
    if (r) for (const x of [...r.ing, ...(CONTORNI[r.contorno]?.ing || [])]) {
      if (x.n === "Acqua") continue;
      const chiave = `${x.n}|${x.u || ""}`;
      const v = m.get(chiave) || { chiave, n: x.n, q: 0, u: x.u || "", reparto: x.r };
      v.q += (x.q || 0) * persone; m.set(chiave, v);
    }
  }
  return [...m.values()].sort((a, b) => a.reparto.localeCompare(b.reparto) || a.n.localeCompare(b.n));
}

const UNO: Record<string, string> = { cucchiai: "cucchiaio", cucchiaini: "cucchiaino", spicchi: "spicchio", foglie: "foglia", rametti: "rametto", rotoli: "rotolo", bustine: "bustina", ciuffi: "ciuffo" };

export function quantita(q: number | undefined, u: string | undefined): string {
  if (!q) return "";
  const n = u === "g" || u === "ml" ? Math.round(q) : Math.ceil(q * 2) / 2;
  const unita = u && n <= 1 ? UNO[u] || u : u;
  return `${String(n).replace(".", ",")}${unita ? " " + unita : ""}`;
}
