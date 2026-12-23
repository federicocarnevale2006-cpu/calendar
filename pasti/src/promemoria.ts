// Promemoria la sera prima di un pasto al lavoro. Calcolati qui, mostrati dal telefono: non passa niente da internet.
import { avanzo, perId, Piano, Quale } from "./plan";
import { piu } from "./shifts";

export function promemoria(piano: Piano, giorni: string[], ora: number, adesso: number): string {
  const righe: string[] = [];
  for (const d of giorni) {
    const quando = new Date(`${d}T${String(ora).padStart(2, "0")}:00:00`).getTime(), dom = piu(d, 1);
    if (!(quando > adesso)) continue;
    const prepara: string[] = [], porta: string[] = [], scongela: string[] = [];
    for (const q of ["pranzo", "cena"] as Quale[]) {
      const p = piano[dom]?.[q], r = p && perId(p.id);
      if (p?.w && r) (p.pronto?.dove === "freezer" ? scongela : p.pronto || avanzo(piano, dom, q) ? porta : prepara).push(r.nome);
    }
    const parti = [scongela.length ? "sposta dal freezer al frigo " + scongela.join(" e ") : "", prepara.length ? "prepara " + prepara.join(" e ") : "", porta.length ? "porta " + porta.join(" e ") + " (già pronto)" : ""].filter(Boolean);
    if (parti.length) righe.push(`${quando}\tDomani mangi al lavoro: ${parti.join(", ")}`.slice(0, 180) + ". Prendi le posate.");
  }
  return righe.join("\n");
}
