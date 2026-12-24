// Copia di sicurezza di Pasti. I dati vengono cifrati QUI, con una chiave ricavata dalla password: il server riceve solo
// un blocco illeggibile (AES-GCM). La password non viene salvata e non esce mai dal telefono.
export const GIRI = 600_000;                       // PBKDF2-SHA256
export const PASSWORD_MIN = 8;
export interface Segreto { s: string; k: string }  // sale e chiave derivata (base64), restano nel telefono

const b64 = (b: ArrayBuffer | Uint8Array) => { const u = new Uint8Array(b as ArrayBuffer); let s = ""; for (let i = 0; i < u.length; i += 0x8000) s += String.fromCharCode(...u.subarray(i, i + 0x8000)); return btoa(s); };
const byte = (s: string) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));

export async function deriva(password: string, sale?: string): Promise<Segreto> {
  const s = sale ? byte(sale) : crypto.getRandomValues(new Uint8Array(16));
  const base = await crypto.subtle.importKey("raw", new TextEncoder().encode(password.normalize("NFC")), "PBKDF2", false, ["deriveBits"]);
  const k = await crypto.subtle.deriveBits({ name: "PBKDF2", hash: "SHA-256", salt: s, iterations: GIRI }, base, 256);
  return { s: b64(s), k: b64(k) };
}

const chiaveAes = (k: string, uso: "encrypt" | "decrypt") => crypto.subtle.importKey("raw", byte(k), "AES-GCM", false, [uso]);

export async function cifra(testo: string, x: Segreto): Promise<string> {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const c = await crypto.subtle.encrypt({ name: "AES-GCM", iv }, await chiaveAes(x.k, "encrypt"), new TextEncoder().encode(testo));
  return JSON.stringify({ v: 1, s: x.s, iv: b64(iv), c: b64(c) });
}

/** null se la password e' sbagliata o il blocco non e' una copia integra. */
export async function decifra(blocco: string, password: string): Promise<{ testo: string; segreto: Segreto } | null> {
  try {
    const j = JSON.parse(blocco);
    if (j?.v !== 1 || [j.s, j.iv, j.c].some((x) => typeof x !== "string")) return null;
    const segreto = await deriva(password, j.s);
    const p = await crypto.subtle.decrypt({ name: "AES-GCM", iv: byte(j.iv) }, await chiaveAes(segreto.k, "decrypt"), byte(j.c));
    return { testo: new TextDecoder().decode(p), segreto };
  } catch { return null; }
}

export const CODICE_OK = /^[A-Za-z0-9+/]{43}=$/;          // 32 byte in base64: il codice di recupero

/** Apre la copia col codice di recupero (la chiave stessa), per chi ha dimenticato la password. */
export async function decifraConChiave(blocco: string, k: string): Promise<string | null> {
  try {
    const j = JSON.parse(blocco);
    if (!CODICE_OK.test(k) || j?.v !== 1 || typeof j.iv !== "string" || typeof j.c !== "string") return null;
    return new TextDecoder().decode(await crypto.subtle.decrypt({ name: "AES-GCM", iv: byte(j.iv) }, await chiaveAes(k, "decrypt"), byte(j.c)));
  } catch { return null; }
}

export async function impronta(testo: string): Promise<string> {
  return b64(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(testo)));
}

const tipo = (x: unknown) => (Array.isArray(x) ? "elenco" : x === null ? "nullo" : typeof x);

/** Dal testo decifrato tiene solo i campi conosciuti e del tipo giusto. null se non e' una copia di Pasti. */
export function leggiContenuto(testo: string, vuoti: Record<string, unknown>): Record<string, unknown> | null {
  try {
    const j = JSON.parse(testo);
    if (j?.app !== "pasti" || j.f !== 1 || tipo(j.dati) !== "object") return null;
    return Object.fromEntries(Object.keys(vuoti).filter((n) => Object.hasOwn(j.dati, n) && tipo(j.dati[n]) === tipo(vuoti[n])).map((n) => [n, j.dati[n]]));
  } catch { return null; }
}
