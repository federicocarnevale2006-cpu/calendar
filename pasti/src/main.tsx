import { CartaCopia } from "./Copia";
import { copiaAutomatica, salvaCopia } from "./copie";
import { render } from "preact";
import { effect } from "@preact/signals";
import type { ComponentChildren } from "preact";
import { useEffect, useState } from "preact/hooks";
import { applicaTema, Tema } from "./tema";
import { signal } from "@preact/signals";
import { Ricetta, Tag, CONTORNI } from "./recipes";
import { analizza, ymd, piu } from "./shifts";
import { completa, cambia, perId, permesse, spesa, quantita, avanzo, doppio, doppioDi, Quale, Voce, preparaSettimana, daCucinare } from "./plan";
import { presa, negozio, testoLista } from "./spesa";
import { promemoria } from "./promemoria";
import { condividi, mandaPromemoria, chiediNotifiche, notificheOk, rileggiPermesso } from "./telefono";
import { persone, esclusi, chiave, piano, turni, errore, leggiTurni, CHIAVE_OK, spunte, casa, aggiunte, giorniSpesa, preferiti, avvisi, voti, Voto, primaSpesa, freezer, scadenze, avvisoScadenze, tema } from "./store";
import FOTO from "./foto.json";
import { RICETTE, WEB } from "./edizione";
import { Reparto } from "./reparti";
import { agg, rimandato, controllaAggiornamento, installa, TESTO } from "./aggiorna";
import { Cucina } from "./Cucina";
import { Timers } from "./timer";
import { Freezer } from "./Freezer";
import { Scadenze } from "./Scadenze";
import { urgenti, quando, daSpesa } from "./scadenze";
import { Dispensa } from "./Dispensa";
import { metti as gela, porzioni as quante } from "./freezer";
import "./style.css";

type Vista = { t: "oggi" | "settimana" | "ricette" | "spesa" | "opzioni" | "crediti" } | { t: "ricetta"; id: string; n?: number } | { t: "idea" } | { t: "cucino" } | { t: "cucina"; id: string; n: number } | { t: "freezer" } | { t: "scadenze" } | { t: "dispensa" };
const vista = signal<Vista>({ t: "oggi" });
const apri = (v: Vista) => { history.pushState(v, ""); vista.value = v; scrollTo(0, 0); };
const scheda = (v: Vista) => { history.replaceState(v, ""); vista.value = v; scrollTo(0, 0); if (!RICETTE) controllaAggiornamento(); };
addEventListener("popstate", (e) => { vista.value = (e.state as Vista) || { t: "oggi" }; });

const oggi = signal(ymd(new Date()));
const giorni = () => Array.from({ length: 7 }, (_, n) => piu(oggi.value, n));
const turno = (d: string) => analizza(chiave.value ? turni.value[d] : undefined);
const nomeGiorno = (d: string, lungo = false) => { const s = new Date(d + "T12:00:00").toLocaleDateString("it-IT", lungo ? { weekday: "long", day: "numeric", month: "long" } : { weekday: "short", day: "numeric" }); return s[0].toUpperCase() + s.slice(1); };

/** Completa il menu dei prossimi 7 giorni (solo se qualcosa e' cambiato, per non ridisegnare a vuoto). */
function aggiorna() {
  const n = completa(piano.value, giorni(), turno, esclusi.value, preferiti.value, mai());
  if (JSON.stringify(n) !== JSON.stringify(piano.value)) piano.value = n;
}
async function sincronizza() {
  oggi.value = ymd(new Date());
  await leggiTurni(piu(oggi.value, -1), piu(oggi.value, 31));
  aggiorna();
}

const foto = (id: string) => (id in FOTO ? `./foto/${id}.jpg` : "");
function Foto({ r, c }: { r: Ricetta; c: string }) {
  const src = foto(r.id);
  return src ? <img class={c} src={src} alt="" loading="lazy" /> : <div class={c + " nofoto"} aria-hidden="true">{r.nome[0]}</div>;
}
const durata = (r: Ricetta) => `${voti.value[r.id]?.min || r.min} minuti${voti.value[r.id]?.mai ? " · mai più" : ""} · ${r.frigo ? `in frigo ${r.frigo} ${r.frigo === 1 ? "giorno" : "giorni"}` : "da mangiare subito"}${r.freezer ? " · si può congelare" : ""}`;

function Riga({ r, sopra, destra }: { r: Ricetta; sopra?: string; destra?: string }) {
  return (
    <button class="riga" onClick={() => apri({ t: "ricetta", id: r.id })}>
      <Foto r={r} c="mini" />
      <span class="cresci">{sopra && <span class="eti">{sopra}</span>}<b>{r.nome}</b><small>{destra || durata(r)}</small></span>
    </button>
  );
}

