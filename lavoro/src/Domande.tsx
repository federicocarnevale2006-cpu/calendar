// «Da chiedere all'agenzia»: le ore che in busta non ci sono, con il messaggio pronto.
import { useState } from "preact/hooks";
import { Domanda } from "./anno";
import { nomeMese } from "./rapportino";

const n = (x: number) => String(Math.round(x * 100) / 100).replace(".", ",");

function Una({ d }: { d: Domanda }) {
  const [esito, setEsito] = useState("");
  const copia = async () => {
    try { await navigator.clipboard.writeText(d.messaggio); setEsito("Copiato: incollalo nella mail o in chat."); }
    catch { setEsito("Non riesco a copiare: tieni premuto sul testo."); }
  };
  return <div class="domanda">
    <b>{nomeMese(d.mese)}: mancano {n(d.mancano)} ore</b>
    {d.euro > 0 && <small class="nota">almeno {Math.round(d.euro).toLocaleString("it-IT")} € lordi</small>}
    <p class="messaggio">{d.messaggio}</p>
    <button class="pieno" onClick={() => void copia()}>Copia il messaggio</button>
    {esito && <p class="nota" role="status">{esito}</p>}
  </div>;
}

export function Domande({ elenco, saltate, controllate }: { elenco: Domanda[]; saltate: { mese: string; perche: string }[]; controllate: number }) {
  return <section class="carta" aria-label="Da chiedere all'agenzia"><span class="eti">Da chiedere all’agenzia</span>
    {elenco.map((d) => <Una key={d.mese} d={d} />)}
    {!elenco.length && controllate > 0 && <p class="buono">Niente da chiedere: nei mesi controllati non ti mancano ore pagate.</p>}
    {saltate.length > 0 && <p class="nota">Non controllati: {saltate.map((x) => `${nomeMese(x.mese)} (${x.perche})`).join(", ")}.</p>}
  </section>;
}
