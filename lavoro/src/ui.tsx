// Pezzi comuni delle schermate: icone, riquadri, scelta a segmenti, finestre dal basso e tasto «indietro».
import { useLayoutEffect, useRef } from "preact/hooks";
import type { ComponentChildren } from "preact";
import { spostaMese } from "./ore";
import { nomeMese } from "./rapportino";

export const n = (x: number) => String(Math.round(x * 100) / 100).replace(".", ",");
export const euro = (x: number) => x.toLocaleString("it-IT", { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + " €";
export const intero = (x: number) => Math.round(x).toLocaleString("it-IT", { useGrouping: true }) + " €";

// Indietro del telefono: chiude l'ultima finestra aperta; a finestre chiuse torna alla schermata principale.
const pila: { fai: () => void }[] = [];
let allaBase: () => boolean = () => false;
export const quandoBase = (f: () => boolean) => { allaBase = f; };
(window as unknown as { __indietro?: () => boolean }).__indietro = () => { const x = pila[pila.length - 1]; if (x) { x.fai(); return true; } return allaBase(); };
export function useIndietro(chiudi: () => void) {
  const ultimo = useRef(chiudi);
  ultimo.current = chiudi;
  useLayoutEffect(() => { const v = { fai: () => ultimo.current() }; pila.push(v); return () => { pila.splice(pila.indexOf(v), 1); }; }, []);
}

export const ICONE = {
  oggi: "M3 11l9-7 9 7v9h-6v-6H9v6H3z", turni: "M4 6h16v14H4zM4 10h16M9 3v4M15 3v4",
  soldi: "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18M15 8.5a4.5 4.5 0 1 0 0 7M6.5 11h6M6.5 14h5.5", foglio: "M6 3h9l4 4v14H6zM14 3v5h5M9 13h7M9 17h7",
  opzioni: "M4 7h10M18 7h2M4 17h4M12 17h8M16 5v4M10 15v4", liberi: "M12 8a4 4 0 1 0 0 8a4 4 0 0 0 0-8M12 2v3M12 19v3M2 12h3M19 12h3",
  regalo: "M4 11h16v10H4zM3 7h18v4H3zM12 7v14M12 7C8 7 7 3 9.5 3S12 7 12 7s0-4 2.5-4S16 7 12 7", salva: "M4 8l8-4 8 4v10l-8 4-8-4zM4 8l8 4 8-4M12 12v10",
  chat: "M4 5h16v11H9l-5 4z", scudo: "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z", campana: "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4",
  giu: "M12 4v11M7 11l5 5 5-5M5 20h14", lega: "M10 14a4 4 0 0 0 6 0l3-3a4 4 0 0 0-6-6l-1 1M14 10a4 4 0 0 0-6 0l-3 3a4 4 0 0 0 6 6l1-1",
};
export type Segno = keyof typeof ICONE;
export const Icona = ({ nome }: { nome: Segno }) => <svg class="icona" aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d={ICONE[nome]} /></svg>;

export function Riquadro({ icona, valore, nome, sotto, tono, attenzione, tocca }: { icona?: Segno; valore?: string; nome: string; sotto?: string; tono?: "ambra" | "verde"; attenzione?: boolean; tocca: () => void }) {
  return <button class={"riquadro" + (attenzione ? " attenzione" : "")} onClick={tocca}>
    {icona && <Icona nome={icona} />}
    <span>{valore && <strong class={tono}>{valore}</strong>}<b>{nome}</b>{sotto && <small class={tono === "verde" && !valore ? "verde" : ""}>{sotto}</small>}</span>
  </button>;
}

export function Segmenti<T extends string>({ voci, scelto, cambia }: { voci: [T, string][]; scelto: T; cambia: (v: T) => void }) {
  return <div class="segmenti" style={{ gridTemplateColumns: `repeat(${voci.length},1fr)` }}>{voci.map(([k, t]) => <button class={k === scelto ? "on" : ""} aria-pressed={k === scelto} onClick={() => cambia(k)}>{t}</button>)}</div>;
}

/** Finestra che sale dal basso. */
export function Scheda({ nome, chiudi, children }: { nome: string; chiudi: () => void; children: ComponentChildren }) {
  useIndietro(chiudi);
  return <div class="velo" onClick={(e) => e.target === e.currentTarget && chiudi()}><div class="foglio" role="dialog" aria-label={nome}>{children}<button onClick={chiudi}>Chiudi</button></div></div>;
}

/** Scorrere col dito: verso sinistra va avanti, verso destra indietro. Non vale con una finestra aperta. */
export function useScorri(vai: (verso: 1 | -1) => void) {
  const ultimo = useRef(vai);
  ultimo.current = vai;
  useLayoutEffect(() => {
    let x = 0, y = 0, quando = 0;
    const giu = (e: TouchEvent) => {
      quando = e.touches.length === 1 && !document.querySelector(".velo,.anteprima") ? Date.now() : 0;
      if (quando) { x = e.touches[0].clientX; y = e.touches[0].clientY; }
    };
    const su = (e: TouchEvent) => {
      if (!quando || Date.now() - quando > 800) return;
      const dx = e.changedTouches[0].clientX - x, dy = e.changedTouches[0].clientY - y;
      quando = 0;
      if (Math.abs(dx) >= 60 && Math.abs(dx) > 1.5 * Math.abs(dy)) ultimo.current(dx < 0 ? 1 : -1);
    };
    document.addEventListener("touchstart", giu, { passive: true });
    document.addEventListener("touchend", su, { passive: true });
    return () => { document.removeEventListener("touchstart", giu); document.removeEventListener("touchend", su); };
  }, []);
}

export function Mese({ mese, cambia }: { mese: string; cambia: (m: string) => void }) {
  useScorri((v) => cambia(spostaMese(mese, v)));
  return <div class="mese"><button aria-label="Mese prima" onClick={() => cambia(spostaMese(mese, -1))}>‹</button><b>{nomeMese(mese)}</b><button aria-label="Mese dopo" onClick={() => cambia(spostaMese(mese, 1))}>›</button></div>;
}