function CartaPasto({ d, q, eroe, data, children }: { d: string; q: Quale; eroe?: boolean; data?: string; children?: ComponentChildren }) {
  const p = piano.value[d]?.[q], r = p && perId(p.id);
  const [msg, setMsg] = useState("");
  const av = avanzo(piano.value, d, q), dp = doppioDi(piano.value, d, q);
  const quando = (x: { day: string; q: Quale }) => `${x.day === oggi.value ? "oggi" : x.day === piu(oggi.value, 1) ? "domani" : nomeGiorno(x.day).toLowerCase()} a ${x.q}`;
  const raddoppia = () => { const x = doppio(piano.value, d, q, giorni(), turno); if (x) { piano.value = x.piano; setMsg(""); } else setMsg("Non c'è un pasto vicino adatto a questo avanzo."); };
  const nessuno = <div class="carta">Nessun piatto adatto: togli qualche esclusione nelle Opzioni.</div>;
  if (!p || !r) return eroe ? <><header><h1>{data}</h1></header>{children}{nessuno}</> : nessuno;
  const eti = <div class={"eti " + q}>{q === "pranzo" ? "Pranzo" : "Cena"}{p.w ? " al lavoro" : " a casa"}</div>;
  const scheda = () => apri({ t: "ricetta", id: r.id });
  const note = <>
    {av && <p class="nota"><b>Già pronto:</b> lo cucini {quando(av)}.</p>}
    {dp && <p class="nota"><b>Cucina doppio:</b> basta anche per {quando(dp)}.</p>}
    {p.pronto && <p class="nota"><b>{p.pronto.dove === "freezer" ? "In freezer:" : "In frigo:"}</b> {p.pronto.il < oggi.value ? "cucinato" : "lo cucini"} {quandoCucinato(p.pronto.il)}{p.pronto.dove === "freezer" ? "; spostalo in frigo la sera prima." : "."}</p>}
    {(p.w || av) && <p class="nota">{r.scalda}</p>}
  </>;
  const doppiabile = !av && !dp && !p.pronto && r.frigo >= 1;
  const raddoppio = <>{doppiabile && <button class="leggero" onClick={raddoppia}>Cucina doppio</button>}{msg && <p class="nota">{msg}</p>}</>;
  const altro = () => { piano.value = cambia(piano.value, d, q, turno(d), esclusi.value, mai()); };
  // il pranzo di oggi: foto a tutta larghezza col nome sopra
  if (eroe) return (
    <>
      <div class="eroe">
        <button class="eroe-foto" tabIndex={-1} aria-hidden="true" onClick={scheda}><Foto key={r.id} r={r} c="eroe-img" /></button>
        <h1 class="data">{data}</h1>
        <div class="eroe-box">
          {eti}
          <button class="piatto" onClick={scheda}><b>{r.nome}</b></button>
          <button class="pieno" onClick={altro}>Cambia piatto</button>
        </div>
      </div>
      {children}
      <div class="carta dettagli">
        <small>{r.contorno ? "Contorno: " + r.contorno : durata(r)}</small>
        {note}
        {raddoppio}
      </div>
    </>
  );
  return (
    <div class="carta">
      <button class="piatto riga0" onClick={scheda}>
        <Foto key={r.id} r={r} c="mini" />
        <span class="cresci">{eti}<b>{r.nome}</b><small>{r.contorno ? "Contorno: " + r.contorno : durata(r)}</small></span>
      </button>
      {note}
      {raddoppio}
      <button class="leggero" onClick={altro}>Cambia piatto</button>
    </div>
  );
}

function Oggi() {
  const d = oggi.value, g = turno(d), dom = piu(d, 1), gd = turno(dom);
  const prep = (["pranzo", "cena"] as Quale[]).filter((q) => !avanzo(piano.value, dom, q) && !piano.value[dom]?.[q]?.pronto).map((q) => piano.value[dom]?.[q]).filter((p) => p?.w).map((p) => perId(p!.id)!).filter(Boolean);
  const presto = urgenti(scadenze.value, d);
  // il riquadro del frigo: se qualcosa sta per scadere lo dice subito
  const frigo = <button class={presto.length ? "tessera idea scadono" : "tessera idea"} onClick={() => apri({ t: "scadenze" })}>
    {presto.length ? <><small>{quando(presto[0].il, d)}</small><b>{presto.filter((x) => x.il === presto[0].il).slice(0, 2).map((x) => x.nome).join(", ")}</b>{presto.length > Math.min(2, presto.filter((x) => x.il === presto[0].il).length) && <small>e altro</small>}</>
      : <><small>Scadenze in frigo</small><b>Segna cosa scade</b></>}
  </button>;
  return (
    <>
      <CartaPasto key={d + "p"} d={d} q="pranzo" eroe data={"Oggi · " + new Date(d + "T12:00:00").toLocaleDateString("it-IT", { weekday: "long", day: "numeric" })}>
        <div class="tessere">
          {chiave.value && <div class="tessera turno"><small>Turno</small><b>{g.testo.split(" · ").map((f, i) => <>{i > 0 && " · "}<span class="fascia">{f}</span></>)}</b>{!g.pausa && g.nota && <small>{g.nota}</small>}</div>}
          {frigo}
        </div>
        {!RICETTE && !chiave.value && <button class="avviso" onClick={() => apri({ t: "opzioni" })}>Collega il Calendario per vedere i turni ›</button>}
        {errore.value && <div class="nota">{errore.value}</div>}
      </CartaPasto>
      <CartaPasto key={d + "c"} d={d} q="cena" />
      {(RICETTE || g.tipo === "riposo") && <button class="idea" onClick={() => apri({ t: "idea" })}><b>{RICETTE ? "Non hai idee?" : "Giorno libero: non hai idee?"}</b><small>Ti propongo una ricetta con più calma</small></button>}
      {prep.length > 0 && <div class="prep"><b>Stasera prepara per domani</b>{prep.map((r) => <button class="link" onClick={() => apri({ t: "ricetta", id: r.id })}>{r.nome} ›</button>)}</div>}
      {gd.tipo === "riposo" && <div class="nota">Domani sei a riposo.</div>}
    </>
  );
}

