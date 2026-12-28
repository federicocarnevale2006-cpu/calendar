// Ore, rapportino e stima della paga. Funzioni pure, provate in tests/.
export type Tipo = "lavoro" | "extra" | "riposo" | "ferie" | "permesso" | "sciopero" | "malattia";
export interface Correzione { tipo: Tipo; fasce: string[]; festivo?: boolean; confermato?: boolean }
export interface Regole { oreGiorno: number }
export interface Giorno {
  day: string; tipo: Tipo | "ignoto"; fasce: [number, number][]; festivo: boolean; corretto: boolean; confermato?: boolean;
  ord: number; str: number; fest: number; ass: number; mal: number; ferie: number; permesso: number; maggiorate: number; notte: number;
}

export const RE = /^([01]?\d|2[0-3]):[0-5]\d-([01]?\d|2[0-4]):[0-5]\d$/;
const min = (s: string) => { const [h, m] = s.split(":"); return Number(h) * 60 + Number(m); };
export const hm = (m: number) => `${Math.floor(m / 60) % 24}:${String(m % 60).padStart(2, "0")}`;
export const ymd = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
export const giorniDi = (mese: string) => {
  const [a, m] = mese.split("-").map(Number);
  return Array.from({ length: new Date(a, m, 0).getDate() }, (_, i) => `${mese}-${String(i + 1).padStart(2, "0")}`);
};
export const spostaMese = (mese: string, n: number) => { const [a, m] = mese.split("-").map(Number); return ymd(new Date(a, m - 1 + n, 1, 12)).slice(0, 7); };

/** Domenica di Pasqua (calendario gregoriano). */
function pasqua(a: number): Date {
  const g = a % 19, c = Math.floor(a / 100), r = a % 100, h = (19 * g + c - Math.floor(c / 4) - Math.floor((c - Math.floor((c + 8) / 25) + 1) / 3) + 15) % 30;
  const l = (32 + 2 * (c % 4) + 2 * Math.floor(r / 4) - h - (r % 4)) % 7, m = Math.floor((g + 11 * h + 22 * l) / 451);
  return new Date(a, Math.floor((h + l - 7 * m + 114) / 31) - 1, ((h + l - 7 * m + 114) % 31) + 1, 12);
}
/** Festa nazionale (le domeniche si contano a parte). Il santo del paese si segna a mano sul giorno. */
export function festaNazionale(day: string): boolean {
  const a = Number(day.slice(0, 4)), md = day.slice(5);
  if (["01-01", "01-06", "04-25", "05-01", "06-02", "08-15", "11-01", "12-08", "12-25", "12-26"].includes(md)) return true;
  if (a >= 2026 && md === "10-04") return true;
  const p = pasqua(a); if (day === ymd(p)) return true;
  p.setDate(p.getDate() + 1); return day === ymd(p);
}
/** Ore tra le 22:00 e le 7:00 (notturno del CCNL Telecomunicazioni). */
export const oreNotte = (t: [number, number][]) => Math.round(t.reduce((s, [a, b]) =>
  s + [[0, 420], [1320, 1860]].reduce((x, [i, f]) => x + Math.max(0, Math.min(b, f) - Math.max(a, i)), 0), 0) / 60 * 100) / 100;
export const domenica = (day: string) => new Date(day + "T12:00:00").getDay() === 0;

/** Fasce valide, ordinate; quelle attaccate o sovrapposte diventano una sola. */
export function unisci(fasce: string[]): [number, number][] {
  const v = fasce.filter((x) => RE.test(x)).map((x) => { const [i, f] = x.split("-").map(min); return [i, f <= i ? f + 1440 : f] as [number, number]; })
    .sort((x, y) => x[0] - y[0]);
  const t: [number, number][] = [];
  for (const [a, b] of v) { const l = t[t.length - 1]; if (l && a <= l[1]) l[1] = Math.max(l[1], b); else t.push([a, b]); }
  return t;
}
export const oreDi = (t: [number, number][]) => Math.round(t.reduce((s, [a, b]) => s + b - a, 0) / 60 * 100) / 100;

/** `motivo`: assenza scritta nella mail. `turno` e' quello arrivato dal Calendario (undefined = non ancora arrivato, [] = riposo); la correzione vince sempre. */
export function giorno(day: string, turno: string[] | undefined, corr: Correzione | undefined, regole: Regole, motivo?: string): Giorno {
  const tipo: Giorno["tipo"] = corr ? corr.tipo : motivo ? motivo as Tipo : turno === undefined ? "ignoto" : turno.length ? "lavoro" : "riposo";
  const lavorato = tipo === "lavoro" || tipo === "extra";
  const fasce = lavorato ? unisci(corr ? corr.fasce : turno ?? []) : [];
  const festivo = corr?.festivo ?? (domenica(day) || festaNazionale(day));
  const g: Giorno = { day, tipo, fasce, festivo, corretto: !!corr, confermato: corr?.confermato, ord: 0, str: 0, fest: 0, ass: 0, mal: 0, ferie: 0, permesso: 0, maggiorate: 0, notte: oreNotte(fasce) };
  const h = oreDi(fasce), base = regole.oreGiorno;
  // ore in un giorno che era di riposo: tutte straordinarie
  if (tipo === "extra" && h) { if (festivo) g.fest = h; else g.str = h; }
  else if (tipo === "lavoro" && h) {
    g.ord = Math.min(base, h);
    const piu = Math.round((h - g.ord) * 100) / 100;
    if (festivo) { g.fest = piu; g.maggiorate = g.ord; } else g.str = piu;
    // il permesso e' pagato: conta nelle ordinarie, non nelle assenze
    if (h < base) { g.permesso = Math.round((base - h) * 100) / 100; g.ord = base; }
  } else if (tipo === "ferie") { if (!festivo) g.ferie = g.ass = base; }
  else if (tipo === "permesso") { g.permesso = g.ord = base; }
  else if (tipo === "sciopero") g.ass = base;
  else if (tipo === "malattia") { if (!domenica(day)) g.mal = base; }
  return g;
}

