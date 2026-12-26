// Cerca in una nota un giorno scritto («sabato», «tra tre sabati», «il 15 gennaio»). Solo proposta: decide sempre l'utente.
export interface Data { giorno: string; ora?: string; chiave: string }

const GIORNI = ["domenica", "luned[iì]", "marted[iì]", "mercoled[iì]", "gioved[iì]", "venerd[iì]", "sabato"];
const PLURALI = ["domeniche", "luned[iì]", "marted[iì]", "mercoled[iì]", "gioved[iì]", "venerd[iì]", "sabati"];
const MESI = ["gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"];
const NUMERI = ["un", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove", "dieci", "undici", "dodici"];
const N = `(\\d{1,2}|una|uno|${NUMERI.join("|")})`;
const numero = (s: string) => /^\d/.test(s) ? Number(s) : s === "una" || s === "uno" ? 1 : NUMERI.indexOf(s) + 1;
// confini di parola che contano anche le lettere accentate
const P = "(?<![\\p{L}\\p{N}])", D = "(?![\\p{L}\\p{N}])";
const re = (x: string) => new RegExp(P + "(?:" + x + ")" + D, "u");

export const giornoISO = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
const piu = (d: Date, n: number) => new Date(d.getFullYear(), d.getMonth(), d.getDate() + n, 12);
/** null se il giorno non esiste (31 febbraio). */
function esiste(anno: number, mese: number, g: number) {
  const d = new Date(anno, mese, g, 12);
  return d.getMonth() === mese && d.getDate() === g ? d : null;
}
/** Il primo giorno `g` del mese `mese` da oggi in poi (se l'anno non e' scritto). */
function prossima(oggi: Date, mese: number, g: number, anno?: number) {
  if (anno !== undefined) return esiste(anno, mese, g);
  for (let a = oggi.getFullYear(); a <= oggi.getFullYear() + 4; a++) { const d = esiste(a, mese, g); if (d && d >= oggi) return d; }
  return null;
}

function orario(t: string): { ora: string; testo: string } | null {
  if (re("a mezzogiorno").test(t)) return { ora: "12:00", testo: "a mezzogiorno" };
  const m = t.match(new RegExp(P + "(?:alle(?: ore)?|all'|ore|h) ?(\\d{1,2})(?:[:.,](\\d{2})| e (mezz[ao]|un quarto|tre quarti|\\d{1,2}))?(?: (di sera|di pomeriggio|del pomeriggio|stasera))?" + D + "(?![%€])", "u"));
  if (!m) return null;
  let h = Number(m[1]);
  const q = m[3], min = m[2] ? Number(m[2]) : !q ? 0 : q.startsWith("mezz") ? 30 : q === "un quarto" ? 15 : q === "tre quarti" ? 45 : Number(q);
  if (m[4] && h < 12) h += 12;
  return h < 24 && min < 60 ? { ora: `${String(h).padStart(2, "0")}:${String(min).padStart(2, "0")}`, testo: m[0] } : null;
}

export function trovaData(testo: string, adesso: Date): Data | null {
  const t = testo.toLowerCase().replace(/[’]/g, "'").replace(/\s+/g, " ").slice(0, 5000);
  const oggi = piu(adesso, 0);
  const trovate: { i: number; d: Date; frase: string }[] = [];
  const prova = (espressione: string, calcola: (m: RegExpMatchArray) => Date | null) => {
    for (const m of t.matchAll(new RegExp(P + "(?:" + espressione + ")" + D, "gu"))) {
      const prima = t.slice(0, m.index).trimEnd();
      if (/(?:^| )(ogni|tutti i|tutte le|scors[oaie])$/.test(prima) || /^ (scors[oaie])/.test(t.slice(m.index! + m[0].length))) continue;
      const d = calcola(m);
      if (d) { trovate.push({ i: m.index!, d, frase: m[0] }); return; }
    }
  };
  const fraGiorni = (wd: number) => (wd - oggi.getDay() + 7) % 7 || 7;          // «sabato» detto di sabato = il prossimo
  // tra N sabati / giorni / settimane / mesi
  PLURALI.forEach((g, wd) => prova(`(?:tra|fra) ${N} (?:${g}|${GIORNI[wd]})`, (m) => numero(m[1]) > 0 ? piu(oggi, fraGiorni(wd) + 7 * (numero(m[1]) - 1)) : null));
  prova(`(?:tra|fra) ${N} (giorn[oi]|settiman[ae]|mes[ei])`, (m) => {
    const n = numero(m[1]);
    if (!n) return null;
    if (m[2].startsWith("giorn")) return piu(oggi, n);
    if (m[2].startsWith("settiman")) return piu(oggi, 7 * n);
    const a = oggi.getFullYear(), me = oggi.getMonth() + n;
    return new Date(a, me, Math.min(oggi.getDate(), new Date(a, me + 1, 0).getDate()), 12);
  });
  // 15 gennaio, sabato 9 gennaio 2027
  prova(`(\\d{1,2})[°º]? (${MESI.join("|")})(?: (20\\d\\d))?`, (m) => prossima(oggi, MESI.indexOf(m[2]), Number(m[1]), m[3] ? Number(m[3]) : undefined));
  // 15/1, 15/01/2027 (non «1/2 kg»)
  prova(`(?<=(?:il|l'|entro|del|per|${GIORNI.join("|")}) ?)(\\d{1,2})/(\\d{1,2})(?:/(20\\d\\d|\\d\\d))?`, (m) =>
    prossima(oggi, Number(m[2]) - 1, Number(m[1]), m[3] ? (m[3].length === 2 ? 2000 : 0) + Number(m[3]) : undefined));
  // sabato 9, il 29 ho il dentista, l'11, giorno 29 (non se il numero conta qualcosa: «il 15 per cento», «il 3 kg»)
  const conta = "per ?cento|euro|kg|g|grammi|litri|litro|ml|cm|mm|metri|km|minuti|ore|anni|giorni|mesi|settimane|volte|pezzi|persone|gradi";
  const fine = `(?![.,:/]\\d| ?[%€]| (?:${conta}|${MESI.join("|")})${D})`;
  prova(`(?:(?:${GIORNI.join("|")}|il|entro il|(?:il )?giorno) |(?:entro )?l')(\\d{1,2})[°º]?${fine}`, (m) => {
    const g = Number(m[1]);
    for (let k = 0; k < 4; k++) { const d = esiste(oggi.getFullYear(), oggi.getMonth() + k, g) ?? (oggi.getMonth() + k > 11 ? esiste(oggi.getFullYear() + 1, oggi.getMonth() + k - 12, g) : null); if (d && d >= oggi) return d; }
    return null;
  });
  // sabato, sabato prossimo, prossimo sabato
  // «sabato 9 gennaio»: conta il numero scritto, non il giorno della settimana da solo
  GIORNI.forEach((g, wd) => prova(`(?:prossim[oa] )?${g}(?: prossim[oa])?(?! \\d{1,2}(?:[°º]? (?:${MESI.join("|")})|/\\d))`, () => piu(oggi, fraGiorni(wd))));
  prova("dopodomani", () => piu(oggi, 2));
  prova("domani|domattina|domani sera", () => piu(oggi, 1));
  prova("oggi|stasera|stamattina", () => oggi);
  if (!trovate.length) return null;
  // vale la prima scritta; a parita' di punto la piu' precisa (quella provata per prima)
  const scelta = trovate.reduce((a, b) => b.i < a.i && !(b.i <= a.i && a.i < b.i + b.frase.length) ? b : a);
  const o = orario(t);
  return { giorno: giornoISO(scelta.d), ora: o?.ora, chiave: scelta.frase + (o ? " " + o.testo : "") };
}
