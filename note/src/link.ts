// I link scritti in una nota. Niente anteprime scaricate: l'app non va su internet per le tue note.
const SITO = /(?<![\p{L}\p{N}@._/-])(?:https?:\/\/|www\.|(?:[a-z0-9-]+\.)+(?:it|com|net|org|eu|io|app|info|cloud|microsoft|tv|me)(?![\p{L}\p{N}_-]))[^\s<>"']*/giu;
export interface Link { url: string; sito: string }

export function trovaLink(testo: string, quanti = 5): Link[] {
  const out: Link[] = [];
  for (const m of testo.matchAll(SITO)) {
    const t = m[0].replace(/[.,;:!?)\]}»]+$/, "");
    if (/^[^/?#]*@/.test(t.replace(/^https?:\/\//i, ""))) continue;          // email, o indirizzi che nascondono il sito vero
    let u: URL;
    try { u = new URL(/^https?:\/\//i.test(t) ? t : "https://" + t); } catch { continue; }
    if (!u.hostname.includes(".") || u.username || u.password || u.href.length > 4000) continue;
    if (!out.some((l) => l.url === u.href)) out.push({ url: u.href, sito: u.hostname.replace(/^www\./, "") });
    if (out.length === quanti) break;
  }
  return out;
}
