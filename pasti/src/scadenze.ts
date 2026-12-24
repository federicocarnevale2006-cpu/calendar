// Scadenze in frigo: cosa c'e' e quando scade. Solo logica: l'elenco resta sul telefono.
import { piu } from "./shifts";

export interface Scadenza { k: number; nome: string; il: string }
export const PRESTO_GIORNI = 2;

export function aggiungi(l: Scadenza[], nome: string, il: string): Scadenza[] {
  const n = nome.replace(/[\u0000-\u001f\u007f]+/g, " ").replace(/\s+/g, " ").trim().slice(0, 40);
  if (!n || !/^\d{4}-\d{2}-\d{2}$/.test(il) || Number.isNaN(Date.parse(il))) return l;
  return [...l, { k: l.reduce((m, x) => Math.max(m, x.k), 0) + 1, nome: n, il }];
}
export const giorniA = (il: string, oggi: string) => Math.round((Date.parse(il) - Date.parse(oggi)) / 86400000);
export const inOrdine = (l: Scadenza[]) => [...l].sort((a, b) => a.il.localeCompare(b.il) || a.nome.localeCompare(b.nome));
export const urgenti = (l: Scadenza[], oggi: string) => inOrdine(l).filter((x) => giorniA(x.il, oggi) <= PRESTO_GIORNI);
export function quando(il: string, oggi: string): string {
  const g = giorniA(il, oggi);
  if (g < 0) return g === -1 ? "Scaduto ieri" : `Scaduto da ${-g} giorni`;
  return g === 0 ? "Scade oggi" : g === 1 ? "Scade domani" : `Scade tra ${g} giorni`;
}
/** Il giorno in cui avvisare: quello prima della scadenza. */
export const avvisaIl = (il: string) => piu(il, -1);

/** Gli ingredienti delle ricette che corrispondono a quello che sta per scadere («Mozzarella di bufala» -> «Mozzarella»). */
export function corrispondenti(l: Scadenza[], ingredienti: string[]): string[] {
  const parole = (s: string) => ` ${s.toLowerCase().replace(/[^a-zà-ù]+/g, " ").trim()} `;
  return ingredienti.filter((i) => l.some((x) => parole(x.nome).includes(parole(i)) || (x.nome.trim().length > 3 && parole(i).startsWith(parole(x.nome)))));
}
