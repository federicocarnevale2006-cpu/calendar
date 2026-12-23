// Comandi a voce in cucina: dal testo sentito all'azione. Solo logica. Frasi lunghe (chiacchiere) vengono ignorate.
export type Comando = { t: "ingredienti" } | { t: "serve" } | { t: "manca" } | { t: "avanti" } | { t: "indietro" } | { t: "rileggi" } | { t: "ferma"; tutti: boolean } | { t: "timer"; min?: number };

const UNITA = ["zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove"];
const NUMERI: Record<string, number> = Object.fromEntries([
  ...UNITA.map((n, i) => [n, i] as [string, number]), ["un", 1], ["una", 1],
  ...["dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove"].map((n, i) => [n, 10 + i] as [string, number]),
  ...(["venti", "trenta", "quaranta", "cinquanta", "sessanta", "settanta", "ottanta", "novanta"].flatMap((d, i) =>
    UNITA.map((u, j) => [j === 0 ? d : (j === 1 || j === 8 ? d.slice(0, -1) : d) + u, 20 + i * 10 + j] as [string, number]))),
]);

function minuti(f: string): number | undefined {
  if (/\bquarto d ora\b/.test(f)) return 15;
  if (/\bmezz ora\b|\bmezzora\b/.test(f)) return 30;
  const parole = f.split(" "), numero = (p: string) => (/^\d+$/.test(p) ? Number(p) : NUMERI[p]);
  const ore = parole.findIndex((p) => p === "ora" || p === "ore");
  if (ore > 0 && numero(parole[ore - 1]) !== undefined) return numero(parole[ore - 1])! * 60 + (/\be mezz[ao]\b/.test(f) ? 30 : 0);
  // il numero piu' vicino a «minuti», altrimenti il primo che c'e' («timer 5»); «un timer» non e' un numero
  const m = parole.findIndex((p) => p.startsWith("minut"));
  if (m > 0 && numero(parole[m - 1]) !== undefined) return numero(parole[m - 1]);
  return parole.filter((p, i) => !["un", "uno", "una"].includes(p) || parole[i + 1]?.startsWith("minut")).map(numero).find((n) => n !== undefined);
}

export function comando(sentito: string): Comando | null {
  const f = sentito.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, " ").trim();
  if (!f || f.split(" ").length > 7) return null;
  if (/\bingredienti\b/.test(f)) return { t: "ingredienti" };
  if (/\bquanto (tempo )?(ci )?(manca|resta|rimane)\b/.test(f)) return { t: "manca" };
  if (/\b(cosa|che) (mi |ci )?(serve|servira|devo prendere)\b/.test(f)) return { t: "serve" };
  if (/\b(ferma|fermati|fermare|stop|annulla|togli|interrompi|spegni|basta)\b/.test(f)) return { t: "ferma", tutti: /\btutt/.test(f) };
  if (/\btimer\b|\bminut[oi]\b|\bmezz ?ora\b|\bquarto d ora\b/.test(f)) {
    const min = minuti(f);
    return min === undefined ? { t: "timer" } : min >= 1 && min <= 240 ? { t: "timer", min } : null;
  }
  if (/\b(rileggi|rileggimi|ripeti|leggi)\b/.test(f)) return { t: "rileggi" };
  if (/\b(indietro|precedente|torna)\b/.test(f)) return { t: "indietro" };
  if (/\b(avanti|prossimo|successivo|continua|comincia|inizia)\b/.test(f)) return { t: "avanti" };
  // «fatto» e «poi» solo in frasi cortissime, per non scattare mentre si chiacchiera
  if ((f.split(" ").length <= 3 && /\bfatto\b/.test(f)) || /^((ok|e|va bene) )?poi( cosa)?$/.test(f)) return { t: "avanti" };
  return null;
}
