import { useEffect, useState } from "preact/hooks";
import { PASSWORD_MIN } from "./copia";
import { attiva, elenco, recupera, recuperaConCodice, statoCopia } from "./copie";
import { chiave, copia } from "./store";

const quando = (t: string | number) => new Date(t).toLocaleString("it-IT", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });

export function CartaCopia() {
  const [a, setA] = useState(""), [b, setB] = useState(""), [msg, setMsg] = useState(""), [occupato, setOccupato] = useState(false);
  const [trovate, setTrovate] = useState<{ data: string; updated_at: string }[] | null>(null);
  const [daCapo, setDaCapo] = useState(false), [scordata, setScordata] = useState(false), [codice, setCodice] = useState(""), [errore, setErrore] = useState(false), [prova, setProva] = useState(0);
  const k = chiave.value, on = copia.value;
  useEffect(() => {
    if (!k || on) return;
    let vivo = true;
    setTrovate(null); setErrore(false);
    elenco().then((r) => { if (vivo) setTrovate(r); }).catch(() => { if (vivo) setErrore(true); });
    return () => { vivo = false; };
  }, [k, !on, prova]);

  const campo = (v: string, set: (s: string) => void, testo: string) => <input type="password" autocomplete="off" placeholder={testo} aria-label={testo} value={v} onInput={(e) => set((e.target as HTMLInputElement).value)} />;
  const fai = async (f: () => Promise<string>) => { setOccupato(true); setMsg("Un momento…"); try { setMsg(await f()); } catch { setMsg("Non riuscito, riprova."); } setOccupato(false); };
  const prendi = (blocchi: string[]) => fai(async () => {
    if (!(await recupera(a, blocchi))) return "Password sbagliata (o file non valido).";
    setA(""); return "Dati recuperati.";
  });
  const conCodice = () => fai(async () => {
    if (!(await recuperaConCodice(codice, trovate!.map((x) => x.data)))) return "Codice sbagliato: copialo di nuovo dal Calendario.";
    setCodice(""); setA(""); setScordata(false); setDaCapo(true);
    return "Dati recuperati. Ora scegli una password nuova.";
  });
  const accendi = () => {
    if (a.length < PASSWORD_MIN) { setMsg(`Almeno ${PASSWORD_MIN} caratteri.`); return; }
    if (a !== b) { setMsg("Le due password sono diverse."); return; }
    void fai(async () => { await attiva(a); setA(""); setB(""); return ""; });
  };
  const daFile = async (e: Event) => {
    const i = e.target as HTMLInputElement, f = i.files?.[0];
    i.value = "";
    if (!f) return;
    if (!a) { setMsg("Scrivi prima la password della copia."); return; }
    if (f.size > 900_000) { setMsg("Non è una copia di Pasti."); return; }
    void prendi([await f.text()]);
  };

  return (
    <div class="carta"><h3>Copia di sicurezza</h3>
      {!k ? <p>Prima collega il Calendario, qui sopra.</p>
        : on ? <>
          <p>Attiva: si salva da sola a ogni modifica.{on.il ? ` Ultima: ${quando(on.il)}.` : ""}</p>
          <button class="leggero" onClick={() => { copia.value = null; setMsg(""); }}>Spegni</button>
        </> : errore ? <><p>Non riesco a controllare se c'è già una copia (manca la rete?).</p><button class="leggero" onClick={() => setProva(prova + 1)}>Riprova</button></>
          : !trovate ? <p class="nota">Controllo…</p>
            : trovate.length && !daCapo ? <>
              <p>C'è una copia del {quando(trovate[0].updated_at)}. Recuperandola <b>sostituisci</b> i dati di questo telefono.</p>
              {campo(a, setA, "Password della copia")}
              <button class="pieno" disabled={occupato || !a} onClick={() => void prendi(trovate.map((x) => x.data))}>Recupera</button>
              <label class="link">Recupera da un file<input type="file" accept=".json,application/json" hidden onChange={(e) => void daFile(e)} /></label>
              <button class="link" onClick={() => { setScordata(!scordata); setMsg(""); }}>Ho dimenticato la password</button>
              {scordata && <>
                <p>Nel Calendario apri Impostazioni → Dispositivi collegati → «Codice di recupero Pasti» e incollalo qui.</p>
                {campo(codice, setCodice, "Codice di recupero")}
                <button class="leggero" disabled={occupato || !codice} onClick={() => void conCodice()}>Recupera col codice</button>
              </>}
              <button class="link" onClick={() => { setDaCapo(true); setA(""); setMsg(""); }}>Non mi serve: salva questo telefono</button>
            </> : <>
              <p>Viene chiusa con la tua password prima di uscire dal telefono. Se la dimentichi, prendi il codice di recupero dal Calendario.</p>
              {campo(a, setA, "Scegli una password")}
              {campo(b, setB, "Ripetila")}
              <button class="pieno" disabled={occupato} onClick={accendi}>Attiva la copia</button>
            </>}
      {(msg || statoCopia.value) && <p class="nota">{msg || statoCopia.value}</p>}
    </div>
  );
}
