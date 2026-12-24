// Dal turno del giorno a "dove e quando mangio". Funzioni pure, provate in tests/.
export type Fasce = string[];                       // ["08:00-12:00","12:30-16:30"]; [] = riposo
export interface Giorno { tipo: "ignoto" | "riposo" | "lavoro"; testo: string; pranzoAlLavoro: boolean; cenaAlLavoro: boolean; pausa: string; nota: string }

const min = (s: string) => Number(s.slice(0, 2)) * 60 + Number(s.slice(3, 5));
const hm = (m: number) => `${Math.floor(m / 60)}:${String(m % 60).padStart(2, "0")}`;
const RE = /^([01]\d|2[0-3]):[0-5]\d-([01]\d|2[0-3]):[0-5]\d$/;

export function analizza(fasce: Fasce | undefined): Giorno {
  const g: Giorno = { tipo: "ignoto", testo: "Turno non ancora arrivato", pranzoAlLavoro: false, cenaAlLavoro: false, pausa: "", nota: "" };
  if (!fasce) return g;
  if (!fasce.length) return { ...g, tipo: "riposo", testo: "Riposo" };
  // fasce attaccate o sovrapposte diventano una sola: senza stacco non c'e' pausa
  const t: [number, number][] = [];
  for (const f of fasce.filter((x) => RE.test(x)).sort()) {
    const a = min(f.slice(0, 5)); let b = min(f.slice(6));
    if (b <= a) b += 1440;
    const l = t[t.length - 1];
    if (l && a - l[1] < 15) l[1] = Math.max(l[1], b); else t.push([a, b]);
  }
  if (!t.length) return g;
  g.tipo = "lavoro";
  g.testo = t.map(([a, b]) => `${hm(a % 1440)}–${b % 1440 ? hm(b % 1440) : "24:00"}`).join(" · ");
  for (let k = 1; k < t.length; k++) {
    const da = t[k - 1][1], a = t[k][0];
    const testo = `Pausa ${hm(da)}–${hm(a)}`;
    if (da >= 660 && da <= 900) { g.pranzoAlLavoro = true; g.pausa = testo; }        // 11:00-15:00
    else if (da >= 1080 && da <= 1290) { g.cenaAlLavoro = true; g.pausa = testo; }   // 18:00-21:30
  }
  const fine = t[t.length - 1][1];
  if (!g.cenaAlLavoro && t[0][0] <= 1200 && fine >= 1260) g.nota = "Turno di sera: cena prima o dopo, meglio un piatto veloce.";
  return g;
}

export const ymd = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
export const piu = (day: string, n: number) => { const d = new Date(day + "T12:00:00"); d.setDate(d.getDate() + n); return ymd(d); };
