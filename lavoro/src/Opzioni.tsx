// Opzioni: sei riquadri con il loro stato; ognuno apre la sua pagina.
import { useState } from "preact/hooks";
import * as S from "./store";
import { spostaMese, ymd } from "./ore";
import { Anagrafica } from "./busta";
import * as T from "./telefono";
import { MIN_PASSWORD, cifra, decifra } from "./copia";
import { CartaNuvola } from "./Nuvola";
import { agg, rimandato, controllaAggiornamento, testoStato } from "./aggiorna";
import { Riquadro, n, useIndietro } from "./ui";

/** Perche' la domanda arriva o no: letto dal telefono ogni volta che si guarda questa pagina. */
function StatoNotifiche() {
  const s = T.statoAvvisi();
  if (!s) return null;
  const quando = (t: number) => t ? new Date(t).toLocaleString("it-IT", { weekday: "short", day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }) : "nessuna";
  const riga = (ok: boolean, si: string, no: string) => <p class={ok ? "nota" : "errore"}>{ok ? "✓ " + si : "✗ " + no}</p>;
  return <section class="carta" aria-label="Stato delle notifiche"><span class="eti">Stato delle notifiche</span>
    {riga(s.notifiche, "Notifiche permesse", "Notifiche bloccate")}
    {riga(s.esatta, "Sveglia all'ora esatta permessa", "Sveglia all'ora esatta non permessa")}
    {riga(s.batteria, "Batteria senza restrizioni", "La batteria può fermare l'app: metti «Nessuna restrizione»")}
    <p class="nota">Prossima domanda: {quando(s.prossima)}</p>
    <p class="nota">Ultima sveglia arrivata: {quando(s.arrivata)}</p>
    <button onClick={T.impostazioniApp}>Apri le impostazioni dell'app</button>
  </section>;
}

export type Sezione = "" | "calendario" | "paga" | "dati" | "notifiche" | "copie" | "aggiornamenti";
const TITOLO: Record<Sezione, string> = { "": "Opzioni", calendario: "Calendario", paga: "La mia paga", dati: "Dati del foglio", notifiche: "Notifiche", copie: "Copie di sicurezza", aggiornamenti: "Aggiornamenti" };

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

function Indietro({ torna }: { torna: () => void }) {
  useIndietro(torna);
  return <button class="opz" onClick={torna}>‹ Opzioni</button>;
}

