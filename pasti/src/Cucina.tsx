// Modalita' cucina: un passo alla volta, scritte grandi, schermo sempre acceso, lettura ad alta voce.
import { signal } from "@preact/signals";
import { useEffect, useRef, useState } from "preact/hooks";
import { CONTORNI } from "./recipes";
import { aVoce, passiCucina, quantoManca, serveDopo, tempi } from "./cucina";
import { perId, quantita } from "./plan";
import { ascolta, ascoltoPossibile, leggi, schermoAcceso, statoAscolto, taci, voceOk } from "./telefono";
import { comando, Comando } from "./comandi";
import { avvia, ferma, preparaAudio, suonaRado, timers } from "./timer";
import { freezer } from "./store";
import { metti } from "./freezer";
import { ymd } from "./shifts";

// a che punto si era, per ogni ricetta: tornando indietro e rientrando si riparte da li' (finche' l'app resta aperta)
const punto = signal<Record<string, number>>({});
const daSolo = signal((() => { try { return localStorage.getItem("pasti-leggi") === "1"; } catch { return false; } })());

export function Cucina({ id, n }: { id: string; n: number }) {
  const r = perId(id);
  const [minuti, setMinuti] = useState(10);
  const [congelate, setCongelate] = useState(Math.max(1, n - 1));
  const [messe, setMesse] = useState(0);
  const [risposta, setRisposta] = useState<{ i: number; t: string }>({ i: -1, t: "" });
  const passi = r ? passiCucina(r) : [], c = r ? CONTORNI[r.contorno] : undefined;
  // 0 = ingredienti, poi i passi, poi «fatto»
  const i = Math.min(punto.value[id] || 0, passi.length + 1);
  const righe = r ? [...r.ing, ...(c?.ing || [])].map((x) => `${x.n}, ${x.q ? quantita(x.q * n, x.u) : "quanto basta"}`) : [];
  const daLeggere = i === 0 ? "Ingredienti. " + aVoce(righe.join(". ")) : i <= passi.length ? passi[i - 1] : "Finito. Buon appetito!";
  useEffect(() => schermoAcceso(), []);
  useEffect(() => { if (daSolo.value) leggi(daLeggere); return taci; }, [i]);
  // comandi a voce, solo con «Leggi da solo» acceso: la funzione e' sempre quella dell'ultimo disegno
  const esegui = useRef<(c: Comando) => void>(() => {});
  const ascoltando = daSolo.value && ascoltoPossibile;
  useEffect(() => {
    if (!ascoltando) return;
    suonaRado(true);
    const fine = ascolta((frasi) => { const c = frasi.map(comando).find(Boolean); if (c) esegui.current(c); });
    return () => { suonaRado(false); fine(); };
  }, [ascoltando]);
  if (!r) return null;
  const vai = (x: number) => { preparaAudio(); punto.value = { ...punto.value, [id]: x }; scrollTo(0, 0); };
  const nomeTimer = `${r.nome}${i >= 1 && i <= passi.length ? ", passo " + i : ""}`;
  // risposta a una domanda: si sente e si vede, finche' si resta su quel passo
  const rispondi = (t: string) => { setRisposta({ i, t }); leggi(t); };
  esegui.current = (c) => {
    if (c.t === "ingredienti") rispondi(aVoce(`Ingredienti per ${n} ${n === 1 ? "porzione" : "porzioni"}. ${righe.join(". ")}.`));
    else if (c.t === "serve") {
      const s = serveDopo(r, i);
      rispondi(s ? aVoce(`Al passo ${s.passo} ti servono: ${s.ing.map((x) => `${x.n}, ${x.q ? quantita(x.q * n, x.u) : "quanto basta"}`).join("; ")}.`) : "Per i prossimi passi non servono altri ingredienti.");
    } else if (c.t === "manca") rispondi(timers.value.length ? quantoManca(timers.value, Date.now()) : `Non ci sono timer. ${i >= 1 && i <= passi.length ? `Sei al passo ${i} di ${passi.length}.` : ""}`);
    else if (c.t === "avanti") { if (i <= passi.length) vai(i + 1); }
    else if (c.t === "indietro") { if (i > 0) vai(i - 1); }
    else if (c.t === "rileggi") leggi(daLeggere);
    else if (c.t === "timer") {
      const m = c.min ?? (i >= 1 && i <= passi.length ? tempi(passi[i - 1])[0] : undefined);
      if (!m) { leggi("Per quanti minuti? Di' timer e il numero."); return; }
      avvia(nomeTimer, m); leggi(`Timer di ${m} ${m === 1 ? "minuto" : "minuti"} avviato.`);
    } else {
      // «ferma»: prima quelli che stanno suonando, altrimenti l'ultimo avviato
      const suonano = timers.value.filter((t) => t.fine <= Date.now());
      const via = c.tutti ? [...timers.value] : suonano.length ? suonano : timers.value.slice(-1);
      via.forEach((t) => ferma(t.id));
      leggi(via.length > 1 ? "Timer fermati." : via.length ? "Timer fermato." : "Non ci sono timer.");
    }
  };
  const esci = () => history.back();
  const ingredienti = <ul class="ingredienti">{[...r.ing, ...(c?.ing || [])].map((x) => <li>{x.n}, {x.q ? quantita(x.q * n, x.u) : "q.b."}</li>)}</ul>;
  const eti = i === 0 ? "Prima di cominciare" : i <= passi.length ? `Passo ${i} di ${passi.length}` : "Finito";
  return (
    <div class="cucina">
      <button class="link" onClick={esci}>‹ Esci dalla cucina</button>
      <div><span class="eti">{eti}</span><b>{r.nome}</b></div>
      <progress max={passi.length + 1} value={i} />
      <div class="filtri">
        <button onClick={() => leggi(daLeggere)}>🔊 Leggi</button>
        <button class={daSolo.value ? "on" : ""} aria-pressed={daSolo.value} onClick={() => { preparaAudio(); daSolo.value = !daSolo.value; try { localStorage.setItem("pasti-leggi", daSolo.value ? "1" : "0"); } catch { /* */ } if (daSolo.value) leggi(daLeggere); else taci(); }}>Leggi da solo</button>
      </div>
      {ascoltando && statoAscolto.value === "ascolto" && <p class="nota ascolto">🎤 Ti ascolto: «fatto» o «poi», «indietro», «rileggi», «cosa serve», «dimmi gli ingredienti», «timer 5 minuti», «quanto manca», «ferma». Aspetta che finisca di leggere.</p>}
      {ascoltando && statoAscolto.value === "permesso" && <p class="nota">Per i comandi a voce serve il permesso del microfono: Impostazioni → App → Pasti → Autorizzazioni.</p>}
      {ascoltando && statoAscolto.value === "manca" && <p class="nota">Questo telefono non ha il riconoscimento vocale senza internet: i comandi a voce non sono disponibili.</p>}
      {ascoltando && statoAscolto.value === "lingua" && <p class="nota">Manca l'italiano per il riconoscimento senza internet: accetta lo scaricamento, poi spegni e riaccendi «Leggi da solo».</p>}
      {ascoltando && statoAscolto.value === "errore" && <p class="nota">Il microfono non risponde: spegni e riaccendi «Leggi da solo».</p>}
      {risposta.i === i && <p class="nota ascolto">{risposta.t}</p>}
      {!voceOk.value && <p class="nota">Sul telefono non c'è una voce italiana che funziona senza internet. Si scarica da Impostazioni → Sintesi vocale.</p>}
      {i === 0 && <><p class="passo">Prepara gli ingredienti per {n} {n === 1 ? "porzione" : "porzioni"}:</p>{ingredienti}</>}
      {i > 0 && i <= passi.length && (
        <>
          <p class="passo">{passi[i - 1]}</p>
          {tempi(passi[i - 1]).map((m) => <button class="tempo" onClick={() => avvia(`${r.nome}, passo ${i}`, m)}>⏱ Avvia timer {m} {m === 1 ? "minuto" : "minuti"}</button>)}
          <div class="porzioni mano">
            <button aria-label="Un minuto in meno" onClick={() => setMinuti(Math.max(1, minuti - 1))}>−</button>
            <button class="largo" onClick={() => avvia(`${r.nome}, passo ${i}`, minuti)}>Timer a mano: {minuti} min</button>
            <button aria-label="Un minuto in più" onClick={() => setMinuti(Math.min(180, minuti + 1))}>+</button>
          </div>
          <details><summary>Ingredienti e quantità</summary>{ingredienti}</details>
        </>
      )}
      {i > passi.length && <>
        <p class="passo">Buon appetito!{r.lavoro ? " Se lo porti al lavoro, lascia intiepidire e mettilo in frigo entro 2 ore." : ""}</p>
        {r.freezer && <div class="carta"><h3>Ne avanza per il freezer?</h3>
          {messe ? <p>Segnate {messe} {messe === 1 ? "porzione" : "porzioni"} nel freezer.</p> : <>
            <div class="porzioni mano">
              <button aria-label="Una porzione in meno" onClick={() => setCongelate(Math.max(1, congelate - 1))}>−</button>
              <button class="largo" onClick={() => { freezer.value = metti(freezer.value, r.id, congelate, ymd(new Date())); setMesse(congelate); }}>Metti {congelate} nel freezer</button>
              <button aria-label="Una porzione in più" onClick={() => setCongelate(Math.min(12, congelate + 1))}>+</button>
            </div>
          </>}
        </div>}
      </>}
      <div class="avanti">
        <button disabled={i === 0} onClick={() => vai(i - 1)}>‹ Indietro</button>
        {i <= passi.length
          ? <button class="si" onClick={() => vai(i + 1)}>{i === 0 ? "Comincia" : i === passi.length ? "Fatto" : "Avanti ›"}</button>
          : <button class="si" onClick={() => { vai(0); esci(); }}>Chiudi</button>}
      </div>
    </div>
  );
}
