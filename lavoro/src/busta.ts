// Lettura della busta paga (formato Zucchetti) dal testo del PDF. Si tengono solo i numeri che servono:
// codice fiscale, IBAN e indirizzi non vengono mai copiati.
export interface Busta {
  mese: string; netto?: number; lordo?: number; oraria?: number; oreOrd?: number; suppl?: number;
  ferie?: number; rol?: number; exfest?: number;
  ferieMat?: number; ferieGod?: number; rolMat?: number; rolGod?: number; exfestMat?: number; exfestGod?: number;   // maturate e usate nell'anno
  ferieRes?: number; rolRes?: number; exfestRes?: number;                                                         // avanzate dall'anno prima
  tfr?: number; tredicesima?: number;                 // TFR accantonato nel mese, 13ª pagata in questa busta
  domeniche?: number; sciopero?: number; notte?: number;     // ore maggiorate al 50%, ore di sciopero, 1 se c'è una voce notturna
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
  for (const x of testo.matchAll(new RegExp(`(?:Lavoro (?:supplementare|straordinario)|\\bStraordinario)[^\\n]*?%\\s+(${NUM})`, "gi"))) { suppl += num(x[1]); trovato = true; }
  if (trovato) busta.suppl = Math.round(suppl * 1000) / 1000;
  const saldo = (voce: string) => primo(new RegExp(`${voce}\\s*:[^\\n]*?Saldo\\s+(${NUM})`, "i"));
  busta.ferie = saldo("FERIE"); busta.rol = saldo("R\\.O\\.L\\."); busta.exfest = saldo("ExFEST");
  for (const [campo, voce] of [["ferie", "FERIE"], ["rol", "R\\.O\\.L\\."], ["exfest", "ExFEST"]] as const) {
    const riga = testo.match(new RegExp(`${voce}\\s*:([^\\n]*?)Saldo`, "i"))?.[1];
    if (riga === undefined) continue;
    const dopo = (nome: string) => { const x = riga.match(new RegExp(`${nome}\\s+(${NUM})`, "i")); return x ? num(x[1]) : 0; };
    busta[`${campo}Mat`] = dopo("Matur\\."); busta[`${campo}God`] = dopo("Goduto"); busta[`${campo}Res`] = dopo("Res\\.AP");
  }
  busta.tfr = primo(new RegExp(`TFR accantonato mese[^\\n]*?(${NUM})`, "i"));
  let tred = 0;
  for (const x of testo.matchAll(new RegExp(`Tredicesima[^\\n]*?(${NUM})[ \\t]*$`, "gim"))) tred += num(x[1]);
  if (tred) busta.tredicesima = Math.round(tred * 100) / 100;
  // ore di una voce (0 se la voce non c'è): servono per il controllo della busta
  const ore = (re: RegExp) => Math.round([...testo.matchAll(re)].reduce((s, x) => s + num(x[1]), 0) * 1000) / 1000;
  busta.domeniche = ore(new RegExp(`Maggiorazione\\s+50\\s*%\\s+(${NUM})`, "gi"));
  busta.sciopero = ore(new RegExp(`\\bSciopero\\s+(${NUM})`, "gi"));
  busta.notte = /nottur|\bnotte\b/i.test(testo) ? 1 : 0;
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

/** TFR e 13ª maturati fino all'ultima busta. Lordi e indicativi: i mesi senza busta sono stimati con la media. */
export function maturato(buste: Busta[], assunzione: string, oreGiorno: number) {
  const ultima = buste.slice().sort((a, b) => b.mese.localeCompare(a.mese))[0];
  if (!ultima) return null;
  const numero = (mese: string) => Number(mese.slice(0, 4)) * 12 + Number(mese.slice(5)) - 1;
  const d = assunzione.match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
  // il mese di assunzione conta se si e' iniziato entro il 15
  const inizio = d ? Number(d[3]) * 12 + Number(d[2]) - 1 + (Number(d[1]) > 15 ? 1 : 0) : undefined;
  const fine = numero(ultima.mese), anno = Number(ultima.mese.slice(0, 4));
  const tondo = (x: number) => Math.round(x * 100) / 100;

  let tfr: number | undefined, stimati = 0;
  const lette = buste.filter((b) => b.tfr !== undefined);
  if (lette.length && inizio !== undefined && inizio <= fine) {
    const media = lette.reduce((s, b) => s + b.tfr!, 0) / lette.length;
    let somma = 0;
    for (let m = inizio; m <= fine; m++) {
      const b = lette.find((x) => numero(x.mese) === m);
      if (!b) stimati++;
      somma += b ? b.tfr! : media;
    }
    tfr = tondo(somma);
  }

  const mesi13 = inizio === undefined ? 0 : Math.max(0, fine - Math.max(inizio, anno * 12) + 1);
  const oraria = buste.slice().sort((a, b) => b.mese.localeCompare(a.mese)).find((b) => b.oraria)?.oraria;
  const tredicesima = oraria && mesi13 ? tondo(oraria * oreGiorno * 260 / 12 * mesi13 / 12) : undefined;   // 260 giorni lavorativi l'anno
  const pagata = tondo(buste.filter((b) => b.mese.startsWith(String(anno))).reduce((s, b) => s + (b.tredicesima ?? 0), 0));
  // previsione per l'anno dopo: stesse ore e stessa paga per 12 mesi
  let prossimo;
  if (oraria) {
    const mensile = oraria * oreGiorno * 260 / 12;
    const quota = (lordo: number) => lordo / 13.5 - lordo * 0.005;      // TFR: un 13,5esimo meno lo 0,5% di legge
    // il mese tipo e' la mediana delle buste senza tredicesima (che gonfia l'accantonamento)
    const v = lette.filter((b) => !b.tredicesima).map((b) => b.tfr!).sort((x, y) => x - y);
    const mese = v.length ? (v[(v.length - 1) >> 1] + v[v.length >> 1]) / 2 : quota(mensile);
    const delAnno = mese * 12 + quota(mensile);                          // 12 mesi piu' la parte della tredicesima
    const restano = 11 - fine % 12;                                      // mesi dopo l'ultima busta, nello stesso anno
    prossimo = {
      anno: anno + 1, tredicesima: tondo(mensile), mese: tondo(mese), restano,
      tredicesimaNetta: tondo(mensile * (1 - 0.0934) * (1 - 0.23)),     // contributi 9,34% e Irpef 23%, senza detrazioni
      tfr: tondo(delAnno), totale: tfr === undefined ? undefined : tondo(tfr + restano * mese + delAnno),
    };
  }
  // ferie e permessi residui: se non goduti vengono liquidati alla paga oraria (lordo)
  const saldi = [ultima.ferie, ultima.rol, ultima.exfest].filter((x): x is number => x !== undefined);
  const nonGodute = oraria && saldi.length ? tondo(Math.max(0, saldi.reduce((s, x) => s + x, 0)) * oraria) : undefined;
  return { nonGodute, prossimo, oraria, mesi13, lette: lette.slice().sort((a, b) => a.mese.localeCompare(b.mese)), ultima, mese: ultima.mese, ferie: ultima.ferie, rol: ultima.rol, exfest: ultima.exfest, tfr, stimati, tredicesima, pagata };
}