export function Opzioni({ sezione, apri, chiudi, mese, avviso, copia, lascia }: { sezione: Sezione; apri: (s: Sezione) => void; chiudi: () => void; mese: string; avviso: string; copia: Uint8Array | null; lascia: () => void }) {
  const [codice, setCodice] = useState("");
  const [err, setErr] = useState("");
  const p = S.paga.value, P = (k: keyof typeof p) => (v: number) => { S.paga.value = { ...S.paga.value, [k]: v }; };
  const collega = async () => {
    const k = codice.trim();
    if (!S.CHIAVE_OK.test(k)) return setErr("Codice non valido.");
    S.chiave.value = k; setErr(""); setCodice("");
    await S.leggiTurni(mese); await S.leggiTurni(spostaMese(mese, -1));
  };
  const collegato = !!S.chiave.value, datiOk = !!S.modulo.value && !!S.anagrafica.value.dipendente, avvisi = S.chiedi.value || S.promemoria.value;
  return <>
    <header class="testata"><h1>{TITOLO[sezione]}</h1>{sezione ? <Indietro torna={() => apri("")} /> : <button class="opz" onClick={chiudi}>Chiudi</button>}</header>
    {!sezione && <div class="riquadri alte">
      <Riquadro icona="lega" nome="Calendario" sotto={collegato ? "● Collegato" : "Da collegare"} tono={collegato ? "verde" : undefined} attenzione={!collegato} tocca={() => apri("calendario")} />
      <Riquadro icona="soldi" nome="La mia paga" sotto={p.oraria ? `${n(p.oraria)} € · ${n(S.oreGiorno.value)} ore` : "Da impostare"} tocca={() => apri("paga")} />
      <Riquadro icona="foglio" nome="Dati del foglio" sotto={datiOk ? "● Completi" : "Da completare"} tono={datiOk ? "verde" : undefined} tocca={() => apri("dati")} />
      <Riquadro icona="campana" nome="Notifiche" sotto={avvisi ? "● Accese" : "Spente"} tono={avvisi ? "verde" : undefined} tocca={() => apri("notifiche")} />
      <Riquadro icona="scudo" nome="Copie" sotto={S.nuvola.value ? "● Online attiva" : S.ultimaCopia.value ? "Solo su file" : "Da attivare"} tono={S.nuvola.value ? "verde" : undefined} attenzione={!S.nuvola.value && !S.ultimaCopia.value} tocca={() => apri("copie")} />
      <Riquadro icona="giu" nome="Aggiornamenti" sotto={agg.value.nuova > 0 ? "Ce n'è uno nuovo" : agg.value.stato === "aggiornata" ? "Già l'ultima" : "Controlla"} tocca={() => apri("aggiornamenti")} />
    </div>}
    {sezione === "calendario" && <section class="carta">
      {collegato ? <><p>Collegato: legge solo giorni, orari e motivo delle assenze.</p><button onClick={() => { S.chiave.value = ""; }}>Scollega</button></>
        : <><p>Nel Calendario: Impostazioni → Dispositivi collegati → «Collega app Pasti», poi incolla qui il codice.</p>
          <input type="password" placeholder="Incolla il codice" value={codice} onInput={(e) => setCodice((e.target as HTMLInputElement).value)} />
          <button class="pieno" onClick={() => void collega()}>Collega</button></>}
      {err && <p class="errore">{err}</p>}
    </section>}
    {sezione === "dati" && <section class="carta campi">
      <button onClick={() => T.scegliPdf("modulo")}>{S.modulo.value ? "Cambia il modulo vuoto" : "Carica il modulo vuoto"}</button>
      {avviso && <p class="nota" role="status">{avviso}</p>}
      {CAMPI.map(([k, e]) => <label>{e}<input type="text" maxLength={70} value={S.anagrafica.value[k]} onChange={(ev) => { S.anagrafica.value = { ...S.anagrafica.value, [k]: (ev.target as HTMLInputElement).value }; }} /></label>)}
    </section>}
    {sezione === "paga" && <section class="carta campi">
      <Numero etichetta="Paga oraria lorda €" valore={p.oraria} salva={P("oraria")} />
      <Numero etichetta="Ore ordinarie al giorno" valore={S.oreGiorno.value} salva={(v) => { if (v > 0 && v <= 12) S.oreGiorno.value = v; }} />
      <Numero etichetta="Straordinari: prime ore" valore={p.soglia} salva={P("soglia")} />
      <Numero etichetta="Maggiorazione prime ore %" valore={p.perc1} salva={P("perc1")} />
      <Numero etichetta="Maggiorazione dopo %" valore={p.perc2} salva={P("perc2")} />
      <Numero etichetta="Straordinario festivo %" valore={p.percFest} salva={P("percFest")} />
      <Numero etichetta="Domenica e festivi %" valore={p.percDomenica} salva={P("percDomenica")} />
      <Numero etichetta="Notturne (dalle 22:00) %" valore={p.percNotte} salva={P("percNotte")} />
      <Numero etichetta="Voci fisse ogni mese € (lordi)" valore={p.fisso} salva={P("fisso")} />
    </section>}
    {sezione === "notifiche" && <>
      <section class="carta"><span class="eti">Orario di ogni giorno</span>
        <label class="spunta"><input type="checkbox" checked={S.chiedi.value} onChange={(e) => { const si = (e.target as HTMLInputElement).checked; if (si) { S.chiediDal.value = ymd(new Date()); if (!T.notificheOk()) T.chiediNotifiche(); } S.chiedi.value = si; }} /> Chiedimi che orario ho fatto</label>
        {S.chiedi.value && <label class="spunta"><input type="checkbox" checked={S.chiediRiposi.value} onChange={(e) => { S.chiediRiposi.value = (e.target as HTMLInputElement).checked; }} /> Anche nei giorni di riposo (alle 20)</label>}
        {S.chiedi.value && <label class="spunta"><input type="checkbox" checked={S.mostraOre.value} onChange={(e) => { S.mostraOre.value = (e.target as HTMLInputElement).checked; }} /> Scrivi l'orario nella notifica (si può leggere anche a telefono bloccato)</label>}
        <button onClick={() => { if (!T.notificheOk()) T.chiediNotifiche(); S.prova.value = true; T.provaNotifica(); }}>Prova la notifica</button>
        {S.prova.value && <p class="nota" role="status">Arriva tra circa un minuto. Chiudi l'app come fai di solito, anche dalle app recenti.</p>}
      </section>
      <StatoNotifiche />
      <section class="carta"><span class="eti">Promemoria di fine mese</span>
        <label class="spunta"><input type="checkbox" checked={S.promemoria.value} onChange={(e) => { const si = (e.target as HTMLInputElement).checked; S.promemoria.value = si; if (si && !T.notificheOk()) T.chiediNotifiche(); T.impostaPromemoria(si); }} /> Avvisami di mandare il foglio</label>
      </section>
    </>}
    {sezione === "copie" && <><CartaNuvola /><Copia file={copia} lascia={lascia} /></>}
    {sezione === "aggiornamenti" && <section class="carta">
      {testoStato() && <p>{testoStato()}</p>}
      <button class="pieno" onClick={() => { rimandato.value = false; controllaAggiornamento(true); }}>Controlla ora</button>
    </section>}
  </>;
}
