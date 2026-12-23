// Cosa c'e' nel freezer: porzioni cucinate, quando, e da quanto tempo. Solo logica: l'elenco resta sul telefono.
import { piu } from "./shifts";

export interface Congelato { k: number; id: string; n: number; il: string }
export const PRESTO = 75, TRE_MESI = 90;               // giorni: dopo circa 3 mesi un piatto cotto congelato perde qualita'

export function metti(l: Congelato[], id: string, n: number, il: string): Congelato[] {
  if (!(n >= 1)) return l;
  const gia = l.find((x) => x.id === id && x.il === il);
  if (gia) return l.map((x) => (x === gia ? { ...x, n: Math.min(99, x.n + n) } : x));
  return [...l, { k: l.reduce((m, x) => Math.max(m, x.k), 0) + 1, id, n: Math.min(99, n), il }];
}
/** Una porzione mangiata (le porzioni finite spariscono). */
export const mangia = (l: Congelato[], k: number) => l.map((x) => (x.k === k ? { ...x, n: x.n - 1 } : x)).filter((x) => x.n > 0);
export const togli = (l: Congelato[], k: number) => l.filter((x) => x.k !== k);
export const daGiorni = (il: string, oggi: string) => Math.round((Date.parse(oggi) - Date.parse(il)) / 86400000);
export const porzioni = (l: Congelato[]) => l.reduce((s, x) => s + x.n, 0);
export const avvisoDel = (il: string) => piu(il, PRESTO);
