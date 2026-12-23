// Modalita' cucina: un passo alla volta, scritte grandi, schermo sempre acceso, lettura ad alta voce.
import { signal } from "@preact/signals";
import { useEffect, useState } from "preact/hooks";
import { CONTORNI } from "./recipes";
import { passiCucina, tempi } from "./cucina";
import { perId, quantita } from "./plan";
import { leggi, schermoAcceso, taci, voceOk } from "./telefono";
import { avvia } from "./timer";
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
  const passi = r ? passiCucina(r) : [], c = r ? CONTORNI[r.contorno] : undefined;
  // 0 = ingredienti, poi i passi, poi «fatto»
  const i = Math.min(punto.value[id] || 0, passi.length + 1);
  const righe = r ? [...r.ing, ...(c?.ing || [])].map((x) => `${x.n}, ${x.q ? quantita(x.q * n, x.u) : "quanto basta"}`) : [];
  const daLeggere = i === 0 ? "Ingredienti. " + righe.join(". ") : i <= passi.length ? passi[i - 1] : "Finito. Buon appetito!";
  useEffect(() => schermoAcceso(), []);
  useEffect(() => { if (daSolo.value) leggi(daLeggere); return taci; }, [i]);
  if (!r) return null;
  const vai = (x: number) => { punto.value = { ...punto.value, [id]: x }; scrollTo(0, 0); };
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
        <button class={daSolo.value ? "on" : ""} aria-pressed={daSolo.value} onClick={() => { daSolo.value = !daSolo.value; try { localStorage.setItem("pasti-leggi", daSolo.value ? "1" : "0"); } catch { /* */ } if (daSolo.value) leggi(daLeggere); else taci(); }}>Leggi da solo</button>
      </div>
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
