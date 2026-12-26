import { ComponentChildren } from "preact";
import { tel } from "./telefono";

export const I = {
  menu: "M4 7h16M4 12h16M4 17h16", griglia: "M4 4h7v16H4zM13 4h7v16h-7z", righe: "M4 4h16v7H4zM4 13h16v7H4z", opz: "M4 7h10M18 7h2M4 17h4M12 17h8M16 5v4M10 15v4",
  indietro: "M19 12H5M11 6l-6 6 6 6", pin: "M9 4h6l-1 6 3 3H7l3-3zM12 13v7", camp: "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 20h4", archivio: "M4 5h16v4H4zM5 9v10h14V9M10 13h4",
  cestino: "M5 7h14M9 7V5h6v2M7 7l1 12h8l1-12", piu: "M12 5v14M5 12h14", lista: "M4 5h16v14H4zM8 12l3 3 5-6", foto: "M4 5h16v14H4zM4 16l5-5 4 4 3-3 4 4",
  mic: "M12 4a3 3 0 0 1 3 3v4a3 3 0 0 1-6 0V7a3 3 0 0 1 3-3zM6 11a6 6 0 0 0 12 0M12 17v3", tav: "M12 4a8 8 0 1 0 0 16c1 0 2-1 1-2s0-3 2-3h2a3 3 0 0 0 3-3c0-4-4-8-8-8M8 9h.01M12 8h.01M7 13h.01",
  globo: "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18", fuori: "M14 4h6v6M20 4l-9 9M18 14v6H4V6h6",
  etichetta: "M4 5h8l8 7-8 7H4zM8 12h.01", condividi: "M12 15V4M8 8l4-4 4 4M5 13v7h14v-7", nota: "M6 4h9l4 4v12H6zM9 12h7M9 16h5", x: "M6 6l12 12M18 6L6 18",
};
export const Icona = ({ d, s = 22 }: { d: string; s?: number }) => <svg aria-hidden="true" width={s} height={s} viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d={d} /></svg>;
export const Tasto = ({ d, nome, on, fa, testo }: { d: string; nome: string; on?: boolean; fa: () => void; testo?: boolean }) =>
  <button class={"ico" + (on ? " on" : "") + (testo ? " contesto" : "")} aria-label={nome} aria-pressed={on} onClick={fa}><Icona d={d} />{testo && <small>{nome}</small>}</button>;
/** Il riquadro di un link, come in Keep: si apre nel browser solo se lo tocchi. */
export const Collegamento = ({ url, sito }: { url: string; sito: string }) =>
  <button class="link" aria-label={"Apri " + sito} onClick={() => tel()?.apri(url)}>
    <span class="globo"><Icona d={I.globo} /></span>
    <span class="nome"><b>{sito}</b><small>{url.replace(/^https?:\/\//, "")}</small></span>
    <Icona d={I.fuori} s={18} />
  </button>;
export function Foglio({ titolo, chiudi, children }: { titolo: string; chiudi: () => void; children: ComponentChildren }) {
  return <div class="velo" onClick={(e) => { if (e.target === e.currentTarget) chiudi(); }}>
    <div class="foglio" role="dialog" aria-label={titolo}><div class="testa"><h2>{titolo}</h2><Tasto d={I.x} nome="Chiudi" fa={chiudi} /></div>{children}</div>
  </div>;
}
