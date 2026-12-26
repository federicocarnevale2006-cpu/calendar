// La forma delle note e le operazioni senza schermo (si provano da sole).
export interface Voce { t: string; fatto: boolean }
export interface Nota {
  id: string; titolo: string; testo: string; voci: Voce[] | null; colore: number; foto: string[]; etichette: string[];
  fissata: boolean; archiviata: boolean; cestino: boolean; modificata: number; promemoria: number | null;
  ordine: number;                                          // il posto nell'elenco: piu' alto, piu' in alto
  colonna: number;                                         // 0 o 1 se l'hai messa tu in una colonna, -1 se no
  nelCalendario: string; ignorata: string;                 // la data gia' aggiunta / rifiutata, per non richiederla
}
export const COLORI = ["Corallo", "Pesca", "Sabbia", "Menta", "Salvia", "Nebbia", "Tempesta", "Crepuscolo", "Fiore", "Argilla", "Gesso"];
export const ID = /^[a-z0-9]{8,40}$/;
export const nuovoId = () => Array.from(crypto.getRandomValues(new Uint8Array(12)), (b) => b.toString(16).padStart(2, "0")).join("");
export const nuova = (lista = false, adesso = Date.now()): Nota => ({ id: nuovoId(), titolo: "", testo: "", voci: lista ? [] : null, colore: -1, foto: [], etichette: [],
  fissata: false, archiviata: false, cestino: false, modificata: adesso, ordine: adesso, colonna: -1, promemoria: null, nelCalendario: "", ignorata: "" });

export const vuota = (n: Nota) => !n.titolo.trim() && !n.testo.trim() && !n.voci?.some((v) => v.t.trim()) && !n.foto.length;
export const tuttoIlTesto = (n: Nota) => [n.titolo, n.testo, ...(n.voci ?? []).filter((v) => !v.fatto).map((v) => v.t)].join("\n");
export const inLista = (n: Nota): Nota => ({ ...n, voci: n.testo.split("\n").filter((r) => r.trim()).map((t) => ({ t: t.trim(), fatto: false })), testo: "" });
export const inTesto = (n: Nota): Nota => ({ ...n, testo: [n.testo, ...(n.voci ?? []).map((v) => v.t)].filter((r) => r.trim()).join("\n"), voci: null });
export const comeTesto = (n: Nota) => [n.titolo, n.testo, ...(n.voci ?? []).map((v) => (v.fatto ? "☑ " : "☐ ") + v.t)].filter((r) => r.trim()).join("\n");

