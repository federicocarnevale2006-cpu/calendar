// Scadenze in frigo: cosa c'e' e quando scade. Solo logica: l'elenco resta sul telefono.
import { piu } from "./shifts";

// s: data stimata dall'app (spesa spuntata); v: voce della spesa da cui viene; dal: giorno in cui e' stata spuntata
export interface Scadenza { k: number; nome: string; il: string; s?: boolean; v?: string; dal?: string }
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

/**
 * Quanti giorni dura di solito in frigo una cosa fresca, da quando la compri. Stime prudenti: fa fede la confezione.
 * Quello che non e' qui (dispensa, cipolle, aglio...) non entra nelle scadenze.
 */
export const DURATA: Record<string, number> = {
  "Petto di pollo": 2, "Petto di pollo a fette": 2, "Cosce di pollo": 2, "Fesa di tacchino": 2, "Arista di maiale": 2, "Salsiccia": 2,
  "Manzo per spezzatino": 2, "Manzo per arrosto": 2, "Fettine di vitello": 2,
  "Macinato di tacchino": 1, "Macinato di manzo": 1, "Macinato di maiale": 1,
  "Filetto di pesce senza spine": 1, "Filetti di merluzzo": 1, "Filetto di salmone": 1, "Vongole": 1,
  "Mozzarella": 4, "Ricotta": 3, "Latte": 5, "Yogurt bianco": 14, "Uova": 21, "Tuorli (uova)": 21, "Parmigiano": 30, "Pecorino": 30, "Burro": 30,
  "Formaggio fresco": 5, "Formaggio spalmabile": 10, "Formaggio a fette": 10, "Formaggio che fonde": 10,
  "Prosciutto cotto": 5, "Prosciutto cotto a dadini": 7, "Prosciutto crudo": 10, "Bresaola": 7, "Guanciale": 14, "Salmone affumicato": 7, "Fesa di tacchino affettata": 5,
  "Gnocchi di patate": 10, "Sfoglia per lasagne": 10, "Tagliatelle": 5, "Pasta sfoglia": 14,
  "Insalata": 3, "Finocchi": 7, "Carote": 14, "Limone": 14, "Prezzemolo": 4, "Basilico": 4,
};

/** Spunta (o toglie la spunta) di una voce della spesa: mette in frigo la cosa fresca con la data stimata. */
export function daSpesa(l: Scadenza[], voce: { chiave: string; n: string }, oggi: string, presa: boolean): Scadenza[] {
  const altre = l.filter((x) => !(x.v === voce.chiave && x.dal === oggi && x.s));    // una data corretta a mano resta
  if (!presa) return altre.length === l.length ? l : altre;
  const giorni = DURATA[voce.n];
  if (!giorni || altre.some((x) => x.v === voce.chiave && x.dal === oggi)) return l;
  return [...altre, { k: altre.reduce((m, x) => Math.max(m, x.k), 0) + 1, nome: voce.n, il: piu(oggi, giorni), s: true, v: voce.chiave, dal: oggi }];
}
/** Data corretta a mano: non e' piu' una stima. */
export const conData = (l: Scadenza[], k: number, il: string) =>
  /^\d{4}-\d{2}-\d{2}$/.test(il) && !Number.isNaN(Date.parse(il)) ? l.map((x) => (x.k === k ? { ...x, il, s: false } : x)) : l;
