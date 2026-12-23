// Timer della cucina: restano mentre si cambia schermata, suonano e fanno vibrare finche' non si tocca «Ferma».
// Funzionano con l'app aperta (in modalita' cucina lo schermo resta acceso); contano sull'orologio, non sui tic.
import { signal } from "@preact/signals";
import { restano, Timer } from "./cucina";

export const timers = signal<Timer[]>([]);
const ora = signal(Date.now());
let prossimo = 1, giro = 0, audio: AudioContext | undefined;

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
  if (timers.value.some((t) => t.fine <= ora.value)) suona();
}
export function avvia(nome: string, minuti: number) {
  // l'audio si puo' accendere solo mentre si tocca un tasto
  try { audio = audio || new AudioContext(); void audio.resume(); } catch { /* senza suono: restano vibrazione e scritta */ }
  ora.value = Date.now();
  timers.value = [...timers.value, { id: prossimo++, nome, fine: ora.value + minuti * 60000 }];
  if (!giro) giro = setInterval(tic, 1000) as unknown as number;
}
export function ferma(id: number) {
  timers.value = timers.value.filter((t) => t.id !== id);
  if (!timers.value.length) { clearInterval(giro); giro = 0; try { navigator.vibrate?.(0); } catch { /* niente */ } }
}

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
    </div>
  );
}