const senzaAccenti = (s: string) => s.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "");
export type Sezione = { t: "note" } | { t: "promemoria" } | { t: "archivio" } | { t: "cestino" } | { t: "etichetta"; nome: string };
export function filtra(note: Nota[], s: Sezione, cerca: string): Nota[] {
  const q = senzaAccenti(cerca.trim());
  return note.filter((n) => {
    if (n.cestino !== (s.t === "cestino")) return false;
    if (s.t === "archivio" && !n.archiviata) return false;
    if (s.t === "note" && n.archiviata && !q) return false;          // la ricerca guarda anche in archivio
    if (s.t === "promemoria" && !n.promemoria) return false;
    if (s.t === "etichetta" && !n.etichette.includes(s.nome)) return false;
    return !q || senzaAccenti([n.titolo, n.testo, ...(n.voci ?? []).map((v) => v.t), ...n.etichette].join(" ")).includes(q);
  }).sort((a, b) => b.ordine - a.ordine);
}
/** Nuovo ordine di un gruppo di note: si ridistribuiscono fra loro i posti che avevano, le altre non si muovono. */
export function riordina(note: Nota[], colonne: string[][]): Nota[] {
  // con due colonne si legge a righe (sinistra, destra, sinistra...), e ogni nota ricorda la sua colonna
  const ids: string[] = [];
  for (let r = 0; r < Math.max(0, ...colonne.map((c) => c.length)); r++) for (const c of colonne) if (c[r]) ids.push(c[r]);
  const dove = new Map(colonne.length > 1 ? colonne.flatMap((c, i) => c.map((id) => [id, i] as const)) : []);
  const posti = note.filter((n) => ids.includes(n.id)).map((n) => n.ordine).sort((a, b) => b - a);
  const nuovi = new Map<string, number>();
  let prima = Infinity;
  ids.forEach((id, i) => { prima = Math.min(posti[i], prima - 1); nuovi.set(id, prima); });
  return note.map((n) => nuovi.has(n.id) ? { ...n, ordine: nuovi.get(n.id)!, colonna: dove.get(n.id) ?? n.colonna } : n);
}
/** Le due colonne: chi e' stata spostata resta dov'e'; le altre vanno nella colonna con meno note. */
export function disponi(gruppo: Nota[]): [Nota[], Nota[]] {
  const fisse = gruppo.filter((n) => n.colonna >= 0), quante = [0, 1].map((c) => fisse.filter((n) => n.colonna === c).length);
  const scelta = new Map<string, number>();
  if (!fisse.length) gruppo.forEach((n, i) => scelta.set(n.id, i % 2));
  // dalla piu' vecchia: una nota nuova non fa cambiare colonna a quelle arrivate prima
  else for (const n of [...gruppo].reverse()) if (n.colonna < 0) { const c = quante[0] <= quante[1] ? 0 : 1; quante[c]++; scelta.set(n.id, c); }
  return [0, 1].map((c) => gruppo.filter((n) => (n.colonna >= 0 ? n.colonna : scelta.get(n.id)) === c)) as [Nota[], Nota[]];
}
export const etichetteDi = (note: Nota[]) => [...new Set(note.filter((n) => !n.cestino).flatMap((n) => n.etichette))].sort((a, b) => a.localeCompare(b, "it"));

/** Controlla un elenco letto dal telefono o da una copia: tiene solo note della forma giusta, altrimenti errore. */
export function controlla(x: unknown): Nota[] {
  const testo = (v: unknown, max = 100_000): v is string => typeof v === "string" && v.length <= max;
  const si = (v: unknown) => typeof v === "boolean";
  if (!Array.isArray(x) || x.length > 20_000) throw new Error("note");
  const visti = new Set<string>();
  return x.map((n: any) => {
    const ok = n && typeof n === "object" && testo(n.id) && ID.test(n.id) && !visti.has(n.id) && testo(n.titolo, 1000) && testo(n.testo)
      && (n.voci === null || (Array.isArray(n.voci) && n.voci.every((v: any) => v && testo(v.t, 2000) && si(v.fatto))))
      && Number.isInteger(n.colore) && n.colore >= -1 && n.colore < COLORI.length
      && Array.isArray(n.foto) && n.foto.every((f: unknown) => testo(f, 40) && ID.test(f))
      && Array.isArray(n.etichette) && n.etichette.every((e: unknown) => testo(e, 50))
      && si(n.fissata) && si(n.archiviata) && si(n.cestino) && Number.isFinite(n.modificata)
      && (n.promemoria === null || Number.isFinite(n.promemoria)) && testo(n.nelCalendario, 200) && testo(n.ignorata, 200);
    if (!ok) throw new Error("nota");
    visti.add(n.id);
    const { id, titolo, testo: t, voci, colore, foto, etichette, fissata, archiviata, cestino, modificata, promemoria, nelCalendario, ignorata } = n;
    const ordine = Number.isFinite(n.ordine) ? n.ordine : modificata;          // note salvate prima del trascinamento
    return { id, titolo, testo: t, voci: voci && voci.map((v: Voce) => ({ t: v.t, fatto: v.fatto })), colore, foto, etichette, fissata, archiviata, cestino, modificata, ordine, colonna: n.colonna === 0 || n.colonna === 1 ? n.colonna : -1, promemoria, nelCalendario, ignorata };
  });
}