function Settimana() {
  return (
    <>
      <header><small>I prossimi 7 giorni</small><h1>Settimana</h1></header>
      {!RICETTE && <button class="idea" onClick={() => apri({ t: "cucino" })}><b>Cucino una volta</b><small>Cucini un giorno per tutta la settimana dopo</small></button>}
      <button class="idea" onClick={() => apri({ t: "freezer" })}><b>Nel freezer</b><small>{quante(freezer.value) ? `${quante(freezer.value)} ${quante(freezer.value) === 1 ? "porzione" : "porzioni"}` : "Niente per ora"}</small></button>
      {giorni().map((d) => {
        const g = turno(d);
        return (
          <section>
            <h2>{nomeGiorno(d)} <small>{chiave.value ? g.testo : ""}</small></h2>
            {(["pranzo", "cena"] as Quale[]).map((q) => { const p = piano.value[d]?.[q], r = p && perId(p.id); return r && <Riga r={r} sopra={(q === "pranzo" ? "Pranzo" : "Cena") + (p!.w ? " al lavoro" : "") + (p!.pronto ? (p!.pronto.dove === "freezer" ? " · in freezer" : " · già pronto") : avanzo(piano.value, d, q) ? " · già pronto" : doppioDi(piano.value, d, q) ? " · cucina doppio" : "")} />; })}
          </section>
        );
      })}
    </>
  );
}

const quandoCucinato = (d: string) => (d === oggi.value ? "oggi" : nomeGiorno(d).toLowerCase());
function Cucino() {
  const gg = Array.from({ length: 14 }, (_, n) => piu(oggi.value, n));
  const dopo = (d: string) => [1, 2, 3, 4, 5, 6, 7].map((n) => turno(piu(d, n)));
  const alLavoro = (d: string) => dopo(d).some((g) => g.pranzoAlLavoro || g.cenaAlLavoro);
  const [il, setIl] = useState(() => gg.find((d) => daCucinare(piano.value, d).length) || gg.find((d) => turno(d).tipo === "riposo" && alLavoro(d)) || gg[0]);
  const [msg, setMsg] = useState("");
  const cotti = daCucinare(piano.value, il);
  const solo: typeof piano.value = {};
  for (const c of cotti) for (const x of c.pasti) solo[x.day] = { ...solo[x.day], [x.q]: piano.value[x.day]![x.q] };
  const voci = spesa(solo, Object.keys(solo), persone.value).filter((v) => !casa.value.includes(v.n));
  const mancano = dopo(il).filter((g) => g.tipo === "ignoto").length;
  const prima = primaSpesa.value, avviso = prima ? new Date(`${piu(il, -prima)}T${String(avvisi.value.ora).padStart(2, "0")}:00:00`).getTime() : 0;
  const prepara = () => {
    // «Cambia i piatti»: quelli di adesso restano fuori da questa scelta
    piano.value = preparaSettimana(piano.value, il, turno, esclusi.value, preferiti.value, [...mai(), ...cotti.map((c) => c.id)]);
    aggiorna();
    setMsg(daCucinare(piano.value, il).length ? "" : "Nei 7 giorni dopo non risultano pasti al lavoro.");
  };
  const spunta = (v: Voce) => {
    const x = { ...spunte.value };
    const prendo = !presa(x[v.chiave], v.q, oggi.value);
    if (prendo) x[v.chiave] = { q: v.q, fino: il }; else delete x[v.chiave];
    spunte.value = x;
    scadenze.value = daSpesa(scadenze.value, v, oggi.value, prendo);
  };
  return (
    <>
      <Indietro />
      <header><small>Per i pasti al lavoro della settimana dopo</small><h1>Cucino una volta</h1></header>
      <div class="carta"><h3>Che giorno cucini?</h3>
        <div class="chip">{gg.map((d) => <button class={il === d ? "on" : ""} aria-pressed={il === d} onClick={() => { setIl(d); setMsg(""); }}>{nomeGiorno(d)}{turno(d).tipo === "riposo" ? " · libero" : ""}</button>)}</div>
        {mancano > 0 && <p class="nota">Nel Calendario mancano i turni di {mancano} {mancano === 1 ? "giorno" : "giorni"} di quella settimana.</p>}
        <button class="pieno" onClick={prepara}>{cotti.length ? "Cambia i piatti" : "Prepara la settimana"}</button>
        {msg && <p class="nota">{msg}</p>}
      </div>
      <div class="carta"><h3>Avvisami di fare la spesa</h3>
        <div class="filtri">{([[0, "No"], [2, "2 giorni prima"], [3, "3 giorni prima"]] as const).map(([k, t]) => <button class={prima === k ? "on" : ""} aria-pressed={prima === k} onClick={() => { primaSpesa.value = k; if (k) chiediNotifiche(); }}>{t}</button>)}</div>
        {prima > 0 && !notificheOk.value && <p class="nota">Le notifiche sono bloccate: attivale in Impostazioni → App → Pasti → Notifiche.</p>}
        {prima > 0 && cotti.length > 0 && <p class="nota">{avviso > Date.now() ? `Ti avviso ${nomeGiorno(piu(il, -prima)).toLowerCase()} alle ${avvisi.value.ora}:00.` : "Per questo giorno il momento dell'avviso è già passato: fai la spesa appena puoi."}</p>}
      </div>
      {cotti.map((c) => { const r = perId(c.id)!, n = c.pasti.length * persone.value; return (
        <div class="carta">
          <button class="piatto riga0" onClick={() => apri({ t: "ricetta", id: r.id, n })}><Foto r={r} c="mini" /><span class="cresci"><b>{r.nome}</b><small>Cucina {n} {n === 1 ? "porzione" : "porzioni"} · {durata(r)}</small></span></button>
          {c.pasti.map((x) => <p class="nota"><b>{x.dove === "freezer" ? "Freezer" : "Frigo"}:</b> {nomeGiorno(x.day)}, {x.q}</p>)}
        </div>
      ); })}
      {cotti.length > 0 && <>
        <div class="carta"><p>Metti tutto in frigo o freezer entro 2 ore. Scongela sempre in frigo, la sera prima. Insalata, carote e finocchi preparali il giorno stesso.</p></div>
        <div class="carta"><h3>Spesa per tutta la settimana</h3>{voci.map((v) => { const ok = presa(spunte.value[v.chiave], v.q, oggi.value); return <div class={"voce" + (ok ? " preso" : "")}><label><input type="checkbox" checked={ok} onChange={() => spunta(v)} /><span>{v.n}<small>{negozio(v).compra}</small></span></label></div>; })}</div>
        <button class="pieno" onClick={async () => setMsg(await condividi(testoLista(voci, [])))}>Condividi la lista</button>
      </>}
    </>
  );
}

