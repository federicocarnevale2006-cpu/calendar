// Tieni premuta una nota e trascinala al suo nuovo posto. Un tocco normale la apre, lo scorrimento resta com'era.
// colonne: gli id com'erano sullo schermo, colonna per colonna (una sola nella vista a elenco)
interface Cose { colonne: string[][]; prova: (colonne: string[][] | null) => void; fine: (colonne: string[][]) => void }
const ATTESA = 380, TOLLERANZA = 10;
let attivo = false, trascinando = false;
let lascia = () => {};                                       // chiude un trascinamento rimasto aperto
// registrato subito: se arriva a tocco gia' iniziato, Android fa scorrere la pagina lo stesso e il trascinamento si interrompe
addEventListener("touchmove", (t) => { if (trascinando) t.preventDefault(); }, { passive: false });
addEventListener("contextmenu", (t) => { if (attivo) t.preventDefault(); });

export function premi(e: PointerEvent, id: string, c: Cose) {
  if (!e.isPrimary || e.button !== 0) return;
  if (attivo) lascia();                                       // un nuovo tocco principale: quello di prima e' finito
  const carta = (e.currentTarget as HTMLElement), x0 = e.clientX, y0 = e.clientY, dito = e.pointerId;
  let x = x0, y = y0, colonne = c.colonne, copia: HTMLElement | null = null, giro = 0;
  const gruppo = carta.closest<HTMLElement>("[data-gruppo]")!;   // resta al suo posto anche mentre le schede si muovono
  attivo = true;

  const inizia = () => {
    const r = carta.getBoundingClientRect();
    trascinando = true;
    // passando nell'altra colonna la scheda viene ricreata: il dito va legato a qualcosa che resta
    try { document.documentElement.setPointerCapture(dito); } catch { /* dito gia' alzato */ }
    copia = carta.cloneNode(true) as HTMLElement;
    copia.classList.add("volante");
    Object.assign(copia.style, { left: r.left + "px", top: r.top + "px", width: r.width + "px" });
    document.body.appendChild(copia);
    navigator.vibrate?.(15);
    c.prova(colonne);
    sposta();
    giro = window.setInterval(() => {                        // vicino ai bordi la pagina scorre
      const v = y < 90 ? -12 : y > innerHeight - 120 ? 12 : 0;
      if (v) { scrollBy(0, v); controlla(); }
    }, 16);
  };
  const attesa = window.setTimeout(inizia, ATTESA);

  // vale la colonna sotto il dito, anche nello spazio vuoto: la nota va sotto a quelle gia' passate a meta'
  const controlla = () => {
    const box = [...(gruppo.matches(".colonna") ? [gruppo] : gruppo.children)] as HTMLElement[];
    const lontano = (e: HTMLElement) => { const r = e.getBoundingClientRect(); return Math.abs(x - (r.left + r.right) / 2); };
    const col = box.reduce((m, e, i) => (lontano(e) < lontano(box[m]) ? i : m), 0);
    // le altre si misurano come se quella in mano non ci fosse: un posto vuoto alto non le spinge via dal dito
    let vuoto = 0, posto = 0;
    for (const e of box[col].querySelectorAll<HTMLElement>("[data-nota]")) {
      const r = e.getBoundingClientRect();
      if (e.dataset.nota === id) vuoto = r.height + (parseFloat(getComputedStyle(box[col]).rowGap) || 0);
      else if ((r.top + r.bottom) / 2 - vuoto < y) posto++;
    }
    const nuove = colonne.map((l) => l.filter((i) => i !== id));
    nuove[col].splice(posto, 0, id);
    if (JSON.stringify(nuove) === JSON.stringify(colonne)) return;
    colonne = nuove;
    c.prova(colonne);
  };
  const sposta = () => { if (copia) copia.style.transform = `translate(${x - x0}px, ${y - y0}px) scale(1.04)`; };

  const muovi = (m: PointerEvent) => {
    if (m.pointerId !== dito) return;
    x = m.clientX; y = m.clientY;
    if (copia) { sposta(); controlla(); } else if (Math.hypot(x - x0, y - y0) > TOLLERANZA) chiudi(false);   // sta scorrendo
  };
  // il tocco resta legato alla scheda di partenza anche quando non e' piu' nella pagina: si ferma lo scorrimento da li'
  const fermo = (t: Event) => { if (trascinando) t.preventDefault(); };
  carta.addEventListener("touchmove", fermo, { passive: false });
  const chiudi = (salva: boolean) => {
    carta.removeEventListener("touchmove", fermo);
    clearTimeout(attesa); clearInterval(giro);
    removeEventListener("pointermove", muovi); removeEventListener("pointerup", su); removeEventListener("pointercancel", via);
    document.removeEventListener("visibilitychange", via);
    attivo = false; trascinando = false;
    if (!copia) return;
    copia.remove(); copia = null;
    // il tocco che segue il rilascio non deve aprire la nota
    const ferma = (k: Event) => { k.stopPropagation(); k.preventDefault(); };
    addEventListener("click", ferma, { capture: true, once: true });
    setTimeout(() => removeEventListener("click", ferma, true), 50);
    if (salva) c.fine(colonne);
    c.prova(null);
  };
  const su = (m: PointerEvent) => { if (m.pointerId === dito) chiudi(true); };
  const via = () => chiudi(false);
  lascia = via;
  addEventListener("pointermove", muovi); addEventListener("pointerup", su); addEventListener("pointercancel", via);
  document.addEventListener("visibilitychange", via);
}
