// Modalita' cucina: un passo alla volta, scritte grandi, schermo sempre acceso.
import { signal } from "@preact/signals";
import { useEffect, useState } from "preact/hooks";
import { CONTORNI } from "./recipes";
import { passiCucina, tempi } from "./cucina";
import { perId, quantita } from "./plan";
import { schermoAcceso } from "./telefono";
import { avvia } from "./timer";

// a che punto si era, per ogni ricetta: tornando indietro e rientrando si riparte da li' (finche' l'app resta aperta)
const punto = signal<Record<string, number>>({});

export function Cucina({ id, n }: { id: string; n: number }) {
  const r = perId(id);
  const [minuti, setMinuti] = useState(10);
  useEffect(() => schermoAcceso(), []);
  if (!r) return null;
  const passi = passiCucina(r), c = CONTORNI[r.contorno];
  // 0 = ingredienti, poi i passi, poi «fatto»
  const i = Math.min(punto.value[id] || 0, passi.length + 1);
  const vai = (x: number) => { punto.value = { ...punto.value, [id]: x }; scrollTo(0, 0); };
  const esci = () => history.back();
  const ingredienti = <ul class="ingredienti">{[...r.ing, ...(c?.ing || [])].map((x) => <li>{x.n}, {x.q ? quantita(x.q * n, x.u) : "q.b."}</li>)}</ul>;
  const eti = i === 0 ? "Prima di cominciare" : i <= passi.length ? `Passo ${i} di ${passi.length}` : "Finito";
  return (
    <div class="cucina">
      <button class="link" onClick={esci}>‹ Esci dalla cucina</button>
      <div><span class="eti">{eti}</span><b>{r.nome}</b></div>
      <progress max={passi.length + 1} value={i} />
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
      {i > passi.length && <p class="passo">Buon appetito!{r.lavoro ? " Se lo porti al lavoro, lascia intiepidire e mettilo in frigo entro 2 ore." : ""}</p>}
      <div class="avanti">
        <button disabled={i === 0} onClick={() => vai(i - 1)}>‹ Indietro</button>
        {i <= passi.length
          ? <button class="si" onClick={() => vai(i + 1)}>{i === 0 ? "Comincia" : i === passi.length ? "Fatto" : "Avanti ›"}</button>
          : <button class="si" onClick={() => { vai(0); esci(); }}>Chiudi</button>}
      </div>
    </div>
  );
}
