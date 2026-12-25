// Quando e cosa copiare online. Passa dall'account del Calendario col codice gia' usato per leggere i turni.
import { effect, signal } from "@preact/signals";
import { cifra, decifra, decifraConChiave, deriva, impronta, leggiContenuto } from "./nuvola-cifra";
import * as S from "./store";

export const statoNuvola = signal("");

const contenuto = () => JSON.stringify({ app: "lavoro", f: 1, dati: S.perLaCopia() });

async function rpc(nome: string, corpo: object): Promise<unknown> {
  const r = await fetch(`${S.SUPABASE_URL}/rest/v1/rpc/${nome}`, { method: "POST", headers: { apikey: S.SUPABASE_KEY, "Content-Type": "application/json" }, body: JSON.stringify(corpo) });
  if (!r.ok) throw new Error(String(r.status));
  return r.status === 204 ? null : r.json();          // le funzioni che non restituiscono niente rispondono vuoto
}

/** Le copie online, dalla piu' recente. */
export const elenco = async () => (await rpc("lavoro_load", { p_key: S.chiave.value })) as { data: string; updated_at: string }[];

let inCorso: Promise<void> = Promise.resolve();
export function salvaNuvola(): Promise<void> {
  // una alla volta: cosi' vince sempre l'ultima versione dei dati
  return (inCorso = inCorso.then(async () => {
    const c = S.nuvola.value, k = S.chiave.value;
    if (!c || !k) return;
    const testo = contenuto(), h = await impronta(testo);
    if (h === c.impronta && c.r) return;
    try {
      if (!c.r) await rpc("lavoro_key_save", { p_key: k, p_s: c.s, p_k: c.k });   // serve se dimentichi la password
      await rpc("lavoro_save", { p_key: k, p_data: await cifra(testo, c) });
      if (S.nuvola.value?.k !== c.k) return;                        // spenta o cambiata nel frattempo
      S.nuvola.value = { ...c, impronta: h, il: Date.now(), r: true };
      statoNuvola.value = "";
    } catch {
      statoNuvola.value = "Copia online non riuscita (manca la rete?): riprovo alla prossima apertura.";
    }
  }).catch(() => { statoNuvola.value = "Copia online non riuscita."; }));
}

export async function attiva(password: string): Promise<void> {
  S.nuvola.value = { ...(await deriva(password)), impronta: "", il: 0 };
  S.nuvolaDaScegliere.value = false;
  await salvaNuvola();
}

/** Recupera con la password: sostituisce i dati di questo telefono e lascia la copia accesa. */
export async function recupera(password: string, blocchi: string[]): Promise<boolean> {
  for (const b of blocchi) {
    const d = await decifra(b, password);
    const dati = d && leggiContenuto(d.testo);
    if (!d || !dati) continue;
    S.ripristina(dati);
    S.scriviNuvola({ ...d.segreto, impronta: "", il: 0 }, false);
    return true;
  }
  return false;
}

/** Password dimenticata: col codice preso dal Calendario. Poi si sceglie una password nuova. */
export async function recuperaConCodice(codice: string, blocchi: string[]): Promise<boolean> {
  for (const b of blocchi) {
    const t = await decifraConChiave(b, codice.trim());
    const dati = t === null ? null : leggiContenuto(t);
    if (!dati) continue;
    S.ripristina(dati);
    S.scriviNuvola(null, true);
    return true;
  }
  return false;
}

/** Copia da sola, pochi secondi dopo una modifica. */
export function copiaAutomatica() {
  let t: ReturnType<typeof setTimeout> | undefined;
  return effect(() => {
    contenuto();                                   // cosi' riparte a ogni modifica
    if (!S.nuvola.value || !S.chiave.value) return;
    clearTimeout(t); t = setTimeout(() => void salvaNuvola(), 4000);
  });
}
