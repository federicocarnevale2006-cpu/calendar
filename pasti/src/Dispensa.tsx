// Schermata «Cucina con quello che ho».
import { casa, dispensa, esclusi, voti } from "./store";
import { cosaCucino, scelte } from "./dispensa";
import { permesse } from "./plan";
import type { Ricetta } from "./recipes";

export function Dispensa({ foto, apri }: { foto: (id: string) => string; apri: (id: string) => void }) {
  const ricette: Ricetta[] = permesse(esclusi.value, Object.keys(voti.value).filter((id) => voti.value[id].mai));
  const ho = dispensa.value, trovate = cosaCucino(ricette, ho, casa.value);
  const tocca = (n: string) => { dispensa.value = ho.includes(n) ? ho.filter((x) => x !== n) : [...ho, n]; };
  return (
    <>
      <button class="link indietro" onClick={() => history.back()}>‹ Indietro</button>
      <header><small>Tocca quello che hai in casa</small><h1>Cucina con quello che ho</h1></header>
      {scelte(ricette).map(([reparto, nomi], i) => (
        <details class="carta" open={i === 0 || nomi.some((n) => ho.includes(n))}>
          <summary>{reparto}</summary>
          <div class="chip">{nomi.map((n) => <button class={ho.includes(n) ? "on" : ""} aria-pressed={ho.includes(n)} onClick={() => tocca(n)}>{n}</button>)}</div>
        </details>
      ))}
      <p class="nota">Sale, pepe, olio, aceto e quello che hai segnato «in casa» nella Spesa li do per presenti. I contorni non sono contati.</p>
      {ho.length > 0 && <button class="leggero" onClick={() => { dispensa.value = []; }}>Azzera la scelta</button>}
      {ho.length > 0 && <h2>{trovate.length ? `${trovate.length} ricette` : "Con questi ingredienti non trovo ricette: aggiungine altri."}</h2>}
      {trovate.map(({ r, manca }) => (
        <button class="riga" onClick={() => apri(r.id)}>
          {foto(r.id) && <img class="mini" src={foto(r.id)} alt="" loading="lazy" />}
          <span class="cresci"><b>{r.nome}</b><small>{manca.length ? "Ti manca: " + manca.join(", ") : "Hai tutto"}</small></span>
        </button>
      ))}
    </>
  );
}
