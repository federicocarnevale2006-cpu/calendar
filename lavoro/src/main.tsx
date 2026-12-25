import { render } from "preact";
import { useEffect, useState } from "preact/hooks";
import "./style.css";
import * as S from "./store";
import { spostaMese } from "./ore";
import { leggiBusta, testoPdf, Anagrafica } from "./busta";
import { controllaModulo, nomeMese } from "./rapportino";
import * as T from "./telefono";
import { prossimiAvvisi } from "./conferme";
import { controlla, esito } from "./controllo";
import { copiaAutomatica } from "./nuvola";
import { agg, rimandato, controllaAggiornamento, installa, testoStato } from "./aggiorna";
import { Oggi, Vai } from "./Oggi";
import { Turni } from "./Turni";
import { Soldi, Parte } from "./Soldi";
import { Foglio } from "./Foglio";
import { Opzioni, Sezione } from "./Opzioni";
import { Icona, quandoBase } from "./ui";

type Pagina = "oggi" | "turni" | "soldi" | "foglio" | "opzioni";

function App() {
  const [pagina, setPagina] = useState<Pagina>("oggi");
  const [parte, setParte] = useState<Parte>("mese");
  const [sezione, setSezione] = useState<Sezione>("");
  const [agenzia, setAgenzia] = useState(false);
  const [mese, setMese] = useState(S.meseOra());
  const [avviso, setAvviso] = useState("");
  const [copia, setCopia] = useState<Uint8Array | null>(null);
  const [nascosto, setNascosto] = useState(0);
  const [salvato, setSalvato] = useState<boolean | null>(null);       // esito dell'ultimo «Scarica PDF»
  const apri = (p: Pagina) => { setPagina(p); setSezione(""); setAgenzia(false); if (p !== "turni" && p !== "soldi" && p !== "foglio") setMese(S.meseOra()); scrollTo(0, 0); };
  // «Indietro» a finestre chiuse: prima gli avvisi al centro, poi si torna a Oggi, poi si esce
  quandoBase(() => {
    if (salvato !== null) { setSalvato(null); return true; }
    if (agg.value.nuova > 0 && !rimandato.value) { rimandato.value = true; return true; }
    if (pagina === "oggi") return false;
    apri("oggi"); return true;
  });
  const vai = (v: Vai) => {
    if (v === "soldi" || v === "agenzia") { apri("soldi"); setMese(S.meseOra()); setParte("mese"); setAgenzia(v === "agenzia"); }
    else if (v === "calendario") { apri("opzioni"); setSezione("calendario"); }
    else { apri(v); if (v !== "opzioni") setMese(S.meseOra()); }
  };
  useEffect(() => { void S.leggiTurni(mese); }, [mese, S.chiave.value]);
  useEffect(() => { controllaAggiornamento(); setAvviso(""); }, [pagina, parte, sezione]);
  useEffect(() => {
    T.quandoPdf(async (tipo, dati) => {
      if (!dati) return setAvviso("File non letto (deve essere sotto i 3 MB).");
      if (tipo === "copia") { setPagina("opzioni"); setSezione("copie"); return setCopia(dati); }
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
        await S.leggiTurni(r.busta.mese);
        const e = esito(controlla(r.busta, S.buste.value, S.giorniMese(r.busta.mese), S.paga.value));
        setAvviso(`Busta di ${nomeMese(r.busta.mese)} aggiunta. ${e.testo}${e.bene ? "." : ": guarda in «Buste»."}`);
      } catch { setAvviso("Non riesco a leggere il file."); }
    });
    T.quandoSalvato(setSalvato);
    T.quandoToccata(() => { setPagina("oggi"); setMese(S.meseOra()); scrollTo(0, 0); });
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
      {pagina === "oggi" ? <Oggi vai={vai} />
        : pagina === "turni" ? <Turni mese={mese} cambia={setMese} />
        : pagina === "soldi" ? <Soldi parte={parte} scegli={setParte} mese={mese} cambia={setMese} apriMese={(x) => { setMese(x); apri("turni"); }} avviso={avviso} agenzia={agenzia} chiediAgenzia={setAgenzia} />
        : pagina === "foglio" ? <Foglio mese={mese} cambia={setMese} avviso={avviso} />
        : <Opzioni sezione={sezione} apri={(s) => { setSezione(s); scrollTo(0, 0); }} chiudi={() => apri("oggi")} mese={mese} avviso={avviso} copia={copia} lascia={() => setCopia(null)} />}
    </main>
    {agg.value.nuova > 0 && !rimandato.value && <div class="velo centro"><div class="conferma" role="dialog" aria-label="Nuovo aggiornamento">
      <h2>Nuovo aggiornamento</h2><p>È disponibile la versione 1.0.{agg.value.nuova}.</p><p class="nota" role="status">{testoStato()}</p>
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
    <nav>{([["oggi", "Oggi"], ["turni", "Turni"], ["soldi", "Soldi"], ["foglio", "Foglio"]] as const).map(([k, t]) =>
      <button class={k === pagina ? "on" : ""} aria-current={k === pagina ? "page" : undefined} onClick={() => apri(k)}><Icona nome={k} />{t}</button>)}</nav>
  </>;
}
render(<App />, document.getElementById("app")!);
copiaAutomatica();
