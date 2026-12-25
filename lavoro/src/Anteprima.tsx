// Il rapportino come verrà, prima di scaricarlo o mandarlo.
import { useEffect, useRef, useState } from "preact/hooks";
import { disegna } from "./disegna";
import { useIndietro } from "./ui";

export function Anteprima({ pdf, salva, condividi, chiudi }: { pdf: Uint8Array; salva: () => void; condividi: () => void; chiudi: () => void }) {
  useIndietro(chiudi);
  const tela = useRef<HTMLCanvasElement>(null);
  const [grande, setGrande] = useState(false);
  const [stato, setStato] = useState("Preparo l'anteprima…");
  useEffect(() => { disegna(pdf, tela.current!, 1785).then(() => setStato(""), () => setStato("Non riesco a mostrarlo: puoi comunque scaricarlo.")); }, [pdf]);
  return <div class="anteprima" role="dialog" aria-label="Anteprima del foglio">
    <div class="alto"><b>Anteprima</b><button onClick={() => setGrande(!grande)}>{grande ? "Rimpicciolisci" : "Ingrandisci"}</button></div>
    <div class="carta-foglio">{stato && <p class="nota" role="status">{stato}</p>}<canvas ref={tela} class={grande ? "grande-foglio" : ""} onClick={() => setGrande(!grande)} /></div>
    <button class="pieno" onClick={() => { salva(); chiudi(); }}>Scarica PDF</button>
    <div class="due-tasti"><button onClick={condividi}>Condividi</button><button onClick={chiudi}>Chiudi</button></div>
  </div>;
}
