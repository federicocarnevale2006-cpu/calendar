// Quando e cosa copiare. La copia passa dall'account del Calendario (col codice di Pasti), gia' cifrata: vedi copia.ts.
import { effect, signal } from "@preact/signals";
import { cifra, decifra, decifraConChiave, deriva, impronta, leggiContenuto, Segreto } from "./copia";
import { RICETTE } from "./edizione";
import * as S from "./store";

const CAMPI = {
  persone: S.persone, esclusi: S.esclusi, piano: S.piano, spunte: S.spunte, casa: S.casa, aggiunte: S.aggiunte,
  "giorni-spesa": S.giorniSpesa, preferiti: S.preferiti, voti: S.voti, "spesa-prima": S.primaSpesa, avvisi: S.avvisi,
  freezer: S.freezer, dispensa: S.dispensa, scadenze: S.scadenze, "scadenze-avviso": S.avvisoScadenze, tema: S.tema,
} as const;

export const statoCopia = signal("");              // ultimo errore, da mostrare in Opzioni

const contenuto = () => JSON.stringify({ app: "pasti", f: 1, dati: Object.fromEntries(Object.entries(CAMPI).map(([n, c]) => [n, c.value])) });

async function rpc(nome: string, corpo: object): Promise<unknown> {
  const r = await fetch(`${S.SUPABASE_URL}/rest/v1/rpc/${nome}`, { method: "POST", headers: { apikey: S.SUPABASE_KEY, "Content-Type": "application/json" }, body: JSON.stringify(corpo) });
  if (!r.ok) throw new Error(String(r.status));
  return r.status === 204 ? null : r.json();          // le funzioni che non restituiscono niente rispondono vuoto
}

/** Le copie salvate, dalla piu' recente. */
export async function elenco(): Promise<{ data: string; updated_at: string }[]> {
  return (await rpc("pasti_load", { p_key: S.chiave.value })) as { data: string; updated_at: string }[];
}

let inCorso: Promise<void> = Promise.resolve();
export function salvaCopia(): Promise<void> {
  // una alla volta: la seconda parte quando la prima ha finito, cosi' vince sempre l'ultima versione dei dati
  return (inCorso = inCorso.then(async () => {
    const c = S.copia.value, k = S.chiave.value;
    if (RICETTE || !c || !k) return;
    const testo = contenuto(), h = await impronta(testo);
    if (h === c.impronta && c.r) return;
    try {
      // la chiave va anche nell'account (la legge solo il Calendario col tuo accesso): serve se dimentichi la password
      if (!c.r) await rpc("pasti_key_save", { p_key: k, p_s: c.s, p_k: c.k });
      await rpc("pasti_save", { p_key: k, p_data: await cifra(testo, c) });
      if (S.copia.value?.k !== c.k) return;                        // spenta o cambiata nel frattempo
      S.copia.value = { ...c, impronta: h, il: Date.now(), r: true };
      statoCopia.value = "";
    } catch {
      statoCopia.value = "Copia non riuscita (manca la rete?): riprovo alla prossima apertura.";
    }
  }).catch(() => { statoCopia.value = "Copia non riuscita."; }));
}

/** Accende la copia da questo telefono. */
export async function attiva(password: string): Promise<void> {
  const x: Segreto = await deriva(password);
  S.copia.value = { ...x, impronta: "", il: 0 };
  await salvaCopia();
}

const applica = (testo: string): boolean => {
  const vuoti = Object.fromEntries(Object.entries(CAMPI).map(([n, c]) => [n, c.value]));
  const dati = leggiContenuto(testo, vuoti);
  if (!dati) return false;
  for (const [n, v] of Object.entries(dati)) (CAMPI as unknown as Record<string, { value: unknown }>)[n].value = v;
  return true;
};

/** Password dimenticata: col codice preso dal Calendario. La copia resta spenta finche' non se ne sceglie una nuova. */
export async function recuperaConCodice(codice: string, blocchi: string[]): Promise<boolean> {
  for (const b of blocchi) {
    const t = await decifraConChiave(b, codice.trim());
    if (t !== null && applica(t)) return true;
  }
  return false;
}

/** Recupera dalla prima copia che la password apre. Sostituisce i dati di questo telefono. */
export async function recupera(password: string, blocchi: string[]): Promise<boolean> {
  for (const b of blocchi) {
    const d = await decifra(b, password);
    if (!d || !applica(d.testo)) continue;
    S.copia.value = { ...d.segreto, impronta: "", il: 0 };
    return true;
  }
  return false;
}

/** Copia da sola: pochi secondi dopo una modifica. */
export function copiaAutomatica() {
  let t: ReturnType<typeof setTimeout> | undefined;
  return effect(() => {
    contenuto();                                   // cosi' riparte a ogni modifica
    if (!S.copia.value || !S.chiave.value) return;
    clearTimeout(t); t = setTimeout(() => void salvaCopia(), 4000);
  });
}
