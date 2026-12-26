// La forma delle note e le operazioni senza schermo (si provano da sole).
export interface Voce { t: string; fatto: boolean }
export interface Nota {
  id: string; titolo: string; testo: string; voci: Voce[] | null; colore: number; foto: string[]; etichette: string[];
  fissata: boolean; archiviata: boolean; cestino: boolean; modificata: number; promemoria: number | null;
  ordine: number;                                          // il posto nell'elenco: piu' alto, piu' in alto
  nelCalendario: string; ignorata: string;                 // la data gia' aggiunta / rifiutata, per non richiederla
}
export const COLORI = ["Corallo", "Pesca", "Sabbia", "Menta", "Salvia", "Nebbia", "Tempesta", "Crepuscolo", "Fiore", "Argilla", "Gesso"];
export const ID = /^[a-z0-9]{8,40}$/;
export const nuovoId = () => Array.from(crypto.getRandomValues(new Uint8Array(12)), (b) => b.toString(16).padStart(2, "0")).join("");
export const nuova = (lista = false, adesso = Date.now()): Nota => ({ id: nuovoId(), titolo: "", testo: "", voci: lista ? [] : null, colore: -1, foto: [], etichette: [],
  fissata: false, archiviata: false, cestino: false, modificata: adesso, ordine: adesso, promemoria: null, nelCalendario: "", ignorata: "" });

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
export function riordina(note: Nota[], ids: string[]): Nota[] {
  const posti = note.filter((n) => ids.includes(n.id)).map((n) => n.ordine).sort((a, b) => b - a);
  const nuovi = new Map<string, number>();
  let prima = Infinity;
  ids.forEach((id, i) => { prima = Math.min(posti[i], prima - 1); nuovi.set(id, prima); });
  return note.map((n) => nuovi.has(n.id) ? { ...n, ordine: nuovi.get(n.id)! } : n);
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
    return { id, titolo, testo: t, voci: voci && voci.map((v: Voce) => ({ t: v.t, fatto: v.fatto })), colore, foto, etichette, fissata, archiviata, cestino, modificata, ordine, promemoria, nelCalendario, ignorata };
  });
}
