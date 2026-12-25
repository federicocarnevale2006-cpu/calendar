// «Maturato» e «Previsione»: pochi numeri grandi; toccandone uno si legge da dove viene, con i propri dati.
import { useState } from "preact/hooks";
import type { ComponentChildren } from "preact";
import { MESI, maturato } from "./busta";

const n = (x: number) => x.toLocaleString("it-IT", { maximumFractionDigits: 2 });
const uno = (x: number) => x.toLocaleString("it-IT", { maximumFractionDigits: 1 });
const soldi = (x: number) => x.toLocaleString("it-IT", { maximumFractionDigits: 0, useGrouping: true }) + " €";
const dieci = (x: number) => soldi(Math.round(x / 10) * 10);          // le previsioni: cifra tonda
const cent = (x: number) => x.toLocaleString("it-IT", { minimumFractionDigits: 2, maximumFractionDigits: 2, useGrouping: true }) + " €";
const mese = (m: string) => MESI[Number(m.slice(5)) - 1];


function Voce({ nome, valore, sotto, children }: { nome: string; valore: string; sotto?: string; children: ComponentChildren }) {
  const [aperta, setAperta] = useState(false);
  return <div class="voce">
    <button aria-expanded={aperta} onClick={() => setAperta(!aperta)}>
      <span>{nome}</span><b>{valore}</b>{sotto && <small>{sotto}</small>}<i>{aperta ? "Chiudi" : "Perché?"}</i>
    </button>
    {aperta && <div class="perche">{children}</div>}
  </div>;
}

export function Maturato({ m, oreGiorno }: { m: NonNullable<ReturnType<typeof maturato>>; oreGiorno: number }) {
  const u = m.ultima, p = m.prossimo;
  const voci = ([["Ferie", u.ferie, u.ferieMat, u.ferieGod, u.ferieRes], ["Permessi (ROL)", u.rol, u.rolMat, u.rolGod, u.rolRes], ["Ex festività", u.exfest, u.exfestMat, u.exfestGod, u.exfestRes]] as const)
    .filter((v) => v[1] !== undefined);
  const ore = Math.round(voci.reduce((s, v) => s + v[1]!, 0) * 100) / 100;
  const mensile = m.oraria ? m.oraria * oreGiorno * 260 / 12 : 0;
  return <>
    <section class="carta maturato" aria-label="Maturato"><span class="eti">Maturato fino a {mese(m.mese)} {m.mese.slice(0, 4)}</span>
      {voci.length > 0 && <Voce nome="Giorni liberi da usare" valore={`${uno(ore / oreGiorno)} giorni`} sotto={m.nonGodute ? `Se non li usi: circa ${soldi(m.nonGodute)} lordi` : undefined}>
        {voci.map(([nome, saldo, mat, god, res]) => <p><b>{nome}: {uno(saldo! / oreGiorno)} giorni</b><br />
          {mat !== undefined ? `${res ? `avanzate ${n(res)} h + ` : ""}maturate ${n(mat)} h − usate ${n(god ?? 0)} h = ${n(saldo!)} h` : `${n(saldo!)} h rimaste`}</p>)}
        <p>Un tuo giorno vale {n(oreGiorno)} ore. In tutto: {n(ore)} h ÷ {n(oreGiorno)} = {uno(ore / oreGiorno)} giorni.</p>
        <p>Aumentano ogni mese che lavori. Il numero è quello scritto nella busta di {mese(m.mese)}.</p>
        {m.nonGodute ? <p>In euro: {n(ore)} h × {cent(m.oraria!)} = {cent(m.nonGodute)} lordi.</p> : null}
        {voci.some((v) => v[2] === undefined) && <p>Per vedere quante ne hai usate, aggiungi di nuovo l’ultima busta.</p>}
      </Voce>}
      {m.tredicesima !== undefined && <Voce nome="Tredicesima" valore={`${soldi(m.tredicesima)} lordi`} sotto={m.pagata > 0 ? `${soldi(m.pagata)} già pagati in busta` : undefined}>
        <p>Intera vale un mese di paga: {cent(m.oraria!)} × {n(oreGiorno)} h × circa 21,7 giorni = {cent(mensile)}.</p>
        <p>Ne maturi un dodicesimo al mese. Quest'anno i mesi sono {m.mesi13}: {cent(mensile)} × {m.mesi13} ÷ 12 = {cent(m.tredicesima)}.</p>
        {m.pagata > 0 && <p>Te ne hanno già dati {cent(m.pagata)}: {m.tredicesima - m.pagata > 1 ? `restano circa ${cent(m.tredicesima - m.pagata)}.` : "sei in pari."}</p>}
      </Voce>}
      {m.tfr !== undefined ? <Voce nome="TFR (liquidazione)" valore={`${soldi(m.tfr)} lordi`}>
        <p>Ogni mese una parte della paga viene messa da parte per te. Nelle tue buste:</p>
        <p>{m.lette.map((b) => <>{mese(b.mese)}: {cent(b.tfr!)}<br /></>)}</p>
        {m.stimati > 0 && <p>{m.stimati === 1 ? "Un mese senza busta è stimato" : `${m.stimati} mesi senza busta sono stimati`} con la media.</p>}
        <p>Totale: {cent(m.tfr)}. Netto ne arriva un po' meno.</p>
      </Voce> : <p class="nota">Per il TFR aggiungi di nuovo l’ultima busta.</p>}
    </section>
    {p && <section class="carta maturato" aria-label="Previsione"><span class="eti">Nel {p.anno}, se continui così</span>
      <Voce nome="Tredicesima" valore={`circa ${dieci(p.tredicesimaNetta)} netti`}>
        <p>Un mese di paga: {cent(p.tredicesima)} lordi.</p>
        <p>Tolti i contributi (9,34%) e le tasse (23%) restano circa {cent(p.tredicesimaNetta)}.</p>
      </Voce>
      <Voce nome="TFR messo da parte" valore={`circa ${dieci(p.tfr)} lordi`} sotto={p.totale !== undefined ? `In tutto a fine ${p.anno}: circa ${dieci(p.totale)}` : undefined}>
        <p>Un mese normale mette da parte circa {cent(p.mese)}. Per 12 mesi, più la parte della tredicesima, fa circa {dieci(p.tfr)}.</p>
        {p.totale !== undefined && <p>Il totale aggiunge quello che hai già{p.restano > 0 ? " e i mesi che mancano a fine anno" : ""}.</p>}
        <p>Vale con le stesse ore e la stessa paga. Se il TFR va a un fondo pensione non ti arriva in busta.</p>
      </Voce>
    </section>}
  </>;
}
