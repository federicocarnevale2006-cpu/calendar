// «Che orario hai fatto oggi?»: quando chiedere e quali giorni aspettano risposta. Funzioni pure, provate in tests/.
import type { Giorno } from "./ore";

export const ORA_RIPOSO = 20 * 60;          // senza turno si chiede alle 20
const DOPO = 10;                            // col turno, 10 minuti dopo l'ultima uscita

/** Istante (ora del telefono) in cui chiedere conferma di un giorno. */
export function quandoChiedere(g: Giorno): number {
  const [a, m, d] = g.day.split("-").map(Number);
  const fine = g.fasce.length ? g.fasce[g.fasce.length - 1][1] + DOPO : ORA_RIPOSO;
  return new Date(a, m - 1, d, 0, fine).getTime();
}
const serve = (g: Giorno, riposi: boolean) => !g.corretto && (riposi || g.tipo !== "riposo");

/** Giorni gia' finiti e senza risposta, dal piu' vecchio. */
export const daConfermare = (giorni: Giorno[], dal: string, adesso: number, riposi: boolean) =>
  giorni.filter((g) => g.day >= dal && serve(g, riposi) && quandoChiedere(g) <= adesso);

/** Le prossime notifiche: solo istanti, nessun dato del turno. */
export const prossimiAvvisi = (giorni: Giorno[], adesso: number, riposi: boolean) =>
  giorni.filter((g) => serve(g, riposi)).map(quandoChiedere).filter((t) => t > adesso).sort((x, y) => x - y).slice(0, 90);
