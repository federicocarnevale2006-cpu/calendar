// Quello che fa la parte Android: archivio cifrato, foto, dettatura, promemoria, Calendario.
interface Ponte {
  leggi(): string; scrivi(json: string): boolean;
  scegliFoto(): void; scattaFoto(): void; togliFoto(id: string): void; fotoB64(id: string): string; mettiFoto(id: string, b64: string): boolean;
  salvaCopia(nome: string, b64: string): void; scegliCopia(): void;
  calendario(titolo: string, giorno: string, ora: string): boolean; condividi(testo: string): void; apri(url: string): void;
  detta(si: boolean): void; promemoria(json: string): void; daAprire(): string;
  notificheOk(): boolean; chiediNotifiche(): void; tema(scuro: boolean): void;
}
type Finestra = { Telefono?: Ponte; __foto?: (id: string) => void; __copia?: (b64: string) => void; __salvato?: (ok: boolean) => void;
  __voce?: (t: string) => void; __voceStato?: (s: string) => void; __apri?: () => void; __indietro?: () => boolean };
export const w = window as unknown as Finestra;
export const tel = () => w.Telefono;
export const inB64 = (u: Uint8Array) => { let s = ""; for (let i = 0; i < u.length; i += 0x8000) s += String.fromCharCode(...u.subarray(i, i + 0x8000)); return btoa(s); };
export const daB64 = (s: string) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
