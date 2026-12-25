import { useEffect, useState } from "preact/hooks";
import { PASSWORD_MIN } from "./nuvola-cifra";
import { attiva, elenco, recupera, recuperaConCodice, statoNuvola } from "./nuvola";
import { chiave, nuvola, nuvolaDaScegliere } from "./store";

const quando = (t: string | number) => new Date(t).toLocaleString("it-IT", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });

export function CartaNuvola() {
  const [a, setA] = useState(""), [b, setB] = useState(""), [msg, setMsg] = useState(""), [occupato, setOccupato] = useState(false);
  const [trovate, setTrovate] = useState<{ data: string; updated_at: string }[] | null>(null);
  const [daCapo, setDaCapo] = useState(false), [scordata, setScordata] = useState(false), [codice, setCodice] = useState(""), [errore, setErrore] = useState(false), [prova, setProva] = useState(0);
  const k = chiave.value, on = nuvola.value, nuova = daCapo || nuvolaDaScegliere.value;
  useEffect(() => {
    if (!k || on) return;
    let vivo = true;
    setTrovate(null); setErrore(false);
    elenco().then((r) => { if (vivo) setTrovate(r); }).catch(() => { if (vivo) setErrore(true); });
    return () => { vivo = false; };
  }, [k, !on, prova]);

  const campo = (v: string, set: (s: string) => void, testo: string) => <input type="password" autocomplete="off" maxLength={100} placeholder={testo} aria-label={testo} value={v} onInput={(e) => set((e.target as HTMLInputElement).value)} />;
  const fai = async (f: () => Promise<string>) => { setOccupato(true); setMsg("Un momento…"); try { setMsg(await f()); } catch { setMsg("Non riuscito, riprova."); } setOccupato(false); };
  const prendi = () => fai(async () => {
    if (!(await recupera(a, trovate!.map((x) => x.data)))) return "Password sbagliata. Non ho cambiato nulla.";
    location.reload(); return "Dati recuperati.";
  });
  const conCodice = () => fai(async () => {
    if (!(await recuperaConCodice(codice, trovate!.map((x) => x.data)))) return "Codice sbagliato: copialo di nuovo dal Calendario.";
    location.reload(); return "Dati recuperati.";
  });
  const accendi = () => {
    if (a.length < PASSWORD_MIN) return setMsg(`Almeno ${PASSWORD_MIN} caratteri.`);
    if (a !== b) return setMsg("Le due password sono diverse.");
    void fai(async () => { await attiva(a); setA(""); setB(""); return ""; });
  };

  return <section class="carta campi"><span class="eti">Copia online</span>
    {!k ? <p>Prima collega il Calendario, qui sopra.</p>
      : on ? <>
        <p>Attiva: si salva da sola a ogni modifica.{on.il ? ` Ultima: ${quando(on.il)}.` : ""}</p>
        <button onClick={() => { nuvola.value = null; setMsg(""); }}>Spegni</button>
      </> : errore ? <><p>Non riesco a controllare se c'è già una copia (manca la rete?).</p><button onClick={() => setProva(prova + 1)}>Riprova</button></>
        : !trovate ? <p class="nota">Controllo…</p>
          : trovate.length && !nuova ? <>
            <p>C'è una copia del {quando(trovate[0].updated_at)}. Recuperandola <b>sostituisci</b> i dati di questo telefono.</p>
            {campo(a, setA, "Password della copia online")}
            <button class="pieno" disabled={occupato || !a} onClick={() => void prendi()}>Recupera</button>
            <button onClick={() => { setScordata(!scordata); setMsg(""); }}>Ho dimenticato la password</button>
            {scordata && <>
              <p>Nel Calendario apri Impostazioni → Dispositivi collegati → «Codice di recupero Lavoro» e incollalo qui.</p>
              {campo(codice, setCodice, "Codice di recupero")}
              <button disabled={occupato || !codice} onClick={() => void conCodice()}>Recupera col codice</button>
            </>}
            <button onClick={() => { setDaCapo(true); setA(""); setMsg(""); }}>Non mi serve: salva questo telefono</button>
          </> : <>
            <p>{nuvolaDaScegliere.value ? "Dati recuperati. Ora scegli una password nuova." : "I dati vengono chiusi con la tua password prima di uscire dal telefono. Se la dimentichi, prendi il codice di recupero dal Calendario."}</p>
            {campo(a, setA, "Scegli una password")}
            {campo(b, setB, "Ripetila")}
            <button class="pieno" disabled={occupato} onClick={accendi}>Attiva la copia online</button>
          </>}
    {(msg || statoNuvola.value) && <p class="nota" role="status">{msg || statoNuvola.value}</p>}
  </section>;
}
