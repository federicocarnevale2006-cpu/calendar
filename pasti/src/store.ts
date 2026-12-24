// Tutto resta sul telefono (memoria privata dell'app). Dal server si leggono i turni e, solo se attivata, si salva la copia
// di sicurezza gia' cifrata (copie.ts).
import { signal } from "@preact/signals";
import type { Tag } from "./recipes";
import type { Piano } from "./plan";
import type { Fasce } from "./shifts";
import { RICETTE } from "./edizione";
import type { Congelato } from "./freezer";
import type { Scadenza } from "./scadenze";
import { CASA_INIZIALE, Spunta, Aggiunta } from "./spesa";

export const SUPABASE_URL = "https://ittsmkvywqnoqyugfckh.supabase.co";
export const SUPABASE_KEY = "sb_publishable_XGU1Aw_MuNkJV67cp1wLoQ_FATnQfLJ";      // chiave pubblica, fatta per stare nelle app

function salvato<T>(nome: string, vuoto: T) {
  let v = vuoto;
  try { const s = localStorage.getItem("pasti-" + nome); if (s) v = JSON.parse(s) as T; } catch { /* dati rovinati: si riparte */ }
  const sig = signal<T>(v);
  return { get value() { return sig.value; }, set value(x: T) { sig.value = x; try { localStorage.setItem("pasti-" + nome, JSON.stringify(x)); } catch { /* */ } } };
}
export const persone = salvato<number>("persone", 1);
export const esclusi = salvato<Tag[]>("esclusi", []);
export const chiave = salvato<string>("chiave", "");
export const piano = salvato<Piano>("piano", {});
export const turni = salvato<Record<string, Fasce>>("turni", {});
export const spunte = salvato<Record<string, Spunta>>("spunte", {});
export const casa = salvato<string[]>("casa", CASA_INIZIALE);
export const aggiunte = salvato<Aggiunta[]>("aggiunte", []);
export const giorniSpesa = salvato<number>("giorni-spesa", 7);
export const preferiti = salvato<string[]>("preferiti", []);
export interface Voto { mai?: boolean; min?: number; nota?: string }
export const voti = salvato<Record<string, Voto>>("voti", {});
export const primaSpesa = salvato<number>("spesa-prima", 0);
export const avvisi = salvato<{ on: boolean; ora: number }>("avvisi", { on: false, ora: 20 });
export const aggiornato = salvato<number>("aggiornato", 0);
export const errore = signal("");

export const freezer = salvato<Congelato[]>("freezer", []);
export const dispensa = salvato<string[]>("dispensa", []);

export const scadenze = salvato<Scadenza[]>("scadenze", []);
export const avvisoScadenze = salvato<boolean>("scadenze-avviso", true);

export const copia = salvato<{ s: string; k: string; impronta: string; il: number; r?: boolean } | null>("copia", null);

export const tema = salvato<"auto" | "chiaro" | "scuro">("tema", "auto");

export const CHIAVE_OK = /^tl_[0-9a-f]{48}$/;

export async function leggiTurni(da: string, a: string): Promise<boolean> {
  if (RICETTE) return false;                                                         // edizione condivisa: nessun collegamento
  const k = chiave.value;
  if (!k) return false;
  try {
    const r = await fetch(`${SUPABASE_URL}/rest/v1/rpc/meal_shifts`, {
      method: "POST", headers: { apikey: SUPABASE_KEY, "Content-Type": "application/json" }, body: JSON.stringify({ p_key: k, p_from: da, p_to: a }),
    });
    if (!r.ok) { errore.value = r.status === 400 ? "Il codice non è più valido: creane uno nuovo nel Calendario." : "Turni non letti, riprovo più tardi."; return false; }
    const righe = (await r.json()) as { day: string; slots: string[] }[];
    if (chiave.value !== k) return false;                                             // scollegato nel frattempo
    turni.value = Object.fromEntries(righe.map((x) => [x.day, x.slots]));
    aggiornato.value = Date.now();
    errore.value = "";
    return true;
  } catch {
    errore.value = "Senza rete: uso gli ultimi turni salvati.";
    return false;
  }
}
