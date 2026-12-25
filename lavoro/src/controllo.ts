// Controllo di una busta paga: cosa torna e cosa no, rispetto ai giorni dell'app e alla busta del mese prima.
// Funzioni pure, provate in tests/. Si confronta solo quello che si riesce a leggere con certezza.
import { Giorno, Paga, spostaMese, totali } from "./ore";
import { mancanti } from "./conferme";
import type { Busta } from "./busta";

export interface Voce { nome: string; stato: "ok" | "no" | "boh"; testo: string }

const tondo = (x: number) => Math.round(x * 100) / 100;
const n = (x: number) => String(tondo(x)).replace(".", ",");
const soldi = (x: number) => x.toLocaleString("it-IT", { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + " €";

export function controlla(b: Busta, buste: Busta[], giorni: Giorno[], paga: Paga): Voce[] {
  const out: Voce[] = [];
  const voce = (nome: string, stato: Voce["stato"], testo: string) => out.push({ nome, stato, testo });
  const prima = buste.find((x) => x.mese === spostaMese(b.mese, -1));
  const t = totali(giorni), turni = t.ignoti < giorni.length / 3;

  if (!turni) voce("Ore", "boh", "Nell'app mancano i turni di questo mese: non posso confrontare le ore.");
  else {
    const c = mancanti(giorni, b.suppl, paga);
    if (!c) voce("Straordinari", "boh", "In busta non leggo straordinari.");
    else if (c.ore > 0) voce("Straordinari", "no", `Nell'app sono ${n(c.nostre)} h: in busta ne mancano ${n(c.ore)}${c.euro ? `, almeno ${soldi(c.euro)} lordi` : ""}.`);
    else if (c.ore < 0) voce("Straordinari", "no", `Nell'app sono solo ${n(c.nostre)} h, in busta ${n(b.suppl!)}: controlla i giorni di quel mese.`);
    else voce("Straordinari", "ok", `${n(c.nostre)} h, come nell'app.`);

    if (b.domeniche !== undefined && (b.domeniche || t.maggiorate)) {
      const d = tondo(t.maggiorate - b.domeniche);
      voce("Domeniche e festivi", d ? "no" : "ok", d ? `Ore maggiorate: nell'app ${n(t.maggiorate)}, in busta ${n(b.domeniche)}.` : `${n(b.domeniche)} h maggiorate, come nell'app.`);
    }
    const sciopero = tondo(giorni.reduce((s, g) => s + (g.tipo === "sciopero" ? g.ass : 0), 0));
    if (b.sciopero !== undefined && (b.sciopero || sciopero))
      voce("Sciopero", b.sciopero === sciopero ? "ok" : "no", b.sciopero === sciopero ? `${n(sciopero)} h trattenute, come nell'app.` : `Trattenute ${n(b.sciopero)} h, nell'app sono ${n(sciopero)}.`);
    if (t.notte > 0 && b.notte !== undefined)
      voce("Notturne", b.notte ? "ok" : "no", b.notte ? "In busta c'è la voce notturna." : `Nell'app hai ${n(t.notte)} h dopo le 22:00, in busta non vedo la maggiorazione.`);
  }

  // ferie e permessi: i conti della busta, poi quanto e' stato scalato nel mese
  const saldi = ([["Ferie", b.ferie, b.ferieRes, b.ferieMat, b.ferieGod], ["Permessi", b.rol, b.rolRes, b.rolMat, b.rolGod], ["Ex festività", b.exfest, b.exfestRes, b.exfestMat, b.exfestGod]] as const)
    .filter((v) => v[1] !== undefined && v[3] !== undefined);
  const storti = saldi.filter((v) => Math.abs((v[2] ?? 0) + v[3]! - (v[4] ?? 0) - v[1]!) > 0.01);
  if (saldi.length) voce("Conti di ferie e permessi", storti.length ? "no" : "ok", storti.length ? `Il saldo non torna: ${storti.map((v) => v[0].toLowerCase()).join(", ")}.` : "Maturate meno usate fa il saldo.");
  const god = (x: Busta) => x.ferieGod === undefined && x.rolGod === undefined && x.exfestGod === undefined ? undefined : (x.ferieGod ?? 0) + (x.rolGod ?? 0) + (x.exfestGod ?? 0);
  const gennaio = b.mese.endsWith("-01");                              // a gennaio il conteggio riparte
  const ora = god(b), prec = gennaio ? 0 : prima && god(prima);
  if (turni && ora !== undefined && prec !== undefined) {
    const scalate = tondo(ora - prec), usate = tondo(t.ferie + t.permesso);
    if (scalate || usate) voce("Ferie e permessi usati", scalate === usate ? "ok" : "no",
      scalate === usate ? `${n(usate)} h, come nell'app.` : `Nel mese ti hanno scalato ${n(scalate)} h, nell'app sono ${n(usate)}.`);
  } else if (ora !== undefined && !gennaio && !prima) voce("Ferie e permessi usati", "boh", "Per controllarli serve anche la busta del mese prima.");

  if (b.oraria && prima?.oraria) {
    const d = b.oraria - prima.oraria;
    voce("Paga oraria", d < -0.000001 ? "no" : "ok", Math.abs(d) < 0.000001 ? `${soldi(b.oraria)}, uguale al mese prima.` : `${d < 0 ? "È scesa" : "È salita"}: da ${soldi(prima.oraria)} a ${soldi(b.oraria)}.`);
  }
  if (b.tfr !== undefined) voce("TFR", "ok", `Messi da parte ${soldi(b.tfr)}.`);
  else if (b.domeniche !== undefined) voce("TFR", "no", "In questa busta non vedo il TFR accantonato.");

  if (b.domeniche === undefined) voce("Domeniche e sciopero", "boh", "Aggiungi di nuovo il PDF di questa busta per controllare anche questi.");
  return out;
}

/** Una riga che riassume il controllo. */
export function esito(v: Voce[]): { bene: boolean; testo: string } {
  const no = v.filter((x) => x.stato === "no").length, boh = v.some((x) => x.stato === "boh");
  return no ? { bene: false, testo: no === 1 ? "1 cosa da controllare" : `${no} cose da controllare` }
    : { bene: true, testo: boh ? "Quello che ho potuto controllare torna" : "Tutto torna" };
}
