// «Messi da parte» e previsione: riquadri con un numero; toccandone uno si legge da dove viene, con i propri dati.
import { useState } from "preact/hooks";
import type { ComponentChildren } from "preact";
import { MESI, maturato } from "./busta";
import { Riquadro, Scheda, Segno } from "./ui";

const n = (x: number) => x.toLocaleString("it-IT", { maximumFractionDigits: 2 });
const uno = (x: number) => x.toLocaleString("it-IT", { maximumFractionDigits: 1 });
const soldi = (x: number) => x.toLocaleString("it-IT", { maximumFractionDigits: 0, useGrouping: true }) + " €";
const dieci = (x: number) => soldi(Math.round(x / 10) * 10);          // le previsioni: cifra tonda
const cent = (x: number) => x.toLocaleString("it-IT", { minimumFractionDigits: 2, maximumFractionDigits: 2, useGrouping: true }) + " €";
const mese = (m: string) => MESI[Number(m.slice(5)) - 1];

interface Voce { id: string; icona: Segno; valore: string; nome: string; sotto?: string; perche: ComponentChildren }

export function Maturato({ m, oreGiorno, extra }: { m: NonNullable<ReturnType<typeof maturato>>; oreGiorno: number; extra: ComponentChildren }) {
  const [aperta, setAperta] = useState("");
  const u = m.ultima, p = m.prossimo;
  const saldi = ([["Ferie", u.ferie, u.ferieMat, u.ferieGod, u.ferieRes], ["Permessi (ROL)", u.rol, u.rolMat, u.rolGod, u.rolRes], ["Ex festività", u.exfest, u.exfestMat, u.exfestGod, u.exfestRes]] as const)
    .filter((v) => v[1] !== undefined);
  const ore = Math.round(saldi.reduce((s, v) => s + v[1]!, 0) * 100) / 100;
  const mensile = m.oraria ? m.oraria * oreGiorno * 260 / 12 : 0;
  const ora: Voce[] = [], poi: Voce[] = [];
  if (saldi.length) ora.push({ id: "Giorni liberi", icona: "liberi", valore: `${uno(ore / oreGiorno)} giorni`, nome: "Liberi", perche: <>
    {saldi.map(([nome, saldo, mat, god, res]) => <p><b>{nome}: {uno(saldo! / oreGiorno)} giorni</b><br />
      {mat !== undefined ? `${res ? `avanzate ${n(res)} h + ` : ""}maturate ${n(mat)} h − usate ${n(god ?? 0)} h = ${n(saldo!)} h` : `${n(saldo!)} h rimaste`}</p>)}
    <p>Un tuo giorno vale {n(oreGiorno)} ore. In tutto: {n(ore)} h ÷ {n(oreGiorno)} = {uno(ore / oreGiorno)} giorni.</p>
    <p>Aumentano ogni mese che lavori. Il numero è quello scritto nella busta di {mese(m.mese)}.</p>
    {m.nonGodute ? <p>Se non li usi, in euro: {n(ore)} h × {cent(m.oraria!)} = {cent(m.nonGodute)} lordi.</p> : null}
    {saldi.some((v) => v[2] === undefined) && <p>Per vedere quante ne hai usate, aggiungi di nuovo l’ultima busta.</p>}
  </> });
  if (m.tredicesima !== undefined) ora.push({ id: "Tredicesima", icona: "regalo", valore: soldi(m.tredicesima), nome: "Tredicesima", sotto: "lordi", perche: <>
    <p>Intera vale un mese di paga: {cent(m.oraria!)} × {n(oreGiorno)} h × circa 21,7 giorni = {cent(mensile)}.</p>
    <p>Ne maturi un dodicesimo al mese. Quest'anno i mesi sono {m.mesi13}: {cent(mensile)} × {m.mesi13} ÷ 12 = {cent(m.tredicesima)}.</p>
    {m.pagata > 0 && <p>Te ne hanno già dati {cent(m.pagata)}: {m.tredicesima - m.pagata > 1 ? `restano circa ${cent(m.tredicesima - m.pagata)}.` : "sei in pari."}</p>}
  </> });
  if (m.tfr !== undefined) ora.push({ id: "TFR", icona: "salva", valore: soldi(m.tfr), nome: "TFR", sotto: "lordi", perche: <>
    <p>Ogni mese una parte della paga viene messa da parte per te. Gli straordinari non contano. Nelle tue buste:</p>
    <p>{m.lette.map((b) => <>{mese(b.mese)}: {cent(b.tfr!)}<br /></>)}</p>
    {m.stimati > 0 && <p>{m.stimati === 1 ? "Un mese senza busta è stimato" : `${m.stimati} mesi senza busta sono stimati`} con la media.</p>}
    <p>Totale: {cent(m.tfr)}. Netto ne arriva un po' meno.</p>
  </> });
  if (p) poi.push({ id: "Tredicesima prossima", icona: "regalo", valore: `${dieci(p.tredicesimaNetta)}`, nome: `13ª ${p.anno}`, sotto: "netti, circa", perche: <>
    <p>Un mese di paga: {cent(p.tredicesima)} lordi.</p><p>Tolti i contributi (9,34%) e le tasse (23%) restano circa {cent(p.tredicesimaNetta)}.</p>
  </> }, { id: "TFR prossimo", icona: "salva", valore: `${dieci(p.tfr)}`, nome: `TFR ${p.anno}`, sotto: "lordi, circa", perche: <>
    <p>Un mese normale mette da parte circa {cent(p.mese)}. Per 12 mesi, più la parte della tredicesima, fa circa {dieci(p.tfr)}.</p>
    {p.totale !== undefined && <p>In tutto a fine {p.anno}, con quello che hai già{p.restano > 0 ? " e i mesi che mancano" : ""}: circa {dieci(p.totale)}.</p>}
    <p>Vale con le stesse ore e la stessa paga. Se il TFR va a un fondo pensione non ti arriva in busta.</p>
  </> });
  const scelta = [...ora, ...poi].find((v) => v.id === aperta);
  const griglia = (voci: Voce[]) => voci.map((v) => <Riquadro icona={v.icona} valore={v.valore} nome={v.nome} sotto={v.sotto} tocca={() => setAperta(v.id)} />);
  return <>
    <span class="titoletto">Messi da parte fino a {mese(m.mese)} {m.mese.slice(0, 4)} · tocca per capire perché</span>
    <div class="riquadri" role="group" aria-label="Maturato">{griglia(ora)}{extra}</div>
    {m.tfr === undefined && <p class="nota">Per il TFR aggiungi di nuovo l’ultima busta.</p>}
    {p && <><span class="titoletto">Nel {p.anno}, se continui così</span><div class="riquadri" role="group" aria-label="Previsione">{griglia(poi)}</div></>}
    {scelta && <Scheda nome={scelta.id} chiudi={() => setAperta("")}><span class="eti">{scelta.id}</span><strong class="cifra">{scelta.valore}</strong><div class="perche">{scelta.perche}</div></Scheda>}
  </>;
}
