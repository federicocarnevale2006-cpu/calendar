import { render } from "preact";
import { useEffect, useState } from "preact/hooks";
import "./style.css";
import * as S from "./store";
import { Correzione, Giorno, Tipo, hm, spostaMese, stima, totali, ymd } from "./ore";
import { leggiBusta, maturato, testoPdf, Anagrafica } from "./busta";
import { compila, controllaModulo, nomeMese } from "./rapportino";
import * as T from "./telefono";
import { daConfermare, daControllare, mancanti, prossimiAvvisi } from "./conferme";
import { MIN_PASSWORD, cifra, decifra } from "./copia";
import { CartaNuvola } from "./Nuvola";
import { Maturato } from "./Maturato";
import { Extra } from "./Extra";
import { Orario } from "./Orario";
import { Anteprima } from "./Anteprima";
import { Domande } from "./Domande";
import { Anno } from "./Anno";
import { domande, nonControllate, riepilogo } from "./anno";
import { copiaAutomatica } from "./nuvola";
import { agg, rimandato, controllaAggiornamento, installa, TESTO } from "./aggiorna";

type Pagina = "ore" | "foglio" | "buste" | "anno" | "opzioni";
const n = (x: number) => String(Math.round(x * 100) / 100).replace(".", ",");
const euro = (x: number) => x.toLocaleString("it-IT", { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + " €";
const NOME: Record<Tipo | "ignoto", string> = { lavoro: "Lavoro", extra: "Straordinario nel riposo", riposo: "Riposo", ferie: "Ferie", permesso: "Permesso", sciopero: "Sciopero", malattia: "Malattia", ignoto: "Turno non arrivato" };
const SETTIMANA = ["dom", "lun", "mar", "mer", "gio", "ven", "sab"];
const testoFasce = (f: [number, number][]) => f.map(([a, b]) => `${hm(a)}–${hm(b)}`).join(" · ");

function Mese({ mese, cambia }: { mese: string; cambia: (m: string) => void }) {
  return <div class="mese"><button aria-label="Mese prima" onClick={() => cambia(spostaMese(mese, -1))}>‹</button><b>{nomeMese(mese)}</b><button aria-label="Mese dopo" onClick={() => cambia(spostaMese(mese, 1))}>›</button></div>;
}

function Modifica({ g, chiudi, lavorato }: { g: Giorno; chiudi: () => void; lavorato?: boolean }) {
  const testo = (m: number | undefined) => m === undefined ? "" : hm(m).padStart(5, "0");
  const [tipo, setTipo] = useState<Tipo>(g.tipo === "ignoto" ? "lavoro" : lavorato && g.tipo === "riposo" ? "extra" : g.tipo);
  const [t, setT] = useState<string[]>([0, 1, 2, 3].map((i) => testo(g.fasce[Math.floor(i / 2)]?.[i % 2])));
  const [festivo, setFestivo] = useState(g.festivo);
  const [err, setErr] = useState("");
  const conOre = tipo === "lavoro" || tipo === "extra";
  const salva = () => {
    const fasce: string[] = [];
    if (conOre) {
      for (const i of [0, 2]) {
        if (!t[i] && !t[i + 1]) continue;
        if (!t[i] || !t[i + 1]) return setErr("Manca un'entrata o un'uscita.");
        fasce.push(`${t[i]}-${t[i + 1] === "00:00" ? "24:00" : t[i + 1]}`);
      }
      if (!fasce.length) return setErr("Scrivi almeno entrata e uscita.");
    }
    S.correzioni.value = { ...S.correzioni.value, [g.day]: { tipo, fasce, festivo } as Correzione };
    chiudi();
  };
  const torna = () => { const c = { ...S.correzioni.value }; delete c[g.day]; S.correzioni.value = c; chiudi(); };
  const d = new Date(g.day + "T12:00:00");
  return <div class="velo" onClick={(e) => e.target === e.currentTarget && chiudi()}><div class="foglio" role="dialog">
    <h2>{SETTIMANA[d.getDay()]} {d.getDate()} {nomeMese(g.day.slice(0, 7))}</h2>
    <div class="tipi">{(["lavoro", "extra", "riposo", "ferie", "permesso", "sciopero", "malattia"] as Tipo[]).map((x) =>
      <button class={x === tipo ? "on" : ""} onClick={() => { setTipo(x); setErr(""); }}>{NOME[x]}</button>)}</div>
    {conOre && <div class="ore4">{([["Entrata", "Entrata"], ["Uscita", "Uscita"], ["Rientro", "Rientro"], ["Uscita", "Uscita dopo il rientro"]] as const).map(([e, nome], i) =>
      <Orario etichetta={e} nome={nome} valore={t[i]} salva={(x) => { const v = t.slice(); v[i] = x; setT(v); setErr(""); }} />)}</div>}
    <label class="spunta"><input type="checkbox" checked={festivo} onChange={(e) => setFestivo((e.target as HTMLInputElement).checked)} /> Giorno festivo</label>
    {err && <p class="errore">{err}</p>}
    <button class="pieno" onClick={salva}>Salva</button>
    {g.corretto && <button onClick={torna}>Torna al turno della mail</button>}
    <button onClick={chiudi}>Chiudi</button>
  </div></div>;
}

/** Il giorno piu' vecchio ancora senza risposta: «Coincide» oppure scrivi l'orario. */
function Conferma() {
  const [apri, setApri] = useState(false);
  const mese = S.meseOra();
  const attesa = S.chiedi.value ? daConfermare([...S.giorniMese(spostaMese(mese, -1)), ...S.giorniMese(mese)], S.chiediDal.value, Date.now(), S.chiediRiposi.value) : [];
  const finta = S.prova.value;
  const g = finta ? S.giorniMese(mese).find((x) => x.day === ymd(new Date())) : attesa[0];
  if (!g) return null;
  const d = new Date(g.day + "T12:00:00");
  return <section class="carta conferme" aria-label="Da confermare">
    <span class="eti">{finta ? "Prova: non salva niente" : "Da confermare" + (g.day === ymd(new Date()) ? " · oggi" : "")}</span>
    <b>{SETTIMANA[d.getDay()]} {d.getDate()} {nomeMese(g.day.slice(0, 7))}</b>
    <p>{g.tipo === "ignoto" ? "Turno non arrivato" : g.fasce.length ? testoFasce(g.fasce) : NOME[g.tipo]}</p>
    {finta ? <>
      <button class="pieno" onClick={() => { S.prova.value = false; }}>{g.tipo === "riposo" ? "Sì, riposo" : "Coincide"}</button>
      <button onClick={() => { S.prova.value = false; }}>{g.tipo === "riposo" ? "No, ho lavorato" : "No, scrivo l'orario"}</button>
      {g.tipo !== "riposo" && <button onClick={() => { S.prova.value = false; }}>Riposo</button>}
    </> : <>
      {g.tipo !== "ignoto" && <button class="pieno" onClick={() => S.conferma(g)}>{g.tipo === "riposo" ? "Sì, riposo" : "Coincide"}</button>}
      <button onClick={() => setApri(true)}>{g.tipo === "ignoto" ? "Scrivo l'orario" : g.tipo === "riposo" ? "No, ho lavorato" : "No, scrivo l'orario"}</button>
      {g.tipo !== "riposo" && <button onClick={() => S.riposo(g.day)}>Riposo</button>}
      {!finta && attesa.length > 1 && <small>Poi {attesa.length - 1 === 1 ? "un altro giorno" : `altri ${attesa.length - 1} giorni`}</small>}
    </>}
    {apri && <Modifica key={g.day} g={g} lavorato chiudi={() => setApri(false)} />}
  </section>;
}

function Ore({ mese, cambia, opzioni }: { mese: string; cambia: (m: string) => void; opzioni: () => void }) {
  const giorni = S.giorniMese(mese), t = totali(giorni), s = stima(giorni, S.paga.value);
  const [apri, setApri] = useState("");
  const vero = S.buste.value.find((b) => b.mese === mese)?.netto;
  const oggi = ymd(new Date());
  return <>
    <Conferma />
    <Mese mese={mese} cambia={cambia} />
    {!S.chiave.value && <button class="avviso" onClick={opzioni}><b>Collega il Calendario</b><small>Così i turni si compilano da soli</small></button>}
    <section class="eroe">
      <span>{vero !== undefined ? "Netto in busta" : "Stima netta del mese"}</span>
      <strong>{vero !== undefined ? euro(vero) : S.paga.value.oraria ? "circa " + euro(s.netto) : "—"}</strong>
      <small>{vero !== undefined ? "La cifra vera della busta paga" + (S.paga.value.oraria ? ` · dai turni dell'app circa ${euro(s.netto)}` : "")
        : S.paga.value.oraria ? `lordo circa ${euro(s.lordo)} · tredicesima esclusa` : "Aggiungi una busta paga per la stima"}</small>
      {t.lavorate > 0 && <div class="misura" aria-hidden="true"><i style={{ flexGrow: t.ord }} /><i class="piu" style={{ flexGrow: t.str + t.fest }} /></div>}
      <div class="numeri"><div><b>{n(t.lavorate)}</b>ore totali</div><div class="ord"><b>{n(t.ord)}</b>ordinarie</div><div class="piu"><b>{n(t.str + t.fest)}</b>straordinari</div></div>
      {(t.ass > 0 || t.mal > 0) && <small>Assenze {n(t.ass)} h · Malattia {n(t.mal)} h</small>}
      {t.notte > 0 && <small>Notturne (dalle 22:00) {n(t.notte)} h · +{n(S.paga.value.percNotte)}%</small>}
    </section>
    <Extra giorni={giorni} paga={S.paga.value} />
    {t.ignoti > 0 && <p class="nota">{t.ignoti} giorni senza turno: toccali per scriverli.</p>}
    <div class="elenco">{giorni.map((g) => { const d = new Date(g.day + "T12:00:00"), h = g.ord + g.str + g.fest; return (
      <button class={"riga " + g.tipo + (g.str + g.fest ? " piu" : "") + (g.day === oggi ? " oggi" : "")} onClick={() => setApri(g.day)}>
        <span class={"data" + (g.festivo ? " festa" : "")}><b>{d.getDate()}</b>{SETTIMANA[d.getDay()]}</span>
        <i class="barra" aria-hidden="true" />
        <span class="cosa">{g.fasce.length ? testoFasce(g.fasce) : NOME[g.tipo]}{g.notte > 0 && <small>{n(g.notte)} h notturne</small>}{g.corretto && <small>{g.confermato ? "✓ confermato" : "corretto da te"}</small>}</span>
        <span class="h">{h ? n(h) + " h" : g.ass ? n(g.ass) + " h ass." : g.mal ? n(g.mal) + " h mal." : ""}</span>
      </button>); })}</div>
    {apri && <Modifica g={giorni.find((g) => g.day === apri)!} chiudi={() => setApri("")} />}
  </>;
}

function Rapportino({ mese, cambia, avviso }: { mese: string; cambia: (m: string) => void; avviso: string }) {
  const giorni = S.giorniMese(mese), t = totali(giorni);
  const [err, setErr] = useState("");
  const [apri, setApri] = useState("");
  const dubbi = daControllare(giorni, S.chiedi.value ? S.chiediDal.value : "9999", Date.now(), S.oreGiorno.value);
  const [vedi, setVedi] = useState<Uint8Array | null>(null);
  const nome = `Rapportino ${nomeMese(mese)}.pdf`;
  const crea = async (come: "salva" | "condividi" | "vedi") => {
    setErr("");
    try {
      const pdf = await compila(T.daB64(S.modulo.value), mese, giorni, S.anagrafica.value, S.paga.value.percDomenica, S.paga.value.percNotte);
      if (come === "vedi") setVedi(pdf); else T[come](nome, pdf);
    } catch { setErr("Non riesco a creare il PDF: ricarica il modulo vuoto nelle Opzioni."); }
  };
  return <>
    <Mese mese={mese} cambia={cambia} />
    <section class="carta tabella">
      {([["Ore ordinarie", t.ord], ["Straordinari", t.str], ["Straordinari festivi", t.fest], ["Assenze", t.ass], ["Malattia", t.mal], ["Notturne", t.notte]] as [string, number][]).map(([a, b]) => <p><span>{a}</span><b>{n(b)}</b></p>)}
    </section>
    {dubbi.length > 0 && <section class="carta conferme" aria-label="Da controllare"><span class="eti">Da controllare prima di mandarlo ({dubbi.length})</span>
      {dubbi.map((x) => <button class="dubbio" onClick={() => setApri(x.day)}><b>{Number(x.day.slice(8))} {SETTIMANA[new Date(x.day + "T12:00:00").getDay()]}</b><span>{x.perche}</span></button>)}
    </section>}
    {apri && <Modifica key={apri} g={giorni.find((g) => g.day === apri)!} chiudi={() => setApri("")} />}
    {t.ignoti > 0 && <p class="nota">Attenzione: {t.ignoti} giorni senza turno, nel foglio restano vuoti.</p>}
    {vedi && <Anteprima pdf={vedi} salva={() => T.salva(nome, vedi)} condividi={() => T.condividi(nome, vedi)} chiudi={() => setVedi(null)} />}
    {S.modulo.value ? <><button class="pieno" onClick={() => void crea("vedi")}>Guarda l'anteprima</button>
      <button onClick={() => void crea("salva")}>Scarica PDF</button><button onClick={() => void crea("condividi")}>Condividi</button>
      <p class="nota">Il PDF va in Download. La firma la metti tu.</p></>
      : <><button class="pieno" onClick={() => T.scegliPdf("modulo")}>Carica il modulo vuoto</button><p class="nota">Si fa una volta sola, con il PDF vuoto del rapportino.</p></>}
    {(err || avviso) && <p class="nota" role="status">{err || avviso}</p>}
  </>;
}

function Buste({ avviso }: { avviso: string }) {
  const elenco = S.buste.value.slice().sort((a, b) => a.mese.localeCompare(b.mese));      // in ordine di mese, comunque si aggiungano
  const m = maturato(elenco, S.anagrafica.value.assunzione, S.oreGiorno.value);
  const [togli, setTogli] = useState("");
  const saltate = nonControllate(elenco, S.giorniMese, S.paga.value);
  // i turni dei mesi con busta servono per il confronto, anche se quei mesi non sono mai stati aperti
  useEffect(() => { void (async () => { for (const b of elenco) await S.leggiTurni(b.mese); })(); }, [elenco.map((b) => b.mese).join(), S.chiave.value]);
  return <>
    <button class="pieno" onClick={() => T.scegliPdf("busta")}>Aggiungi busta paga (PDF)</button>
    {avviso && <p class="nota" role="status">{avviso}</p>}
    {elenco.length > 0 && <Domande elenco={domande(elenco, S.giorniMese, S.paga.value, S.anagrafica.value.dipendente)} saltate={saltate} controllate={elenco.length - saltate.length} />}
    {m && <Maturato m={m} oreGiorno={S.oreGiorno.value} />}
    {elenco.map((b) => {
      const c = mancanti(S.giorniMese(b.mese), b.suppl, S.paga.value);
      return <section class="carta tabella"><span class="eti">{nomeMese(b.mese)}</span>
        {b.netto !== undefined && <p><span>Netto</span><b>{euro(b.netto)}</b></p>}
        {b.lordo !== undefined && <p><span>Lordo</span><b>{euro(b.lordo)}</b></p>}
        {b.suppl !== undefined && <p><span>Straordinari pagati</span><b>{n(b.suppl)} h</b></p>}
        {c && <p class={c.ore ? "errore" : "buono"}>{c.ore > 0 ? `Nell'app sono ${n(c.nostre)} h: in busta ne mancano ${n(c.ore)}${c.euro ? `, almeno ${euro(c.euro)} lordi` : ""}.` : c.ore < 0 ? `Nell'app sono solo ${n(c.nostre)} h: controlla i giorni di quel mese.` : "Straordinari: tornano."}</p>}
        {togli === b.mese ? <button class="errore" onClick={() => { S.buste.value = S.buste.value.filter((x) => x.mese !== b.mese); setTogli(""); }}>Tocca ancora per togliere</button>
          : <button class="piccolo" onClick={() => setTogli(b.mese)}>Togli</button>}
      </section>; })}
    <p class="nota">Il PDF viene letto qui sul telefono e non viene conservato: restano solo questi numeri.</p>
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

const CAMPI: [keyof Anagrafica, string][] = [["dipendente", "Dipendente"], ["azienda", "Azienda"], ["matr", "N° matricola"], ["contratto", "Contratto N°"], ["telefono", "Telefono azienda"], ["riferimento", "Persona di riferimento"], ["assunzione", "Data assunzione"], ["ccnl", "CCNL"], ["sede", "Matricola di sede"]];
function Numero({ etichetta, valore, salva }: { etichetta: string; valore: number; salva: (n: number) => void }) {
  return <label>{etichetta}<input type="text" inputMode="decimal" value={valore ? String(valore).replace(".", ",") : "0"}
    onChange={(e) => { const x = Number((e.target as HTMLInputElement).value.replace(",", ".")); if (Number.isFinite(x) && x >= 0 && x < 10000) salva(x); }} /></label>;
}

function Copia({ file, lascia }: { file: Uint8Array | null; lascia: () => void }) {
  const [password, setPassword] = useState("");
  const [msg, setMsg] = useState("");
  const [lavora, setLavora] = useState(false);
  const fai = async (come: "salva" | "condividi") => {
    if (password.length < MIN_PASSWORD) return setMsg(`Scegli una password di almeno ${MIN_PASSWORD} caratteri.`);
    setLavora(true); setMsg("Preparo la copia…");
    try {
      const d = await cifra(S.perLaCopia(), password);
      T[come](`Lavoro copia ${ymd(new Date())}.lavoro`, d);
      S.ultimaCopia.value = ymd(new Date()); setPassword(""); setMsg("");
    } catch { setMsg("Non riesco a creare la copia."); }
    setLavora(false);
  };
  const rimetti = async () => {
    setLavora(true); setMsg("Apro la copia…");
    try { S.ripristina(await decifra(file!, password)); location.reload(); return; }
    catch { setMsg("Password sbagliata o file non valido. Non ho cambiato nulla."); }
    setLavora(false);
  };
  return <section class="carta campi"><span class="eti">Copia su file</span>
    <label>Password del file<input type="password" autoComplete="off" maxLength={100} value={password} onInput={(e) => setPassword((e.target as HTMLInputElement).value)} /></label>
    {file ? <>
      <p>File scelto. Scrivi la sua password: i dati dell'app saranno sostituiti con quelli della copia.</p>
      <button class="pieno" disabled={lavora || !password} onClick={() => void rimetti()}>Sostituisci i dati</button>
      <button onClick={() => { lascia(); setPassword(""); setMsg(""); }}>Annulla</button>
    </> : <>
      <button class="pieno" disabled={lavora} onClick={() => void fai("salva")}>Salva copia</button>
      <button disabled={lavora} onClick={() => void fai("condividi")}>Condividi copia</button>
      <button onClick={() => T.scegliPdf("copia")}>Ripristina da un file</button>
      <p class="nota">{S.ultimaCopia.value ? `Ultima copia: ${S.ultimaCopia.value.split("-").reverse().join("/")}. ` : ""}Senza password non si apre e non si recupera: segnatela.</p>
    </>}
    {msg && <p class="nota" role="status">{msg}</p>}
  </section>;
}

function Opzioni({ mese, avviso, copia, lascia }: { mese: string; avviso: string; copia: Uint8Array | null; lascia: () => void }) {
  const [codice, setCodice] = useState("");
  const [err, setErr] = useState("");
  const p = S.paga.value, P = (k: keyof typeof p) => (v: number) => { S.paga.value = { ...S.paga.value, [k]: v }; };
  const collega = async () => {
    const k = codice.trim();
    if (!S.CHIAVE_OK.test(k)) return setErr("Codice non valido.");
    S.chiave.value = k; setErr(""); setCodice("");
    await S.leggiTurni(mese); await S.leggiTurni(spostaMese(mese, -1));
  };
  return <>
    <section class="carta"><span class="eti">Calendario</span>
      {S.chiave.value ? <><p>Collegato: legge solo giorni, orari e motivo delle assenze.</p><button onClick={() => { S.chiave.value = ""; }}>Scollega</button></>
        : <><p>Nel Calendario: Impostazioni → Dispositivi collegati → «Collega app Pasti», poi incolla qui il codice.</p>
          <input type="password" placeholder="Incolla il codice" value={codice} onInput={(e) => setCodice((e.target as HTMLInputElement).value)} />
          <button class="pieno" onClick={() => void collega()}>Collega</button></>}
      {err && <p class="errore">{err}</p>}
    </section>
    <section class="carta campi"><span class="eti">Dati per il foglio</span>
      {CAMPI.map(([k, e]) => <label>{e}<input type="text" maxLength={70} value={S.anagrafica.value[k]} onChange={(ev) => { S.anagrafica.value = { ...S.anagrafica.value, [k]: (ev.target as HTMLInputElement).value }; }} /></label>)}
      <button onClick={() => T.scegliPdf("modulo")}>{S.modulo.value ? "Cambia il modulo vuoto" : "Carica il modulo vuoto"}</button>
      {avviso && <p class="nota" role="status">{avviso}</p>}
    </section>
    <section class="carta campi"><span class="eti">Paga (per la stima)</span>
      <Numero etichetta="Paga oraria lorda €" valore={p.oraria} salva={P("oraria")} />
      <Numero etichetta="Ore ordinarie al giorno" valore={S.oreGiorno.value} salva={(v) => { if (v > 0 && v <= 12) S.oreGiorno.value = v; }} />
      <Numero etichetta="Straordinari: prime ore" valore={p.soglia} salva={P("soglia")} />
      <Numero etichetta="Maggiorazione prime ore %" valore={p.perc1} salva={P("perc1")} />
      <Numero etichetta="Maggiorazione dopo %" valore={p.perc2} salva={P("perc2")} />
      <Numero etichetta="Straordinario festivo %" valore={p.percFest} salva={P("percFest")} />
      <Numero etichetta="Domenica e festivi %" valore={p.percDomenica} salva={P("percDomenica")} />
      <Numero etichetta="Notturne (dalle 22:00) %" valore={p.percNotte} salva={P("percNotte")} />
      <Numero etichetta="Voci fisse ogni mese € (lordi)" valore={p.fisso} salva={P("fisso")} />
    </section>
    <section class="carta"><span class="eti">Orario di ogni giorno</span>
      <label class="spunta"><input type="checkbox" checked={S.chiedi.value} onChange={(e) => { const si = (e.target as HTMLInputElement).checked; if (si) { S.chiediDal.value = ymd(new Date()); if (!T.notificheOk()) T.chiediNotifiche(); } S.chiedi.value = si; }} /> Chiedimi che orario ho fatto</label>
      {S.chiedi.value && <label class="spunta"><input type="checkbox" checked={S.chiediRiposi.value} onChange={(e) => { S.chiediRiposi.value = (e.target as HTMLInputElement).checked; }} /> Anche nei giorni di riposo (alle 20)</label>}
      {S.chiedi.value && <label class="spunta"><input type="checkbox" checked={S.mostraOre.value} onChange={(e) => { S.mostraOre.value = (e.target as HTMLInputElement).checked; }} /> Scrivi l'orario nella notifica (si può leggere anche a telefono bloccato)</label>}
      <button onClick={() => { if (!T.notificheOk()) T.chiediNotifiche(); S.prova.value = true; T.provaNotifica(); }}>Prova la notifica</button>
      {S.prova.value && <p class="nota" role="status">Arriva tra 5 secondi. Torna alla schermata Home del telefono, poi toccala.</p>}
    </section>
    <section class="carta"><span class="eti">Promemoria di fine mese</span>
      <label class="spunta"><input type="checkbox" checked={S.promemoria.value} onChange={(e) => { const si = (e.target as HTMLInputElement).checked; S.promemoria.value = si; if (si && !T.notificheOk()) T.chiediNotifiche(); T.impostaPromemoria(si); }} /> Avvisami di mandare il foglio</label>
    </section>
    <CartaNuvola />
    <Copia file={copia} lascia={lascia} />
    <section class="carta"><span class="eti">Aggiornamenti</span>
      {TESTO[agg.value.stato] && <p>{TESTO[agg.value.stato]}</p>}
      <button onClick={() => { rimandato.value = false; controllaAggiornamento(true); }}>Controlla ora</button>
    </section>
  </>;
}

function App() {
  const [pagina, setPagina] = useState<Pagina>("ore");
  const [mese, setMese] = useState(S.meseOra());
  const [avviso, setAvviso] = useState("");
  const [copia, setCopia] = useState<Uint8Array | null>(null);
  const [nascosto, setNascosto] = useState(0);
  const [salvato, setSalvato] = useState<boolean | null>(null);       // esito dell'ultimo «Scarica PDF»
  useEffect(() => { void S.leggiTurni(mese); }, [mese, S.chiave.value]);
  useEffect(() => { controllaAggiornamento(); setAvviso(""); }, [pagina]);
  useEffect(() => {
    T.quandoPdf(async (tipo, dati) => {
      if (!dati) return setAvviso("File non letto (deve essere sotto i 3 MB).");
      if (tipo === "copia") { setPagina("opzioni"); return setCopia(dati); }
      try {
        if (tipo === "modulo") {
          if (!(await controllaModulo(dati))) return setAvviso("Non è il modulo vuoto: serve il PDF di una pagina.");
          S.modulo.value = T.inB64(dati); return setAvviso("Modulo caricato.");
        }
        setAvviso("Leggo la busta…");
        const r = leggiBusta(await testoPdf(dati));
        if (!r) return setAvviso("Non riconosco questa busta paga.");
        S.buste.value = [...S.buste.value.filter((b) => b.mese !== r.busta.mese), r.busta];
        const a = { ...S.anagrafica.value };
        for (const [k, v] of Object.entries(r.anagrafica)) if (!a[k as keyof Anagrafica]) a[k as keyof Anagrafica] = v;
        S.anagrafica.value = a;
        // la paga oraria e il rapporto netto/lordo vengono dalla busta piu' recente
        const ultima = S.buste.value.slice().sort((x, y) => y.mese.localeCompare(x.mese))[0];
        S.paga.value = { ...S.paga.value, oraria: ultima.oraria ?? S.paga.value.oraria };
        const c = mancanti(S.giorniMese(r.busta.mese), r.busta.suppl, S.paga.value);
        setAvviso(`Busta di ${nomeMese(r.busta.mese)} aggiunta.` + (c && c.ore > 0 ? ` Attenzione: mancano ${n(c.ore)} h di straordinario${c.euro ? ` (almeno ${euro(c.euro)} lordi)` : ""}.` : ""));
      } catch { setAvviso("Non riesco a leggere il file."); }
    });
    T.quandoSalvato(setSalvato);
    T.quandoToccata(() => { setPagina("ore"); setMese(S.meseOra()); scrollTo(0, 0); });
    const turniVicini = () => { void S.leggiTurni(S.meseOra()); void S.leggiTurni(spostaMese(S.meseOra(), 1)); };
    turniVicini();
    S.applicaConfermati(T.presiConfermati());
    T.impostaPromemoria(S.promemoria.value);
    if ((S.promemoria.value || S.chiedi.value) && !T.notificheOk()) T.chiediNotifiche();
    T.temaBarre(true);                                                  // l'app e' solo in stile «notte"
    const torna = () => { if (!document.hidden) { setNascosto((x) => x + 1); controllaAggiornamento(); S.applicaConfermati(T.presiConfermati()); turniVicini(); } };
    document.addEventListener("visibilitychange", torna);
    const ogni = setInterval(() => { if (!document.hidden) controllaAggiornamento(); }, 60000);
    return () => { document.removeEventListener("visibilitychange", torna); clearInterval(ogni); };
  }, []);
  useEffect(() => { if (nascosto) void S.leggiTurni(mese); }, [nascosto]);
  // ogni volta che cambiano turni o risposte si rifanno le notifiche
  const mese0 = S.meseOra();
  const avvisi = S.chiedi.value ? prossimiAvvisi([-1, 0, 1, 2].flatMap((i) => S.giorniMese(spostaMese(mese0, i))), Date.now(), S.chiediRiposi.value) : [];
  useEffect(() => { T.impostaAvvisi(avvisi, S.mostraOre.value); }, [avvisi.join(), S.mostraOre.value]);
  return <>
    <main>
      {S.errore.value && <p class="nota" role="status">{S.errore.value}</p>}
      {pagina === "ore" ? <Ore mese={mese} cambia={setMese} opzioni={() => setPagina("opzioni")} />
        : pagina === "foglio" ? <Rapportino mese={mese} cambia={setMese} avviso={avviso} />
        : pagina === "buste" ? <Buste avviso={avviso} />
        : pagina === "anno" ? <Riepilogo apri={(x) => { setMese(x); setPagina("ore"); scrollTo(0, 0); }} /> : <Opzioni mese={mese} avviso={avviso} copia={copia} lascia={() => setCopia(null)} />}
    </main>
    {agg.value.nuova > 0 && !rimandato.value && <div class="velo centro"><div class="conferma" role="dialog" aria-label="Nuovo aggiornamento">
      <h2>Nuovo aggiornamento</h2><p>È disponibile la versione 1.0.{agg.value.nuova}.</p><p class="nota">{TESTO[agg.value.stato]}</p>
      <button class="pieno" disabled={agg.value.stato === "scarico"} onClick={installa}>Scarica aggiornamento</button>
      <button onClick={() => { rimandato.value = true; }}>Più tardi</button>
    </div></div>}
    {salvato !== null && <div class="velo centro"><div class="conferma" role="alertdialog">
      <span class={salvato ? "segno" : "segno no"}>{salvato ? "✓" : "!"}</span>
      <h2>{T.ultimoNome.endsWith(".lavoro") ? (salvato ? "Copia salvata" : "Copia non salvata") : salvato ? "PDF scaricato" : "PDF non salvato"}</h2>
      <p>{salvato ? "Lo trovi nella cartella Download." : "Riprova, oppure usa «Condividi»."}</p>
      {salvato && !T.ultimoNome.endsWith(".lavoro") && <button class="pieno" onClick={() => { T.apri(); setSalvato(null); }}>Apri il PDF</button>}
      <button onClick={() => setSalvato(null)}>{salvato ? "Fatto" : "Chiudi"}</button>
    </div></div>}
    <nav>{([["ore", "Ore"], ["foglio", "Foglio"], ["buste", "Buste"], ["anno", "Anno"], ["opzioni", "Opzioni"]] as [Pagina, string][]).map(([k, t]) =>
      <button class={k === pagina ? "on" : ""} onClick={() => { setPagina(k); scrollTo(0, 0); }}>{t}</button>)}</nav>
  </>;
}
render(<App />, document.getElementById("app")!);
copiaAutomatica();
