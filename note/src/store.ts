// Le note in memoria e il loro salvataggio (cifrato, sul telefono).
import { signal } from "@preact/signals";
import { controlla, Nota, riordina, vuota } from "./modello";
import { tel } from "./telefono";

export const note = signal<Nota[]>([]);
export const guasto = signal("");                       // se l'archivio non si legge NON si scrive sopra
export const avviso = signal("");
let t: ReturnType<typeof setTimeout> | undefined, sporco = false;

export function carica() {
  const s = tel()?.leggi() ?? "";
  if (!s) return;
  try { if (s === "!") throw new Error(); note.value = controlla(JSON.parse(s)); }
  catch { guasto.value = "Non riesco a leggere le note. Non ho cambiato niente: chiudi l'app e riprova."; }
}
export function salvaOra() {
  clearTimeout(t);
  if (!sporco || guasto.value) return;
  if (tel()?.scrivi(JSON.stringify(note.value)) === false) { dillo("Non sono riuscito a salvare: libera spazio e riprova"); return; }
  sporco = false;
  const adesso = Date.now();
  tel()?.promemoria(JSON.stringify(note.value.filter((n) => !n.cestino && n.promemoria && n.promemoria > adesso)
    .map((n) => ({ id: n.id, quando: n.promemoria, titolo: (n.titolo || n.testo || n.voci?.[0]?.t || "Nota").slice(0, 80) }))));
}
function cambiate() { sporco = true; clearTimeout(t); t = setTimeout(salvaOra, 400); }

export function metti(n: Nota) {
  if (guasto.value) return;
  note.value = note.value.some((x) => x.id === n.id) ? note.value.map((x) => x.id === n.id ? n : x) : [n, ...note.value];
  cambiate();
}
export function sposta(colonne: string[][]) {
  if (guasto.value) return;
  note.value = riordina(note.value, colonne);
  cambiate();
}
/** Toglie per sempre: solo dal cestino (o una nota lasciata vuota), con le sue foto. */
export function elimina(ids: string[]) {
  const via = note.value.filter((n) => ids.includes(n.id) && (n.cestino || vuota(n)));
  if (!via.length) return;
  note.value = note.value.filter((n) => !via.includes(n));
  cambiate(); salvaOra();
  if (!sporco) for (const n of via) for (const f of n.foto) tel()?.togliFoto(f);
}
export function sostituisci(tutte: Nota[]) { note.value = tutte; cambiate(); salvaOra(); }

let ta: ReturnType<typeof setTimeout> | undefined;
export function dillo(x: string) { avviso.value = x; clearTimeout(ta); ta = setTimeout(() => (avviso.value = ""), 4000); }
