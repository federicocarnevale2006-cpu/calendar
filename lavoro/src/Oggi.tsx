// Schermata principale: l'orario di oggi (o il primo da confermare), domani e quattro riquadri sul mese.
import { useState } from "preact/hooks";
import * as S from "./store";
import { Giorno, giorniDi, spostaMese, stima, totali, ymd } from "./ore";
import { daConfermare, daControllare } from "./conferme";
import { domande, nonControllate } from "./anno";
import { nomeMese } from "./rapportino";
import { Modifica, NOME, dataLunga, testoFasce } from "./Giorno";
import { Icona, Riquadro, intero, n } from "./ui";

export type Vai = "turni" | "soldi" | "foglio" | "opzioni" | "agenzia" | "calendario";
const giornoDi = (day: string) => S.giorniMese(day.slice(0, 7)).find((x) => x.day === day)!;
const orario = (g: Giorno) => g.fasce.length ? testoFasce(g.fasce) : NOME[g.tipo];

export function Oggi({ vai }: { vai: (v: Vai) => void }) {
  const [apri, setApri] = useState<{ day: string; lavorato?: boolean } | null>(null);
  const mese = S.meseOra(), oggi = ymd(new Date());
  const domani = ymd(new Date(new Date(oggi + "T12:00:00").getTime() + 86400000));
  const attesa = S.chiedi.value ? daConfermare([...S.giorniMese(spostaMese(mese, -1)), ...S.giorniMese(mese)], S.chiediDal.value, Date.now(), S.chiediRiposi.value) : [];
  const finta = S.prova.value;
  const conferma = finta ? giornoDi(oggi) : attesa[0];
  const g = conferma ?? giornoDi(oggi);
  const giorni = S.giorniMese(mese), t = totali(giorni), s = stima(giorni, S.paga.value);
  const vero = S.buste.value.find((b) => b.mese === mese)?.netto;
  const dubbi = daControllare(giorni, S.chiedi.value ? S.chiediDal.value : "9999", Date.now(), S.oreGiorno.value).length;
  const buste = S.buste.value, chiedere = domande(buste, S.giorniMese, S.paga.value, S.anagrafica.value.dipendente);
  const controllate = buste.length - nonControllate(buste, S.giorniMese, S.paga.value).length;
  const mancano = chiedere.reduce((x, d) => x + d.mancano, 0);
  const manda = giorniDi(mese).length - 1;
  return <>
    <header class="testata"><h1>Ciao</h1><button class="opz" onClick={() => vai("opzioni")}><Icona nome="opzioni" />Opzioni</button></header>
    {!S.chiave.value && <button class="avviso" onClick={() => vai("calendario")}><b>Collega il Calendario</b><small>Così i turni si compilano da soli</small></button>}
    <section class={"carta oggi-carta" + (conferma ? " conferme" : "")} aria-label={conferma ? "Da confermare" : "Oggi"}>
      <span class="eti">{finta ? "Prova: non salva niente" : (conferma && g.day !== oggi ? "Da confermare · " : "Oggi · ") + dataLunga(g.day)}</span>
      <p class="grande-orario">{g.fasce.length ? g.fasce.map((f) => <span>{testoFasce([f])}</span>) : NOME[g.tipo]}</p>
      {finta ? <>
        <div class="due-tasti"><button class="pieno" onClick={() => { S.prova.value = false; }}>{g.tipo === "riposo" ? "Sì, riposo" : "Coincide"}</button>
          <button onClick={() => { S.prova.value = false; }}>{g.tipo === "riposo" ? "No, ho lavorato" : "No, cambio"}</button></div>
        {g.tipo !== "riposo" && <button onClick={() => { S.prova.value = false; }}>Riposo</button>}
      </> : conferma ? <>
        <p class="nota">{g.fasce.length ? "Hai fatto questo orario?" : "È andata così?"}</p>
        <div class="due-tasti">
          {g.tipo !== "ignoto" && <button class="pieno" onClick={() => S.conferma(g)}>{g.tipo === "riposo" ? "Sì, riposo" : "Coincide"}</button>}
          <button onClick={() => setApri({ day: g.day, lavorato: true })}>{g.tipo === "ignoto" ? "Scrivo l'orario" : g.tipo === "riposo" ? "No, ho lavorato" : "No, cambio"}</button>
        </div>
        {g.tipo !== "riposo" && <button onClick={() => S.riposo(g.day)}>Riposo</button>}
        {attesa.length > 1 && <small class="nota">Poi {attesa.length - 1 === 1 ? "un altro giorno" : `altri ${attesa.length - 1} giorni`}</small>}
      </> : <>
        {g.corretto && <p class="nota">{g.confermato ? "✓ confermato" : "corretto da te"}</p>}
        <button onClick={() => setApri({ day: g.day })}>Cambia</button>
      </>}
    </section>
    {conferma && conferma.day !== oggi && !finta && <button class="riga-giorno" onClick={() => setApri({ day: oggi })}><span>Oggi</span><b>{orario(giornoDi(oggi))}</b></button>}
    <button class="riga-giorno" onClick={() => setApri({ day: domani })}><span>Domani</span><b>{orario(giornoDi(domani))}</b></button>
    <span class="titoletto">{nomeMese(mese)}</span>
    <div class="riquadri basse">
      <Riquadro valore={vero !== undefined ? intero(vero) : S.paga.value.oraria ? intero(s.netto) : "—"} tono="ambra" nome={vero !== undefined ? "Netto in busta" : "Stima netto"} tocca={() => vai("soldi")} />
      <Riquadro valore={`${n(t.lavorate)} h`} nome="Ore del mese" sotto={`${n(t.str + t.fest)} straordinari`} tocca={() => vai("turni")} />
      <Riquadro valore={!S.modulo.value ? "Manca" : dubbi ? String(dubbi) : t.ignoti ? String(t.ignoti) : "Pronto"} tono={S.modulo.value && !dubbi && !t.ignoti ? "verde" : undefined}
        nome="Foglio" sotto={!S.modulo.value ? "carica il modulo" : dubbi ? "da controllare" : t.ignoti ? "giorni vuoti" : `si manda il ${manda}`} tocca={() => vai("foglio")} />
      <Riquadro valore={controllate ? `${n(mancano)} h` : "—"} nome="Da chiedere" sotto={!buste.length ? "aggiungi una busta" : mancano ? "all'agenzia" : controllate ? "tutto pagato" : "non controllato"} attenzione={mancano > 0} tocca={() => vai("agenzia")} />
    </div>
    {apri && <Modifica key={apri.day} g={giornoDi(apri.day)} lavorato={apri.lavorato} chiudi={() => setApri(null)} />}
  </>;
}