function Idea() {
  const [giro] = useState(() => permesse(esclusi.value, mai()).filter((r) => r.libero).sort(() => Math.random() - 0.5));
  const [n, setN] = useState(0);
  const r = giro[n % Math.max(1, giro.length)];
  return (
    <>
      <Indietro />
      <header><small>Per quando hai tempo</small><h1>Non ho idee</h1></header>
      {r ? <div class="carta">
        <button class="piatto" onClick={() => apri({ t: "ricetta", id: r.id })}><Foto r={r} c="grande" /><span class="cresci"><b>{r.nome}</b><small>{durata(r)}</small></span></button>
        <button class="pieno" onClick={() => apri({ t: "ricetta", id: r.id })}>Vedi ricetta</button>
        <button class="leggero" onClick={() => setN(n + 1)}>Un'altra idea</button>
      </div> : <div class="carta">Nessuna ricetta con le tue esclusioni.</div>}
    </>
  );
}

const filtro = signal<"tutte" | "lavoro" | "libero" | "preferiti">("tutte");
function Ricette() {
  const [cerca, setCerca] = useState("");
  const l = permesse(esclusi.value).filter((r) => (filtro.value === "tutte" || (filtro.value === "preferiti" ? preferiti.value.includes(r.id) : r[filtro.value])) && (r.nome + " " + r.ing.map((x) => x.n).join(" ")).toLowerCase().includes(cerca.trim().toLowerCase()));
  return (
    <>
      <header><small>{l.length} ricette</small><h1>Ricette</h1></header>
      <button class="idea" onClick={() => apri({ t: "dispensa" })}><b>Cucina con quello che ho</b><small>Scegli gli ingredienti</small></button>
      <button class="idea" onClick={() => apri({ t: "idea" })}><b>Non ho idee</b><small>Scegli tu per me, con calma</small></button>
      <div class="filtri">{([["tutte", "Tutte"], ["lavoro", "Da lavoro"], ["libero", "Libero"], ["preferiti", "♥"]] as const).map(([k, t]) => <button class={filtro.value === k ? "on" : ""} aria-label={k === "preferiti" ? "Preferiti" : undefined} onClick={() => { filtro.value = k; }}>{t}</button>)}</div>
      <input type="search" placeholder="Cerca piatto o ingrediente" value={cerca} onInput={(e) => setCerca((e.target as HTMLInputElement).value)} />
      {filtro.value === "preferiti" && !l.length && <div class="nota">Tocca ♡ Buono in fondo a una ricetta per salvarla qui.</div>}
      {l.map((r) => <Riga r={r} />)}
    </>
  );
}

