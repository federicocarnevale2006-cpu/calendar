// Riepilogo dell'anno: totali in alto, poi un mese per riga con le ore a barre. Toccando un mese si aprono i suoi giorni.
import { Mese } from "./anno";
import { nomeMese } from "./rapportino";
import { useScorri } from "./ui";

const n = (x: number) => (Math.round(x * 100) / 100).toLocaleString("it-IT");
const soldi = (x: number) => Math.round(x).toLocaleString("it-IT", { useGrouping: true }) + " €";

export function Anno({ anno, mesi, cambia, apri }: { anno: number; mesi: Mese[]; cambia: (a: number) => void; apri: (m: string) => void }) {
  const ore = mesi.reduce((s, m) => s + m.ord + m.str, 0), str = mesi.reduce((s, m) => s + m.str, 0);
  const netto = mesi.reduce((s, m) => s + (m.netto ?? 0), 0), stimati = mesi.filter((m) => m.netto !== undefined && !m.vero).length;
  const massimo = Math.max(1, ...mesi.map((m) => m.ord + m.str));
  useScorri((v) => cambia(anno + v));
  return <>
    <div class="mese"><button aria-label="Anno prima" onClick={() => cambia(anno - 1)}>‹</button><b>{anno}</b><button aria-label="Anno dopo" onClick={() => cambia(anno + 1)}>›</button></div>
    {mesi.length === 0 ? <p class="nota">Ancora niente per il {anno}.</p> : <>
      <section class="eroe" aria-label="Totale dell'anno">
        <span>Netto del {anno}</span><strong>{netto ? (stimati ? "circa " : "") + soldi(netto) : "—"}</strong>
        <small>{stimati ? `${stimati === 1 ? "1 mese è stimato" : `${stimati} mesi sono stimati`}, gli altri dalle buste` : "tutto dalle buste paga"}</small>
        <div class="numeri"><div><b>{ore ? n(ore) : "—"}</b>ore totali</div><div class="ord"><b>{ore ? n(ore - str) : "—"}</b>ordinarie</div><div class="piu"><b>{ore ? n(str) : "—"}</b>straordinari</div></div>
      </section>
      <p class="legenda"><i class="o" />ordinarie<i class="s" />straordinari</p>
      <div class="elenco">{mesi.slice().reverse().map((m) => <button class="mesi" onClick={() => apri(m.mese)}>
        <span><b>{nomeMese(m.mese)}</b>{m.inCorso && <small>in corso</small>}</span>
        <span class="soldi">{m.netto !== undefined ? soldi(m.netto) : "—"}<small>{m.netto === undefined ? "" : m.vero ? "in busta" : "stima"}</small></span>
        {m.turni ? <><span class="barre" aria-hidden="true">{m.ord > 0 && <i class="o" style={{ width: `${m.ord / massimo * 100}%` }} />}{m.str > 0 && <i class="s" style={{ width: `${m.str / massimo * 100}%` }} />}</span>
          <small class="sotto">{n(m.ord + m.str)} h · {n(m.str)} straordinari</small></> : <small class="sotto">Turni non presenti: richiedi la mail di quel mese</small>}
      </button>)}</div>
      <p class="nota">Tocca un mese per vedere i suoi giorni.</p>
    </>}
  </>;
}
