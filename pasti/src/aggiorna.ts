// Aggiornamento dell'app: il lavoro vero (scaricare e controllare) lo fa la parte Android.
import { signal } from "@preact/signals";
import { RICETTE } from "./edizione";

export type Stato = "" | "nuova" | "scarico" | "permesso" | "aperto" | "aggiornata" | "senzarete" | "rifiutato" | "errore";
export const agg = signal<{ stato: Stato; build: number; nuova: number }>({ stato: "", build: 0, nuova: 0 });
export const rimandato = signal(false);

interface Ponte { controlla(): void; installa(): void }
const w = window as unknown as { Aggiorna?: Ponte; __aggiorna?: (s: Stato, b: number) => void };
w.__aggiorna = (stato, build) => {
  // «nuova» resta segnata anche se poi qualcosa va storto, cosi' si puo' riprovare
  const nuova = stato === "aggiornata" ? 0 : build || agg.value.nuova;
  agg.value = { stato, build, nuova };
};
let ultimo = 0;
export function controllaAggiornamento(subito = false) {
  if (RICETTE || !w.Aggiorna || (!subito && Date.now() - ultimo < 300000)) return;
  if (!subito && agg.value.stato === "scarico") return;                    // non si disturba uno scaricamento in corso
  ultimo = Date.now();
  w.Aggiorna.controlla();
}
export const installa = () => w.Aggiorna?.installa();
export const TESTO: Record<Stato, string> = {
  "": "", nuova: "Si scarica qui dentro, viene controllata e poi Android ti chiede di installarla. I tuoi dati restano.",
  scarico: "Scaricamento e controllo…", permesso: "Consenti l'installazione da Pasti, torna indietro e tocca di nuovo.",
  aperto: "Conferma l'installazione nella schermata di Android.", aggiornata: "Hai già l'ultima versione.",
  senzarete: "Non riesco a controllare: riprova con la rete.", rifiutato: "Il file non ha superato i controlli: NON installato.",
  errore: "Scaricamento non riuscito: riprova.",
};
