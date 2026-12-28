// Prove dei calcoli. Dati inventati.
import { giorno, totali, stima, netto, unisci, festaNazionale, giorniDi, spostaMese, PAGA_INIZIALE, Correzione, inPiu, orePagateMalattia } from "../src/ore";
import { domande, nonControllate, riepilogo } from "../src/anno";
import { leggiBusta, maturato } from "../src/busta";
import { controlla, esito } from "../src/controllo";
import { daConfermare, daControllare, mancanti, prossimiAvvisi, quandoChiedere } from "../src/conferme";

export const BUSTA_FINTA = `PERIODO DI RETRIBUZIONE
Marzo 2026
1234567ROSSI MARIO RSSMRA80A01H501U 1 0000000001
123456 01/01/1980 02/02/2026 Impiegato 2
AA245 Retribuzione 80,000 10,00000 800,00
SS1500 Lavoro supplementare 15% 30,000 11,50000 345,00
SS1800 Lavoro supplementare 18% 6,500 11,80000 76,70
R2110 Tredicesima anticipo 10,000 10,00000 100,00
ZTFRME * TFR accantonato mese 50,00
FERIE : Res.AP Matur. 20,500 Goduto Saldo 20,500
R.O.L. : Res.AP Matur. 10,000 Goduto 2,000 Saldo 8,000
ExFEST : Res.AP Matur. 4,250 Goduto Saldo 4,250
Ragione sociale azienda utilizzatrice ESEMPIO S.R.L.
IBAN IT00X0000000000000000000000
300,00 100,00 100,00 200,00
1250,00 1000,00 0,10 0,86 1221,70 221,70
****1000,00`;

