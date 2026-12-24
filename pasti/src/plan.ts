// Menu: sceglie i piatti variando le fonti di proteine e rispettando quello che non si mangia.
import { RICETTE, Ricetta, Tag, Proteina, CONTORNI } from "./recipes";
import { Giorno, piu } from "./shifts";

export type Dove = "frigo" | "freezer";
export interface Pasto { id: string; w: boolean; da?: string; pronto?: { il: string; dove: Dove } }        // w = pensato per il lavoro; da = "giorno pasto" in cui e' stato cucinato
export interface Menu { pranzo?: Pasto; cena?: Pasto }
export type Piano = Record<string, Menu>;
export type Quale = "pranzo" | "cena";
const MAX: Record<Proteina, number> = { legumi: 4, pesce: 3, bianca: 3, rossa: 2, uova: 3, latticini: 3 };

export const perId = (id: string) => RICETTE.find((r) => r.id === id);
export const permesse = (esclusi: Tag[], mai: string[] = []) => RICETTE.filter((r) => !mai.includes(r.id) && !r.tag.some((t) => esclusi.includes(t)));
const hash = (s: string) => { let h = 2166136261; for (let k = 0; k < s.length; k++) h = Math.imul(h ^ s.charCodeAt(k), 16777619); return (h >>> 0) % 100; };

function adatte(q: Quale, g: Giorno, esclusi: Tag[], mai: string[]): { lista: Ricetta[]; w: boolean } {
  const w = q === "pranzo" ? g.pranzoAlLavoro : g.cenaAlLavoro;
  const tutte = permesse(esclusi, mai);
  let lista = w ? tutte.filter((r) => r.lavoro && r.frigo >= 1)
    : g.tipo === "riposo" && q === "pranzo" ? tutte.filter((r) => r.libero)          // giorno libero: piatto piu' ricco
    : tutte.filter((r) => !r.libero);                                                // gli altri: piatti semplici
  if (!lista.length && !w) lista = tutte;
  return { lista, w };
}

function scegli(piano: Piano, day: string, lista: Ricetta[], w: boolean, preferiti: string[]): Ricetta | undefined {
  const vicini: Ricetta[] = [], settimana: Ricetta[] = [];
  for (let n = -6; n <= 6; n++) {
    const m = piano[piu(day, n)];
    for (const p of [m?.pranzo, m?.cena]) { const r = p && perId(p.id); if (r) { settimana.push(r); if (Math.abs(n) <= 2) vicini.push(r); } }
  }
  const voto = (r: Ricetta) => {
    const usi = settimana.filter((x) => x.p === r.p).length;
    return usi * 100 + (usi >= MAX[r.p] ? 1000 : 0) + settimana.filter((x) => x.id === r.id).length * 300 + (vicini.some((x) => x.id === r.id) ? 2000 : 0) + (w && r.libero ? 1500 : 0) - (preferiti.includes(r.id) ? 150 : 0) + hash(day + r.id);     // per il lavoro prima i piatti semplici
  };
  return lista.slice().sort((a, b) => voto(a) - voto(b))[0];
}

/** Completa il piano per i giorni dati; tiene le scelte ancora valide. Non modifica l'originale. */
export function completa(vecchio: Piano, giorni: string[], turno: (d: string) => Giorno, esclusi: Tag[], preferiti: string[] = [], mai: string[] = []): Piano {
  const piano: Piano = {};
  for (const [d, m] of Object.entries(vecchio)) if (d >= piu(giorni[0], -14)) piano[d] = { ...m };
  for (const d of giorni) {
    const g = turno(d), m: Menu = (piano[d] = piano[d] || {});
    for (const q of ["pranzo", "cena"] as Quale[]) {
      const { lista, w } = adatte(q, g, esclusi, mai);
      const c = m[q] && perId(m[q]!.id);
      // «mai piu'» vale dal giorno dopo: quello di oggi puo' essere gia' cucinato
      const valido = c && (d === giorni[0] || !!m[q]!.pronto || !mai.includes(c.id)) && m[q]!.w === w && !c.tag.some((t) => esclusi.includes(t)) && (!w || (c.lavoro && c.frigo >= 1));
      if (valido) continue;
      const r = scegli(piano, d, lista, w, preferiti);
      if (r) m[q] = { id: r.id, w }; else delete m[q];
    }
  }
  return piano;
}

/**
 * Un altro piatto al posto di quello proposto, restando in equilibrio: nella settimana intorno a quel giorno non si
 * supera il limite di ogni proteina e non si ripete un piatto vicino. Toccando ancora si scorrono tutti quelli adatti.
 */
export function cambia(piano: Piano, day: string, q: Quale, g: Giorno, esclusi: Tag[], mai: string[] = []): Piano {
  const { lista, w } = adatte(q, g, esclusi, mai);
  // cosa c'e' gia' negli altri pasti (quello che si sta cambiando non conta)
  const usi: Partial<Record<Proteina, number>> = {}, vicini = new Set<string>();
  for (let n = -3; n <= 3; n++) for (const x of ["pranzo", "cena"] as Quale[]) {
    const p = n === 0 && x === q ? undefined : piano[piu(day, n)]?.[x], r = p && perId(p.id);
    if (r) { usi[r.p] = (usi[r.p] || 0) + 1; if (Math.abs(n) <= 2) vicini.add(r.id); }
  }
  const ora = piano[day]?.[q]?.id, i = lista.findIndex((r) => r.id === ora);
  const altri = lista.filter((r) => r.id !== ora);
  let buoni = altri.filter((r) => (usi[r.p] || 0) < MAX[r.p] && !vicini.has(r.id));
  if (!buoni.length) {                                        // con tante esclusioni: si prende la proteina usata meno
    const meno = Math.min(...altri.map((r) => usi[r.p] || 0));
    buoni = altri.filter((r) => (usi[r.p] || 0) === meno);
  }
  const r = lista.map((_, k) => lista[(i + 1 + k) % lista.length]).find((x) => buoni.includes(x));
  return r ? { ...piano, [day]: { ...piano[day], [q]: { id: r.id, w } } } : piano;
}