const Indietro = () => <button class="link indietro" onClick={() => history.back()}>‹ Indietro</button>;

const mai = () => Object.keys(voti.value).filter((id) => voti.value[id].mai);
/** Il tuo giudizio sul piatto: resta sul telefono. */
function ComeVenuto({ r }: { r: Ricetta }) {
  const v = voti.value[r.id] || {}, buono = preferiti.value.includes(r.id);
  const salva = (x: Voto) => { voti.value = { ...voti.value, [r.id]: { ...voti.value[r.id], ...x } }; };
  const toglib = () => { preferiti.value = preferiti.value.filter((x) => x !== r.id); };
  const piaciuto = () => { if (buono) toglib(); else { preferiti.value = [...preferiti.value, r.id]; if (v.mai) { salva({ mai: false }); aggiorna(); } } };
  const maiPiu = () => { if (!v.mai) toglib(); salva({ mai: !v.mai }); aggiorna(); };
  const tempo = v.min || r.min;
  return (
    <div class="carta"><h3>Com'è venuto?</h3>
      <div class="filtri">
        <button class={buono ? "on" : ""} aria-pressed={buono} onClick={piaciuto}>{buono ? "♥" : "♡"} Buono</button>
        <button class={v.mai ? "on" : ""} aria-pressed={!!v.mai} onClick={maiPiu}>✕ Mai più</button>
      </div>
      {buono && <p class="nota">Te lo propongo più spesso.</p>}
      {v.mai && <p class="nota">Non te lo propongo più. Tocca di nuovo «Mai più» per ripensarci.</p>}
      <p>Quanto ci hai messo?</p>
      <div class="porzioni"><button aria-label="5 minuti in meno" onClick={() => salva({ min: Math.max(5, tempo - 5) })}>−</button><b>{tempo} min</b><button aria-label="5 minuti in più" onClick={() => salva({ min: Math.min(600, tempo + 5) })}>+</button></div>
      <textarea maxLength={200} rows={2} placeholder="Nota per la prossima volta: più sale, meno forno…" value={v.nota || ""} onInput={(e) => salva({ nota: (e.target as HTMLTextAreaElement).value.slice(0, 200) })} />
    </div>
  );
}

function Scheda({ id, porzioni }: { id: string; porzioni?: number }) {
  const r = perId(id);
  const [n, setN] = useState(porzioni || persone.value);
  const [msg, setMsg] = useState(""), [gelo, setGelo] = useState("");
  if (!r) return <Indietro />;
  const c = CONTORNI[r.contorno];
  const metti = (q: Quale) => {
    const d = oggi.value, w = q === "pranzo" ? turno(d).pranzoAlLavoro : turno(d).cenaAlLavoro;
    if (w && !(r.lavoro && r.frigo >= 1)) { setMsg("Oggi lo mangeresti al lavoro: questo piatto non è adatto."); return; }
    piano.value = { ...piano.value, [d]: { ...piano.value[d], [q]: { id: r.id, w } } };
    setMsg(`Messo a ${q} di oggi.`);
  };
  return (
    <>
      <Indietro />
      <Foto r={r} c="grande" />
      <h1>{r.nome}</h1>
      <p class="nota">{durata(r)}</p>
      <button class="pieno" onClick={() => apri({ t: "cucina", id: r.id, n })}>Cucina ora, un passo alla volta</button>
      {voti.value[r.id]?.nota && <p class="nota"><b>La tua nota:</b> {voti.value[r.id].nota}</p>}
      <div class="carta">
        <div class="porzioni"><h3>Ingredienti</h3><span><button onClick={() => setN(Math.max(1, n - 1))} aria-label="Meno porzioni">−</button> {n} {n === 1 ? "porzione" : "porzioni"} <button onClick={() => setN(Math.min(12, n + 1))} aria-label="Più porzioni">+</button></span></div>
        <ul>{r.ing.map((x) => <li>{x.n}, {x.q ? quantita(x.q * n, x.u) : "q.b."}</li>)}</ul>
        {c && <><h3>Per il contorno: {r.contorno}</h3><ul>{c.ing.map((x) => <li>{x.n}, {x.q ? quantita(x.q * n, x.u) : "q.b."}</li>)}</ul></>}
      </div>
      <div class="carta"><h3>Come si fa, passo per passo</h3><ol class="passi">{r.passi.map((p) => <li>{p}</li>)}</ol>{c && <><h3>Il contorno</h3><p>{c.passi}</p></>}</div>
      {r.freezer && <div class="carta"><h3>Freezer</h3>
        <button class="leggero" onClick={() => { freezer.value = gela(freezer.value, r.id, n, oggi.value); setMsg(""); setGelo(`Segnate ${n} ${n === 1 ? "porzione" : "porzioni"} nel freezer.`); }}>Metti nel freezer {n} {n === 1 ? "porzione" : "porzioni"}</button>
        {gelo && <p class="nota">{gelo} <button class="link" onClick={() => apri({ t: "freezer" })}>Vedi il freezer ›</button></p>}
      </div>}
      <ComeVenuto r={r} />
      {r.lavoro && <div class="turno"><small>Al lavoro</small><span>{r.scalda}</span></div>}
      <div class="carta"><h3>Mettilo oggi</h3><div class="filtri"><button onClick={() => metti("pranzo")}>A pranzo</button><button onClick={() => metti("cena")}>A cena</button></div>{msg && <p class="nota">{msg}</p>}</div>
    </>
  );
}

