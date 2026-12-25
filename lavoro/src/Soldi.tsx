// Tutto quello che riguarda i soldi: il mese, l'anno e le buste paga.
import { useEffect, useState } from "preact/hooks";
import * as S from "./store";
import { stima, totali } from "./ore";
import { maturato } from "./busta";
import { domande, nonControllate, riepilogo } from "./anno";
import { controlla, esito } from "./controllo";
import { nomeMese } from "./rapportino";
import * as T from "./telefono";
import { Maturato } from "./Maturato";
import { Domande } from "./Domande";
import { Anno } from "./Anno";
import { Mese, Riquadro, Scheda, Segmenti, euro, n } from "./ui";

export type Parte = "mese" | "anno" | "buste";

function QuestoMese({ mese, cambia }: { mese: string; cambia: (m: string) => void }) {
  const giorni = S.giorniMese(mese), t = totali(giorni), s = stima(giorni, S.paga.value);
  const vero = S.buste.value.find((b) => b.mese === mese)?.netto;
  return <>
    <Mese mese={mese} cambia={cambia} />
    <section class="eroe" aria-label="Il mese">
      <span>{vero !== undefined ? "Netto in busta" : "Stima netta del mese"}</span>
      <strong>{vero !== undefined ? euro(vero) : S.paga.value.oraria ? "circa " + euro(s.netto) : "—"}</strong>
      <small>{vero !== undefined ? "La cifra vera della busta paga" + (S.paga.value.oraria ? ` · dai turni dell'app circa ${euro(s.netto)}` : "")
        : S.paga.value.oraria ? `lordo circa ${euro(s.lordo)} · tredicesima esclusa` : "Aggiungi una busta paga per la stima"}</small>
      {t.lavorate > 0 && <div class="misura" aria-hidden="true"><i style={{ flexGrow: t.ord }} /><i class="piu" style={{ flexGrow: t.str + t.fest }} /></div>}
      <div class="numeri"><div><b>{n(t.lavorate)}</b>ore totali</div><div class="ord"><b>{n(t.ord)}</b>ordinarie</div><div class="piu"><b>{n(t.str + t.fest)}</b>straordinari</div></div>
      {(t.ass > 0 || t.mal > 0) && <small>Assenze {n(t.ass)} h · Malattia {n(t.mal)} h</small>}
      {t.notte > 0 && <small>Notturne (dalle 22:00) {n(t.notte)} h · +{n(S.paga.value.percNotte)}%</small>}
    </section>
  </>;
}

function Riepilogo({ apri }: { apri: (m: string) => void }) {
  const [anno, setAnno] = useState(Number(S.meseOra().slice(0, 4)));
  useEffect(() => {
    let basta = false;
    void (async () => { for (let i = 1; i <= 12 && !basta; i++) { const m = `${anno}-${String(i).padStart(2, "0")}`; if (m <= S.meseOra()) await S.leggiTurni(m); } })();
    return () => { basta = true; };
  }, [anno, S.chiave.value]);
  return <Anno anno={anno} mesi={riepilogo(anno, S.meseOra(), S.giorniMese, S.buste.value, S.paga.value)} cambia={setAnno} apri={apri} />;
}

export function Soldi({ parte, scegli, mese, cambia, apriMese, avviso, agenzia, chiediAgenzia }: {
  parte: Parte; scegli: (p: Parte) => void; mese: string; cambia: (m: string) => void; apriMese: (m: string) => void; avviso: string; agenzia: boolean; chiediAgenzia: (si: boolean) => void;
}) {
  const elenco = S.buste.value.slice().sort((a, b) => a.mese.localeCompare(b.mese));      // in ordine di mese, comunque si aggiungano
  const m = maturato(elenco, S.anagrafica.value.assunzione, S.oreGiorno.value);
  const [togli, setTogli] = useState("");
  const chiedere = domande(elenco, S.giorniMese, S.paga.value, S.anagrafica.value.dipendente);
  const saltate = nonControllate(elenco, S.giorniMese, S.paga.value), controllate = elenco.length - saltate.length;
  const mancano = chiedere.reduce((x, d) => x + d.mancano, 0);
  // i turni dei mesi con busta servono per il confronto, anche se quei mesi non sono mai stati aperti
  useEffect(() => { void (async () => { for (const b of elenco) await S.leggiTurni(b.mese); })(); }, [elenco.map((b) => b.mese).join(), S.chiave.value]);
  const aggiungi = <button onClick={() => T.scegliPdf("busta")}>Aggiungi busta paga (PDF)</button>;
  const domanda = elenco.length > 0 && <Riquadro icona="chat" valore={controllate ? `${n(mancano)} h` : "—"} nome="Da chiedere" sotto={mancano ? "messaggio pronto" : controllate ? "tutto pagato" : "non controllato"} attenzione={mancano > 0} tocca={() => chiediAgenzia(true)} />;
  return <>
    <header class="testata"><h1>Soldi</h1></header>
    <Segmenti voci={[["mese", "Questo mese"], ["anno", "Anno"], ["buste", "Buste"]]} scelto={parte} cambia={scegli} />
    {avviso && <p class="nota" role="status">{avviso}</p>}
    {parte === "mese" && <><QuestoMese mese={mese} cambia={cambia} />
      {m && <Maturato m={m} oreGiorno={S.oreGiorno.value} extra={domanda} />}
      {aggiungi}</>}
    {parte === "anno" && <Riepilogo apri={apriMese} />}
    {parte === "buste" && <>{aggiungi}
      {elenco.map((b) => {
        const voci = controlla(b, elenco, S.giorniMese(b.mese), S.paga.value), e = esito(voci);
        return <section class="carta tabella" aria-label={nomeMese(b.mese)}><span class="eti">{nomeMese(b.mese)}</span>
          {b.netto !== undefined && <p><span>Netto</span><b>{euro(b.netto)}</b></p>}
          {b.lordo !== undefined && <p><span>Lordo</span><b>{euro(b.lordo)}</b></p>}
          <p class={"esito " + (e.bene ? "buono" : "errore")}>{e.testo}</p>
          {voci.map((v) => <div class={"controllo " + v.stato}><i aria-label={v.stato === "ok" ? "Torna" : v.stato === "no" ? "Da controllare" : "Non controllato"}>{v.stato === "ok" ? "✓" : v.stato === "no" ? "!" : "?"}</i><span><b>{v.nome}</b>{v.testo}</span></div>)}
          {togli === b.mese ? <button class="errore" onClick={() => { S.buste.value = S.buste.value.filter((x) => x.mese !== b.mese); setTogli(""); }}>Tocca ancora per togliere</button>
            : <button class="piccolo" onClick={() => setTogli(b.mese)}>Togli</button>}
        </section>; })}
      <p class="nota">Il PDF viene letto qui sul telefono e non viene conservato: restano solo questi numeri.</p></>}
    {agenzia && <Scheda nome="Da chiedere all'agenzia" chiudi={() => chiediAgenzia(false)}><Domande elenco={chiedere} saltate={saltate} controllate={controllate} /></Scheda>}
  </>;
}
