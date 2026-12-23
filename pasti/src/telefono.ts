// Le due cose che fa la parte Android: condividere un testo (solo quando tocchi il tasto) e i promemoria.
import { signal } from "@preact/signals";

interface Ponte { condividi(testo: string): void; promemoria(elenco: string): void; notificheOk(): boolean; chiediNotifiche(): void; schermoAcceso(si: boolean): void }
const w = window as unknown as { Telefono?: Ponte; __notifiche?: (ok: boolean) => void };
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
