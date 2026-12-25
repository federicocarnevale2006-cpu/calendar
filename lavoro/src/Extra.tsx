// «Se faccio ore in più»: quanto netto aggiungono al mese che si sta guardando.
import { useState } from "preact/hooks";
import { Giorno, Paga, inPiu } from "./ore";

export function Extra({ giorni, paga }: { giorni: Giorno[]; paga: Paga }) {
  const [ore, setOre] = useState(10);
  const [festivo, setFestivo] = useState(false);
  const x = inPiu(giorni, paga, ore, festivo);
  const soldi = (v: number) => Math.round(v).toLocaleString("it-IT") + " €";
  return <section class="carta extra" aria-label="Ore in più"><span class="eti">Se faccio ore in più</span>
    <div class="passo">
      <button aria-label="Un'ora in meno" disabled={ore <= 1} onClick={() => setOre(ore - 1)}>−</button>
      <b>{ore} {ore === 1 ? "ora" : "ore"}</b>
      <button aria-label="Un'ora in più" disabled={ore >= 100} onClick={() => setOre(ore + 1)}>+</button>
    </div>
    <div class="scelta">{([[false, "Giorni normali"], [true, "Domenica o festivo"]] as const).map(([v, t]) =>
      <button class={festivo === v ? "on" : ""} aria-pressed={festivo === v} onClick={() => setFestivo(v)}>{t}</button>)}</div>
    {paga.oraria ? <><strong>+ circa {soldi(x.netto)} netti</strong><small class="nota">{soldi(x.lordo)} lordi, in più rispetto a questo mese</small></>
      : <p class="nota">Aggiungi una busta paga in «Buste» per vedere quanto sono.</p>}
  </section>;
}
