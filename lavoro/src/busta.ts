// Lettura della busta paga (formato Zucchetti) dal testo del PDF. Si tengono solo i numeri che servono:
// codice fiscale, IBAN e indirizzi non vengono mai copiati.
export interface Busta {
  mese: string; netto?: number; lordo?: number; oraria?: number; oreOrd?: number; suppl?: number;
  ferie?: number; rol?: number; exfest?: number;
}
export interface Anagrafica { dipendente: string; azienda: string; matr: string; contratto: string; telefono: string; riferimento: string; assunzione: string; ccnl: string; sede: string }

export const MESI = ["gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"];
const num = (s: string) => Number(s.replace(/\./g, "").replace(",", "."));
const NUM = "-?\\d{1,3}(?:\\.\\d{3})*,\\d+|-?\\d+,\\d+";

/** null se non sembra una busta paga (mese e netto o paga oraria non trovati). */
export function leggiBusta(testo: string): { busta: Busta; anagrafica: Partial<Anagrafica> } | null {
  const m = testo.match(new RegExp(`\\b(${MESI.join("|")})\\s+(20\\d\\d)\\b`, "i"));
  if (!m) return null;
  const busta: Busta = { mese: `${m[2]}-${String(MESI.indexOf(m[1].toLowerCase()) + 1).padStart(2, "0")}` };
  const primo = (re: RegExp) => { const x = testo.match(re); return x ? num(x[1]) : undefined; };
  busta.netto = primo(/\*{2,}\s*([\d.]+,\d{2})/);
  const retr = testo.match(new RegExp(`Retribuzione\\s+(${NUM})\\s+(${NUM})\\s+(${NUM})`));
  if (retr) { busta.oreOrd = num(retr[1]); busta.oraria = num(retr[2]); }
  let suppl = 0, trovato = false;
  for (const x of testo.matchAll(new RegExp(`Lavoro (?:supplementare|straordinario)[^\\n]*?%\\s+(${NUM})`, "gi"))) { suppl += num(x[1]); trovato = true; }
  if (trovato) busta.suppl = Math.round(suppl * 1000) / 1000;
  const saldo = (voce: string) => primo(new RegExp(`${voce}\\s*:[^\\n]*?Saldo\\s+(${NUM})`, "i"));
  busta.ferie = saldo("FERIE"); busta.rol = saldo("R\\.O\\.L\\."); busta.exfest = saldo("ExFEST");
  // il lordo: nella riga dei totali e' il numero che, tolte le trattenute, da' il netto
  if (busta.netto) {
    for (const riga of testo.split("\n")) {
      const n = (riga.match(new RegExp(NUM, "g")) ?? []).map(num);
      for (let i = 0; i + 1 < n.length; i++) if (n[i] > busta.netto && Math.abs(n[i] - n[i + 1] - busta.netto) <= 1) busta.lordo = n[i];
    }
  }
  if (busta.netto === undefined && busta.oraria === undefined) return null;
  const anagrafica: Partial<Anagrafica> = {};
  const nome = testo.match(/\d*([A-ZÀ-Ü][A-ZÀ-Ü' ]{4,60}?)\s+[A-Z]{6}\d{2}[A-Z]\d{2}[A-Z]\d{3}[A-Z]/);
  if (nome) anagrafica.dipendente = nome[1].trim();
  const az = testo.match(/azienda utilizzatrice\s+([^\n]+)/i);
  if (az) anagrafica.azienda = az[1].trim().slice(0, 60);
  const mat = testo.match(/\b(\d{4,8})\s+\d{2}\/\d{2}\/\d{4}\s+(\d{2}\/\d{2}\/\d{4})/);
  if (mat) { anagrafica.matr = mat[1]; anagrafica.assunzione = mat[2]; }
  return { busta, anagrafica };
}

/** Testo del PDF riga per riga. Tutto dentro l'app, senza rete. */
export async function testoPdf(dati: Uint8Array): Promise<string> {
  const worker = await import("pdfjs-dist/legacy/build/pdf.worker.mjs" as string);
  (globalThis as unknown as { pdfjsWorker: unknown }).pdfjsWorker = worker;
  const pdfjs = await import("pdfjs-dist/legacy/build/pdf.mjs" as string);
  const compito = pdfjs.getDocument({ data: dati, isEvalSupported: false, enableXfa: false, disableFontFace: true, useSystemFonts: false });
  const doc = await compito.promise;
  let out = "";
  for (let p = 1; p <= Math.min(doc.numPages, 6); p++) {
    const righe: { y: number; pezzi: { x: number; s: string }[] }[] = [];
    for (const it of (await (await doc.getPage(p)).getTextContent()).items as { str: string; transform: number[] }[]) {
      if (!it.str?.trim()) continue;
      const y = it.transform[5];
      let r = righe.find((q) => Math.abs(q.y - y) < 3);
      if (!r) righe.push(r = { y, pezzi: [] });
      r.pezzi.push({ x: it.transform[4], s: it.str });
    }
    out += righe.sort((a, b) => b.y - a.y).map((r) => r.pezzi.sort((a, b) => a.x - b.x).map((q) => q.s).join(" ").replace(/\s+/g, " ")).join("\n") + "\n";
  }
  await compito.destroy();
  return out;
}
