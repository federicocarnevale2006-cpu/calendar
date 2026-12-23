import { RICETTE, CONTORNI } from "../src/recipes";
import { analizza, piu } from "../src/shifts";
import { completa, cambia, perId, permesse, spesa, quantita } from "../src/plan";
import FOTO from "../src/foto.json";

export default function (ok: (c: unknown, n: string) => void) {
  // turni
  const g = analizza(["08:00-12:00", "12:30-16:30"]);
  ok(g.pranzoAlLavoro && !g.cenaAlLavoro && g.pausa === "Pausa 12:00–12:30", "pausa a pranzo");
  ok(!analizza(["09:00-13:00"]).pranzoAlLavoro, "turno corto: pranzo a casa");
  ok(!analizza(["08:00-12:00", "12:00-14:00"]).pranzoAlLavoro, "fasce attaccate: nessuna pausa");
  ok(analizza([]).tipo === "riposo" && analizza(undefined).tipo === "ignoto", "riposo e turno non arrivato");
  ok(analizza(["18:00-22:00"]).nota !== "" && analizza(["14:00-19:00", "19:30-22:00"]).cenaAlLavoro, "turni di sera");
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
  const citati: [RegExp, RegExp][] = [[/(?<!senza )\bolio\b|\bungi/i, /Olio|Burro/], [/\bsal[ai]\b|\bsale\b|salat[ao]/i, /^Sale/], [/\baceto\b/i, /Aceto/], [/\bfarina\b/i, /Farina/], [/\bburro\b/i, /Burro/], [/\bpepe\b/i, /Pepe/], [/\baglio\b/i, /Aglio/]];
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
  ok(permesse(["glutine", "latte", "uova", "pesce", "pollo", "manzo", "maiale", "legumi"]).length === 0 && Object.keys(completa({}, giorni, turno, ["glutine", "latte", "uova", "pesce", "pollo", "manzo", "maiale", "legumi"])["2026-12-28"]).length === 0, "tutto escluso: nessun errore");

  // spesa
  const s = spesa({ x: { pranzo: { id: "riso", w: true }, cena: { id: "riso", w: false } } }, ["x"], 2);
  ok(s.find((v) => v.n === "Riso")!.q === 320, "spesa sommata per porzioni");
  ok(spesa({ x: { pranzo: { id: "pizza", w: false } } }, ["x"], 1).every((v) => v.n !== "Acqua") && s.some((v) => v.n === "Carote" && v.q === 400), "spesa: contorno sì, acqua no");
  ok(quantita(1, "cucchiai") === "1 cucchiaio" && quantita(3, "cucchiai") === "3 cucchiai", "singolare e plurale");
  ok(quantita(320, "g") === "320 g" && quantita(0.25, "") === "0,5" && quantita(undefined, "") === "", "quantita' leggibili");
}
