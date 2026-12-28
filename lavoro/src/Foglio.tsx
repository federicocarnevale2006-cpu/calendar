// Il rapportino del mese: cosa controllare, come viene, scarica e condividi.
import { useEffect, useRef, useState } from "preact/hooks";
import * as S from "./store";
import { totali } from "./ore";
import { daControllare } from "./conferme";
import { compila, nomeMese } from "./rapportino";
import { disegna } from "./disegna";
import * as T from "./telefono";
import { Modifica, SETTIMANA } from "./Giorno";
import { Anteprima } from "./Anteprima";
import { DisegnaFirma, VediFirma } from "./Firma";
import { Mese, n } from "./ui";

export function Foglio({ mese, cambia, avviso }: { mese: string; cambia: (m: string) => void; avviso: string }) {
  const giorni = S.giorniMese(mese), t = totali(giorni);
  const [err, setErr] = useState("");
  const [apri, setApri] = useState("");
  const [pdf, setPdf] = useState<{ mese: string; dati: Uint8Array } | null>(null);
  const [grande, setGrande] = useState(false);
  const tela = useRef<HTMLCanvasElement>(null);
  const [firmo, setFirmo] = useState(false);
  const dubbi = daControllare(giorni, S.chiedi.value ? S.chiediDal.value : "9999", Date.now(), S.oreGiorno.value);
  const nome = `Rapportino ${nomeMese(mese)}.pdf`;
  // l'anteprima si rifa' quando cambia qualcosa che finisce nel foglio
  const impronta = S.modulo.value ? JSON.stringify([mese, giorni, S.anagrafica.value, S.paga.value.percDomenica, S.paga.value.percNotte, S.modulo.value.length, S.firmaMia.value]) : "";
  useEffect(() => {
    let vivo = true;
    setPdf(null); setErr("");
    if (!impronta) return;
    void (async () => {
      try {
        const dati = await compila(T.daB64(S.modulo.value), mese, giorni, S.anagrafica.value, S.paga.value.percDomenica, S.paga.value.percNotte, S.firmaMia.value);
        if (!vivo) return;
        setPdf({ mese, dati });
        const prima = document.createElement("canvas");
        await disegna(dati, prima, 900).catch(() => {});
        if (vivo && tela.current && prima.width) { tela.current.width = prima.width; tela.current.height = prima.height; tela.current.getContext("2d")!.drawImage(prima, 0, 0); }
      } catch { if (vivo) setErr("Non riesco a creare il PDF: ricarica il modulo vuoto."); }
    })();
    return () => { vivo = false; };
  }, [impronta]);
  const pronto = pdf && pdf.mese === mese ? pdf.dati : null;
  return <>
    <Mese mese={mese} cambia={cambia} />
    {dubbi.length > 0 ? <button class="stato attenzione" onClick={() => document.getElementById("controlli")?.scrollIntoView({ block: "start" })}>{dubbi.length === 1 ? "1 giorno" : `${dubbi.length} giorni`} da controllare ↓</button>
      : t.ignoti === 0 && S.modulo.value && <p class="stato buono">✓ Tutto compilato</p>}
    {t.ignoti > 0 && <p class="nota">Attenzione: {t.ignoti} giorni senza turno, nel foglio restano vuoti.</p>}
    {S.modulo.value ? <>
      <button class="miniatura" aria-label="Apri l'anteprima del foglio" disabled={!pronto} onClick={() => setGrande(true)}><canvas ref={tela} /><span>{pronto ? "Tocca per ingrandire" : "Preparo l'anteprima…"}</span></button>
      <button class="pieno" disabled={!pronto} onClick={() => T.salva(nome, pronto!)}>Scarica PDF</button>
      <button disabled={!pronto} onClick={() => T.condividi(nome, pronto!)}>Condividi</button>
      <p class="nota">Il PDF va in Download{S.firmaMia.value ? ", già firmato" : ""}.</p>
      <section class="carta" aria-label="La tua firma"><span class="eti">La tua firma</span>
        {S.firmaMia.value ? <><VediFirma png={S.firmaMia.value} />
          <div class="due-tasti"><button onClick={() => setFirmo(true)}>Rifai</button><button onClick={() => { S.firmaMia.value = ""; }}>Togli</button></div></>
          : <><p class="nota">Falla una volta: poi la trovi su ogni rapportino.</p><button onClick={() => setFirmo(true)}>Metti la tua firma</button></>}
      </section></>
      : <><button class="pieno" onClick={() => T.scegliPdf("modulo")}>Carica il modulo vuoto</button><p class="nota">Si fa una volta sola, con il PDF vuoto del rapportino.</p></>}
    {(err || avviso) && <p class="nota" role="status">{err || avviso}</p>}
    {dubbi.length > 0 && <section id="controlli" class="carta conferme" aria-label="Da controllare"><span class="eti">Da controllare prima di mandarlo</span>
      {dubbi.map((x) => <button class="dubbio" onClick={() => setApri(x.day)}><b>{Number(x.day.slice(8))} {SETTIMANA[new Date(x.day + "T12:00:00").getDay()]}</b><span>{x.perche}</span></button>)}
    </section>}
    <section class="carta tabella" aria-label="Totali del foglio">
      {([["Ore ordinarie", t.ord], ["Straordinari", t.str], ["Straordinari festivi", t.fest], ["Assenze", t.ass], ["Malattia", t.mal], ["Notturne", t.notte]] as [string, number][]).map(([a, b]) => <p><span>{a}</span><b>{n(b)}</b></p>)}
    </section>
    {firmo && <DisegnaFirma salva={(f) => { S.firmaMia.value = f; setFirmo(false); }} chiudi={() => setFirmo(false)} />}
    {apri && <Modifica key={apri} g={giorni.find((g) => g.day === apri)!} chiudi={() => setApri("")} />}
    {grande && pronto && <Anteprima pdf={pronto} salva={() => T.salva(nome, pronto)} condividi={() => T.condividi(nome, pronto)} chiudi={() => setGrande(false)} />}
  </>;
}