function Spesa() {
  const [testo, setTesto] = useState(""), [msg, setMsg] = useState("");
  const [mosso, setMosso] = useState("");                       // la voce appena spuntata entra scivolando
  const n = giorniSpesa.value;
  const tutte = spesa(piano.value, giorni().slice(0, n), persone.value);
  const voci = tutte.filter((v) => !casa.value.includes(v.n));
  const presaV = (v: Voce) => presa(spunte.value[v.chiave], v.q, oggi.value);
  const da = voci.filter((v) => !presaV(v)), prese = voci.filter(presaV);
  const totale = voci.length + aggiunte.value.length, fatte = prese.length + aggiunte.value.filter((a) => a.preso).length;
  const spunta = (v: Voce) => {
    const x = { ...spunte.value };
    const prendo = !presaV(v);
    if (prendo) x[v.chiave] = { q: v.q, fino: piu(oggi.value, n - 1) }; else delete x[v.chiave];
    spunte.value = x;
    scadenze.value = daSpesa(scadenze.value, v, oggi.value, prendo);
    setMosso(v.chiave);
  };
  const aggiungi = (e: Event) => {
    e.preventDefault();
    const t = testo.trim().slice(0, 60);
    if (!t || aggiunte.value.length >= 100) return;
    aggiunte.value = [...aggiunte.value, { id: Date.now(), n: t, preso: false }]; setTesto("");
  };
  const riga = (v: Voce) => {
    const c = negozio(v);
    return (
      <div key={v.chiave} class={"voce" + (presaV(v) ? " preso" : "") + (mosso === v.chiave ? " arriva" : "")}>
        <label><input type="checkbox" checked={presaV(v)} onChange={() => spunta(v)} /><span>{v.n}<small>{[c.compra, c.serve].filter(Boolean).join(" · ")}</small></span></label>
        {!presaV(v) && <button class="mini-b" aria-label={"Ho già in casa: " + v.n} onClick={() => { casa.value = [...casa.value, v.n]; }}>🏠</button>}
      </div>
    );
  };
  return (
    <>
      <header><small>{n === 1 ? "Per i pasti di oggi" : `Per i pasti dei prossimi ${n} giorni`} · {persone.value} {persone.value === 1 ? "porzione" : "porzioni"}</small><h1>Spesa</h1></header>
      <div class="filtri">{([[1, "Oggi"], [3, "3 giorni"], [7, "7 giorni"]] as const).map(([g, t]) => <button class={n === g ? "on" : ""} onClick={() => { giorniSpesa.value = g; }}>{t}</button>)}</div>
      {totale > 0 && <div class="avanzo"><b>{fatte} di {totale} presi</b><progress max={totale} value={fatte} aria-label="Spesa fatta" /></div>}
      <p class="nota">Tocca 🏠 per le cose che hai già in casa.</p>
      {[...new Set(da.map((v) => v.reparto))].map((rep) => <div key={rep} class="carta"><Reparto nome={rep} />{da.filter((v) => v.reparto === rep).map(riga)}</div>)}
      <div class="carta"><Reparto nome="Altro" />
        {aggiunte.value.map((a) => (
          <div class={"voce" + (a.preso ? " preso" : "")}>
            <label><input type="checkbox" checked={a.preso} onChange={() => { aggiunte.value = aggiunte.value.map((x) => (x.id === a.id ? { ...x, preso: !x.preso } : x)); }} /><span>{a.n}</span></label>
            <button class="mini-b" aria-label={"Togli " + a.n} onClick={() => { aggiunte.value = aggiunte.value.filter((x) => x.id !== a.id); }}>✕</button>
          </div>
        ))}
        <form class="aggiungi" onSubmit={aggiungi}><input type="text" maxLength={60} placeholder="Aggiungi: latte, caffè…" value={testo} onInput={(e) => setTesto((e.target as HTMLInputElement).value)} /><button type="submit">Aggiungi</button></form>
      </div>
      <p class="nota">Le cose fresche che spunti vanno da sole in «Scadenze in frigo», con una data stimata.</p>
      {prese.length > 0 && <div class="carta"><h3>Nel carrello</h3>{prese.map(riga)}</div>}
      <button class="pieno" onClick={async () => setMsg(await condividi(testoLista(da, aggiunte.value)))}>Condividi la lista</button>
      {msg && <p class="nota">{msg}</p>}
      {(prese.length > 0 || aggiunte.value.some((a) => a.preso)) && <button class="leggero" onClick={() => { spunte.value = {}; aggiunte.value = aggiunte.value.filter((a) => !a.preso); }}>Spesa finita: azzera le spunte</button>}
      {casa.value.length > 0 && <details class="carta"><summary>Hai già in casa ({casa.value.length})</summary>
        {casa.value.map((x) => <div class="voce"><label><span>{x}</span></label><button class="leggero stretto" onClick={() => { casa.value = casa.value.filter((y) => y !== x); }}>Rimetti in lista</button></div>)}
      </details>}
    </>
  );
}