/** Il pasto e' un avanzo solo se quello da cui viene c'e' ancora ed e' lo stesso piatto. */
export function avanzo(piano: Piano, day: string, q: Quale): { day: string; q: Quale } | null {
  const p = piano[day]?.[q];
  if (!p?.da) return null;
  const [d, k] = p.da.split(" ") as [string, Quale];
  return piano[d]?.[k]?.id === p.id ? { day: d, q: k } : null;
}
/** Dove finisce il doppio di questo pasto, se lo si e' gia' cucinato doppio. */
export function doppioDi(piano: Piano, day: string, q: Quale): { day: string; q: Quale } | null {
  for (let n = 0; n <= 3; n++) for (const k of ["pranzo", "cena"] as Quale[]) {
    const d = piu(day, n), a = avanzo(piano, d, k);
    if (a && a.day === day && a.q === q) return { day: d, q: k };
  }
  return null;
}
/** Cucina doppio: mette lo stesso piatto in un pasto vicino, entro i giorni di frigo. null = non si puo'. */
export function doppio(piano: Piano, day: string, q: Quale, giorni: string[], turno: (d: string) => Giorno): { piano: Piano; day: string; q: Quale } | null {
  const p = piano[day]?.[q], r = p && perId(p.id);
  if (!r || r.frigo < 1 || avanzo(piano, day, q) || doppioDi(piano, day, q)) return null;
  const altro: Quale = q === "pranzo" ? "cena" : "pranzo", dom = piu(day, 1);
  const posti: [string, Quale, number][] = [[dom, q, 1], [dom, altro, 1]];
  if (q === "pranzo") posti.push([day, "cena", 0]);
  for (let n = 2; n <= r.frigo; n++) posti.push([piu(day, n), q, n], [piu(day, n), altro, n]);
  for (const [d, k, dist] of posti) {
    if (dist > r.frigo || !giorni.includes(d) || avanzo(piano, d, k) || doppioDi(piano, d, k)) continue;
    const g = turno(d), w = k === "pranzo" ? g.pranzoAlLavoro : g.cenaAlLavoro;
    if (w && !r.lavoro) continue;
    return { piano: { ...piano, [d]: { ...piano[d], [k]: { id: r.id, w, da: `${day} ${q}` } } }, day: d, q: k };
  }
  return null;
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

/**
 * Cucino una volta a settimana: il giorno «il» si cucinano i pasti al lavoro dei 7 giorni DOPO.
 * Pochi piatti diversi (al massimo 3), tutti congelabili: in frigo quelli che si mangiano in tempo, gli altri in freezer.
 */
export function preparaSettimana(vecchio: Piano, il: string, turno: (d: string) => Giorno, esclusi: Tag[], preferiti: string[] = [], mai: string[] = []): Piano {
  const piano: Piano = {};
  for (const [d, m] of Object.entries(vecchio)) {
    piano[d] = { ...m };
    // una preparazione precedente non ancora passata viene sostituita
    for (const q of ["pranzo", "cena"] as Quale[]) if (d > il && piano[d][q]?.pronto) delete piano[d][q];
  }
  const posti: { d: string; q: Quale; n: number }[] = [];
  for (let n = 1; n <= 7; n++) {
    const d = piu(il, n), g = turno(d);
    if (g.pranzoAlLavoro) posti.push({ d, q: "pranzo", n });
    if (g.cenaAlLavoro) posti.push({ d, q: "cena", n });
  }
  let lista = permesse(esclusi, mai).filter((r) => r.lavoro && r.freezer && r.frigo >= 1);
  for (const { d, q } of posti) delete piano[d]?.[q];
  const piatti: Ricetta[] = [];
  const quanti = Math.min(3, Math.ceil(posti.length / 2));
  while (piatti.length < quanti && lista.length) {
    // scegli() varia le proteine guardando il menu intorno: il piatto appena scelto va messo nel piano
    const prova = { ...piano };
    piatti.forEach((r, k) => { const x = posti[k]; prova[x.d] = { ...prova[x.d], [x.q]: { id: r.id, w: true } }; });
    const r = scegli(prova, posti[piatti.length].d, lista, true, preferiti)!;
    piatti.push(r); lista = lista.filter((x) => x.id !== r.id && (x.p !== r.p || lista.every((y) => y.p === r.p)));
  }
  if (piatti.length) posti.forEach(({ d, q, n }, k) => {
    const r = piatti[k % piatti.length];
    piano[d] = { ...piano[d], [q]: { id: r.id, w: true, pronto: { il, dove: n <= r.frigo ? "frigo" : "freezer" } } };
  });
  return piano;
}

export interface Cotto { id: string; pasti: { day: string; q: Quale; dove: Dove }[] }
/** Cosa si cucina il giorno «il» e dove va ogni porzione. */
export function daCucinare(piano: Piano, il: string): Cotto[] {
  const out: Cotto[] = [];
  for (let n = 1; n <= 7; n++) for (const q of ["pranzo", "cena"] as Quale[]) {
    const day = piu(il, n), p = piano[day]?.[q];
    if (p?.pronto?.il !== il) continue;
    let c = out.find((x) => x.id === p.id);
    if (!c) out.push((c = { id: p.id, pasti: [] }));
    c.pasti.push({ day, q, dove: p.pronto.dove });
  }
  return out;
}
