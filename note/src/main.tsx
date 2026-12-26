import { render } from "preact";
import { useEffect, useState } from "preact/hooks";
import "./style.css";
import { controllaAggiornamento, agg, installa, rimandato, testoStato, percento } from "./aggiorna";
import { Editor, Subito } from "./Editor";
import { Impostazioni } from "./Impostazioni";
import { trovaLink } from "./link";
import { etichetteDi, filtra, Nota, nuova, Sezione, tuttoIlTesto, vuota, disponi } from "./modello";
import { avviso, carica, elimina, guasto, metti, note, salvaOra, sposta } from "./store";
import { tel, w } from "./telefono";
import { premi } from "./trascina";
import { Collegamento, Foglio, I, Icona, Tasto } from "./ui";

const leggi = (k: string) => { try { return localStorage.getItem(k) ?? ""; } catch { return ""; } };
const scrivi = (k: string, v: string) => { try { localStorage.setItem(k, v); } catch { /* solo una preferenza */ } };
const scuroDelTelefono = matchMedia("(prefers-color-scheme: dark)");

// dove si e': ogni passo avanti entra nella cronologia, cosi' «indietro» torna di uno
interface Dove { sez: Sezione; id?: string; subito?: Subito; foglio: string; menu?: boolean; opz?: boolean }
const CASA: Dove = { sez: { t: "note" }, foglio: "" };

function Carta({ n, apri, premuta, presa }: { n: Nota; apri: () => void; premuta?: (e: PointerEvent) => void; presa: boolean }) {
  const righe = n.voci?.filter((v) => v.t.trim()) ?? [];
  const link = trovaLink(tuttoIlTesto(n), 2);
  return <div class={"carta c" + n.colore + (presa ? " presa" : "")} data-nota={n.id} onPointerDown={premuta}>
  <button class="nota" onClick={apri}>
    {n.foto[0] && <img src={"./foto/" + n.foto[0]} alt="Foto della nota" loading="lazy" draggable={false} />}
    <span class="dentro">
      {n.titolo && <b>{n.titolo}</b>}
      {n.testo && <span class={"anteprima" + (!n.titolo && !n.voci && n.testo.length <= 30 && !n.testo.includes("\n") ? " corta" : "")}>{n.testo.slice(0, 400)}</span>}
      {righe.slice(0, 6).map((v, i) => <span key={i} class={"voce" + (v.fatto ? " fatta" : "")}><i />{v.t}</span>)}
      {righe.length > 6 && <span>…</span>}
      {(n.etichette.length > 0 || n.promemoria) && <span class="chips">
        {n.promemoria && <span class="chip"><Icona d={I.camp} s={12} /> {new Date(n.promemoria).toLocaleDateString("it-IT", { day: "numeric", month: "short" })}</span>}
        {n.etichette.map((e) => <span class="chip" key={e}>{e}</span>)}
      </span>}
    </span>
  </button>
  {link.map((l) => <Collegamento key={l.url} {...l} />)}
  </div>;
}

