// Le cose che fa la parte Android: scegliere un PDF, salvarlo o condividerlo, il promemoria di fine mese.
export type Scelta = "busta" | "modulo" | "copia";
interface Ponte {
  apri(): void;
  scegliPdf(tipo: string): void; salva(nome: string, b64: string): void; condividi(nome: string, b64: string): void;
  promemoria(si: boolean): void; avvisi(voci: string, mostraOre: boolean): void; confermati(): string; prova(): void; notificheOk(): boolean; chiediNotifiche(): void; tema(scuro: boolean): void; statoAvvisi?(): string; impostazioniApp?(): void; orizzontale(si: boolean): void;
}
const w = window as unknown as { Telefono?: Ponte; __pdf?: (tipo: string, b64: string) => void; __salvato?: (ok: boolean) => void };
export const inB64 = (u: Uint8Array) => { let s = ""; for (let i = 0; i < u.length; i += 0x8000) s += String.fromCharCode(...u.subarray(i, i + 0x8000)); return btoa(s); };
export const daB64 = (s: string) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
export function quandoPdf(f: (tipo: Scelta, dati: Uint8Array | null) => void) { w.__pdf = (tipo, b64) => f(tipo as Scelta, b64 ? daB64(b64) : null); }
export function quandoSalvato(f: (ok: boolean) => void) { w.__salvato = f; }
export const scegliPdf = (t: Scelta) => w.Telefono?.scegliPdf(t);
export const apri = () => w.Telefono?.apri();
export let ultimoNome = "";
export const salva = (nome: string, dati: Uint8Array) => { ultimoNome = nome; w.Telefono?.salva(nome, inB64(dati)); };
export const condividi = (nome: string, dati: Uint8Array) => w.Telefono?.condividi(nome, inB64(dati));
export const impostaPromemoria = (si: boolean) => w.Telefono?.promemoria(si);
export const impostaAvvisi = (voci: string[], mostraOre: boolean) => w.Telefono?.avvisi(voci.join(","), mostraOre);
export const presiConfermati = () => (w.Telefono?.confermati() ?? "").split(",").filter(Boolean);
export const provaNotifica = () => w.Telefono?.prova();
export function quandoToccata(f: () => void) { (w as unknown as { __oggi?: () => void }).__oggi = f; }
export const notificheOk = () => w.Telefono?.notificheOk() ?? true;
export const chiediNotifiche = () => w.Telefono?.chiediNotifiche();
export const orizzontale = (si: boolean) => w.Telefono?.orizzontale(si);
export interface StatoAvvisi { notifiche: boolean; esatta: boolean; batteria: boolean; prossima: number; arrivata: number }
export function statoAvvisi(): StatoAvvisi | null { try { return JSON.parse(w.Telefono?.statoAvvisi?.() || "null"); } catch { return null; } }
export const impostazioniApp = () => w.Telefono?.impostazioniApp?.();
export const temaBarre = (scuro: boolean) => w.Telefono?.tema(scuro);
