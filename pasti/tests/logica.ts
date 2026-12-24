import { RICETTE, CONTORNI } from "../src/recipes";
import { analizza, piu } from "../src/shifts";
import { completa, cambia, perId, permesse, spesa, quantita, doppio, doppioDi, avanzo, Piano, preparaSettimana, daCucinare } from "../src/plan";
import { presa, negozio, testoLista } from "../src/spesa";
import { promemoria } from "../src/promemoria";
import { tempi, restano, passiCucina, serveDopo, quantoManca, nominato, aVoce } from "../src/cucina";
import { metti, mangia, togli, daGiorni, porzioni } from "../src/freezer";
import { cosaCucino, scelte, nomeBase } from "../src/dispensa";
import { comando } from "../src/comandi";
import { aggiungi, giorniA, inOrdine, urgenti, quando, corrispondenti } from "../src/scadenze";
import FOTO from "../src/foto.json";

export default function (ok: (c: unknown, n: string) => void) {
  // turni
  const g = analizza(["08:00-12:00", "12:30-16:30"]);
  ok(g.pranzoAlLavoro && !g.cenaAlLavoro && g.pausa === "Pausa 12:00–12:30", "pausa a pranzo");
  ok(!analizza(["09:00-13:00"]).pranzoAlLavoro, "turno corto: pranzo a casa");
  ok(!analizza(["08:00-12:00", "12:00-14:00"]).pranzoAlLavoro, "fasce attaccate: nessuna pausa");
  ok(analizza([]).tipo === "riposo" && analizza(undefined).tipo === "ignoto", "riposo e turno non arrivato");
  ok(analizza(["18:00-22:00"]).nota !== "" && analizza(["14:00-19:00", "19:30-22:00"]).cenaAlLavoro, "turni di sera");
  const notte = analizza(["20:00-00:00"]);
  ok(notte.testo === "20:00–24:00" && notte.tipo === "lavoro" && notte.nota !== "" && !notte.cenaAlLavoro, "turno fino a mezzanotte");
  ok(piu("2026-12-31", 1) === "2027-01-01", "cambio anno");

  // ricette
  ok(new Set(RICETTE.map((r) => r.id)).size === RICETTE.length, "id ricette unici");
  ok(RICETTE.every((r) => !r.lavoro || r.frigo >= 1), "al lavoro solo piatti che si conservano");
  ok(RICETTE.every((r) => !r.ing.some((x) => x.n.startsWith("Riso")) || r.frigo <= 1), "riso: al massimo 1 giorno in frigo");
  ok(RICETTE.every((r) => r.ing.length > 1 && r.passi.length > 1), "ricette complete");
  ok(Object.keys(FOTO).every((id) => perId(id)), "ogni foto ha la sua ricetta");
  const prive = RICETTE.filter((r) => !(r.id in FOTO)).map((r) => r.id);
  ok(!prive.length, "ogni ricetta ha la sua foto, mancano: " + prive.join(" "));
  ok(RICETTE.every((r) => !r.ing.some((x) => /^Pomodor/i.test(x.n))), "niente pomodori crudi: solo passata");
  ok(RICETTE.every((r) => r.passi.length >= 5), "ogni ricetta spiegata passo per passo");
  ok(RICETTE.every((r) => r.ing.every((x) => x.q! > 0 || x.n === "Sale" || x.n === "Pepe")), "ogni ingrediente ha la quantità (sale e pepe q.b.)");
  ok(RICETTE.every((r) => !r.contorno || CONTORNI[r.contorno]), "ogni contorno ha ingredienti e passaggi");
  const citati: [RegExp, RegExp][] = [[/(?<!senza )\bolio\b|\bungi/i, /Olio|Burro/], [/\bsal[ai]\b|\bsale\b|\bsalat[ao]/i, /^Sale/], [/\baceto\b/i, /Aceto/], [/\bfarina\b/i, /Farina/], [/\bburro\b/i, /Burro/], [/\bpepe\b/i, /Pepe/], [/\baglio\b/i, /Aglio/]];
  const mancanti = RICETTE.flatMap((r) => citati.filter(([detto, nome]) => r.passi.some((p) => detto.test(p)) && !r.ing.some((x) => nome.test(x.n))).map(([d]) => r.id + " " + d.source));
  ok(!mancanti.length, "nei passaggi niente ingredienti fuori elenco: " + mancanti.join("; "));
  const conTag = (t: string, parole: RegExp) => RICETTE.filter((r) => r.ing.some((x) => parole.test(x.n))).every((r) => r.tag.includes(t as never));
  ok(conTag("latte", /Latte|Burro|Parmigiano|Mozzarella|Pecorino|Formaggio|Yogurt|Ricotta/), "esclusioni: latte");
  ok(conTag("uova", /Uova|Tuorli/), "esclusioni: uova");
  ok(conTag("maiale", /Prosciutto|Guanciale|maiale/), "esclusioni: maiale");
  ok(conTag("cipolla", /Cipolla/) && conTag("pomodoro", /pomodoro/) && conTag("glutine", /^(Pasta|Pane|Farina|Farro|Orzo|Cous|Piadina|Spaghetti|Trofie|Sfoglia|Panini|Pangrattato|Gnocchi|Tagliatelle|Cannelloni|Bucatini)/), "esclusioni: cipolla, pomodoro, glutine");

  // menu
  const giorni = Array.from({ length: 7 }, (_, n) => piu("2026-12-28", n));
  const turno = (d: string) => analizza(d.endsWith("30") || d.endsWith("03") ? [] : ["08:00-12:00", "12:30-16:30"]);
  const p = completa({}, giorni, turno, []);
  ok(giorni.every((d) => p[d].pranzo && p[d].cena), "7 giorni completi");
  ok(giorni.filter((d) => turno(d).pranzoAlLavoro).every((d) => { const r = perId(p[d].pranzo!.id)!; return r.lavoro && r.frigo >= 1 && p[d].pranzo!.w; }), "pranzo al lavoro adatto");
  ok(giorni.every((d) => !p[d].pranzo!.w || !perId(p[d].pranzo!.id)!.libero), "al lavoro piatti semplici");
  ok(perId(p["2026-12-30"].pranzo!.id)!.libero, "a riposo un piatto piu' ricco");
  ok(new Set(giorni.map((d) => p[d].pranzo!.id)).size === 7, "pranzi tutti diversi");
  const conta: Record<string, number> = {};
  for (const d of giorni) for (const x of [p[d].pranzo!, p[d].cena!]) { const k = perId(x.id)!.p; conta[k] = (conta[k] || 0) + 1; }
  ok((conta.rossa || 0) <= 2 && Object.keys(conta).length >= 4, "settimana varia: " + JSON.stringify(conta));
  ok(JSON.stringify(completa(p, giorni, turno, [])) === JSON.stringify(p), "il menu non cambia da solo");
  const riposo = completa(p, giorni, () => analizza([]), []);
  ok(giorni.every((d) => !riposo[d].pranzo!.w), "se cambia il turno cambia il pasto");
  const senza = completa(p, giorni, turno, ["pesce", "latte"]);
  ok(giorni.every((d) => [senza[d].pranzo, senza[d].cena].every((x) => !perId(x!.id)!.tag.some((t) => t === "pesce" || t === "latte"))), "esclusioni rispettate");
  ok(cambia(p, giorni[0], "pranzo", turno(giorni[0]), [])[giorni[0]].pranzo!.id !== p[giorni[0]].pranzo!.id, "cambia piatto");
  {
    const MASSIMI: Record<string, number> = { legumi: 4, pesce: 3, bianca: 3, rossa: 2, uova: 3, latticini: 3 };
    let x = p; const visti = new Set<string>(); let sbilanciato = 0, vicino = 0;
    for (let k = 0; k < 60; k++) {
      const d = giorni[k % 5], q = k % 2 ? "cena" : "pranzo";
      x = cambia(x, d, q, turno(d), []);
      const r = perId(x[d][q]!.id)!; visti.add(r.id);
      const altri: string[] = [];
      for (let n = -3; n <= 3; n++) for (const z of ["pranzo", "cena"] as const) { const y = n === 0 && z === q ? undefined : x[piu(d, n)]?.[z]; if (y) altri.push(y.id); }
      if (altri.filter((id) => perId(id)!.p === r.p).length >= MASSIMI[r.p]) sbilanciato++;
      if (altri.includes(r.id)) vicino++;
    }
    ok(!sbilanciato && !vicino, "cambia piatto: la settimana resta in equilibrio e senza doppioni");
    ok(visti.size >= 15, "cambia piatto: restano tante alternative");
  }
  ok(permesse(["glutine", "latte", "uova", "pesce", "pollo", "manzo", "maiale", "legumi"]).length === 0 && Object.keys(completa({}, giorni, turno, ["glutine", "latte", "uova", "pesce", "pollo", "manzo", "maiale", "legumi"])["2026-12-28"]).length === 0, "tutto escluso: nessun errore");

  // spesa
  const s = spesa({ x: { pranzo: { id: "riso", w: true }, cena: { id: "riso", w: false } } }, ["x"], 2);
  ok(s.find((v) => v.n === "Riso")!.q === 320, "spesa sommata per porzioni");
  ok(spesa({ x: { pranzo: { id: "pizza", w: false } } }, ["x"], 1).every((v) => v.n !== "Acqua") && s.some((v) => v.n === "Carote" && v.q === 400), "spesa: contorno sì, acqua no");
  ok(quantita(1, "cucchiai") === "1 cucchiaio" && quantita(3, "cucchiai") === "3 cucchiai", "singolare e plurale");
  ok(quantita(320, "g") === "320 g" && quantita(0.25, "") === "0,5" && quantita(undefined, "") === "", "quantita' leggibili");

  // preferiti: proposti piu' spesso, senza ripeterli a raffica
  const senzaPref = completa({}, giorni, () => analizza([]), []);
  const scelti = new Set(Object.values(senzaPref).flatMap((x) => [x.pranzo!.id, x.cena!.id]));
  const fuori = RICETTE.filter((r) => !r.libero && !scelti.has(r.id)).slice(0, 6).map((r) => r.id);
  const conPref = completa({}, giorni, () => analizza([]), [], fuori);
  ok(Object.values(conPref).some((x) => fuori.includes(x.cena!.id)), "i preferiti entrano nel menu");

  // cucina doppio
  const base: Piano = { "2026-12-28": { pranzo: { id: "farro", w: true }, cena: { id: "uova-pomodoro", w: false } }, "2026-12-29": { pranzo: { id: "riso", w: true }, cena: { id: "bresaola", w: false } } };
  const x = doppio(base, "2026-12-28", "pranzo", giorni, turno)!;
  ok(x.day === "2026-12-29" && x.q === "pranzo" && x.piano["2026-12-29"].pranzo!.id === "farro" && x.piano["2026-12-29"].pranzo!.w, "doppio: domani allo stesso pasto");
  ok(avanzo(x.piano, x.day, x.q)!.day === "2026-12-28" && doppioDi(x.piano, "2026-12-28", "pranzo")!.day === "2026-12-29", "doppio: avanzo collegato");
  ok(doppio(x.piano, "2026-12-28", "pranzo", giorni, turno) === null && doppio(x.piano, x.day, x.q, giorni, turno) === null, "doppio: non a catena");
  ok(avanzo(cambia(x.piano, "2026-12-28", "pranzo", turno("2026-12-28"), []), x.day, x.q) === null, "doppio: se cambio l'originale non e' piu' un avanzo");
  ok(doppio({ "2026-12-28": { cena: { id: "carbonara", w: false } } }, "2026-12-28", "cena", giorni, turno) === null, "doppio: non quello da mangiare subito");
  const y = doppio({ "2026-12-28": { cena: { id: "uova-pomodoro", w: false } } }, "2026-12-28", "cena", giorni, turno);
  ok(!y || !y.piano[y.day][y.q]!.w, "doppio: al lavoro solo piatti da lavoro");
  ok(spesa(x.piano, giorni, 1).find((v) => v.n === "Farro")!.q === 160, "doppio: la spesa conta due porzioni");

  // spesa: confezioni, spunte, testo
  const voce = (n: string, q: number, u: string) => ({ chiave: n, n, q, u, reparto: "Dispensa" });
  ok(negozio(voce("Passata di pomodoro", 850, "g")).compra === "2 bottiglie da 700 g" && negozio(voce("Uova", 2.5, "")).compra === "1 confezione da 6" && negozio(voce("Pasta", 500, "g")).compra === "1 pacco da 500 g", "confezioni da negozio");
  ok(negozio(voce("Petto di pollo", 390, "g")).compra === "390 g", "a peso resta in grammi");
  const sp = { q: 500, fino: "2026-12-30" };
  ok(presa(sp, 500, "2026-12-30") && presa(sp, 300, "2026-12-28") && !presa(sp, 600, "2026-12-28") && !presa(sp, 500, "2026-12-31") && !presa(undefined, 1, "2026-12-28"), "le spunte scadono da sole");
  const lista = testoLista([voce("Farro", 160, "g")], [{ id: 1, n: "Caffè", preso: false }, { id: 2, n: "Pane", preso: true }]);
  ok(lista.includes("- Farro: 1 pacco da 500 g") && lista.includes("- Caffè") && !lista.includes("- Pane"), "testo da condividere");

  // promemoria
  const adesso = new Date("2026-12-28T12:00:00").getTime();
  const el = promemoria(x.piano, giorni, 20, adesso).split("\n");
  ok(el[0].startsWith(String(new Date("2026-12-28T20:00:00").getTime()) + "\t") && el[0].includes("porta Farro"), "promemoria la sera prima, con l'avanzo");
  ok(promemoria(base, giorni, 20, adesso).includes("prepara Riso con pollo al curry"), "promemoria: cosa preparare");
  ok(promemoria({}, giorni, 20, adesso) === "" && !promemoria(base, giorni, 20, adesso + 86400000).includes("Riso"), "niente avvisi vuoti o passati");

  // voto «mai piu'»
  const primo = completa({}, giorni, turno, []);
  const via = primo[giorni[1]].cena!.id;
  const dopo = completa(primo, giorni, turno, [], [], [via]);
  ok(giorni.slice(1).every((d) => dopo[d].pranzo!.id !== via && dopo[d].cena!.id !== via), "mai piu': non torna nel menu");
  const oggiId = primo[giorni[0]].cena!.id;
  ok(completa(primo, giorni, turno, [], [], [oggiId])[giorni[0]].cena!.id === oggiId, "mai piu': il piatto di oggi resta");
  ok(permesse([], [via]).every((r) => r.id !== via) && cambia(primo, giorni[1], "cena", turno(giorni[1]), [], [via])[giorni[1]].cena!.id !== via, "mai piu': fuori anche da idee e cambia piatto");
  ok(RICETTE.length >= 74, "almeno 74 ricette");

  // cucino una volta a settimana
  const il = giorni[0];
  const prep = preparaSettimana(completa({}, giorni, turno, []), il, turno, []);
  const cotti = daCucinare(prep, il), tutti = cotti.flatMap((c) => c.pasti.map((x) => ({ ...x, r: perId(c.id)! })));
  const alLavoro = [1, 2, 3, 4, 5, 6, 7].reduce((s, n) => s + (turno(piu(il, n)).pranzoAlLavoro ? 1 : 0) + (turno(piu(il, n)).cenaAlLavoro ? 1 : 0), 0);
  ok(alLavoro > 0 && tutti.length === alLavoro && cotti.length >= 1 && cotti.length <= 3, "settimana: tutti i pasti al lavoro con pochi piatti");
  ok(tutti.every((x) => x.r.lavoro && x.r.freezer), "settimana: solo piatti congelabili");
  ok(tutti.every((x) => { let n = 0; while (piu(il, n) !== x.day) n++; return x.dove === (n <= x.r.frigo ? "frigo" : "freezer"); }), "settimana: in frigo solo se si mangia in tempo");
  ok(JSON.stringify(completa(prep, giorni, turno, [])) === JSON.stringify(prep), "settimana: il menu non la cambia");
  ok(JSON.stringify(completa(prep, giorni, turno, [], [], [cotti[0].id]).valueOf()).includes(cotti[0].id), "settimana: «mai piu'» non butta il cibo gia' cucinato");
  ok(daCucinare(preparaSettimana(prep, il, turno, []), il).reduce((s, c) => s + c.pasti.length, 0) === alLavoro, "settimana: rifatta non si raddoppia");
  ok(daCucinare(preparaSettimana({}, il, () => analizza([]), []), il).length === 0, "settimana: senza turni niente");
  ok(tutti.every((x) => x.day > il && x.day <= piu(il, 7)), "settimana: i 7 giorni DOPO quello in cui cucino");
  const lontano = preparaSettimana({}, piu(il, 5), turno, []);
  if (daCucinare(lontano, piu(il, 5)).length) {
    const sp2 = promemoria(lontano, [], 20, new Date(`${il}T12:00:00`).getTime(), false, 2);
    ok(sp2.startsWith(String(new Date(`${piu(il, 3)}T20:00:00`).getTime()) + "\t") && sp2.includes("compra gli ingredienti") && !sp2.includes("\n"), "avviso spesa 2 giorni prima");
    ok(promemoria(lontano, [], 20, new Date(`${il}T12:00:00`).getTime(), false, 3).startsWith(String(new Date(`${piu(il, 2)}T20:00:00`).getTime())), "avviso spesa 3 giorni prima");
    ok(promemoria(lontano, [], 20, new Date(`${piu(il, 4)}T12:00:00`).getTime(), false, 2) === "" && promemoria(lontano, [], 20, 0, false, 0) === "", "avviso spesa: passato o spento");
  } else ok(false, "turni di prova per la settimana lontana");
  const freddo = tutti.find((x) => x.dove === "freezer")!;
  ok(!!freddo && promemoria(prep, [piu(freddo.day, -1)], 20, 0).includes("sposta dal freezer al frigo"), "settimana: ricorda di scongelare");
  ok(promemoria(prep, [piu(freddo.day, -1)], 20, 0).includes("posate"), "promemoria: posate");

  // modalita' cucina
  const t = (s: string) => tempi(s).join();
  ok(t("Rosola 8-10 minuti, girando.") === "8" && t("Aggiungi il curry e mescola 1 minuto.") === "1", "timer: minuti");
  ok(t("Cuoci 1 ora, girandola ogni 15 minuti.") === "60,15" && t("cuoci almeno 1 ora e mezza") === "90" && t("lievitare 2 ore circa") === "120", "timer: ore");
  ok(t("Metti in frigo entro 2 ore.") === "" && t("Taglia a cubetti di 2 cm e scalda il forno a 200°.") === "" && t("salta 3 orate") === "", "timer: solo i tempi di cottura");
  ok(restano(65_000, 0) === "1:05" && restano(3_720_000, 0) === "1:02:00" && restano(0, 5000) === "0:00", "timer: conto alla rovescia");
  ok(RICETTE.every((r) => { const p = passiCucina(r); return p.length >= r.passi.length && p.every((x) => x.length > 3 && tempi(x).every((m) => m >= 1 && m <= 240)); }), "cucina: passi e tempi di tutte le ricette");

  // freezer
  let gelo = metti(metti([], "pasta", 3, "2026-01-01"), "pasta", 2, "2026-01-01");
  ok(gelo.length === 1 && gelo[0].n === 5 && porzioni(gelo) === 5, "freezer: stesso piatto stesso giorno si somma");
  gelo = metti(gelo, "riso", 1, "2026-01-02");
  ok(gelo.length === 2 && gelo[0].k !== gelo[1].k && mangia(gelo, gelo[1].k).length === 1 && mangia(gelo, gelo[0].k)[0].n === 4 && togli(gelo, gelo[0].k).length === 1, "freezer: mangia e togli");
  ok(metti(gelo, "riso", 0, "2026-01-02") === gelo && daGiorni("2026-01-01", "2026-03-30") === 88, "freezer: niente porzioni a zero, giorni giusti");
  const il75 = new Date(`${piu("2026-01-01", 75)}T20:00:00`).getTime();
  const gp = promemoria({}, [], 20, il75 - 3600000, false, 0, [{ nome: "Pasta", il: "2026-01-01" }, { nome: "Riso", il: "2026-01-01" }]);
  ok(gp === `${il75}\tNel freezer da 75 giorni: Pasta, Riso. Da mangiare presto.`, "freezer: avviso unico dopo 75 giorni");
  ok(promemoria({}, [], 20, il75 - 40 * 86400000, false, 0, [{ nome: "Pasta", il: "2026-01-01" }]) === "" && promemoria({}, [], 20, il75 + 1, false, 0, [{ nome: "Pasta", il: "2026-01-01" }]) === "", "freezer: niente avvisi lontani o passati");

  // cucina con quello che ho
  ok(nomeBase("Spaghetti") === "Pasta" && nomeBase("Uova") === "Uova", "dispensa: nomi uguali");
  const gruppi = scelte(RICETTE).flatMap((x) => x[1]);
  ok(gruppi.includes("Pasta") && !gruppi.includes("Spaghetti") && !gruppi.includes("Sale") && new Set(gruppi).size === gruppi.length, "dispensa: scelte senza doppioni");
  ok(cosaCucino(RICETTE, [], []).length === 0, "dispensa: senza scelta niente");
  const tr = cosaCucino(RICETTE, ["Pasta", "Tonno sott'olio sgocciolato", "Mozzarella"], []);
  ok(tr[0].r.id === "pasta-tonno" && tr[0].manca.length === 0 && tr.every((x) => x.manca.length <= 3) && tr.every((x, i) => !i || x.manca.length >= tr[i - 1].manca.length), "dispensa: prima quelle complete");

  // comandi a voce
  const c = (s: string) => JSON.stringify(comando(s));
  const e = (x: unknown) => JSON.stringify(x);
  ok(["avanti", "Vai avanti", "prossimo passo"].every((s) => c(s) === e({ t: "avanti" })) && c("torna indietro") === e({ t: "indietro" }) && ["rileggi", "Ripeti", "leggi di nuovo"].every((s) => c(s) === e({ t: "rileggi" })), "voce: avanti, indietro, rileggi");
  ok(c("timer 5 minuti") === e({ t: "timer", min: 5 }) && c("metti un timer di dieci minuti") === e({ t: "timer", min: 10 }) && c("timer ventotto minuti") === e({ t: "timer", min: 28 }) && c("un minuto") === e({ t: "timer", min: 1 }), "voce: timer con i minuti");
  ok(c("timer mezz'ora") === e({ t: "timer", min: 30 }) && c("timer un quarto d'ora") === e({ t: "timer", min: 15 }) && c("timer 1 ora e mezza") === e({ t: "timer", min: 90 }) && c("metti un timer") === e({ t: "timer" }), "voce: ore e timer del passo");
  ok(c("ferma il timer") === e({ t: "ferma", tutti: false }) && c("stop") === e({ t: "ferma", tutti: false }) && c("ferma tutti i timer") === e({ t: "ferma", tutti: true }), "voce: ferma");
  ok(comando("domani dobbiamo andare avanti con quella cosa del lavoro") === null && comando("che buon profumo") === null && comando("") === null && comando("timer 900 minuti") === null, "voce: chiacchiere ignorate");

  ok(c("fatto") === e({ t: "avanti" }) && c("ecco fatto") === e({ t: "avanti" }) && c("poi") === e({ t: "avanti" }) && c("e poi") === e({ t: "avanti" }), "voce: fatto e poi");
  ok(comando("poi domani vediamo") === null && comando("hai fatto la spesa oggi") === null, "voce: fatto e poi nelle chiacchiere");
  ok(c("cosa serve") === e({ t: "serve" }) && c("che cosa mi serve adesso") === e({ t: "serve" }) && c("dimmi gli ingredienti") === e({ t: "ingredienti" }) && c("leggi gli ingredienti") === e({ t: "ingredienti" }), "voce: cosa serve e ingredienti");
  ok(c("quanto manca") === e({ t: "manca" }) && c("quanto tempo manca al timer") === e({ t: "manca" }), "voce: quanto manca");
  ok(nominato("Sale", "Dispensa", "Sala a fine cottura.") && nominato("Uova", "Banco frigo", "rompi l'uovo") && nominato("Carote", "Frutta e verdura", "Pela la carota.") && !nominato("Pane", "Dispensa", "aggiungi il pangrattato") && nominato("Finocchi", "Frutta e verdura", "Lava il finocchio.") && nominato("Petto di pollo", "Carne e pesce", "rosola la carne"), "cucina: ingredienti nel passo");
  const rp = RICETTE.find((r) => r.id === "riso")!, s0 = serveDopo(rp, 0)!;
  ok(s0.passo === 1 && s0.ing.some((x) => x.n === "Riso") && serveDopo(rp, 2)!.passo === 3 && serveDopo(rp, 2)!.ing.some((x) => x.n === "Petto di pollo") && serveDopo(rp, 99) === null, "cucina: cosa serve dopo");
  ok(RICETTE.every((r) => serveDopo(r, 0) !== null), "cucina: ogni ricetta ha ingredienti riconosciuti nei passi");
  const mai = RICETTE.flatMap((r) => r.ing.filter((x) => !r.passi.some((p) => nominato(x.n, x.r, p))).map((x) => r.id + ":" + x.n));
  if (mai.length) console.log("ingredienti mai riconosciuti nei passi (" + mai.length + "): " + mai.join(", "));
  ok(quantoManca([{ id: 1, nome: "riso", fine: 200_000 }], 0) === "Mancano 3 minuti e 20 secondi per riso." && quantoManca([{ id: 1, nome: "riso", fine: 0 }], 5) === "Il timer di riso è finito." && aVoce("Riso, 80 g") === "Riso, 80 grammi", "cucina: quanto manca");

  // scadenze in frigo
  let fr = aggiungi(aggiungi([], "  Mozzarella\tdi bufala ", "2026-12-26"), "Latte", "2026-12-25");
  ok(fr.length === 2 && fr[0].nome === "Mozzarella di bufala" && fr[0].k !== fr[1].k && inOrdine(fr)[0].nome === "Latte", "scadenze: nome ripulito e ordine");
  ok(aggiungi(fr, "  ", "2026-12-25") === fr && aggiungi(fr, "Uova", "") === fr && aggiungi(fr, "Uova", "2026-13-40") === fr, "scadenze: dati non validi scartati");
  ok(giorniA("2026-12-26", "2026-12-24") === 2 && urgenti(fr, "2026-12-24").length === 2 && urgenti(fr, "2026-12-20").length === 0, "scadenze: quelle vicine");
  ok(quando("2026-12-24", "2026-12-24") === "Scade oggi" && quando("2026-12-25", "2026-12-24") === "Scade domani" && quando("2026-12-23", "2026-12-24") === "Scaduto ieri" && quando("2026-12-30", "2026-12-24") === "Scade tra 6 giorni", "scadenze: testo");
  ok(corrispondenti(fr, ["Mozzarella", "Uova", "Pasta"]).join() === "Mozzarella", "scadenze: ingredienti corrispondenti");
  const ad = new Date("2026-12-24T10:00:00").getTime(), alle20 = new Date("2026-12-24T20:00:00").getTime();
  ok(promemoria({}, [], 20, ad, false, 0, [], fr) === `${alle20}\tDomani scade: Latte. Usalo stasera.\n${alle20 + 86400000}\tDomani scade: Mozzarella di bufala. Usalo stasera.`, "scadenze: avviso il giorno prima");
  let tanti: ReturnType<typeof aggiungi> = [];
  for (let k = 30; k >= 1; k--) tanti = aggiungi(tanti, "cosa" + k, piu("2026-12-24", k));
  const tl = promemoria({}, [], 20, ad, false, 0, [], tanti).split("\n");
  ok(tl.length === 14 && tl[0].includes("cosa1.") && tl.every((r, i) => !i || parseInt(r) > parseInt(tl[i - 1])), "scadenze: i 14 avvisi piu' vicini");
  ok(promemoria({}, [], 20, ad, false, 0, [], [{ nome: "x", il: "2026-12-24" }]) === "", "scadenze: niente avvisi passati");
}