export interface Totali { ord: number; str: number; fest: number; ass: number; mal: number; ferie: number; permesso: number; maggiorate: number; notte: number; lavorate: number; ignoti: number }
export function totali(g: Giorno[]): Totali {
  const t: Totali = { ord: 0, str: 0, fest: 0, ass: 0, mal: 0, ferie: 0, permesso: 0, maggiorate: 0, notte: 0, lavorate: 0, ignoti: 0 };
  for (const x of g) {
    for (const k of ["ord", "str", "fest", "ass", "mal", "ferie", "permesso", "maggiorate", "notte"] as const) t[k] = Math.round((t[k] + x[k]) * 100) / 100;
    if (x.tipo === "ignoto") t.ignoti++;
  }
  t.lavorate = Math.round((t.ord + t.str + t.fest) * 100) / 100;
  return t;
}

export interface Paga { oraria: number; soglia: number; perc1: number; perc2: number; percFest: number; percDomenica: number; percNotte: number; netto: number; fisso: number }
/** Valori di partenza vuoti: la paga oraria arriva dalla busta paga o si scrive nelle Opzioni. */
export const PAGA_INIZIALE: Paga = { oraria: 0, soglia: 30, perc1: 15, perc2: 18, percFest: 50, percDomenica: 50, percNotte: 15, netto: 80, fisso: 0 };

/** Netto di un mese come in busta: contributi 9,34%, Irpef 23% meno la detrazione per i giorni (1.955 € l'anno), più l'indennità L.207 (5,3%).
 *  Vale per redditi bassi (primo scaglione), senza addizionali né conguaglio. */
export function netto(lordo: number, giorni: number): number {
  const imp = lordo * (1 - 0.0934);
  return Math.round((imp - Math.max(0, imp * 0.23 - 1955 * giorni / 365) + imp * 0.053) * 100) / 100;
}

/** Ore di malattia «pagate», come nelle buste di luglio e agosto 2026: i primi 3 giorni di ogni malattia pieni, poi circa il 74,5%
 *  (INPS più integrazione). La malattia è segnata 6 giorni a settimana, la paga ne conta 5. È un'approssimazione. */
export function orePagateMalattia(g: Giorno[]): number {
  let giorno = 0, ore = 0;                                              // giorno = da quanti giorni di calendario dura
  for (const x of g) {
    if (x.tipo === "malattia") { giorno++; ore += x.mal * (giorno <= 3 ? 1 : 0.745); }
    else if (giorno && domenica(x.day)) giorno++;                        // la domenica in mezzo non la interrompe
    else giorno = 0;
  }
  return Math.round(ore * 5 / 6 * 100) / 100;
}

/** Stima: ore per paga oraria con le maggiorazioni. Niente tredicesima. */
export function stima(g: Giorno[], p: Paga, piu = { str: 0, fest: 0 }): { lordo: number; netto: number } {
  const t = totali(g);
  t.str += piu.str; t.fest += piu.fest;                                 // ore ipotetiche di «se faccio ore in più»
  // festa non lavorata (o che cade di domenica): pagata un sesto della settimana
  const feste = g.filter((x) => festaNazionale(x.day) && (domenica(x.day) || !(x.ord + x.str + x.fest))).length;
  const settimana = 5 * (g.length ? Math.max(...g.map((x) => x.ord + x.ferie), 0) : 0);
  const s1 = Math.min(t.str, p.soglia), s2 = Math.max(0, t.str - p.soglia);
  // il 4 novembre (festa soppressa) viene pagato a novembre come una festa
  const quattro = g.length && g[0].day.slice(5, 7) === "11" ? 1 : 0;
  const ore = t.ord + t.ferie + orePagateMalattia(g) + (feste + quattro) * settimana / 6
    + s1 * (1 + p.perc1 / 100) + s2 * (1 + p.perc2 / 100) + t.fest * (1 + p.percFest / 100) + t.maggiorate * p.percDomenica / 100 + t.notte * p.percNotte / 100;
  const lordo = Math.round((ore * p.oraria + (p.oraria ? p.fisso : 0)) * 100) / 100;
  return { lordo, netto: netto(lordo, g.length) };
}

/** Quanto si prende in più facendo `ore` di straordinario oltre quelle del mese. */
export function inPiu(g: Giorno[], p: Paga, ore: number, festivo: boolean): { lordo: number; netto: number } {
  const prima = stima(g, p), dopo = stima(g, p, { str: festivo ? 0 : ore, fest: festivo ? ore : 0 });
  return { lordo: Math.round((dopo.lordo - prima.lordo) * 100) / 100, netto: Math.round((dopo.netto - prima.netto) * 100) / 100 };
}