export default function (ok: (c: boolean, n: string) => void) {
  const r = { oreGiorno: 4 };
  {
    const paga = { ...PAGA_INIZIALE, oraria: 10 };
    const mese = (m: string) => giorniDi(m).map((d) => giorno(d, d.endsWith("-03") ? ["09:00-17:00"] : [], undefined, r));
    const su = inPiu(mese("2026-03"), paga, 10, false), fest = inPiu(mese("2026-03"), paga, 10, true);
    ok(su.lordo === 115 && fest.lordo === 150 && su.netto > 0 && su.netto < 115 && inPiu(mese("2026-03"), paga, 0, false).netto === 0, "ore in più " + JSON.stringify([su, fest]));
    ok(inPiu(mese("2026-03"), paga, 30, false).lordo === 26 * 11.5 + 4 * 11.8, "ore in più: oltre la soglia cambia la maggiorazione");
    const busta = { mese: "2026-03", netto: 900, suppl: 1.5 };
    const d = domande([busta], mese, paga, "ROSSI MARIO");
    ok(d.length === 1 && d[0].mancano === 2.5 && /marzo 2026 vedo 1,5 ore/.test(d[0].messaggio) && /3\/3: 4 h/.test(d[0].messaggio) && d[0].messaggio.endsWith("ROSSI MARIO"), "domanda all'agenzia " + JSON.stringify(d));
    ok(domande([{ ...busta, suppl: 4 }], mese, paga, "").length === 0, "se torna non chiede niente");
    const vuoto = (m: string) => giorniDi(m).map((x) => giorno(x, undefined, undefined, r));
    ok(nonControllate([busta], vuoto, paga)[0]?.perche === "mancano i turni" && nonControllate([{ mese: "2026-03" }], mese, paga)[0]?.perche === "in busta non leggo straordinari" && nonControllate([busta], mese, paga).length === 0, "le buste non controllate si dicono");
    const soloFeb = (m: string) => m === "2026-02" ? mese(m) : giorniDi(m).map((x) => giorno(x, undefined, undefined, r));
    const a = riepilogo(2026, "2026-03", soloFeb, [busta], paga);
    ok(a.length === 2 && a[0].mese === "2026-02" && a[0].str === 4 && !a[0].vero && a[0].netto! > 0 && a[1].netto === 900 && a[1].vero && !a[1].turni && a[1].inCorso, "riepilogo anno " + JSON.stringify(a));
  }
  const g = (day: string, turno?: string[], c?: Correzione) => giorno(day, turno, c, r);
  const otto = ["14:00-18:00", "09:30-13:30"];
  let x = g("2026-03-03", otto);
  ok(x.ord === 4 && x.str === 4 && x.fest === 0 && x.ass === 0, "giorno da 8 ore: 4 + 4");
  ok(x.fasce.length === 2 && x.fasce[0][0] === 570, "fasce in ordine");
  x = g("2026-03-01", ["16:00-20:00"]); ok(x.ord === 4 && x.maggiorate === 4 && x.festivo, "domenica: ordinarie maggiorate");
  x = g("2026-03-01", otto); ok(x.ord === 4 && x.fest === 4 && x.str === 0, "domenica: il resto e' straordinario festivo");
  x = g("2026-03-03", ["09:00-11:00"]); ok(x.ord === 4 && x.ass === 0 && x.permesso === 2, "meno di 4 ore: il permesso conta nelle ordinarie");
  x = g("2026-03-01", ["09:00-11:00"]); ok(x.ord === 4 && x.maggiorate === 2 && x.ass === 0, "domenica col permesso: maggiorate solo le ore lavorate");
  x = g("2026-03-03", [], { tipo: "permesso", fasce: [] }); ok(x.ord === 4 && x.ass === 0 && x.permesso === 4, "permesso tutto il giorno: ordinarie 4");
  x = g("2026-03-03", [], { tipo: "extra", fasce: ["09:00-13:00"] }); ok(x.ord === 0 && x.str === 4, "riposo lavorato: tutto straordinario");
  x = g("2026-03-03", otto, { tipo: "lavoro", fasce: ["09:30-13:30"] }); ok(x.str === 0 && x.ord === 4 && x.corretto, "la correzione vince sul turno");
  ok(g("2026-03-03", otto, { tipo: "sciopero", fasce: [] }).ass === 4, "sciopero: assenza");
  ok(g("2026-03-03", undefined, { tipo: "malattia", fasce: [] }).mal === 4 && g("2026-03-01", undefined, { tipo: "malattia", fasce: [] }).mal === 0, "malattia, non di domenica");
  ok(g("2026-03-03", undefined, { tipo: "ferie", fasce: [] }).ferie === 4 && g("2026-03-01", undefined, { tipo: "ferie", fasce: [] }).ferie === 0, "ferie, non nei festivi");
  ok(g("2026-03-03").tipo === "ignoto" && g("2026-03-03", []).tipo === "riposo", "non arrivato e riposo sono diversi");
  const m = (day: string, motivo: string) => giorno(day, [], undefined, r, motivo);
  ok(m("2026-03-03", "malattia").mal === 4 && m("2026-03-03", "sciopero").ass === 4 && m("2026-03-03", "permesso").permesso === 4, "assenze dalla mail");
  ok(giorno("2026-03-03", [], { tipo: "lavoro", fasce: ["09:00-13:00"] }, r, "malattia").ord === 4, "la correzione vince sul motivo");
  ok(unisci(["08:00-12:00", "12:00-14:00", "boh"]).length === 1 && unisci(["20:00-24:00"])[0][1] === 1440, "fasce attaccate e mezzanotte");
  ok(festaNazionale("2026-04-05") && festaNazionale("2026-04-06") && festaNazionale("2026-10-04") && !festaNazionale("2025-10-04") && !festaNazionale("2026-03-03"), "feste");
  ok(giorniDi("2026-02").length === 28 && spostaMese("2026-12", 1) === "2027-01", "mesi");
  const mese = giorniDi("2026-03").map((d) => g(d, d === "2026-03-03" ? otto : []));
  const t = totali(mese); ok(t.ord === 4 && t.str === 4 && t.lavorate === 8, "totali");
  const s = stima(mese, { ...PAGA_INIZIALE, oraria: 10 }); ok(s.lordo === 86 && s.netto === netto(86, mese.length), "stima " + s.lordo);
  ok(stima(mese, PAGA_INIZIALE).lordo === 0, "senza paga oraria niente stima");

  const b = leggiBusta(BUSTA_FINTA)!;
  ok(!!b && b.busta.mese === "2026-03" && b.busta.netto === 1000 && b.busta.lordo === 1221.7 && b.busta.oraria === 10 && b.busta.suppl === 36.5, "busta: numeri " + JSON.stringify(b?.busta));
  ok(b.busta.ferie === 20.5 && b.busta.rol === 8 && b.busta.exfest === 4.25, "busta: saldi");
  const dettaglio = leggiBusta("Novembre 2026\nRetribuzione 1,00 8,80 1,00\nR.O.L. : Res.AP Matur. 16,595 Goduto 2,000 Saldo 14,595\nFERIE : Res.AP Matur. 36,878 Goduto Saldo 36,878\nExFEST : Res.AP 1,500 Matur. 2,000 Goduto Saldo 3,500")!.busta;
  ok(dettaglio.rolMat === 16.595 && dettaglio.rolGod === 2 && dettaglio.rol === 14.595 && dettaglio.ferieMat === 36.878 && dettaglio.ferieGod === 0 && dettaglio.exfestRes === 1.5 && dettaglio.exfestMat === 2 && dettaglio.ferieRes === 0, "busta: maturate e usate " + JSON.stringify(dettaglio));
  ok(b.anagrafica.dipendente === "ROSSI MARIO" && b.anagrafica.matr === "123456" && b.anagrafica.assunzione === "02/02/2026" && b.anagrafica.azienda === "ESEMPIO S.R.L.", "busta: dati per il foglio " + JSON.stringify(b.anagrafica));
  ok(!/RSSMRA|IT00X/.test(JSON.stringify(b)), "codice fiscale e IBAN non vengono tenuti");
  ok(b.busta.tfr === 50 && b.busta.tredicesima === 100, "busta: TFR e tredicesima " + JSON.stringify(b.busta));
  const mt = maturato([b.busta], "02/02/2026", 4)!;
  ok(mt.tfr === 100 && mt.stimati === 1 && mt.tredicesima === 144.44 && mt.pagata === 100, "maturato " + JSON.stringify(mt));
  ok(maturato([{ ...b.busta, oraria: 10, ferie: 20, rol: 6, exfest: 1.5 }], "02/02/2026", 4)!.nonGodute === 275, "ferie non godute in euro");
  ok(maturato([{ ...b.busta, ferie: undefined, rol: undefined, exfest: undefined }], "02/02/2026", 4)!.nonGodute === undefined, "senza saldi niente euro");
  const p = mt.prossimo!;
  ok(p.anno === 2027 && p.tredicesima === 866.67 && p.tredicesimaNetta === 605 && p.tfr === 778.23 && p.totale === 1417.01, "previsione " + JSON.stringify(p));
  ok(maturato([b.busta], "20/02/2026", 4)!.tfr === 50, "assunto dopo il 15: il mese non conta");
  ok(maturato([b.busta], "", 4)!.tfr === undefined && maturato([], "02/02/2026", 4) === null, "senza dati niente stima");
  // netto: sopra la soglia paga l'Irpef, sotto la detrazione la azzera
  ok(netto(1000, 31) === 912.17 && netto(2000, 31) === 1658.3, "netto " + netto(1000, 31) + " " + netto(2000, 31));
  ok(leggiBusta(BUSTA_FINTA.replace("SS1800 Lavoro supplementare 18%", "S02500 Straordinario 25%"))!.busta.suppl === 36.5, "anche lo straordinario al 25% conta");
  ok(g("2026-03-03", ["20:00-00:00"]).notte === 2 && g("2026-03-03", ["20:00-22:00"]).notte === 0, "notturne dalle 22");
  ok(g("2026-03-03", ["23:00-02:00"]).notte === 3 && g("2026-03-03", ["06:00-10:00"]).notte === 1, "notturne oltre mezzanotte e mattina presto");
  const ora = (d: number, h: number, m = 0) => new Date(2026, 2, d, h, m).getTime();
  const lav = g("2026-03-03", ["08:00-12:00", "12:30-16:30"]), notte = g("2026-03-03", ["20:00-00:00"]), rip = g("2026-03-04", []);
  ok(quandoChiedere(lav) === ora(3, 16, 40) && quandoChiedere(notte) === ora(4, 0, 10) && quandoChiedere(rip) === ora(4, 20), "quando chiedere l'orario");
  ok(daConfermare([lav, rip], "2026-03-01", ora(3, 17), true).length === 1 && daConfermare([lav, rip], "2026-03-01", ora(5, 0), false).length === 1
    && daConfermare([lav, rip], "2026-03-04", ora(5, 0), true).length === 1 && daConfermare([{ ...lav, corretto: true }], "2026-03-01", ora(5, 0), true).length === 0, "giorni da confermare");
  ok(prossimiAvvisi([rip, lav], ora(3, 12), true).join() === `${ora(3, 16, 40)}:20260303:lavoro:0800-1200+1230-1630,${ora(4, 20)}:20260304:riposo:` && prossimiAvvisi([rip, lav], ora(3, 17), false).length === 0, "prossime notifiche");
  const corto = g("2026-03-05", ["08:00-10:00"]), lungo = g("2026-03-06", ["08:00-19:00"]);
  const dubbi = daControllare([lav, { ...rip, corretto: true }, corto, lungo, g("2026-03-07", undefined), g("2026-03-30", otto)], "2026-03-01", ora(10, 0), 4);
  ok(dubbi.map((x) => x.day.slice(8)).join() === "03,05,06,07" && dubbi[0].perche === "non confermato" && dubbi[2].perche === "più di 10 ore", "da controllare " + JSON.stringify(dubbi));
  const manca = mancanti([lav, lungo], 8, { oraria: 10, perc1: 15, perc2: 18 })!;
  ok(manca.ore === 3 && manca.euro === 34.5 && mancanti([lav], undefined, PAGA_INIZIALE) === null, "straordinari mancanti " + JSON.stringify(manca));
  const conNotte = stima([g("2026-03-03", ["20:00-00:00"])], { ...PAGA_INIZIALE, oraria: 10 });
  ok(conNotte.lordo === 43, "2 ore notturne al 15%: " + conNotte.lordo);
  // controllo della busta
  const letta = leggiBusta("Novembre 2026\nRetribuzione 1,00 8,80 1,00\nM05003 Maggiorazione 50% 8,000 4,37754 35,02\nW0350 Sciopero 4,000 8,79801 35,19\nSS1500 Lavoro supplementare 15% 4,000 10,0 40,00\nZTFRME * TFR accantonato mese 72,32")!.busta;
  ok(letta.domeniche === 8 && letta.sciopero === 4 && letta.notte === 0, "lette domeniche, sciopero e nessuna notte");
  // 1 e 8 novembre domeniche lavorate 4 h, il 3 (martedi') 8 h, il 4 sciopero, il 5 ferie
  const novembre = giorniDi("2026-11").map((d) => {
    const g = d.slice(8);
    return giorno(d, g === "01" || g === "08" ? ["9:00-13:00"] : g === "03" ? ["9:00-17:00"] : [], g === "04" ? { tipo: "sciopero", fasce: [] } : g === "05" ? { tipo: "ferie", fasce: [] } : undefined, { oreGiorno: 4 });
  });
  const ott = { mese: "2026-10", oraria: 8.8, ferieGod: 0, rolGod: 2, exfestGod: 0 };
  const nov = { ...letta, ferie: 6, ferieMat: 10, ferieGod: 4, ferieRes: 0, rol: 1, rolMat: 3, rolGod: 2, rolRes: 0 };
  const v = controlla(nov, [ott, nov], novembre, PAGA_INIZIALE), stato = (n: string) => v.find((x) => x.nome === n)?.stato;
  ok(stato("Straordinari") === "ok" && stato("Domeniche e festivi") === "ok" && stato("Sciopero") === "ok", "ore che tornano");
  ok(stato("Conti di ferie e permessi") === "ok" && stato("Ferie e permessi usati") === "ok" && stato("Paga oraria") === "ok" && esito(v).testo === "Tutto torna", "tutto torna");
  const male = controlla({ ...nov, suppl: 0, domeniche: 0, sciopero: 8, ferie: 9, ferieGod: 8, oraria: 8, tfr: undefined }, [ott], novembre, { ...PAGA_INIZIALE, oraria: 8 });
  ok(male.filter((x) => x.stato === "no").length === 7 && esito(male).testo === "7 cose da controllare", "le differenze si vedono tutte");
  const giorni = (n: string) => male.find((x) => x.nome === n)!.giorni!.map((g) => g.day.slice(8));
  ok(giorni("Straordinari").join() === "03" && giorni("Domeniche e festivi").join() === "01,08,15,22,29" && giorni("Sciopero").join() === "04" && giorni("Ferie e permessi usati").join() === "05", "per ogni voce i giorni giusti");
  ok(male.find((x) => x.nome === "Ferie e permessi usati")!.testo === "In busta: 8 h di ferie. Nell'app: 4 h.", "dice che cosa hanno scalato");
  const vecchia = controlla({ mese: "2026-11", suppl: 4 }, [], giorniDi("2026-11").map((d) => giorno(d, undefined, undefined, { oreGiorno: 4 })), PAGA_INIZIALE);
  ok(vecchia.every((x) => x.stato === "boh") && vecchia.length === 2 && !esito(vecchia).testo.includes("Tutto"), "senza turni e con busta vecchia non dice che torna");

  // malattia: 8 giorni di fila da lunedi' 6 luglio (domenica compresa) piu' un giorno solo il 20
  const ml = giorniDi("2026-07").map((d) => giorno(d, undefined, (d >= "2026-07-06" && d <= "2026-07-13") || d === "2026-07-20" ? { tipo: "malattia", fasce: [] } : { tipo: "riposo", fasce: [] }, { oreGiorno: 4 }));
  ok(orePagateMalattia(ml) === Math.round((12 + 16 * 0.745 + 4) * 5 / 6 * 100) / 100, "malattia: primi 3 giorni pieni, poi ridotta, su 5 giorni");
  const paga = { ...PAGA_INIZIALE, oraria: 10, fisso: 0 };
  ok(stima(ml, paga).lordo < stima(ml.map((x) => ({ ...x, tipo: "riposo" as const })), paga).lordo + 36 * 10, "la stima conta la malattia meno delle ore piene");

  ok(leggiBusta("una lettera qualsiasi") === null, "non e' una busta");
}
