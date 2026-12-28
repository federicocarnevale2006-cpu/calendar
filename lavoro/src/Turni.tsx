// I giorni del mese, settimana per settimana.
import { useEffect, useState } from "preact/hooks";
import * as S from "./store";
import { Giorno, ymd } from "./ore";
import { MESI } from "./busta";
import { Modifica, NOME, SETTIMANA, testoFasce } from "./Giorno";
import { Extra } from "./Extra";
import { Mese, Scheda, n } from "./ui";

/** Settimane da lunedì a domenica, tagliate ai bordi del mese. */
function settimane(giorni: Giorno[]) {
  const out: Giorno[][] = [];
  for (const g of giorni) { if (!out.length || new Date(g.day + "T12:00:00").getDay() === 1) out.push([]); out[out.length - 1].push(g); }
  return out;
}

export function Turni({ mese, cambia }: { mese: string; cambia: (m: string) => void }) {
  const giorni = S.giorniMese(mese), oggi = ymd(new Date());
  const [apri, setApri] = useState("");
  const [piu, setPiu] = useState(false);
  const [cerca, setCerca] = useState(0);
  useEffect(() => { if (cerca) document.querySelector(".riga.oggi")?.scrollIntoView({ block: "center" }); }, [cerca, mese]);
  const ignoti = giorni.filter((g) => g.tipo === "ignoto").length;
  return <>
    <Mese mese={mese} cambia={cambia} />
    <div class="due-tasti"><button onClick={() => { cambia(S.meseOra()); setCerca(cerca + 1); }}>Vai a oggi</button><button class="pieno" onClick={() => setPiu(true)}>+ Ore in più</button></div>
    {ignoti > 0 && <p class="nota">{ignoti} giorni senza turno: toccali per scriverli.</p>}
    <div class="elenco">{settimane(giorni).map((s) => <>
      <p class="settimana"><span>{s.length > 1 && `${Number(s[0].day.slice(8))}–`}{Number(s[s.length - 1].day.slice(8))} {MESI[Number(mese.slice(5)) - 1]}</span><span>{n(s.reduce((x, g) => x + g.ord + g.str + g.fest, 0))} ore</span></p>
      {s.map((g) => { const d = new Date(g.day + "T12:00:00"), h = g.ord + g.str + g.fest; return (
        <button class={"riga " + g.tipo + (g.str + g.fest ? " piu" : "") + (g.day === oggi ? " oggi" : "")} onClick={() => setApri(g.day)}>
          <span class={"data" + (g.festivo ? " festa" : "")}><b>{d.getDate()}</b>{SETTIMANA[d.getDay()]}</span>
          <i class="barra" aria-hidden="true" />
          <span class="cosa">{g.fasce.length ? testoFasce(g.fasce) : NOME[g.tipo]}{g.fasce.length > 0 && g.permesso > 0 && <small>{n(g.permesso)} h di permesso</small>}{g.notte > 0 && <small>{n(g.notte)} h notturne</small>}{g.corretto && <small>{g.confermato ? "✓ confermato" : "corretto da te"}</small>}</span>
          <span class="h">{h ? n(h) + " h" : g.ass ? n(g.ass) + " h ass." : g.mal ? n(g.mal) + " h mal." : ""}</span>
        </button>); })}
    </>)}</div>
    {apri && <Modifica key={apri} g={giorni.find((g) => g.day === apri)!} chiudi={() => setApri("")} />}
    {piu && <Scheda nome="Ore in più" chiudi={() => setPiu(false)}><Extra giorni={giorni} paga={S.paga.value} /></Scheda>}
  </>;
}
