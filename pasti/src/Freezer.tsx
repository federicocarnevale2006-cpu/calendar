// Schermata «Nel freezer».
import { avvisi, freezer } from "./store";
import { daGiorni, mangia, porzioni, PRESTO, togli, TRE_MESI } from "./freezer";
import { perId } from "./plan";
import { ymd } from "./shifts";
import { RICETTE } from "./edizione";

export function Freezer({ foto, apri }: { foto: (id: string) => string; apri: (id: string) => void }) {
  const oggi = ymd(new Date()), l = [...freezer.value].sort((a, b) => a.il.localeCompare(b.il));
  return (
    <>
      <button class="link indietro" onClick={() => history.back()}>‹ Indietro</button>
      <header><small>{porzioni(l)} {porzioni(l) === 1 ? "porzione" : "porzioni"}, prima le più vecchie</small><h1>Nel freezer</h1></header>
      {!l.length && <div class="carta">Ancora niente. Quando cucini un piatto che si può congelare, tocca «Metti nel freezer» nella ricetta.</div>}
      {l.map((x) => {
        const r = perId(x.id), g = daGiorni(x.il, oggi);
        if (!r) return null;
        return (
          <div class="carta ghiaccio">
            <button class="piatto riga0" onClick={() => apri(r.id)}>
              {foto(r.id) && <img class="mini" src={foto(r.id)} alt="" loading="lazy" />}
              <span class="cresci"><b>{r.nome}</b><small>{x.n} {x.n === 1 ? "porzione" : "porzioni"} · {g <= 0 ? "congelato oggi" : g === 1 ? "da ieri" : `da ${g} giorni`}</small></span>
            </button>
            {g >= PRESTO && <p class="nota"><b>{g >= TRE_MESI ? "Oltre 3 mesi: controllalo bene, la qualità cala." : "Da mangiare presto."}</b></p>}
            <div class="filtri">
              <button onClick={() => { freezer.value = mangia(freezer.value, x.k); }}>Ne ho presa 1</button>
              <button onClick={() => { freezer.value = togli(freezer.value, x.k); }}>Togli tutto</button>
            </div>
          </div>
        );
      })}
      {l.length > 0 && !RICETTE && !avvisi.value.on && <p class="nota">Per essere avvisato quando un piatto è lì da {PRESTO} giorni, attiva i promemoria nelle Opzioni.</p>}
    </>
  );
}