const NON_MANGIO: [Tag, string][] = [["pesce", "Pesce"], ["pollo", "Pollo e tacchino"], ["manzo", "Manzo"], ["maiale", "Maiale"], ["uova", "Uova"], ["latte", "Latte e formaggi"], ["legumi", "Legumi"], ["pomodoro", "Pomodoro"], ["cipolla", "Cipolla"], ["glutine", "Glutine"]];
function Opzioni() {
  const [cod, setCod] = useState(""), [msg, setMsg] = useState("");
  const collega = async () => {
    const k = cod.trim();
    if (!CHIAVE_OK.test(k)) { setMsg("Il codice non sembra completo: copialo di nuovo dal Calendario."); return; }
    chiave.value = k; setCod(""); setMsg("Controllo…");
    await sincronizza();
    setMsg(errore.value || "Collegato.");
  };
  const scollega = () => { chiave.value = ""; turni.value = {}; errore.value = ""; setMsg("Scollegato. Per annullare il codice vai in Calendario → Dispositivi collegati."); aggiorna(); };
  const escludi = (t: Tag) => { esclusi.value = esclusi.value.includes(t) ? esclusi.value.filter((x) => x !== t) : [...esclusi.value, t]; aggiorna(); };
  return (
    <>
      <Indietro />
      <header><h1>Opzioni</h1></header>
      {!RICETTE && <div class="carta"><h3>Turni dal Calendario</h3>
        {chiave.value ? <><p>Collegato: l'app legge solo giorni e orari di lavoro.</p><button class="leggero" onClick={scollega}>Scollega</button></>
          : <><p>Nel Calendario apri Impostazioni → Collega app Pasti, copia il codice e incollalo qui.</p>
            <input type="password" autocomplete="off" placeholder="Incolla il codice" value={cod} onInput={(e) => setCod((e.target as HTMLInputElement).value)} />
            <button class="pieno" onClick={collega}>Collega</button></>}
        {msg && <p class="nota">{msg}</p>}
      </div>}
      <div class="carta"><h3>Aspetto</h3><div class="filtri">{([["auto", "Come il telefono"], ["chiaro", "Chiaro"], ["scuro", "Nero"]] as [Tema, string][]).map(([t, n]) => <button aria-pressed={tema.value === t} class={tema.value === t ? "on" : ""} onClick={() => { tema.value = t; }}>{n}</button>)}</div></div>
      {!RICETTE && <CartaCopia />}
      <div class="carta"><h3>Porzioni per la spesa</h3><div class="porzioni"><span><button onClick={() => { persone.value = Math.max(1, persone.value - 1); }}>−</button> {persone.value} <button onClick={() => { persone.value = Math.min(12, persone.value + 1); }}>+</button></span></div></div>
      <div class="carta"><h3>Cosa non mangio</h3><div class="chip">{NON_MANGIO.map(([t, n]) => <button aria-pressed={esclusi.value.includes(t)} class={esclusi.value.includes(t) ? "on" : ""} onClick={() => escludi(t)}>{n}</button>)}</div></div>
      {!RICETTE && <div class="carta"><h3>Promemoria la sera prima</h3>
        <p>Ti avviso se il giorno dopo mangi al lavoro. Resta tutto sul telefono.</p>
        <button class="leggero" aria-pressed={avvisi.value.on} onClick={() => { const on = !avvisi.value.on; avvisi.value = { ...avvisi.value, on }; if (on) chiediNotifiche(); }}>{avvisi.value.on ? "Spegni i promemoria" : "Attiva i promemoria"}</button>
        {avvisi.value.on && <><div class="filtri">{[18, 19, 20, 21].map((h) => <button class={avvisi.value.ora === h ? "on" : ""} onClick={() => { avvisi.value = { ...avvisi.value, ora: h }; }}>{h}:00</button>)}</div>
          {!notificheOk.value && <p class="nota">Le notifiche sono bloccate: attivale in Impostazioni → App → Pasti → Notifiche.</p>}
          <p class="nota">Apri Pasti almeno una volta a settimana: i promemoria coprono 7 giorni. L'orario può slittare di qualche minuto.</p></>}
      </div>}
      {!RICETTE && <div class="carta"><h3>Aggiornamenti</h3><button class="leggero" onClick={() => { rimandato.value = false; controllaAggiornamento(true); }}>Controlla ora</button>{agg.value.stato && <p class="nota">{agg.value.nuova ? `Disponibile la versione 1.0.${agg.value.nuova}.` : TESTO[agg.value.stato]}</p>}</div>}
      <div class="carta"><p class="nota">{RICETTE ? "Menu, gusti e spesa restano solo su questo telefono." : "Menu, gusti e spesa stanno su questo telefono: escono solo cifrati, se attivi la copia."} Le ricette sono indicazioni per variare, non una dieta medica.</p><button class="link" onClick={() => apri({ t: "crediti" })}>Crediti foto ›</button></div>
    </>
  );
}

function Aggiornamento() {
  const a = agg.value;
  if (RICETTE || !a.nuova || rimandato.value) return null;
  return (
    <div class="velo"><div class="carta" role="dialog" aria-label="Nuovo aggiornamento">
      <h3>Nuovo aggiornamento</h3><p>È disponibile la versione 1.0.{a.nuova}.</p><p class="nota">{TESTO[a.stato]}</p>
      <button class="pieno" disabled={a.stato === "scarico"} onClick={installa}>Scarica aggiornamento</button>
      <button class="leggero" onClick={() => { rimandato.value = true; }}>Più tardi</button>
    </div></div>
  );
}

function Crediti() {
  return (
    <>
      <Indietro />
      <header><small>Da Pexels e Wikimedia Commons, ritagliate e ridotte</small><h1>Crediti foto</h1></header>
      {Object.entries(FOTO as Record<string, { autore: string; licenza: string; file: string }>).map(([id, f]) => { const r = perId(id); return r && <Riga r={r} destra={`${f.autore} · ${f.licenza} · ${f.file}`} />; })}
    </>
  );
}

function App() {
  useEffect(() => {
    aggiorna();
    void sincronizza();
    if (!RICETTE) controllaAggiornamento();
    const stop = RICETTE ? undefined : copiaAutomatica();
    const f = () => { if (!document.hidden) { rileggiPermesso(); void sincronizza(); if (!RICETTE) { controllaAggiornamento(); void salvaCopia(); } }
      else if (!RICETTE) void salvaCopia(); };                                     // uscendo: non si aspettano i 4 secondi
    document.addEventListener("visibilitychange", f);
    // anche con l'app lasciata aperta su una schermata
    const giro = RICETTE ? undefined : setInterval(() => { if (!document.hidden) controllaAggiornamento(); }, 60000);
    return () => { document.removeEventListener("visibilitychange", f); clearInterval(giro); stop?.(); };
  }, []);
  const v = vista.value;
  return (
    <>
      <main>
        <Timers />
        <div class="pagina" key={v.t + ("id" in v ? v.id : "")}>
        {v.t === "cucina" && <Cucina key={v.id} id={v.id} n={v.n} />}
        {v.t === "oggi" && <><button class="ingr" onClick={() => apri({ t: "opzioni" })} aria-label="Opzioni"><svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" /></svg></button><Oggi /></>}
        {v.t === "settimana" && <Settimana />}
        {v.t === "ricette" && <Ricette />}
        {v.t === "spesa" && <Spesa />}
        {v.t === "opzioni" && <Opzioni />}
        {v.t === "crediti" && <Crediti />}
        {v.t === "idea" && <Idea />}
        {v.t === "ricetta" && <Scheda key={v.id} id={v.id} porzioni={v.n} />}
        {v.t === "cucino" && <Cucino />}
        {v.t === "freezer" && <Freezer foto={foto} apri={(id) => apri({ t: "ricetta", id })} />}
        {v.t === "scadenze" && <Scadenze cucina={() => apri({ t: "dispensa" })} />}
        {v.t === "dispensa" && <Dispensa foto={foto} apri={(id) => apri({ t: "ricetta", id })} />}
        </div>
      </main>
      {v.t !== "cucina" && <Aggiornamento />}{/* mentre si cucina non compare */}
      {v.t !== "cucina" && <nav>{([["oggi", "Oggi"], ["settimana", "Settimana"], ["ricette", "Ricette"], ["spesa", "Spesa"]] as const).map(([t, n]) => <button class={v.t === t ? "on" : ""} onClick={() => scheda({ t })}>{n}</button>)}</nav>}
    </>
  );
}

effect(() => applicaTema(tema.value));

// i promemoria seguono da soli il menu, i turni e le Opzioni
effect(() => {
  const menu = avvisi.value.on || primaSpesa.value > 0, frigo = avvisoScadenze.value && scadenze.value.length > 0;
  mandaPromemoria(!RICETTE && (menu || frigo) ? promemoria(piano.value, giorni(), avvisi.value.ora, Date.now(), avvisi.value.on, primaSpesa.value,
    menu ? freezer.value.map((x) => ({ nome: perId(x.id)?.nome || "un piatto", il: x.il })) : [], frigo ? scadenze.value : []) : "");
});

// versione web per iPhone: si salva sul telefono per funzionare anche senza rete
if (WEB && "serviceWorker" in navigator && location.protocol === "https:" || WEB && location.hostname === "localhost") void navigator.serviceWorker.register("./sw.js").catch(() => { /* senza: funziona comunque, ma solo in linea */ });

render(<App />, document.getElementById("app")!);
