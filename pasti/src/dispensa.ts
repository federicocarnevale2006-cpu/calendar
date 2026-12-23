// «Cucina con quello che ho»: dagli ingredienti scelti alle ricette che si possono fare. Solo logica.
import type { Ricetta } from "./recipes";

const UGUALI: Record<string, string> = {
  "Pasta corta": "Pasta", "Spaghetti": "Pasta", "Bucatini": "Pasta", "Riso basmati": "Riso", "Riso carnaroli": "Riso",
  "Petto di pollo a fette": "Petto di pollo", "Tuorli (uova)": "Uova", "Prosciutto cotto a dadini": "Prosciutto cotto",
  "Lenticchie rosse": "Lenticchie", "Lenticchie secche": "Lenticchie", "Fagioli borlotti in barattolo": "Fagioli in barattolo", "Fagioli cannellini in barattolo": "Fagioli in barattolo",
};
export const nomeBase = (n: string) => UGUALI[n] || n;
const SEMPRE = ["Sale", "Pepe", "Olio extravergine", "Aceto", "Acqua"];
const servono = (r: Ricetta) => [...new Set(r.ing.map((x) => nomeBase(x.n)))].filter((n) => !SEMPRE.includes(n));

/** Gli ingredienti da poter scegliere, divisi per reparto, dal piu' usato. */
export function scelte(ricette: Ricetta[]): [string, string[]][] {
  const conto = new Map<string, { r: string; n: number }>();
  for (const r of ricette) for (const x of r.ing) {
    const n = nomeBase(x.n);
    if (SEMPRE.includes(n)) continue;
    const c = conto.get(n) || { r: x.r, n: 0 };
    conto.set(n, { r: c.r, n: c.n + 1 });
  }
  const l = [...conto].sort((a, b) => b[1].n - a[1].n || a[0].localeCompare(b[0]));
  return [...new Set(l.map((x) => x[1].r))].map((rep) => [rep, l.filter((x) => x[1].r === rep).map((x) => x[0])]);
}

/** Ricette con almeno un ingrediente scelto e al massimo «troppi» mancanti; prima quelle complete. */
export function cosaCucino(ricette: Ricetta[], ho: string[], casa: string[], troppi = 3): { r: Ricetta; manca: string[] }[] {
  const scelto = new Set(ho.map(nomeBase)), tutto = new Set([...scelto, ...casa.map(nomeBase)]);
  return ricette
    .filter((r) => servono(r).some((n) => scelto.has(n)))
    .map((r) => ({ r, manca: servono(r).filter((n) => !tutto.has(n)), usa: servono(r).filter((n) => scelto.has(n)).length }))
    .filter((x) => x.manca.length <= troppi)
    .sort((a, b) => a.manca.length - b.manca.length || b.usa - a.usa || a.r.min - b.r.min)
    .map(({ r, manca }) => ({ r, manca }));
}
