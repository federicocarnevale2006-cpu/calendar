import { useEffect, useRef, useState } from "preact/hooks";
import { trovaData } from "./date";
import { trovaLink } from "./link";
import { COLORI, comeTesto, etichetteDi, inLista, inTesto, Nota, tuttoIlTesto, vuota } from "./modello";
import { dillo, elimina, metti, note, salvaOra } from "./store";
import { tel, w } from "./telefono";
import { Collegamento, Foglio, I, Icona, Tasto } from "./ui";

export type Subito = "" | "voce" | "foto";
const grande = (e: HTMLTextAreaElement | null) => { if (e) { e.rows = 1; while (e.scrollHeight > e.clientHeight + 2 && e.rows < 400) e.rows++; } };
const quando = (ts: number) => new Date(ts).toLocaleString("it-IT", { weekday: "short", day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" });
const dueCifre = (n: number) => String(n).padStart(2, "0");

export function Editor({ id, subito, chiudi, foglio, apriFoglio }: { id: string; subito: Subito; chiudi: () => void; foglio: string; apriFoglio: (f: string) => void }) {
  const n = note.value.find((x) => x.id === id);
  const [voce, setVoce] = useState("");                          // stato della dettatura
  const [altra, setAltra] = useState<{ giorno: string; ora: string } | null>(null);
  const base = useRef(n?.modificata ?? Date.now());              // «sabato» si conta da quando la nota e' stata scritta
  const ultima = () => note.value.find((x) => x.id === id)!;
  const cambia = (c: Partial<Nota>) => metti({ ...ultima(), ...c, modificata: Date.now() });

  const ascolta = (si: boolean) => { if (!tel()) return; setVoce(si ? "avvio" : ""); tel()!.detta(si); };
  useEffect(() => {
    w.__voce = (t) => {
      base.current = Date.now();
      const x = ultima(), frase = t.trim();
      if (!frase) return;
      const F = frase[0].toUpperCase() + frase.slice(1);
      if (x.voci) cambia({ voci: [...x.voci, { t: F.slice(0, 2000), fatto: false }] });
      else cambia({ testo: (x.testo ? x.testo.replace(/\s+$/, "") + " " : "") + (x.testo ? frase : F) });
    };
    w.__voceStato = setVoce;
    w.__foto = (f) => { if (f) cambia({ foto: [...ultima().foto, f] }); else dillo("Foto non aggiunta"); };
    if (subito === "voce") ascolta(true);
    if (subito === "foto") apriFoglio("foto");
    return () => { tel()?.detta(false); w.__voce = w.__voceStato = w.__foto = undefined; salvaOra(); };
  }, []);
  if (!n) return null;

  const d = n.cestino ? null : trovaData(tuttoIlTesto(n), new Date(base.current));
  const proposta = d && d.chiave !== n.nelCalendario && d.chiave !== n.ignorata && d.giorno >= new Date().toLocaleDateString("sv-SE") ? d : null;
  const aggiungi = (giorno: string, ora: string) => {
    const titolo = (n.titolo || n.testo.split("\n")[0] || n.voci?.[0]?.t || "Nota").slice(0, 100);
    if (tel()?.calendario(titolo, giorno, ora)) { cambia({ nelCalendario: d?.chiave ?? "" }); setAltra(null); }
    else dillo("Non riesco ad aprire il Calendario: aggiorna il Calendario e riprova");
  };
  const voceRiga = (i: number, c: Partial<{ t: string; fatto: boolean }> | null) =>
    cambia({ voci: c ? n.voci!.map((v, k) => k === i ? { ...v, ...c } : v) : n.voci!.filter((_, k) => k !== i) });
  const nuovaRiga = (dopo: number) => { const v = [...n.voci!]; v.splice(dopo + 1, 0, { t: "", fatto: false }); cambia({ voci: v }); setTimeout(() => document.querySelectorAll<HTMLInputElement>(".riga input[type=text]")[dopo + 1]?.focus(), 30); };
  const esci = (c: Partial<Nota>, detto: string) => { cambia(c); dillo(detto); chiudi(); };

  return <div class={"editor c" + n.colore}>
    <header class="barra">
      <Tasto d={I.indietro} nome="Indietro" fa={chiudi} />
      <span class="spazio" />
      {!n.cestino && <>
        <Tasto d={I.pin} nome="Fissa in alto" on={n.fissata} fa={() => cambia({ fissata: !n.fissata, archiviata: false })} />
        <Tasto d={I.camp} nome="Promemoria" on={!!n.promemoria} fa={() => apriFoglio("promemoria")} />
        <Tasto d={I.archivio} nome={n.archiviata ? "Togli dall'archivio" : "Archivia"} on={n.archiviata} fa={() => vuota(n) ? chiudi() : esci({ archiviata: !n.archiviata, fissata: false }, n.archiviata ? "Tolta dall'archivio" : "Archiviata")} />
        <Tasto d={I.cestino} nome="Sposta nel cestino" fa={() => vuota(n) ? chiudi() : esci({ cestino: true, fissata: false, promemoria: null }, "Nel cestino")} />
      </>}
    </header>
    <div class="corpo">
      {n.cestino && <div class="cestinata"><b>Nel cestino</b><button class="pieno" onClick={() => esci({ cestino: false }, "Ripristinata")}>Ripristina</button><button onClick={() => apriFoglio("elimina")}>Elimina per sempre</button></div>}
      {n.foto.map((f) => <figure key={f}><img src={"./foto/" + f} alt="Foto della nota" />{!n.cestino && <button onClick={() => apriFoglio("togli:" + f)}>Togli foto</button>}</figure>)}
      <input class="titolo" aria-label="Titolo" placeholder="Titolo" value={n.titolo} maxLength={1000} readOnly={n.cestino} onInput={(e) => { base.current = Date.now(); cambia({ titolo: e.currentTarget.value }); }} />
      {n.voci === null
        ? <textarea class="testo" aria-label="Testo della nota" placeholder="Nota" value={n.testo} maxLength={100000} readOnly={n.cestino} ref={grande} onInput={(e) => { grande(e.currentTarget); base.current = Date.now(); cambia({ testo: e.currentTarget.value }); }} />
        : <div class="righe">
          {[false, true].map((fatti) => n.voci!.map((v, i) => v.fatto === fatti && <div class={"riga" + (fatti ? " fatta" : "")} key={i}>
            <input type="checkbox" aria-label={"Fatto: " + v.t} checked={v.fatto} disabled={n.cestino} onChange={() => voceRiga(i, { fatto: !v.fatto })} />
            <input type="text" aria-label="Voce" value={v.t} maxLength={2000} readOnly={n.cestino} onInput={(e) => { base.current = Date.now(); voceRiga(i, { t: e.currentTarget.value }); }}
              onKeyDown={(e) => { if (e.key === "Enter") { e.preventDefault(); nuovaRiga(i); } }} />
            {!n.cestino && <Tasto d={I.x} nome="Togli voce" fa={() => voceRiga(i, null)} />}
          </div>))}
          {!n.cestino && <button class="aggiungi" onClick={() => nuovaRiga(n.voci!.length - 1)}><Icona d={I.piu} /> Aggiungi voce</button>}
        </div>}
      {trovaLink(tuttoIlTesto(n)).map((l) => <Collegamento key={l.url} {...l} />)}
      <div class="chips">
        {n.promemoria && <button class="chip" onClick={() => !n.cestino && apriFoglio("promemoria")}><Icona d={I.camp} s={14} /> {quando(n.promemoria)}</button>}
        {n.etichette.map((e) => <button class="chip" key={e} onClick={() => !n.cestino && apriFoglio("etichette")}>{e}</button>)}
      </div>
    </div>
    <div class="fondo">
    {voce && <div class="ascolto" role="status">
      <span>{({ avvio: "Preparo il microfono…", ascolto: "Ti ascolto: parla pure", manca: "Su questo telefono non c'è il riconoscimento vocale interno", permesso: "Serve il permesso del microfono", lingua: "Sto chiedendo ad Android di scaricare l'italiano: riprova tra poco", errore: "Non riesco ad ascoltare" } as Record<string, string>)[voce] ?? voce}</span>
      <button class="pieno" onClick={() => ascolta(false)}>{voce === "ascolto" || voce === "avvio" ? "Fine" : "Chiudi"}</button>
    </div>}
    {proposta && <div class="proposta">
      <small>{new Date(proposta.giorno + "T12:00").toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long" })}{proposta.ora ? " · " + proposta.ora : ""}</small>
      <b>Aggiungo al calendario?</b>
      {altra
        ? <><div class="due"><input type="date" aria-label="Giorno" value={altra.giorno} onInput={(e) => setAltra({ ...altra, giorno: e.currentTarget.value })} /><input type="time" aria-label="Ora" value={altra.ora} onInput={(e) => setAltra({ ...altra, ora: e.currentTarget.value })} /></div>
          <button class="pieno" disabled={!altra.giorno} onClick={() => aggiungi(altra.giorno, altra.ora)}>Aggiungi</button></>
        : <div class="tre"><button class="pieno" onClick={() => aggiungi(proposta.giorno, proposta.ora ?? "")}>Aggiungi</button><button onClick={() => setAltra({ giorno: proposta.giorno, ora: proposta.ora ?? "" })}>Data</button><button onClick={() => cambia({ ignorata: proposta.chiave })}>No</button></div>}
    </div>}
    {!n.cestino && <footer class="strumenti">
      <Tasto testo d={I.foto} nome="Foto" fa={() => apriFoglio("foto")} />
      <Tasto testo d={I.mic} nome="Voce" on={!!voce} fa={() => ascolta(!voce)} />
      <Tasto testo d={I.lista} nome="Lista" on={n.voci !== null} fa={() => cambia(n.voci === null ? inLista(n) : inTesto(n))} />
      <Tasto testo d={I.tav} nome="Colore" fa={() => apriFoglio("colore")} />
      <Tasto testo d={I.etichetta} nome="Etichette" fa={() => apriFoglio("etichette")} />
      <Tasto testo d={I.condividi} nome="Condividi" fa={() => vuota(n) ? dillo("La nota è vuota") : tel()?.condividi(comeTesto(n))} />
    </footer>}
    </div>

    {foglio === "colore" && <Foglio titolo="Colore" chiudi={() => history.back()}>
      <div class="tondi">{[-1, ...COLORI.map((_, i) => i)].map((i) => <button key={i} class={"tondo c" + i + (n.colore === i ? " on" : "")} aria-label={i < 0 ? "Nessun colore" : COLORI[i]} aria-pressed={n.colore === i} onClick={() => cambia({ colore: i })} />)}</div>
    </Foglio>}
    {foglio === "foto" && <Foglio titolo="Aggiungi foto" chiudi={() => history.back()}>
      <button class="pieno" onClick={() => { history.back(); tel()?.scattaFoto(); }}>Scatta una foto</button>
      <button onClick={() => { history.back(); tel()?.scegliFoto(); }}>Scegli dalla galleria</button>
    </Foglio>}
    {foglio.startsWith("togli:") && <Foglio titolo="Togliere la foto?" chiudi={() => history.back()}>
      <button class="pieno" onClick={() => { const f = foglio.slice(6); cambia({ foto: ultima().foto.filter((x) => x !== f) }); salvaOra(); tel()?.togliFoto(f); history.back(); }}>Sì, togli</button>
    </Foglio>}
    {foglio === "elimina" && <Foglio titolo="Eliminare per sempre?" chiudi={() => history.back()}>
      <p>Non si potrà recuperare.</p>
      <button class="pieno" onClick={() => { elimina([id]); history.go(-2); }}>Elimina</button>
    </Foglio>}
    {foglio === "etichette" && <Etichette n={n} cambia={cambia} />}
    {foglio === "promemoria" && <Promemoria n={n} cambia={cambia} proposta={d} />}
  </div>;
}

function Etichette({ n, cambia }: { n: Nota; cambia: (c: Partial<Nota>) => void }) {
  const [nuovaE, setNuova] = useState("");
  const tutte = [...new Set([...etichetteDi(note.value), ...n.etichette])];
  return <Foglio titolo="Etichette" chiudi={() => history.back()}>
    {tutte.map((e) => <label class="scelta" key={e}><input type="checkbox" checked={n.etichette.includes(e)} onChange={() => cambia({ etichette: n.etichette.includes(e) ? n.etichette.filter((x) => x !== e) : [...n.etichette, e] })} /> {e}</label>)}
    <form class="due" onSubmit={(ev) => { ev.preventDefault(); const e = nuovaE.trim().slice(0, 50); if (e && !n.etichette.includes(e)) cambia({ etichette: [...n.etichette, e] }); setNuova(""); }}>
      <input type="text" aria-label="Nuova etichetta" placeholder="Nuova etichetta" value={nuovaE} maxLength={50} onInput={(e) => setNuova(e.currentTarget.value)} /><button class="pieno" type="submit">Crea</button>
    </form>
  </Foglio>;
}

function Promemoria({ n, cambia, proposta }: { n: Nota; cambia: (c: Partial<Nota>) => void; proposta: { giorno: string; ora?: string } | null }) {
  const p = n.promemoria ? new Date(n.promemoria) : null;
  const [g, setG] = useState(p ? p.toLocaleDateString("sv-SE") : proposta?.giorno ?? new Date(Date.now() + 86400000).toLocaleDateString("sv-SE"));
  const [o, setO] = useState(p ? dueCifre(p.getHours()) + ":" + dueCifre(p.getMinutes()) : proposta?.ora ?? "09:00");
  return <Foglio titolo="Promemoria" chiudi={() => history.back()}>
    <div class="due"><input type="date" aria-label="Giorno del promemoria" value={g} onInput={(e) => setG(e.currentTarget.value)} /><input type="time" aria-label="Ora del promemoria" value={o} onInput={(e) => setO(e.currentTarget.value)} /></div>
    <button class="pieno" onClick={() => {
      const t = new Date(`${g}T${o}:00`).getTime();
      if (!(t > Date.now())) return dillo("Scegli un momento futuro");
      if (tel() && !tel()!.notificheOk()) tel()!.chiediNotifiche();
      cambia({ promemoria: t }); salvaOra(); history.back();
    }}>Avvisami</button>
    {n.promemoria && <button onClick={() => { cambia({ promemoria: null }); salvaOra(); history.back(); }}>Togli il promemoria</button>}
  </Foglio>;
}
