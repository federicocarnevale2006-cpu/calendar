// Scrive le ore sopra il modulo vuoto caricato da te (mod. 103, una pagina A4). Il modulo non e' dentro l'app.
import { PDFDocument, StandardFonts, rgb } from "pdf-lib";
import { Giorno, hm, totali } from "./ore";
import { Anagrafica, MESI } from "./busta";

export const nomeMese = (mese: string) => `${MESI[Number(mese.slice(5)) - 1]} ${mese.slice(0, 4)}`;
const num = (n: number) => String(Math.round(n * 100) / 100).replace(".", ",");
const PAROLA: Partial<Record<Giorno["tipo"], string>> = { riposo: "riposo", ferie: "ferie", permesso: "permesso", sciopero: "sciopero", malattia: "malattia" };

export async function controllaModulo(dati: Uint8Array): Promise<boolean> {
  try {
    const d = await PDFDocument.load(dati);
    const { width, height } = d.getPage(0).getSize();
    return d.getPageCount() === 1 && Math.abs(width - 595) < 3 && Math.abs(height - 842) < 3;
  } catch { return false; }
}

// colonne (punti, dal bordo sinistro) e righe (dall'alto) misurate sul modulo
const ORARI = [96.5, 139.5, 182.5, 225.8];
const COL = { ord: 277.6, str: 321, fest: 361.4, ass: 403.6, mal: 449.3 };
const riga = (i: number) => 240.7 + 11.66 * i;

export async function compila(modulo: Uint8Array, mese: string, giorni: Giorno[], a: Anagrafica, percDomenica: number, percNotte: number, firma = ""): Promise<Uint8Array> {
  const doc = await PDFDocument.load(modulo);
  const pg = doc.getPage(0), H = pg.getHeight();
  const font = await doc.embedFont(StandardFonts.Helvetica), grasso = await doc.embedFont(StandardFonts.HelveticaBold);
  const nero = rgb(0, 0, 0);
  // il PDF standard scrive solo caratteri occidentali: gli altri si tolgono
  const pulito = (s: string) => s.replace(/[^\x20-\x7e\xa0-\xff]/g, "");
  const scrivi = (s: string, x: number, y: number, size = 8, f = font, max = 0) => {
    const t = pulito(s); if (!t) return;
    let z = size; while (max && z > 4 && f.widthOfTextAtSize(t, z) > max) z -= 0.25;
    pg.drawText(t, { x, y: H - y, size: z, font: f, color: nero });
  };
  const centro = (s: string, x: number, y: number, size = 8, f = font) => scrivi(s, x - f.widthOfTextAtSize(pulito(s), size) / 2, y, size, f);
  const M = nomeMese(mese);
  scrivi(M[0].toUpperCase() + M.slice(1), 79, 85, 8, font, 75);
  scrivi(a.dipendente, 302, 85, 8, font, 245);
  scrivi(a.azienda, 79, 101.5, 8, font, 165);
  scrivi(a.matr, 304, 101.5, 8, font, 40);
  scrivi(a.contratto, 384, 101.5, 8, font, 170);
  scrivi(a.telefono, 79, 118, 8, font, 82);
  scrivi(a.riferimento, 338, 118, 8, font, 215);
  scrivi(a.assunzione, 78, 138, 7, font, 39);
  scrivi(a.ccnl, 302, 149.5, 8, font, 250);
  scrivi(a.sede, 302, 161, 8, font, 250);
  for (const g of giorni) {
    const y = riga(Number(g.day.slice(8)) - 1);
    if (g.fasce.length) {
      // il modulo ha due turni: con tre o piu' fasce l'ultima colonna porta l'uscita finale
      const f = g.fasce.length > 2 ? [g.fasce[0], [g.fasce[1][0], g.fasce[g.fasce.length - 1][1]] as [number, number]] : g.fasce;
      f.flat().forEach((m, i) => centro(hm(m), ORARI[i], y));
    } else if (PAROLA[g.tipo]) scrivi(PAROLA[g.tipo]!, 79, y);
    for (const k of ["ord", "str", "fest", "ass", "mal"] as const) if (g[k]) centro(num(g[k]), COL[k], y);
  }
  const t = totali(giorni);
  for (const k of ["ord", "str", "fest", "ass", "mal"] as const) if (t[k]) centro(num(t[k]), COL[k], 611, 8.5, grasso);
  // MAGG. TURNI: una riga per la domenica/festivi, una per le notturne
  [[percDomenica, t.maggiorate], [percNotte, t.notte]].filter(([, ore]) => ore).forEach(([perc, ore], i) => {
    centro(num(perc), 58, 677.5 + 11.7 * i, 8, grasso); centro(num(ore), 96.5, 677.5 + 11.7 * i, 8, grasso);
  });
  // la firma sulla riga «Firma lavoratore», in basso a sinistra
  if (firma.startsWith("data:image/png;base64,")) {
    const img = await doc.embedPng(firma);
    const k = Math.min(130 / img.width, 38 / img.height), w = img.width * k, h = img.height * k;
    pg.drawImage(img, { x: 108 + (130 - w) / 2, y: H - 757, width: w, height: h });
  }
  return doc.save();
}