function App() {
  const [d, setD] = useState<Dove>(CASA);
  const [cerca, setCerca] = useState("");
  const [prova, setProva] = useState<{ id: string; colonne: string[][] } | null>(null);      // mentre si trascina
  const [lista, setLista] = useState(leggi("vista") === "lista");
  const [tema, setTema] = useState(leggi("tema"));
  const vai = (c: Partial<Dove>, sostituisci = false) => {
    const n = { ...d, ...c };
    history[sostituisci ? "replaceState" : "pushState"](n, "");
    setD(n);
  };

  useEffect(() => {
    const applica = () => {
      const scuro = tema ? tema === "scuro" : scuroDelTelefono.matches;
      document.documentElement.dataset.tema = scuro ? "scuro" : "chiaro";
      tel()?.tema(scuro);
    };
    applica(); scuroDelTelefono.addEventListener("change", applica);
    return () => scuroDelTelefono.removeEventListener("change", applica);
  }, [tema]);

  useEffect(() => {
    history.replaceState(CASA, "");
    const torna = (e: PopStateEvent) => setD((e.state as Dove) ?? CASA);
    addEventListener("popstate", torna);
    const nascosta = () => { if (document.hidden) salvaOra(); else controllaAggiornamento(); };
    document.addEventListener("visibilitychange", nascosta);
    addEventListener("pagehide", salvaOra);
    controllaAggiornamento();
    // toccata la notifica di un promemoria: si apre quella nota
    w.__apri = () => { const id = tel()?.daAprire(); if (id && note.value.some((n) => n.id === id)) { const n: Dove = { ...CASA, id }; history.pushState(n, ""); setD(n); } };
    w.__apri();
    return () => removeEventListener("popstate", torna);
  }, []);
  w.__indietro = () => { if (d === CASA || (d.sez.t === "note" && !d.id && !d.menu && !d.opz && !d.foglio)) return false; history.back(); return true; };

  // uscendo da una nota lasciata vuota, sparisce
  useEffect(() => { const v = note.value.filter((n) => n.id !== d.id && vuota(n)); if (v.length) elimina(v.map((n) => n.id)); }, [d.id]);

  const crea = (cosa: "" | "lista" | Subito) => {
    const n = nuova(cosa === "lista");
    if (d.sez.t === "etichetta") n.etichette = [d.sez.nome];
    metti(n);
    vai({ id: n.id, subito: cosa === "lista" ? "" : cosa, foglio: "" });
  };
  const sezione = (sez: Sezione) => { setCerca(""); vai({ sez, menu: false, opz: false }, true); };

  if (guasto.value) return <main><p class="errore" role="alert">{guasto.value}</p></main>;
  if (d.id && note.value.some((n) => n.id === d.id))
    return <><Editor key={d.id} id={d.id} subito={d.subito ?? ""} chiudi={() => history.back()} foglio={d.foglio} apriFoglio={(foglio) => vai({ foglio, subito: "" }, !!d.foglio)} />{avviso.value && <div class="avviso" role="status">{avviso.value}</div>}</>;

  const trovate = filtra(note.value, d.sez, cerca);
  const fissate = d.sez.t === "note" ? trovate.filter((n) => n.fissata) : [], altre = trovate.filter((n) => !fissate.includes(n));
  const titolo = d.sez.t === "etichetta" ? d.sez.nome : { note: "", promemoria: "Promemoria", archivio: "Archivio", cestino: "Cestino" }[d.sez.t];
  const trascinabili = !cerca && (d.sez.t === "note" || d.sez.t === "etichetta" || d.sez.t === "archivio");
  const griglia = (gruppo: Nota[]) => {
    const per = new Map(gruppo.map((n) => [n.id, n]));
    const base = lista ? [gruppo] : disponi(gruppo);
    const l = prova && per.has(prova.id) ? prova.colonne.map((c) => c.map((i) => per.get(i)!).filter(Boolean)) : base;
    const carta = (n: Nota) => <Carta key={n.id} n={n} presa={prova?.id === n.id} apri={() => vai({ id: n.id, subito: "" })}
      premuta={trascinabili ? (e) => premi(e, n.id, { colonne: base.map((c) => c.map((x) => x.id)), prova: (p) => setProva(p && { id: n.id, colonne: p }), fine: sposta }) : undefined} />;
    return lista
      ? <div class="colonna" data-gruppo>{l[0].map(carta)}</div>
      : <div class="griglia" data-gruppo>{[0, 1].map((c) => <div class="colonna" key={c}>{l[c].map(carta)}</div>)}</div>;
  };

  return <>
    <main>
      {d.opz
        ? <><header class="barra"><Tasto d={I.indietro} nome="Indietro" fa={() => history.back()} /><h1>Impostazioni</h1></header><Impostazioni tema={tema} cambiaTema={(t) => { setTema(t); scrivi("tema", t); }} /></>
        : <>
          <header class="ricerca">
            <Tasto d={I.menu} nome="Menu" fa={() => vai({ menu: true })} />
            <input type="search" aria-label="Cerca nelle note" placeholder={titolo ? "Cerca in " + titolo : "Cerca nelle note"} value={cerca} onInput={(e) => setCerca(e.currentTarget.value)} />
            <Tasto d={lista ? I.griglia : I.righe} nome={lista ? "Due colonne" : "Una colonna"} fa={() => { setLista(!lista); scrivi("vista", lista ? "" : "lista"); }} />
            <Tasto d={I.opz} nome="Impostazioni" fa={() => vai({ opz: true })} />
          </header>
          {titolo && <h2 class="sez">{titolo}</h2>}
          {d.sez.t === "cestino" && trovate.length > 0 && <button class="svuota" onClick={() => vai({ foglio: "svuota" })}>Svuota il cestino</button>}
          {!trovate.length && <p class="niente">{cerca ? "Nessuna nota trovata" : d.sez.t === "note" ? "Tocca + per la prima nota" : "Qui non c'è niente"}</p>}
          {fissate.length > 0 && <><h3>Fissate</h3>{griglia(fissate)}{altre.length > 0 && <h3>Altre</h3>}</>}
          {griglia(altre)}
        </>}
    </main>
    {!d.opz && (d.sez.t === "note" || d.sez.t === "etichetta") && <nav class="sotto">
      <Tasto testo d={I.lista} nome="Lista" fa={() => crea("lista")} />
      <Tasto testo d={I.mic} nome="Voce" fa={() => crea("voce")} />
      <Tasto testo d={I.foto} nome="Foto" fa={() => crea("foto")} />
      <button class="piu" aria-label="Nuova nota" onClick={() => crea("")}><Icona d={I.piu} s={30} /></button>
    </nav>}
    {d.menu && <div class="velo sinistra" onClick={(e) => { if (e.target === e.currentTarget) history.back(); }}><nav class="menu" aria-label="Menu">
      <h1>Note</h1>
      {([["note", "Note", I.nota], ["promemoria", "Promemoria", I.camp]] as const).map(([t, nome, ic]) => <button key={t} class={d.sez.t === t ? "on" : ""} onClick={() => sezione({ t })}><Icona d={ic} /> {nome}</button>)}
      {etichetteDi(note.value).map((e) => <button key={e} class={d.sez.t === "etichetta" && d.sez.nome === e ? "on" : ""} onClick={() => sezione({ t: "etichetta", nome: e })}><Icona d={I.etichetta} /> {e}</button>)}
      {([["archivio", "Archivio", I.archivio], ["cestino", "Cestino", I.cestino]] as const).map(([t, nome, ic]) => <button key={t} class={d.sez.t === t ? "on" : ""} onClick={() => sezione({ t })}><Icona d={ic} /> {nome}</button>)}
      <button onClick={() => vai({ menu: false, opz: true }, true)}><Icona d={I.opz} /> Impostazioni</button>
    </nav></div>}
    {!d.opz && agg.value.nuova > 0 && !rimandato.value && <div class="velo centro"><div class="conferma" role="dialog" aria-modal="true" aria-label="Nuovo aggiornamento">
      <h2>Nuovo aggiornamento</h2><p>È disponibile la versione 1.0.{agg.value.nuova}.</p>
      {testoStato() && <p class="piccolo" role="status">{testoStato()}</p>}
      {agg.value.stato === "scarico" && <progress max={100} value={percento.value} />}
      <button class="pieno" disabled={agg.value.stato === "scarico"} onClick={installa}>Scarica aggiornamento</button>
      <button onClick={() => (rimandato.value = true)}>Più tardi</button>
    </div></div>}
    {d.foglio === "svuota" && <Foglio titolo="Svuotare il cestino?" chiudi={() => history.back()}><p>Le note nel cestino si cancellano per sempre.</p><button class="pieno" onClick={() => { elimina(note.value.filter((n) => n.cestino).map((n) => n.id)); history.back(); }}>Svuota</button></Foglio>}
    {avviso.value && <div class="avviso" role="status">{avviso.value}</div>}
  </>;
}

carica();
render(<App />, document.getElementById("app")!);
