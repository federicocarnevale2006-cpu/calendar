// Schermata «Scadenze in frigo».
import { useState } from "preact/hooks";
import { avvisi, avvisoScadenze, dispensa, scadenze } from "./store";
import { aggiungi, conData, corrispondenti, giorniA, inOrdine, PRESTO_GIORNI, quando, urgenti } from "./scadenze";
import { scelte } from "./dispensa";
import { piu, ymd } from "./shifts";
import { RICETTE } from "./edizione";
import { chiediNotifiche, notificheOk } from "./telefono";
import { RICETTE as RICETTARIO } from "./recipes";

export function Scadenze({ cucina }: { cucina: () => void }) {
  const oggi = ymd(new Date()), l = inOrdine(scadenze.value);
  const [nome, setNome] = useState(""), [il, setIl] = useState(piu(oggi, 3));
  const nomi = scelte(RICETTARIO).flatMap((x) => x[1]);
  const usabili = corrispondenti(urgenti(scadenze.value, oggi).filter((x) => giorniA(x.il, oggi) >= 0), nomi);
  const metti = () => {
    const nuovo = aggiungi(scadenze.value, nome, il);
    if (nuovo === scadenze.value) return;
    scadenze.value = nuovo; setNome("");
    if (!RICETTE && avvisoScadenze.value && !notificheOk.value) chiediNotifiche();
  };
  return (
    <>
      <button class="link indietro" onClick={() => history.back()}>‹ Indietro</button>
      <header><small>Prima quello che scade prima</small><h1>Scadenze in frigo</h1></header>
      <form class="carta scade" onSubmit={(e) => { e.preventDefault(); metti(); }}>
        <input type="text" aria-label="Cosa" placeholder="Cosa hai? (es. mozzarella)" maxLength={40} list="ingredienti-noti" value={nome} onInput={(e) => setNome(e.currentTarget.value)} />
        <datalist id="ingredienti-noti">{nomi.map((n) => <option value={n} />)}</datalist>
        <div class="chip">{([["Domani", 1], ["3 giorni", 3], ["1 settimana", 7], ["2 settimane", 14]] as const).map(([t, g]) => <button type="button" class={il === piu(oggi, g) ? "on" : ""} aria-pressed={il === piu(oggi, g)} onClick={() => setIl(piu(oggi, g))}>{t}</button>)}</div>
        <label>Scade il <input type="date" value={il} onInput={(e) => setIl(e.currentTarget.value)} /></label>
        <button class="pieno" type="submit" disabled={!nome.trim() || !il}>Aggiungi</button>
      </form>
      {usabili.length > 0 && <button class="idea" onClick={() => { dispensa.value = usabili; cucina(); }}><b>Cosa cucino con quello che scade?</b><small>{usabili.join(", ")}</small></button>}
      {!l.length && <div class="carta">Ancora niente. Aggiungi quello che hai in frigo con la sua data.</div>}
      {l.map((x) => (
        <div class={giorniA(x.il, oggi) <= PRESTO_GIORNI ? "carta scadenza urgente" : "carta scadenza"}>
          <span class="cresci"><b>{x.nome}</b><small>{quando(x.il, oggi)} · {x.il.slice(8)}/{x.il.slice(5, 7)}{x.s ? " · stimata" : ""}</small>
            <input type="date" class="data-voce" aria-label={`Data di ${x.nome}`} value={x.il} onChange={(e) => { scadenze.value = conData(scadenze.value, x.k, e.currentTarget.value); }} /></span>
          <button aria-label={`Finito: ${x.nome}`} onClick={() => { scadenze.value = scadenze.value.filter((y) => y.k !== x.k); }}>Finito</button>
        </div>
      ))}
      <p class="nota">Le date «stimate» vengono dalla spesa spuntata: controlla la confezione e, se è diversa, cambiala.</p>
      <p class="nota">«Da consumare entro»: dopo quella data non mangiarlo. «Preferibilmente entro»: di solito è ancora buono, controllalo.</p>
      {!RICETTE && <label class="carta riga-scelta"><input type="checkbox" checked={avvisoScadenze.value} onChange={(e) => { avvisoScadenze.value = e.currentTarget.checked; if (avvisoScadenze.value && !notificheOk.value) chiediNotifiche(); }} /> Avvisami il giorno prima, alle {avvisi.value.ora}:00</label>}
      {!RICETTE && avvisoScadenze.value && l.length > 0 && !notificheOk.value && <p class="nota">Le notifiche sono bloccate: consentile per ricevere l'avviso.</p>}
    </>
  );
}
