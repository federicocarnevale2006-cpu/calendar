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
