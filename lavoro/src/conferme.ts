// «Che orario hai fatto oggi?»: quando chiedere e quali giorni aspettano risposta. Funzioni pure, provate in tests/.
import type { Giorno } from "./ore";

const hhmm = (m: number) => String(Math.floor(m / 60) * 100 + (m % 60)).padStart(4, "0");
/** Quello che si conferma di un giorno: tipo e orari. Se cambia, la conferma data dalla notifica non vale piu'. */
export const firma = (g: Giorno) => `${g.day.replace(/-/g, "")}:${g.tipo}:${g.fasce.map(([a, b]) => `${hhmm(a)}-${hhmm(b)}`).join("+")}`;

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

/** Le prossime notifiche («istante:giorno:tipo:orari»): restano nella memoria privata del telefono. */
export const prossimiAvvisi = (giorni: Giorno[], adesso: number, riposi: boolean) =>
  giorni.filter((g) => serve(g, riposi)).map((g) => [quandoChiedere(g), g] as const).filter(([t]) => t > adesso)
    .sort((x, y) => x[0] - y[0]).slice(0, 90).map(([t, g]) => `${t}:${firma(g)}`);

/** Cose da guardare prima di mandare il foglio. */
export function daControllare(giorni: Giorno[], dal: string, adesso: number, oreGiorno: number) {
  const out: { day: string; perche: string }[] = [];
  for (const g of giorni) {
    if (quandoChiedere(g) > adesso) continue;
    const h = g.fasce.reduce((s, [a, b]) => s + b - a, 0) / 60;
    const perche = g.tipo === "ignoto" ? "turno non arrivato"
      : h > 10 ? "più di 10 ore"
      : g.tipo === "lavoro" && h < oreGiorno ? `meno di ${oreGiorno} ore: il resto va in permesso`
      : !g.corretto && g.day >= dal ? "non confermato" : "";
    if (perche) out.push({ day: g.day, perche });
  }
  return out;
}

/** Straordinari che risultano nell'app e non in busta; gli euro sono il minimo lordo (maggiorazione piu' bassa). */
export function mancanti(giorni: Giorno[], pagate: number | undefined, p: { oraria: number; perc1: number; perc2: number }) {
  if (pagate === undefined || giorni.filter((g) => g.tipo === "ignoto").length >= giorni.length / 3) return null;
  const nostre = Math.round(giorni.reduce((s, g) => s + g.str + g.fest, 0) * 100) / 100, ore = Math.round((nostre - pagate) * 100) / 100;
  return { nostre, ore, euro: ore > 0 && p.oraria ? Math.round(ore * p.oraria * (1 + Math.min(p.perc1, p.perc2) / 100) * 100) / 100 : 0 };
}
