// La finestra di un giorno: tipo a colori, orari, ore calcolate mentre cambi.
import { useState } from "preact/hooks";
import * as S from "./store";
import { Correzione, Giorno, Tipo, giorno, hm } from "./ore";
import { nomeMese } from "./rapportino";
import { Orario } from "./Orario";
import { Scheda, n } from "./ui";

export const NOME: Record<Tipo | "ignoto", string> = { lavoro: "Lavoro", extra: "Straordinario nel riposo", riposo: "Riposo", ferie: "Ferie", permesso: "Permesso", sciopero: "Sciopero", malattia: "Malattia", ignoto: "Turno non arrivato" };
export const SETTIMANA = ["dom", "lun", "mar", "mer", "gio", "ven", "sab"];
export const testoFasce = (f: [number, number][]) => f.map(([a, b]) => `${hm(a)}–${hm(b)}`).join(" · ");
export const dataLunga = (day: string) => `${SETTIMANA[new Date(day + "T12:00:00").getDay()]} ${Number(day.slice(8))} ${nomeMese(day.slice(0, 7))}`;

export function Modifica({ g, chiudi, lavorato }: { g: Giorno; chiudi: () => void; lavorato?: boolean }) {
  const testo = (m: number | undefined) => m === undefined ? "" : hm(m).padStart(5, "0");
  const [tipo, setTipo] = useState<Tipo>(g.tipo === "ignoto" ? "lavoro" : lavorato && g.tipo === "riposo" ? "extra" : g.tipo);
  const [t, setT] = useState<string[]>([0, 1, 2, 3].map((i) => testo(g.fasce[Math.floor(i / 2)]?.[i % 2])));
  const [festivo, setFestivo] = useState(g.festivo);
  const [err, setErr] = useState("");
  const conOre = tipo === "lavoro" || tipo === "extra";
  const fasceScritte = () => [0, 2].filter((i) => t[i] && t[i + 1]).map((i) => `${t[i]}-${t[i + 1] === "00:00" ? "24:00" : t[i + 1]}`);
  const prova = giorno(g.day, [], { tipo, fasce: conOre ? fasceScritte() : [], festivo }, { oreGiorno: S.oreGiorno.value });
  const ore = prova.ord + prova.str + prova.fest;
  const salva = () => {
    if (conOre) {
      if ([0, 2].some((i) => !t[i] !== !t[i + 1])) return setErr("Manca un'entrata o un'uscita.");
      if (!fasceScritte().length) return setErr("Scrivi almeno entrata e uscita.");
    }
    S.correzioni.value = { ...S.correzioni.value, [g.day]: { tipo, fasce: conOre ? fasceScritte() : [], festivo } as Correzione };
    chiudi();
  };
  const torna = () => { const c = { ...S.correzioni.value }; delete c[g.day]; S.correzioni.value = c; chiudi(); };
  return <Scheda nome={dataLunga(g.day)} chiudi={chiudi}>
    <div class="titolo"><h2>{dataLunga(g.day)}</h2><b>{ore ? `${n(ore)} ore` : ""}</b></div>
    <div class="tipi">{(["lavoro", "extra", "riposo", "ferie", "permesso", "malattia", "sciopero"] as Tipo[]).map((x) =>
      <button class={x + (x === tipo ? " on" : "")} aria-pressed={x === tipo} onClick={() => { setTipo(x); setErr(""); }}><i aria-hidden="true" />{x === "extra" ? "Extra nel riposo" : NOME[x]}</button>)}</div>
    {conOre && <div class="ore4">{([["Entrata", "Entrata"], ["Uscita", "Uscita"], ["Rientro", "Rientro"], ["Uscita", "Uscita dopo il rientro"]] as const).map(([e, nome], i) =>
      <Orario etichetta={e} nome={nome} valore={t[i]} salva={(x) => { const v = t.slice(); v[i] = x; setT(v); setErr(""); }} />)}</div>}
    <label class="spunta"><input type="checkbox" checked={festivo} onChange={(e) => setFestivo((e.target as HTMLInputElement).checked)} /> Giorno festivo</label>
    {err && <p class="errore">{err}</p>}
    <button class="pieno" onClick={salva}>Salva</button>
    {g.corretto && <button onClick={torna}>Torna al turno della mail</button>}
  </Scheda>;
}
