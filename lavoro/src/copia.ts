// Copia di sicurezza: un file cifrato con la password (PBKDF2-SHA256 + AES-256-GCM). Non contiene il codice del Calendario.
import { RE } from "./ore";

export const NOMI = ["turni", "motivi", "correzioni", "paga", "ore-giorno", "anagrafica", "buste", "modulo", "promemoria", "chiedi", "chiedi-riposi", "conferme-dal", "mostra-ore"] as const;
export const MIN_PASSWORD = 8;
const TESTA = "LAVORO1", GIRI = 600_000, MAX = 3 * 1024 * 1024;
const TIPI = ["lavoro", "extra", "riposo", "ferie", "permesso", "sciopero", "malattia"];

async function chiave(password: string, sale: Uint8Array<ArrayBuffer>) {
  const base = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveKey"]);
  return crypto.subtle.deriveKey({ name: "PBKDF2", hash: "SHA-256", salt: sale, iterations: GIRI }, base, { name: "AES-GCM", length: 256 }, false, ["encrypt", "decrypt"]);
}

export async function cifra(dati: Record<string, unknown>, password: string): Promise<Uint8Array> {
  if (password.length < MIN_PASSWORD) throw new Error("password corta");
  const sale = crypto.getRandomValues(new Uint8Array(16)), iv = crypto.getRandomValues(new Uint8Array(12));
  const c = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, await chiave(password, sale), new TextEncoder().encode(JSON.stringify(dati))));
  const out = new Uint8Array(TESTA.length + 28 + c.length);
  out.set(new TextEncoder().encode(TESTA)); out.set(sale, 7); out.set(iv, 23); out.set(c, 35);
  return out;
}

const oggetto = (x: unknown): x is Record<string, unknown> => !!x && typeof x === "object" && !Array.isArray(x);
const tutti = (x: unknown, f: (v: unknown) => boolean) => oggetto(x) && Object.values(x).every(f);
const testo = (x: unknown) => typeof x === "string";
const si = (x: unknown) => typeof x === "boolean";
/** Ogni dato deve avere la forma giusta, altrimenti l'app potrebbe non aprirsi piu'. */
const FORMA: Record<string, (x: unknown) => boolean> = {
  turni: (x) => tutti(x, (v) => Array.isArray(v) && v.every(testo)),
  motivi: (x) => tutti(x, testo),
  correzioni: (x) => tutti(x, (v) => oggetto(v) && TIPI.includes(v.tipo as string) && Array.isArray(v.fasce) && v.fasce.every((f) => testo(f) && RE.test(f as string))),
  paga: (x) => tutti(x, (v) => typeof v === "number" && Number.isFinite(v)),
  "ore-giorno": (x) => typeof x === "number" && x > 0 && x <= 12,
  anagrafica: (x) => tutti(x, testo),
  buste: (x) => Array.isArray(x) && x.every((b) => oggetto(b) && /^\d{4}-\d\d$/.test(String(b.mese)) && Object.entries(b).every(([k, v]) => k === "mese" || typeof v === "number")),
  modulo: (x) => testo(x) && /^[A-Za-z0-9+/]*={0,2}$/.test(x as string),
  promemoria: si, chiedi: si, "chiedi-riposi": si, "mostra-ore": si,
  "conferme-dal": (x) => testo(x) && /^(\d{4}-\d\d-\d\d)?$/.test(x as string),
};

/** Apre il file; errore se la password e' sbagliata, il file e' stato toccato o non e' una copia di Lavoro. */
export async function decifra(file: Uint8Array, password: string): Promise<Record<string, unknown>> {
  if (file.length < 52 || file.length > MAX || new TextDecoder().decode(file.slice(0, 7)) !== TESTA) throw new Error("non e' una copia");
  const chiaro = await crypto.subtle.decrypt({ name: "AES-GCM", iv: file.slice(23, 35) }, await chiave(password, file.slice(7, 23)), file.slice(35));
  return controlla(JSON.parse(new TextDecoder().decode(chiaro)));
}

/** Tiene solo i dati conosciuti e della forma giusta; errore altrimenti. */
export function controlla(d: unknown): Record<string, unknown> {
  if (!oggetto(d)) throw new Error("contenuto");
  const out: Record<string, unknown> = {};
  for (const n of NOMI) if (n in d) { if (!FORMA[n](d[n])) throw new Error("contenuto " + n); out[n] = d[n]; }
  if (!("correzioni" in out) || !("buste" in out)) throw new Error("contenuto");
  return out;
}
