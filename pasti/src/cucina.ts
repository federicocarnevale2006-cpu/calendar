// Modalita' cucina: i passi da mostrare uno alla volta e i tempi scritti in ogni passo (per i timer). Solo logica.
import { CONTORNI, Ricetta } from "./recipes";

export const passiCucina = (r: Ricetta): string[] => {
  const c = CONTORNI[r.contorno];
  return c && c.passi ? [...r.passi, "Il contorno. " + c.passi] : [...r.passi];
};

/** Minuti da mettere nel timer per un passo. Con «8-10 minuti» vale 8 (poi si controlla); «entro 2 ore» non e' un timer. */
export function tempi(testo: string): number[] {
  const re = /(\d+)(?:\s*-\s*\d+)?\s+(minut[oi]|or[ae](?![a-zà-ù]))(\s+e\s+mezz[ao])?/gi;
  const trovati: number[] = [];
  for (const m of testo.matchAll(re)) {
    if (/\bentro\s+$/i.test(testo.slice(0, m.index))) continue;
    const ore = m[2].toLowerCase().startsWith("or");
    const min = Number(m[1]) * (ore ? 60 : 1) + (ore && m[3] ? 30 : 0);
    if (min > 0 && !trovati.includes(min)) trovati.push(min);
  }
  return trovati;
}

export interface Timer { id: number; nome: string; fine: number }
/** «4:05», «1:02:00»; a tempo scaduto «0:00». */
export function restano(fine: number, adesso: number): string {
  const s = Math.max(0, Math.ceil((fine - adesso) / 1000)), h = Math.floor(s / 3600), m = Math.floor(s / 60) % 60;
  const due = (x: number) => String(x).padStart(2, "0");
  return h ? `${h}:${due(m)}:${due(s % 60)}` : `${m}:${due(s % 60)}`;
}

/** Le quantita' dette a voce: «80 grammi», non «80 g». */
export const aVoce = (riga: string) => riga.replace(/(\d) g\b/g, "$1 grammi").replace(/(\d) kg\b/g, "$1 chili").replace(/(\d) ml\b/g, "$1 millilitri");

const VUOTE = ["di", "da", "del", "al", "in", "a", "e", "che", "sott", "olio", "sgocciolato", "barattolo", "affettata", "affettato", "dadini", "fette", "secco", "secche", "pulita", "bianco", "morbidi", "corta"];
const senza = (s: string) => s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");

/** L'ingrediente e' nominato nel passo? Si guardano le parole del nome, al singolare o al plurale. */
export function nominato(nome: string, reparto: string, passo: string): boolean {
  const testo = senza(passo);
  if (nome === "Sale") return /\b(sale|sala|salala|salali|salalo|salate|salata|salato)\b/.test(testo);
  const parole = senza(nome).split(/[^a-z]+/).filter((p) => p.length > 2 && !VUOTE.includes(p));
  if (nome.startsWith("Olio")) parole.push("olio");
  if (reparto === "Carne e pesce") parole.push(/merluzzo|salmone|orata|pesce|vongole/.test(senza(nome)) ? "pesce" : "carne");
  if (nome === "Farina" && /\binfarin/.test(testo)) return true;
  if (nome.endsWith("a fette") && /\b(fetta|fette|fettine)\b/.test(testo)) return true;
  return parole.some((p) => {
    const radice = p.replace(/(chi|che|co|ca)$/, "c").replace(/[aeio]$/, "");
    return new RegExp(`\\b${radice}(a|e|i|o|io|hi|he)?\\b`).test(testo);
  });
}

/** «Cosa serve»: il primo passo DOPO quello in cui si e' (0 = elenco iniziale) che usa degli ingredienti. */
export function serveDopo(r: Ricetta, i: number): { passo: number; ing: Ricetta["ing"] } | null {
  const c = CONTORNI[r.contorno], passi = passiCucina(r);
  for (let k = i; k < passi.length; k++) {
    const lista = k >= r.passi.length ? c?.ing || [] : r.ing;
    const ing = lista.filter((x) => nominato(x.n, x.r, passi[k]));
    if (ing.length) return { passo: k + 1, ing };
  }
  return null;
}

/** «Quanto manca»: i timer accesi, detti a parole. */
export function quantoManca(timers: Timer[], adesso: number): string {
  return timers.map((t) => {
    const s = Math.ceil((t.fine - adesso) / 1000);
    if (s <= 0) return `Il timer di ${t.nome} è finito.`;
    const m = Math.floor(s / 60), sec = s % 60;
    const parti = [m ? `${m} ${m === 1 ? "minuto" : "minuti"}` : "", sec ? `${sec} ${sec === 1 ? "secondo" : "secondi"}` : ""].filter(Boolean).join(" e ");
    return `${m === 1 && !sec || !m && sec === 1 ? "Manca" : "Mancano"} ${parti} per ${t.nome}.`;
  }).join(" ");
}
