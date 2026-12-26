// Copia di sicurezza: un file cifrato con la password (PBKDF2-SHA256 + AES-256-GCM). Dentro note e foto.
import { controlla, ID, Nota } from "./modello";

export const MIN_PASSWORD = 8, MAX = 40 * 1024 * 1024;
const TESTA = "NOTE0001", GIRI = 600_000;
async function chiave(password: string, sale: Uint8Array<ArrayBuffer>) {
  const base = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveKey"]);
  return crypto.subtle.deriveKey({ name: "PBKDF2", hash: "SHA-256", salt: sale, iterations: GIRI }, base, { name: "AES-GCM", length: 256 }, false, ["encrypt", "decrypt"]);
}
export interface Contenuto { note: Nota[]; foto: Record<string, string> }

export async function cifra(dati: Contenuto, password: string): Promise<Uint8Array> {
  if (password.length < MIN_PASSWORD) throw new Error("password corta");
  const sale = crypto.getRandomValues(new Uint8Array(16)), iv = crypto.getRandomValues(new Uint8Array(12));
  const c = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, await chiave(password, sale), new TextEncoder().encode(JSON.stringify(dati))));
  const out = new Uint8Array(36 + c.length);
  out.set(new TextEncoder().encode(TESTA)); out.set(sale, 8); out.set(iv, 24); out.set(c, 36);
  if (out.length > MAX) throw new Error("troppo grande");
  return out;
}

/** Errore se la password e' sbagliata, il file e' stato toccato o non e' una copia delle Note. */
export async function decifra(file: Uint8Array, password: string): Promise<Contenuto> {
  if (file.length < 53 || file.length > MAX || new TextDecoder().decode(file.slice(0, 8)) !== TESTA) throw new Error("non e' una copia");
  const chiaro = await crypto.subtle.decrypt({ name: "AES-GCM", iv: file.slice(24, 36) }, await chiave(password, file.slice(8, 24)), file.slice(36));
  const d = JSON.parse(new TextDecoder().decode(chiaro));
  const foto: Record<string, string> = {};
  for (const [id, b] of Object.entries(d?.foto ?? {})) {
    if (!ID.test(id) || typeof b !== "string" || !/^[A-Za-z0-9+/]*={0,2}$/.test(b)) throw new Error("foto");
    foto[id] = b;
  }
  return { note: controlla(d?.note), foto };
}
