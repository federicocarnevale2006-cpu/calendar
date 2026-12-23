// Le due cose che fa la parte Android: condividere un testo (solo quando tocchi il tasto) e i promemoria.
import { signal } from "@preact/signals";
import { RICETTE } from "./edizione";

interface Ponte { condividi(testo: string): void; promemoria(elenco: string): void; notificheOk(): boolean; chiediNotifiche(): void; schermoAcceso(si: boolean): void; timer(id: number, fine: number, nome: string): void; annullaTimer(id: number): void; leggi(testo: string): void; taci(): void; ascolta(si: boolean): void }
const w = window as unknown as { Telefono?: Ponte; __notifiche?: (ok: boolean) => void; __voce?: (ok: boolean) => void; __ascolto?: (s: string) => void; __sentito?: (s: string) => void };
export const notificheOk = signal(w.Telefono ? w.Telefono.notificheOk() : true);
w.__notifiche = (ok) => { notificheOk.value = ok; };
export const rileggiPermesso = () => { if (w.Telefono) notificheOk.value = w.Telefono.notificheOk(); };
export const chiediNotifiche = () => w.Telefono?.chiediNotifiche();
export const mandaPromemoria = (elenco: string) => w.Telefono?.promemoria(elenco);
export async function condividi(testo: string): Promise<string> {
  if (w.Telefono) { w.Telefono.condividi(testo); return ""; }
  // iPhone e altri: menu «Condividi» del sistema (sceglie la persona chi tocca il tasto); altrimenti si copia
  if (typeof navigator.share === "function") { try { await navigator.share({ text: testo }); return ""; } catch (e) { if ((e as Error).name === "AbortError") return ""; } }
  try { await navigator.clipboard.writeText(testo); return "Lista copiata."; } catch { return "Non riesco a condividere."; }
}
/** Tiene lo schermo acceso finche' non si chiama la funzione restituita. */
export function schermoAcceso(): () => void {
  if (w.Telefono) { w.Telefono.schermoAcceso(true); return () => w.Telefono?.schermoAcceso(false); }
  // iPhone e altri: il blocco del sistema, che si perde quando si esce dalla pagina e va richiesto di nuovo
  let blocco: { release(): Promise<void> } | undefined, finito = false;
  const chiedi = async () => {
    try {
      const b = await (navigator as unknown as { wakeLock?: { request(t: "screen"): Promise<{ release(): Promise<void> }> } }).wakeLock?.request("screen");
      if (finito) void b?.release(); else blocco = b;
    } catch { /* non permesso: lo schermo si spegne come sempre */ }
  };
  const torna = () => { if (!document.hidden) void chiedi(); };
  document.addEventListener("visibilitychange", torna);
  void chiedi();
  return () => { finito = true; document.removeEventListener("visibilitychange", torna); void blocco?.release(); };
}
// timer che avvisano anche ad app chiusa: solo Android, non nell'edizione «Ricette» (che non ha notifiche)
export const timerFuori = !RICETTE && !!w.Telefono;
export const programmaTimer = (id: number, fine: number, nome: string) => { if (timerFuori) w.Telefono?.timer(id, fine, nome); };
export const annullaTimer = (id: number) => { if (timerFuori) w.Telefono?.annullaTimer(id); };
/** Lettura ad alta voce: solo voci italiane che funzionano sul telefono, senza internet. */
export const voceOk = signal(true);
w.__voce = (ok) => { voceOk.value = ok; };
export function leggi(testo: string) {
  if (w.Telefono) { w.Telefono.leggi(testo); return; }
  const s = (window as unknown as { speechSynthesis?: SpeechSynthesis }).speechSynthesis;
  const voce = s?.getVoices().find((v) => v.lang.toLowerCase().startsWith("it") && v.localService);
  if (!s || !voce) { voceOk.value = false; return; }
  voceOk.value = true; s.cancel();
  const u = new SpeechSynthesisUtterance(testo); u.voice = voce; u.lang = voce.lang; s.speak(u);
}
export function taci() {
  if (w.Telefono) w.Telefono.taci();
  else (window as unknown as { speechSynthesis?: SpeechSynthesis }).speechSynthesis?.cancel();
}
/** Comandi a voce: solo Android (edizione normale), con il riconoscimento del telefono che non usa la rete. */
export const ascoltoPossibile = !RICETTE && !!w.Telefono;
export const statoAscolto = signal("");            // "", "ascolto", "permesso", "manca", "lingua", "errore"
w.__ascolto = (s) => { statoAscolto.value = s; };
export function ascolta(sentito: (frasi: string[]) => void): () => void {
  if (!ascoltoPossibile) return () => {};
  w.__sentito = (s) => sentito(String(s).split("\n"));
  w.Telefono?.ascolta(true);
  return () => { w.__sentito = undefined; statoAscolto.value = ""; w.Telefono?.ascolta(false); };
}
