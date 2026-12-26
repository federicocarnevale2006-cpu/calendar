import { useEffect, useState } from "preact/hooks";
import { agg, controllaAggiornamento, installa, testoStato } from "./aggiorna";
import { cifra, decifra, MIN_PASSWORD } from "./copia";
import { nuovoId } from "./modello";
import { dillo, note, salvaOra, sostituisci } from "./store";
import { daB64, inB64, tel, w } from "./telefono";

export function Impostazioni({ tema, cambiaTema }: { tema: string; cambiaTema: (t: string) => void }) {
  const [p1, setP1] = useState(""), [p2, setP2] = useState(""), [pr, setPr] = useState("");
  const [file, setFile] = useState(""), [fatto, setFatto] = useState(""), [occupato, setOccupato] = useState(false);
  useEffect(() => {
    w.__salvato = (ok) => setFatto(ok ? "Copia salvata in Download" : "Non sono riuscito a salvare la copia");
    w.__copia = (b64) => { setFile(b64); if (!b64) dillo("File non letto (o troppo grande)"); };
    return () => { w.__salvato = w.__copia = undefined; };
  }, []);
  async function salva() {
    if (p1.length < MIN_PASSWORD) return dillo(`La password deve avere almeno ${MIN_PASSWORD} caratteri`);
    if (p1 !== p2) return dillo("Le due password non sono uguali");
    setOccupato(true); setFatto("");
    try {
      salvaOra();
      const foto: Record<string, string> = {};
      for (const n of note.value) for (const f of n.foto) { const b = tel()?.fotoB64(f); if (b) foto[f] = b; }
      const d = await cifra({ note: note.value, foto }, p1);
      tel()?.salvaCopia(`Note ${new Date().toLocaleDateString("sv-SE")} ${nuovoId().slice(0, 4)}.copianote`, inB64(d));
      setP1(""); setP2("");
    } catch { dillo("Copia troppo grande: togli qualche foto"); }
    setOccupato(false);
  }
  async function ripristina() {
    setOccupato(true);
    try {
      const d = await decifra(daB64(file), pr);
      // si aggiunge: nessuna nota di adesso viene tolta; tra due uguali resta la piu' recente
      const tutte = new Map(note.value.map((n) => [n.id, n]));
      let quante = 0;
      for (const n of d.note) if (!tutte.has(n.id) || tutte.get(n.id)!.modificata < n.modificata) { tutte.set(n.id, n); quante++; }
      for (const [id, b] of Object.entries(d.foto)) tel()?.mettiFoto(id, b);
      sostituisci([...tutte.values()]);
      setFile(""); setPr(""); dillo(quante ? `Ripristinate ${quante} note` : "Le note della copia ci sono già");
    } catch { dillo("Password sbagliata o file non valido"); }
    setOccupato(false);
  }
  return <div class="impostazioni">
    <section><h2>Colori</h2><div class="tre">{[["", "Telefono"], ["chiaro", "Chiaro"], ["scuro", "Scuro"]].map(([k, t]) => <button key={k} class={tema === k ? "pieno" : ""} aria-pressed={tema === k} onClick={() => cambiaTema(k)}>{t}</button>)}</div></section>
    <section><h2>Copia di sicurezza</h2>
      <p>Le note stanno solo su questo telefono: se lo perdi o disinstalli l'app, si perdono. Salva ogni tanto una copia cifrata e mettila al sicuro. La password non si può recuperare.</p>
      <input type="password" aria-label="Password della copia" placeholder="Password" autocomplete="new-password" value={p1} onInput={(e) => setP1(e.currentTarget.value)} />
      <input type="password" aria-label="Ripeti la password" placeholder="Ripeti la password" autocomplete="new-password" value={p2} onInput={(e) => setP2(e.currentTarget.value)} />
      <button class="pieno" disabled={occupato} onClick={() => void salva()}>Salva copia</button>
      {fatto && <p role="status"><b>{fatto}</b></p>}
      <button onClick={() => tel()?.scegliCopia()}>Ripristina da un file…</button>
      {file && <><input type="password" aria-label="Password del file" placeholder="Password del file" value={pr} onInput={(e) => setPr(e.currentTarget.value)} /><button class="pieno" disabled={occupato || !pr} onClick={() => void ripristina()}>Ripristina</button></>}
    </section>
    <section><h2>Aggiornamento</h2>
      {testoStato() && <p role="status">{testoStato()}</p>}
      {agg.value.nuova ? <button class="pieno" onClick={installa}>Scarica aggiornamento</button> : <button onClick={() => controllaAggiornamento(true)}>Controlla</button>}
    </section>
  </div>;
}
