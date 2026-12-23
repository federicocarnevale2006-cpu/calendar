// Timer della cucina: restano mentre si cambia schermata (e se l'app viene chiusa), suonano finche' non si tocca «Ferma».
// Con Pasti aperta suona la pagina; con Pasti chiusa o in secondo piano avvisa il telefono (solo Android, edizione normale).
import { signal } from "@preact/signals";
import { restano, Timer } from "./cucina";
import { annullaTimer, chiediNotifiche, notificheOk, programmaTimer, timerFuori } from "./telefono";

function salvati(): Timer[] {
  try { return (JSON.parse(localStorage.getItem("pasti-timer") || "[]") as Timer[]).filter((t) => t.fine > Date.now() - 3600000); } catch { return []; }
}
export const timers = signal<Timer[]>(salvati());
const ora = signal(Date.now());
let giro = 0, audio: AudioContext | undefined, tocchi = 0, rado = false;
/** Mentre il telefono ascolta i comandi, l'allarme suona ogni 4 secondi: cosi' si riesce a dire «ferma». */
export const suonaRado = (si: boolean) => { rado = si; };
/** L'audio si puo' accendere solo mentre si tocca un tasto: lo si prepara al primo tocco, per i timer avviati a voce. */
export function preparaAudio() { try { audio = audio || new AudioContext(); void audio.resume(); } catch { /* senza suono: restano vibrazione e scritta */ } }

function cambia(l: Timer[]) {
  timers.value = l;
  try { localStorage.setItem("pasti-timer", JSON.stringify(l)); } catch { /* */ }
  if (l.length && !giro) giro = setInterval(tic, 1000) as unknown as number;
  if (!l.length) { clearInterval(giro); giro = 0; }
}
function suona() {
  try { navigator.vibrate?.([400, 200, 400]); } catch { /* senza vibrazione */ }
  if (!audio) return;
  for (const da of [0, 0.25, 0.5]) {
    const o = audio.createOscillator(), g = audio.createGain();
    o.frequency.value = 880; g.gain.value = 0.4; o.connect(g); g.connect(audio.destination);
    o.start(audio.currentTime + da); o.stop(audio.currentTime + da + 0.15);
  }
}
function tic() {
  ora.value = Date.now();
  if (timers.value.some((t) => t.fine <= ora.value) && (!rado || tocchi++ % 4 === 0)) suona();
}
export function avvia(nome: string, minuti: number) {
  preparaAudio();
  ora.value = Date.now();
  const t = { id: (timers.value.reduce((m, x) => Math.max(m, x.id), Math.floor(ora.value / 1000) % 1000000000)) + 1, nome, fine: ora.value + minuti * 60000 };
  cambia([...timers.value, t]);
  if (timerFuori && !notificheOk.value) chiediNotifiche();
  programmaTimer(t.id, t.fine, t.nome);
}
export function ferma(id: number) {
  cambia(timers.value.filter((t) => t.id !== id));
  annullaTimer(id);
  if (!timers.value.length) try { navigator.vibrate?.(0); } catch { /* niente */ }
}
cambia(timers.value);

export function Timers() {
  if (!timers.value.length) return null;
  return (
    <div class="timers" aria-live="polite">
      {timers.value.map((t) => {
        const finito = t.fine <= ora.value;
        return (
          <div class={finito ? "timer finito" : "timer"}>
            <span class="cresci"><b>{finito ? "Tempo!" : restano(t.fine, ora.value)}</b> <small>{t.nome}</small></span>
            <button onClick={() => ferma(t.id)}>{finito ? "Ferma" : "Annulla"}</button>
          </div>
        );
      })}
      {timerFuori && !notificheOk.value && <div class="timer"><small>Notifiche bloccate: il timer suona solo con Pasti aperta.</small></div>}
    </div>
  );
}
