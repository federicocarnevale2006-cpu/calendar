// Lista della spesa: confezioni da negozio, spunte che scadono, testo da condividere.
import { quantita, Voce } from "./plan";

export interface Spunta { q: number; fino: string }
export interface Aggiunta { id: number; n: string; preso: boolean }
export const CASA_INIZIALE = ["Olio extravergine", "Sale", "Pepe", "Aceto", "Curry"];

/** Una spunta vale finche' non serve piu' roba di quella presa e il periodo per cui si e' fatta la spesa non e' finito. */
export const presa = (s: Spunta | undefined, q: number, oggi: string) => !!s && oggi <= s.fino && q <= s.q + 0.001;

// nome -> [quanto contiene, singolare, plurale]
const PACCO: [string[], number, string, string][] = [
  [["Passata di pomodoro"], 700, "bottiglia da 700 g", "bottiglie da 700 g"],
  [["Uova", "Tuorli (uova)"], 6, "confezione da 6", "confezioni da 6"],
  [["Latte"], 1000, "bottiglia da 1 litro", "bottiglie da 1 litro"],
  [["Brodo"], 1000, "litro di brodo", "litri di brodo"],
  [["Pasta", "Pasta corta", "Spaghetti", "Bucatini", "Trofie"], 500, "pacco da 500 g", "pacchi da 500 g"],
  [["Tagliatelle", "Sfoglia per lasagne"], 250, "confezione da 250 g", "confezioni da 250 g"],
  [["Riso", "Riso basmati", "Riso carnaroli"], 1000, "pacco da 1 kg", "pacchi da 1 kg"],
  [["Farina"], 1000, "pacco da 1 kg", "pacchi da 1 kg"],
  [["Farro", "Orzo perlato", "Cous cous", "Lenticchie rosse", "Lenticchie secche"], 500, "pacco da 500 g", "pacchi da 500 g"],
  [["Pangrattato"], 400, "pacco da 400 g", "pacchi da 400 g"],
  [["Gnocchi di patate"], 500, "confezione da 500 g", "confezioni da 500 g"],
  [["Burro"], 250, "panetto da 250 g", "panetti da 250 g"],
  [["Ricotta"], 250, "confezione da 250 g", "confezioni da 250 g"],
  [["Yogurt bianco"], 125, "vasetto", "vasetti"],
  [["Mozzarella"], 125, "mozzarella da 125 g", "mozzarelle da 125 g"],
  [["Tonno sott'olio sgocciolato"], 52, "scatoletta", "scatolette"],
  [["Ceci in barattolo", "Fagioli borlotti in barattolo", "Fagioli cannellini in barattolo"], 240, "barattolo da 400 g", "barattoli da 400 g"],
  [["Insalata"], 150, "busta", "buste"],
  [["Finocchi"], 250, "finocchio", "finocchi"],
  [["Carote"], 100, "carota", "carote"],
  [["Pasta sfoglia"], 1, "rotolo", "rotoli"],
  [["Lievito di birra secco"], 7, "bustina", "bustine"],
  [["Piadina"], 3, "confezione da 3", "confezioni da 3"],
  [["Limone"], 1, "limone", "limoni"],
];

/** Cosa mettere nel carrello («2 bottiglie da 700 g») e, sotto, quanto serve davvero. */
export function negozio(v: Voce): { compra: string; serve: string } {
  const serve = quantita(v.q, v.u);
  const p = PACCO.find(([nomi]) => nomi.includes(v.n));
  if (!p || !v.q) return { compra: serve, serve: "" };
  const n = Math.max(1, Math.ceil(v.q / p[1] - 0.001));
  return { compra: `${n} ${n === 1 ? p[2] : p[3]}`, serve: "servono " + serve };
}

export function testoLista(voci: Voce[], aggiunte: Aggiunta[]): string {
  const righe = ["Spesa"];
  for (const rep of new Set(voci.map((v) => v.reparto))) {
    righe.push("", rep);
    for (const v of voci.filter((x) => x.reparto === rep)) { const c = negozio(v).compra; righe.push(`- ${v.n}${c ? ": " + c : ""}`); }
  }
  const altro = aggiunte.filter((a) => !a.preso);
  if (altro.length) righe.push("", "Altro", ...altro.map((a) => "- " + a.n));
  return righe.join("\n");
}
