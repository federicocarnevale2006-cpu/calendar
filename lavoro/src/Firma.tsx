// La tua firma: la disegni una volta col dito e finisce su ogni rapportino. Resta solo sul telefono (non va nelle copie).
import { useEffect, useRef, useState } from "preact/hooks";
import { useIndietro } from "./ui";
import { orizzontale } from "./telefono";

const L = 900, A = 300;                                     // il foglio su cui si firma

/** Ritaglia il segno, senza i margini vuoti. Vuoto se non c'e' niente (o solo un puntino). */
function ritaglia(tela: HTMLCanvasElement): string {
  const d = tela.getContext("2d")!.getImageData(0, 0, L, A).data;
  let x0 = L, y0 = A, x1 = 0, y1 = 0;
  for (let y = 0; y < A; y++) for (let x = 0; x < L; x++) if (d[(y * L + x) * 4 + 3] > 20) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
  if (x1 - x0 < 60) return "";
  const out = document.createElement("canvas");
  out.width = x1 - x0 + 9; out.height = y1 - y0 + 9;
  out.getContext("2d")!.drawImage(tela, x0, y0, x1 - x0 + 1, y1 - y0 + 1, 4, 4, x1 - x0 + 1, y1 - y0 + 1);
  return out.toDataURL("image/png");
}

export function DisegnaFirma({ salva, chiudi }: { salva: (png: string) => void; chiudi: () => void }) {
  const tela = useRef<HTMLCanvasElement>(null);
  const [err, setErr] = useState("");
  const prima = useRef<ImageData[]>([]);                     // com'era il riquadro prima di ogni tratto
  const ricorda = () => { const p = prima.current; p.push(tela.current!.getContext("2d")!.getImageData(0, 0, L, A)); if (p.length > 40) p.shift(); };
  const ultimo = () => { const v = prima.current.pop(); if (v) tela.current!.getContext("2d")!.putImageData(v, 0, 0); setErr(""); };
  const tutto = () => { if (prima.current.length) ricorda(); tela.current!.getContext("2d")!.clearRect(0, 0, L, A); setErr(""); };
  useIndietro(chiudi);
  useEffect(() => { orizzontale(true); return () => { orizzontale(false); }; }, []);   // di lato c'e' molto piu' spazio
  useEffect(() => {
    const c = tela.current!, g = c.getContext("2d")!;
    g.strokeStyle = g.fillStyle = "#101a5c"; g.lineWidth = 6; g.lineCap = g.lineJoin = "round";
    let dito: number | null = null, px = 0, py = 0;
    const qui = (e: PointerEvent) => { const r = c.getBoundingClientRect(); return [(e.clientX - r.left) * L / r.width, (e.clientY - r.top) * A / r.height]; };
    const giu = (e: PointerEvent) => {
      if (dito !== null) return;
      dito = e.pointerId; try { c.setPointerCapture(dito); } catch { /* dito gia' alzato */ }
      ricorda();
      [px, py] = qui(e); g.beginPath(); g.arc(px, py, 3, 0, 7); g.fill(); setErr("");
    };
    const muovi = (e: PointerEvent) => {
      if (e.pointerId !== dito) return;
      const [x, y] = qui(e); g.beginPath(); g.moveTo(px, py); g.lineTo(x, y); g.stroke(); px = x; py = y;
    };
    const su = (e: PointerEvent) => { if (e.pointerId === dito) dito = null; };
    c.addEventListener("pointerdown", giu); c.addEventListener("pointermove", muovi); c.addEventListener("pointerup", su); c.addEventListener("pointercancel", su);
    return () => { c.removeEventListener("pointerdown", giu); c.removeEventListener("pointermove", muovi); c.removeEventListener("pointerup", su); c.removeEventListener("pointercancel", su); };
  }, []);
  return <div class="velo firma-piena" role="dialog" aria-label="La tua firma">
    <p class={err ? "errore" : "firma-titolo"}>{err || "Firma qui col dito"}</p>
    <div class="firma-spazio"><canvas ref={tela} class="firma-tela" width={L} height={A} aria-label="Riquadro per la firma" /></div>
    <div class="firma-tasti">
      <button onClick={chiudi}>Chiudi</button>
      <button onClick={tutto}>Cancella tutto</button>
      <button onClick={ultimo}>Cancella ultimo</button>
      <button class="pieno" onClick={() => { const f = ritaglia(tela.current!); if (f) salva(f); else setErr("Scrivi la firma nel riquadro."); }}>Salva la firma</button>
    </div>
  </div>;
}

/** La firma salvata, disegnata su un canvas (le immagini «data:» sono vietate dalle regole di sicurezza della pagina). */
export function VediFirma({ png }: { png: string }) {
  const tela = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    let vivo = true;
    const byte = Uint8Array.from(atob(png.slice(png.indexOf(",") + 1)), (c) => c.charCodeAt(0));
    void createImageBitmap(new Blob([byte], { type: "image/png" })).then((b) => {
      const c = tela.current;
      if (vivo && c) { c.width = b.width; c.height = b.height; c.getContext("2d")!.drawImage(b, 0, 0); }
    });
    return () => { vivo = false; };
  }, [png]);
  return <div class="firma-vista"><canvas ref={tela} role="img" aria-label="La tua firma" /></div>;
}
