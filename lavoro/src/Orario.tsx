// Scelta dell'orario nello stile dell'app, al posto dell'orologio di Android: un tocco per l'ora, uno per i minuti.
import { useState } from "preact/hooks";
import { useIndietro } from "./ui";

const due = (x: number) => String(x).padStart(2, "0");

function Scelta({ nome, valore, salva, chiudi }: { nome: string; valore: string; salva: (v: string) => void; chiudi: () => void }) {
  const [ora, setOra] = useState<number | null>(valore ? Number(valore.slice(0, 2)) : null);
  const [min, setMin] = useState(valore ? Number(valore.slice(3, 5)) : 0);
  useIndietro(chiudi);
  const sposta = (n: number) => setMin((min + n + 60) % 60);
  return <div class="velo sopra" onClick={(e) => e.target === e.currentTarget && chiudi()}><div class="foglio" role="dialog" aria-label={"Orario: " + nome}>
    <span class="eti">{nome}</span>
    <div class="grande" aria-live="polite"><b>{ora === null ? "--" : due(ora)}</b>:<b>{due(min)}</b></div>
    <span class="piccolo-titolo">Ora</span>
    <div class="ore24">{Array.from({ length: 24 }, (_, i) => (i + 6) % 24).map((h) =>
      <button class={h === ora ? "on" : ""} aria-pressed={h === ora} aria-label={"ore " + h} onClick={() => setOra(h)}>{h}</button>)}</div>
    <span class="piccolo-titolo">Minuti</span>
    <div class="minuti">{[0, 15, 30, 45].map((m) => <button class={m === min ? "on" : ""} aria-pressed={m === min} aria-label={"minuti " + due(m)} onClick={() => setMin(m)}>{due(m)}</button>)}</div>
    <div class="minuti due"><button onClick={() => sposta(-5)}>− 5 min</button><button onClick={() => sposta(5)}>+ 5 min</button></div>
    <button class="pieno" disabled={ora === null} onClick={() => { salva(`${due(ora!)}:${due(min)}`); chiudi(); }}>Fatto</button>
    <div class="minuti due"><button onClick={chiudi}>Annulla</button><button onClick={() => { salva(""); chiudi(); }}>Svuota</button></div>
  </div></div>;
}

export function Orario({ nome, etichetta, valore, salva }: { nome: string; etichetta: string; valore: string; salva: (v: string) => void }) {
  const [aperto, setAperto] = useState(false);
  return <div class="campo-ora"><span>{etichetta}</span>
    <button class={valore ? "" : "vuoto"} aria-label={nome} onClick={() => setAperto(true)}>{valore || "--:--"}</button>
    {aperto && <Scelta nome={nome} valore={valore} salva={salva} chiudi={() => setAperto(false)} />}
  </div>;
}
