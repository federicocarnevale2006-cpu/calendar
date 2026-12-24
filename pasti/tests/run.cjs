// Prove di Pasti: logica e app compilata aperta in un browser con un server finto. Se una non passa, l'APK non esce.
const http = require("http"), fs = require("fs"), path = require("path"), os = require("os");
const { chromium } = require("playwright");
const DIST = path.join(__dirname, "..", "dist"), SUPA = "https://ittsmkvywqnoqyugfckh.supabase.co";
let fallite = 0, fatte = 0;
const ok = (c, n) => { fatte++; if (!c) { fallite++; console.log("ERR " + n); } };

(async () => {
  const { build } = await import("rolldown");
  const out = path.join(os.tmpdir(), "pasti-logica.mjs");
  await build({ input: path.join(__dirname, "logica.ts"), output: { file: out, format: "esm" }, logLevel: "warn" });
  (await import("file://" + out)).default(ok);
  // il file di ogni foto c'e' davvero nell'app compilata
  const elenco = Object.keys(require("../src/foto.json"));
  ok(elenco.every((id) => fs.existsSync(path.join(DIST, "foto", id + ".jpg")) && fs.statSync(path.join(DIST, "foto", id + ".jpg")).size > 3000), "file delle foto presenti");

  const TIPI = { ".js": "text/javascript", ".css": "text/css", ".html": "text/html", ".jpg": "image/jpeg" };
  const srv = http.createServer((q, r) => {
    let p = path.join(DIST, decodeURIComponent(q.url.split("?")[0]));
    if (!p.startsWith(DIST + path.sep) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) p = path.join(DIST, "index.html");
    r.writeHead(200, { "Content-Type": TIPI[path.extname(p)] || "application/octet-stream" }); r.end(fs.readFileSync(p));
  }).listen(8795);
  const browser = await chromium.launch(), ctx = await browser.newContext({ viewport: { width: 390, height: 844 } });
  // le prove non devono dipendere dall'ora in cui girano (i promemoria delle 20:00 sarebbero «gia' passati» dopo le 20): sempre mezzogiorno
  { const d = new Date(); d.setHours(12, 0, 0, 0); await ctx.clock.setFixedTime(d); }
  const chiave = "tl_" + "a".repeat(48), richieste = [], fuori = [], errori = [];
  const giorno = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`; };
  let stato = 200;
  const chiavi = [], copie = [];                                                  // server finto della copia di sicurezza
  await ctx.route("**/*", (route) => {
    const u = route.request().url();
    if (u.startsWith("http://localhost:8795/")) return route.continue();
    if (u === SUPA + "/rest/v1/rpc/pasti_key_save") {
      const h = { "access-control-allow-origin": "*", "access-control-allow-headers": "*" };
      if (route.request().method() === "POST") chiavi.push(JSON.parse(route.request().postData()));
      return route.fulfill({ status: 204, headers: h });     // come il server vero: nessun contenuto
    }
    if (u === SUPA + "/rest/v1/rpc/pasti_load" || u === SUPA + "/rest/v1/rpc/pasti_save") {
      const b = route.request().method() === "POST" ? JSON.parse(route.request().postData()) : null, h = { "access-control-allow-origin": "*", "access-control-allow-headers": "*" };
      if (b && u.endsWith("save")) copie.unshift({ data: b.p_data, updated_at: new Date().toISOString(), key: b.p_key });
      return route.fulfill({ status: 200, headers: h, json: u.endsWith("load") ? copie.map(({ data, updated_at }) => ({ data, updated_at })) : new Date().toISOString() });
    }
    if (u !== SUPA + "/rest/v1/rpc/meal_shifts") { fuori.push(u); return route.abort(); }
    if (route.request().method() === "POST") richieste.push(JSON.parse(route.request().postData()));
    return route.fulfill({ status: stato, headers: { "access-control-allow-origin": "*", "access-control-allow-headers": "*" },
      json: stato === 200 ? [{ day: giorno(0), slots: ["08:00-12:00", "12:30-16:30"] }, { day: giorno(1), slots: ["08:00-12:00", "12:30-16:30"] }, { day: giorno(2), slots: [] }] : { message: "no" } });
  });
  // parte Android finta per l'aggiornamento
  await ctx.addInitScript(() => { window.chiamate = []; window.Aggiorna = { controlla: () => window.chiamate.push("controlla"), installa: () => window.chiamate.push("installa") };
    window.tel = { condiviso: [], avvisi: [], chiesto: 0, schermo: [], timer: [], annullati: [], letti: [], ascolto: [] };
    window.Telefono = { condividi: (t) => window.tel.condiviso.push(t), promemoria: (e) => window.tel.avvisi.push(e), notificheOk: () => false, chiediNotifiche: () => { window.tel.chiesto++; window.__notifiche(true); }, schermoAcceso: (s) => window.tel.schermo.push(s), timer: (id, fine, nome) => window.tel.timer.push([id, fine, nome]), annullaTimer: (id) => window.tel.annullati.push(id), leggi: (t) => window.tel.letti.push(t), taci: () => {}, ascolta: (s) => { window.tel.ascolto.push(s); if (s) window.__ascolto("ascolto"); } }; });
  const pg = await ctx.newPage();
  pg.on("pageerror", (e) => errori.push(String(e)));
  pg.on("console", (m) => { if (m.type() === "error" && !/status of 400/.test(m.text())) errori.push(m.text()); });
  const testo = () => pg.locator("main").innerText();
  await pg.goto("http://localhost:8795/");
  ok((await testo()).includes("Collega il Calendario") && richieste.length === 0, "senza codice non chiama il server");

  await pg.getByRole("button", { name: "Opzioni" }).click();
  await pg.getByPlaceholder("Incolla il codice").fill("sbagliato");
  await pg.getByRole("button", { name: "Collega", exact: true }).click();
  ok((await testo()).includes("non sembra completo") && richieste.length === 0, "codice incompleto rifiutato");
  await pg.getByPlaceholder("Incolla il codice").fill(chiave);
  await pg.getByRole("button", { name: "Collega", exact: true }).click();
  await pg.getByText("Collegato.", { exact: true }).waitFor();
  ok(richieste[0].p_key === chiave && Object.keys(richieste[0]).sort().join() === "p_from,p_key,p_to", "al server va solo codice e date");
  await pg.getByRole("button", { name: "Pesce" }).click();
  await pg.goBack();
  let t = await testo();
  ok(t.includes("8:00–12:00 · 12:30–16:30") && /pranzo al lavoro/i.test(t) && t.includes("Stasera prepara per domani"), "schermata Oggi col turno");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-oggi.png") });
  {
    const b = pg.locator("nav button").nth(1), r = await b.boundingBox();
    await pg.mouse.move(r.x + r.width / 2, r.y + r.height / 2); await pg.mouse.down();
    const st = await b.evaluate((e) => { const c = getComputedStyle(e); return [c.webkitTapHighlightColor, c.boxShadow, c.borderRadius].join("|"); });
    await pg.mouse.move(0, 400); await pg.mouse.up();
    ok(st.startsWith("rgba(0, 0, 0, 0)|") && st.includes("inset") && st.endsWith("999px"), "tocco: niente blu, bordo della forma del tasto");
  }
  const tema = () => pg.evaluate(() => [document.documentElement.dataset.tema, getComputedStyle(document.body).backgroundColor, document.fonts.check("700 16px Sora")]);
  ok((await tema()).join("|") === "chiaro|rgb(243, 248, 242)|true", "tema chiaro e scrittura Sora inclusa");
  await pg.emulateMedia({ colorScheme: "dark" });
  await pg.waitForFunction(() => document.documentElement.dataset.tema === "scuro");
  ok((await tema())[1] === "rgb(0, 0, 0)", "col telefono scuro diventa nera");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-oggi-nero.png") });
  await pg.getByRole("button", { name: "Opzioni" }).click();
  await pg.getByRole("button", { name: "Chiaro", exact: true }).click();
  ok((await tema())[0] === "chiaro", "la scelta in Opzioni vince sul telefono");
  await pg.getByRole("button", { name: "Come il telefono" }).click();
  await pg.emulateMedia({ colorScheme: "light" });
  await pg.goBack();

  const prima = await pg.locator(".piatto b").first().innerText();
  await pg.getByRole("button", { name: "Cambia piatto" }).first().click();
  ok((await pg.locator(".piatto b").first().innerText()) !== prima, "Cambia piatto");

  await pg.locator(".piatto").first().click();
  ok((await testo()).includes("Ingredienti"), "apre la ricetta");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-ricetta.png"), fullPage: true });
  await pg.getByRole("button", { name: "Più porzioni" }).click();
  ok((await testo()).includes("2 porzioni"), "porzioni");
  await pg.goBack();
  ok((await testo()).includes("Oggi"), "tasto indietro");

  await pg.locator("nav").getByText("Settimana").click();
  ok((await pg.locator("section").count()) === 7 && (await testo()).includes("Riposo"), "Settimana");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-settimana.png") });
  await pg.locator("nav").getByText("Ricette").click();
  ok((await testo()).includes("Non ho idee"), "Ricette");
  await pg.getByRole("button", { name: "Libero", exact: true }).click();
  await pg.getByPlaceholder("Cerca piatto o ingrediente").fill("lasagne");
  ok((await pg.locator(".riga").count()) === 1, "filtro e ricerca");
  await pg.getByRole("button", { name: /Non ho idee/ }).click();
  const a = await pg.locator(".piatto b").innerText();
  await pg.getByRole("button", { name: "Un'altra idea" }).click();
  ok((await pg.locator(".piatto b").innerText()) !== a, "un'altra idea");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-idea.png") });
  await pg.locator("nav").getByText("Spesa").click();
  await pg.locator(".voce input").first().click();
  await pg.reload();
  await pg.locator("nav").getByText("Spesa").click();
  ok((await testo()).includes("Nel carrello") && (await pg.locator(".voce input:checked").count()) === 1, "spunte salvate");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-spesa.png") });
  {
    const frigo = () => pg.evaluate(() => JSON.parse(localStorage.getItem("pasti-scadenze") || "[]"));
    const avanzo = () => pg.locator(".avanzo b").innerText();
    const [f0, tot] = (await avanzo()).match(/\d+/g).map(Number);
    ok(tot > f0 && (await pg.locator(".reparto svg").count()) > 1, "spesa: disegnini dei reparti e conteggio");
    const prima = await frigo();
    ok(prima.every((x) => x.s), "le spunte gia' messe hanno portato in frigo solo date stimate");
    const riga = pg.locator(".voce", { has: pg.locator("span", { hasText: /^(Uova|Mozzarella|Insalata|Carote|Finocchi|Yogurt bianco)/ }) }).filter({ has: pg.locator("input:not(:checked)") }).first();
    const nome = (await riga.locator("span").first().evaluate((e) => e.firstChild.textContent)).trim();
    await riga.locator("input").click();
    ok((await avanzo()).startsWith(f0 + 1 + " di ") && (await pg.locator("progress").getAttribute("value")) === String(f0 + 1), "la barra avanza spuntando");
    const nuova = (await frigo()).find((x) => x.nome === nome);
    ok(!!nuova && nuova.s === true && nuova.il > nuova.dal && (await frigo()).length === prima.length + 1, "spesa spuntata: la cosa fresca va in frigo con la data stimata");
    await pg.locator(".voce", { hasText: nome }).locator("input").click();
    ok((await frigo()).length === prima.length, "tolta la spunta, va via anche la scadenza");
  }

  // spesa: aggiunte, casa, condividi, giorni
  await pg.locator("nav").getByText("Spesa").click();
  await pg.getByPlaceholder("Aggiungi: latte, caffè…").fill("Caffè <b>x</b>");
  await pg.getByRole("button", { name: "Aggiungi", exact: true }).click();
  ok((await testo()).includes("Caffè <b>x</b>") && (await pg.locator("main .carta b").count()) === 0, "aggiunta a mano, come testo");
  ok((await pg.locator("main .carta:not(details) .voce").filter({ hasText: "Sale" }).count()) === 0, "il sale e' gia' in casa");
  const nome = (await pg.locator("main .voce label span").first().evaluate((e) => e.firstChild.textContent)).trim();
  await pg.getByRole("button", { name: "Ho già in casa: " + nome, exact: true }).click();
  ok((await pg.getByRole("button", { name: "Ho già in casa: " + nome, exact: true }).count()) === 0, "tolto perche' in casa");
  await pg.getByRole("button", { name: "Condividi la lista" }).click();
  const mandato = await pg.evaluate(() => window.tel.condiviso.at(-1));
  ok(mandato.startsWith("Spesa") && mandato.includes("Caffè") && !mandato.includes("- " + nome + ":") && !mandato.includes("tl_"), "condivide solo la lista");
  await pg.getByRole("button", { name: "Oggi", exact: true }).first().click();
  ok((await testo()).includes("Per i pasti di oggi"), "spesa solo per oggi");
  await pg.getByRole("button", { name: "7 giorni" }).click();
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-spesa2.png"), fullPage: true });
  // preferiti
  await pg.locator("nav").getByText("Ricette").click();
  await pg.getByText("Pasta e fagioli").first().click();
  await pg.getByRole("button", { name: /Buono/ }).click();
  await pg.getByRole("button", { name: "5 minuti in più" }).click();
  await pg.locator("textarea").fill("più sale <i>x</i>");
  ok((await testo()).includes("La tua nota: più sale <i>x</i>") && (await pg.locator("main i").count()) === 0 && (await testo()).includes("40 minuti"), "voto: tempo e nota come testo");
  await pg.getByRole("button", { name: /Mai più/ }).click();
  ok((await testo()).includes("Non te lo propongo più") && (await pg.getByRole("button", { name: /Buono/ }).getAttribute("aria-pressed")) === "false", "mai piu' toglie buono");
  await pg.getByRole("button", { name: /Mai più/ }).click();
  await pg.getByRole("button", { name: /Buono/ }).click();
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-voto.png"), fullPage: true });
  await pg.goBack();
  await pg.getByRole("button", { name: "Preferiti", exact: true }).click();
  ok((await pg.locator("main .riga").count()) === 1, "filtro preferiti");
  // cucino una volta a settimana
  await pg.locator("nav").getByText("Settimana").click();
  await pg.getByRole("button", { name: /Cucino una volta/ }).click();
  await pg.getByRole("button", { name: /Prepara la settimana/ }).click();
  ok((await testo()).includes("Spesa per tutta la settimana") && /Cucina \d+ porzion/.test(await testo()) && /(Frigo|Freezer):/.test(await testo()), "piano di cucina");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-cucino.png"), fullPage: true });
  const primoPiatto = await pg.locator("main .piatto b").first().innerText();
  await pg.getByRole("button", { name: "Cambia i piatti" }).click();
  ok((await pg.locator("main .piatto b").first().innerText()) !== primoPiatto, "cambia i piatti");
  await pg.getByRole("button", { name: "Condividi la lista" }).click();
  ok((await pg.evaluate(() => window.tel.condiviso.at(-1))).startsWith("Spesa"), "lista per cucinare condivisa");
  await pg.getByRole("button", { name: "3 giorni prima" }).click();
  ok((await testo()).includes("momento dell'avviso è già passato") || (await testo()).includes("Ti avviso"), "avviso spesa impostato");
  await pg.getByRole("button", { name: "No", exact: true }).click();
  await pg.locator("main .voce input").first().click();
  ok((await pg.locator("main .voce input:checked").count()) === 1, "spunta nella spesa della settimana");
  await pg.locator("main .piatto").first().click();
  ok((await testo()).includes("Come si fa"), "dalla cucina alla ricetta");
  // modalita' cucina: passo dopo passo, schermo acceso, timer
  await pg.getByRole("button", { name: /Cucina ora/ }).click();
  await pg.waitForFunction(() => window.tel.schermo.length > 0, null, { timeout: 5000 }).catch(() => {});
  ok((await testo()).includes("Prepara gli ingredienti") && (await pg.locator("nav").count()) === 0 && (await pg.evaluate(() => window.tel.schermo.at(-1))) === true, "cucina: ingredienti e schermo acceso");
  await pg.getByRole("button", { name: "Comincia" }).click();
  ok(/passo 1 di \d+/i.test(await testo()), "cucina: primo passo");
  await pg.getByRole("button", { name: /Timer a mano/ }).click();
  ok((await pg.locator(".timer").innerText()).includes("10:00"), "timer avviato");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-passo.png") });
  ok(await pg.evaluate(() => window.tel.timer.length === 1 && window.tel.timer[0][0] > 0 && window.tel.timer[0][1] - Date.now() === 600000 && window.tel.timer[0][2].includes("passo 1")), "timer passato al telefono");
  await pg.getByRole("button", { name: "🔊 Leggi" }).click();
  ok(await pg.evaluate(() => window.tel.letti.length === 1 && window.tel.letti[0].length > 10), "legge il passo");
  await pg.getByRole("button", { name: "Leggi da solo" }).click();
  await pg.getByRole("button", { name: "Avanti" }).click();
  ok(/passo 2 di/i.test(await testo()) && (await pg.locator(".timer").filter({ hasText: "10:00" }).count()) === 1, "il timer resta cambiando passo");
  await pg.waitForFunction(() => window.tel.letti.length >= 3, null, { timeout: 5000 }).catch(() => {});
  ok(await pg.evaluate(() => window.tel.letti.length === 3 && window.tel.letti[2] !== window.tel.letti[1]), "legge da solo il passo nuovo");
  // comandi a voce (con «Leggi da solo» acceso)
  await pg.waitForFunction(() => window.tel.ascolto.at(-1) === true, null, { timeout: 5000 }).catch(() => {});
  ok((await testo()).includes("Ti ascolto"), "con «Leggi da solo» ascolta");
  const di = async (frase) => { await pg.evaluate((f) => window.__sentito(f), frase); await pg.waitForTimeout(150); };
  await di("indietro");
  ok(/passo 1 di/i.test(await testo()), "voce: indietro");
  await di("bla bla\navanti");
  ok(/passo 2 di/i.test(await testo()), "voce: avanti (anche dalla seconda ipotesi)");
  const n = await pg.evaluate(() => window.tel.letti.length);
  await di("rileggi");
  ok(await pg.evaluate((n) => window.tel.letti.length === n + 1, n), "voce: rileggi");
  await di("timer tre minuti");
  ok((await pg.locator(".timer").filter({ hasText: "3:00" }).count()) === 1 && (await pg.evaluate(() => window.tel.timer.at(-1)[1] - Date.now() === 180000 && window.tel.letti.at(-1).includes("3 minuti"))), "voce: timer");
  await di("ferma il timer");
  ok((await pg.locator(".timer").count()) === 1 && (await pg.evaluate(() => window.tel.annullati.at(-1) === window.tel.timer.at(-1)[0])), "voce: ferma l'ultimo timer");
  await di("cosa serve");
  ok(await pg.evaluate(() => /Al passo \d+ ti servono|non servono altri/.test(window.tel.letti.at(-1))), "voce: cosa serve");
  await di("dimmi gli ingredienti");
  ok(await pg.evaluate(() => window.tel.letti.at(-1).startsWith("Ingredienti per") && window.tel.letti.at(-1).includes("grammi")) && (await testo()).includes("Ingredienti per"), "voce: tutti gli ingredienti");
  await di("quanto manca");
  ok(await pg.evaluate(() => /Mancano 10 minuti per /.test(window.tel.letti.at(-1))), "voce: quanto manca");
  await di("fatto");
  ok(/passo 3 di/i.test(await testo()) && !(await testo()).includes("Ingredienti per"), "voce: fatto va avanti e la risposta sparisce");
  await di("indietro");
  await pg.getByRole("button", { name: "Leggi da solo" }).click();
  await pg.waitForFunction(() => window.tel.ascolto.at(-1) === false, null, { timeout: 5000 }).catch(() => {});
  ok((await pg.evaluate(() => window.tel.ascolto.at(-1) === false && !window.__sentito)) && !(await testo()).includes("Ti ascolto"), "spento «Leggi da solo» non ascolta piu'");
  await pg.evaluate(() => window.__voce(false));
  ok((await testo()).includes("voce italiana"), "senza voce offline: lo dice");
  await pg.evaluate(() => window.__voce(true));
  await pg.getByRole("button", { name: "Esci dalla cucina" }).click();
  await pg.getByRole("button", { name: /Cucina ora/ }).waitFor();
  await pg.waitForFunction(() => window.tel.schermo.at(-1) === false, null, { timeout: 5000 }).catch(() => {});
  ok((await pg.evaluate(() => window.tel.schermo.at(-1))) === false && (await pg.locator(".timer").count()) === 1, "uscendo lo schermo torna normale, il timer resta");
  await pg.getByRole("button", { name: /Cucina ora/ }).click();
  ok(/passo 2 di/i.test(await testo()), "si riparte dal passo lasciato");
  const mezzogiorno = new Date(); mezzogiorno.setHours(12, 0, 0, 0);
  await ctx.clock.setFixedTime(new Date(mezzogiorno.getTime() + 11 * 60000));
  await pg.getByText("Tempo!").waitFor({ timeout: 5000 }).catch(() => {});
  ok((await pg.locator(".timer.finito").count()) === 1, "timer scaduto: avvisa");
  await pg.getByRole("button", { name: "Ferma" }).click();
  ok((await pg.locator(".timer").count()) === 0 && (await pg.evaluate(() => window.tel.annullati.at(-1) === window.tel.timer[0][0])), "timer fermato anche nel telefono");
  await ctx.clock.setFixedTime(mezzogiorno);
  for (let k = 0; k < 30 && !(await pg.getByRole("button", { name: "Chiudi" }).count()); k++) await pg.locator(".avanti .si").click();
  ok((await testo()).includes("Buon appetito"), "cucina: fino in fondo");
  await pg.getByRole("button", { name: "Chiudi" }).click();
  await pg.getByRole("button", { name: /Cucina ora/ }).waitFor();
  await pg.goBack();
  await pg.goBack();
  // freezer e «cucina con quello che ho»
  await pg.locator("nav").getByText("Ricette").click();
  await pg.getByRole("button", { name: /Cucina con quello che ho/ }).click();
  await pg.locator("summary", { hasText: "Banco frigo" }).click();
  await pg.getByRole("button", { name: "Uova", exact: true }).click();
  ok(/\d+ ricette/.test(await testo()) && (await pg.locator("main .riga").count()) > 0, "ricette da quello che ho");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-dispensa.png") });
  await pg.getByRole("button", { name: "Azzera la scelta" }).click();
  ok((await pg.locator("main .riga").count()) === 0, "scelta azzerata");
  await pg.goBack();
  await pg.getByRole("button", { name: "Tutte", exact: true }).click();
  await pg.getByPlaceholder("Cerca piatto o ingrediente").fill("ragù di lenticchie");
  await pg.locator("main .riga").first().click();
  await pg.getByRole("button", { name: /Metti nel freezer/ }).click();
  await pg.getByRole("button", { name: /Vedi il freezer/ }).click();
  ok((await testo()).includes("congelato oggi") && (await pg.locator(".ghiaccio").count()) === 1, "nel freezer");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-freezer.png") });
  await pg.getByRole("button", { name: "Togli tutto" }).click();
  ok((await testo()).includes("Ancora niente"), "tolto dal freezer");
  await pg.locator("nav").getByText("Settimana").click();
  ok((await testo()).includes("Nel freezer"), "freezer dalla Settimana");
  // scadenze in frigo
  await pg.locator("nav").getByText("Oggi").click();
  await pg.getByRole("button", { name: /Scadenze in frigo/ }).click();
  // via quelle arrivate dalla spesa di prova
  while (await pg.getByRole("button", { name: /^Finito:/ }).count()) await pg.getByRole("button", { name: /^Finito:/ }).first().click();
  await pg.getByLabel("Cosa", { exact: true }).fill("Mozzarella");
  await pg.getByRole("button", { name: "Domani", exact: true }).click();
  await pg.getByRole("button", { name: "Aggiungi" }).click();
  ok((await testo()).includes("Scade domani") && (await pg.locator(".scadenza.urgente").count()) === 1, "aggiunta la scadenza");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-scadenze.png") });
  await pg.getByRole("button", { name: /Cosa cucino con quello che scade/ }).click();
  ok((await testo()).includes("Cucina con quello che ho") && (await pg.locator("main .riga").count()) > 0, "ricette con quello che scade");
  await pg.goBack();
  await pg.goBack();
  await pg.locator(".idea.scadono").waitFor({ timeout: 5000 }).catch(() => {});
  ok((await pg.locator(".idea.scadono").innerText()).replace(/\s+/g, " ").includes("Scade domani Mozzarella"), "in Oggi si vede cosa scade");
  await pg.locator(".idea.scadono").click();
  await pg.getByRole("button", { name: "Finito: Mozzarella" }).click();
  ok((await testo()).includes("Ancora niente"), "scadenza tolta");
  await pg.goBack();
  // promemoria: spenti di base, poi accesi
  ok(await pg.evaluate(() => window.tel.avvisi.some((e) => e.includes("Domani scade: Mozzarella"))), "scadenza: avviso programmato");
  ok((await pg.evaluate(() => window.tel.avvisi.at(-1) === "" && window.tel.avvisi.every((e) => !e.includes("Domani mangi al lavoro")))), "promemoria spenti di base");
  await pg.locator("nav").getByText("Oggi").click();
  await pg.getByRole("button", { name: "Opzioni" }).click();
  await pg.getByRole("button", { name: "Attiva i promemoria" }).click();
  ok(await pg.evaluate(() => window.tel.chiesto >= 1 && window.tel.avvisi.at(-1).includes("Domani mangi al lavoro")), "promemoria accesi e programmati");
  await pg.getByRole("button", { name: "Spegni i promemoria" }).click();
  ok(await pg.evaluate(() => window.tel.avvisi.at(-1) === ""), "promemoria spenti: sveglie tolte");
  await pg.goBack();

  stato = 400;
  await pg.locator("nav").getByText("Oggi").click();
  await pg.reload();
  await pg.getByText("Il codice non è più valido").waitFor();
  ok((await testo()).includes("12:30–16:30"), "codice revocato: avvisa e tiene gli ultimi turni");
  await pg.getByRole("button", { name: "Opzioni" }).click();
  // copia di sicurezza: esce solo cifrata, si recupera con la password
  const password = "prova-lunga-123";
  await pg.getByPlaceholder("Scegli una password").fill("corta"); await pg.getByRole("button", { name: "Attiva la copia" }).click();
  ok((await testo()).includes("Almeno 8") && copie.length === 0, "copia: password corta rifiutata");
  await pg.getByPlaceholder("Scegli una password").fill(password); await pg.getByPlaceholder("Ripetila").fill(password + "x"); await pg.getByRole("button", { name: "Attiva la copia" }).click();
  ok((await testo()).includes("sono diverse") && copie.length === 0, "copia: password diverse rifiutate");
  await pg.getByPlaceholder("Ripetila").fill(password); await pg.getByRole("button", { name: "Attiva la copia" }).click();
  await pg.getByText("si salva da sola").waitFor();
  // la scritta compare appena attivata: l'invio finisce un attimo dopo
  for (let i = 0; i < 100 && !copie.length; i++) await pg.waitForTimeout(100);
  ok(copie.length === 1 && copie[0].key === chiave && Object.keys(JSON.parse(copie[0].data)).sort().join() === "c,iv,s,v", "copia: mandata una volta, cifrata");
  ok(!/pesce|piano|esclusi|pasti/i.test(copie[0].data) && !copie[0].data.includes(password), "copia: niente in chiaro");
  ok(!(await pg.evaluate((p) => Object.values(localStorage).join().includes(p), password)), "copia: password non salvata");
  await pg.locator(".porzioni button").last().click();
  await pg.waitForTimeout(5500);
  ok(copie.length === 2, "copia: si rifa' da sola dopo una modifica");
  // «telefono nuovo»: stessi codice, dati vuoti
  await pg.getByRole("button", { name: "Spegni" }).click();
  await pg.evaluate(() => { for (const n of ["piano", "esclusi", "persone"]) localStorage.removeItem("pasti-" + n); });
  await pg.reload(); await pg.getByRole("button", { name: "Opzioni" }).click();
  await pg.getByPlaceholder("Password della copia").fill("sbagliata-123"); await pg.getByRole("button", { name: "Recupera", exact: true }).click();
  await pg.getByText("Password sbagliata").waitFor({ timeout: 15000 });
  ok((await pg.evaluate(() => localStorage.getItem("pasti-esclusi"))) === null, "copia: password sbagliata non tocca niente");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-copia.png"), fullPage: true });
  await pg.getByPlaceholder("Password della copia").fill(password); await pg.getByRole("button", { name: "Recupera", exact: true }).click();
  await pg.getByText("Dati recuperati.").waitFor();
  ok(await pg.evaluate(() => JSON.parse(localStorage.getItem("pasti-persone")) === 2 && JSON.parse(localStorage.getItem("pasti-esclusi")).length === 1), "copia: dati recuperati");
  // password dimenticata: codice di recupero preso dal Calendario
  ok(chiavi.length >= 1 && chiavi[0].p_key === chiave && chiavi[0].p_s === JSON.parse(copie.at(-1).data).s && !JSON.stringify(chiavi).includes(password), "recupero: la chiave va nell'account, la password no");
  await pg.getByRole("button", { name: "Spegni" }).click();
  await pg.evaluate(() => { for (const n of ["esclusi", "persone"]) localStorage.removeItem("pasti-" + n); });
  await pg.reload(); await pg.getByRole("button", { name: "Opzioni" }).click();
  await pg.getByRole("button", { name: "Ho dimenticato la password" }).click();
  await pg.getByPlaceholder("Codice di recupero").fill("B".repeat(43) + "="); await pg.getByRole("button", { name: "Recupera col codice" }).click();
  await pg.getByText("Codice sbagliato").waitFor();
  await pg.getByPlaceholder("Codice di recupero").fill(" " + chiavi[0].p_k + " "); await pg.getByRole("button", { name: "Recupera col codice" }).click();
  await pg.getByText("Ora scegli una password nuova").waitFor();
  ok(await pg.evaluate(() => JSON.parse(localStorage.getItem("pasti-persone")) === 2 && JSON.parse(localStorage.getItem("pasti-copia")) === null), "recupero col codice: dati tornati, copia da riattivare");
  await pg.getByPlaceholder("Scegli una password").fill("nuova-password-1"); await pg.getByPlaceholder("Ripetila").fill("nuova-password-1"); await pg.getByRole("button", { name: "Attiva la copia" }).click();
  await pg.getByText("si salva da sola").waitFor();
  ok(chiavi.at(-1).p_k !== chiavi[0].p_k, "recupero: password nuova, chiave nuova");
  await pg.getByRole("button", { name: "Spegni" }).click();
  await pg.getByRole("button", { name: "Scollega" }).click();
  ok(await pg.evaluate(() => JSON.parse(localStorage.getItem("pasti-chiave")) === "" && localStorage.getItem("pasti-turni") === "{}"), "scollega cancella codice e turni");
  await pg.getByText("Crediti foto").click();
  ok((await testo()).includes("CC BY-SA"), "crediti");
  const rotte = await pg.evaluate(async () => { const l = [...document.images]; l.forEach((i) => (i.loading = "eager")); await Promise.all(l.map((i) => i.decode().catch(() => {}))); return l.filter((i) => !i.naturalWidth).length; });
  ok(rotte === 0, "foto presenti");

  await pg.reload();
  await pg.waitForFunction(() => window.chiamate.length > 0, null, { timeout: 5000 }).catch(() => {});
  ok((await pg.evaluate(() => window.chiamate.join())) === "controlla", "all'avvio controlla gli aggiornamenti");
  {
    const quanti = () => pg.evaluate(() => window.chiamate.filter((x) => x === "controlla").length);
    const prima = await quanti();
    await pg.evaluate(() => { const vero = Date.now.bind(Date); Date.now = () => vero() + 6 * 60000; });
    await pg.locator("nav").getByText("Ricette").click();
    ok((await quanti()) === prima + 1, "cambiando sezione si ricontrolla l'aggiornamento");
    await pg.evaluate(() => window.__aggiorna("nuova", 9));
    ok((await pg.getByRole("button", { name: "Scarica aggiornamento" }).count()) === 1, "la finestra compare anche fuori da Oggi");
    await pg.evaluate(() => window.__aggiorna("aggiornata", 3));
    await pg.locator("nav").getByText("Oggi").click();
    await pg.getByRole("button", { name: "Opzioni" }).click();
  }
  await pg.evaluate(() => window.__aggiorna("aggiornata", 3));
  ok((await pg.getByRole("dialog").count()) === 0, "gia' aggiornata: nessun avviso");
  await pg.evaluate(() => window.__aggiorna("nuova", 9));
  ok((await pg.getByRole("dialog").innerText()).includes("1.0.9"), "avvisa della versione nuova");
  await pg.getByRole("button", { name: "Scarica aggiornamento" }).click();
  ok((await pg.evaluate(() => window.chiamate.at(-1))) === "installa", "scarica su richiesta");
  await pg.evaluate(() => window.__aggiorna("rifiutato", 0));
  await pg.getByText("NON installato").waitFor({ timeout: 5000 }).catch(() => {});
  ok((await pg.getByRole("dialog").innerText()).includes("NON installato"), "file non valido: avvisa");
  await pg.getByRole("button", { name: "Più tardi" }).click();
  await pg.getByRole("dialog").waitFor({ state: "detached", timeout: 5000 }).catch(() => {});
  ok((await pg.getByRole("dialog").count()) === 0, "si puo' rimandare");

  ok(fuori.length === 0, "nessuna connessione verso altri siti: " + fuori.join(" "));
  ok(errori.length === 0, "nessun errore nel browser: " + errori.join(" | "));
  await browser.close(); srv.close();
  console.log(fallite ? `\n${fallite} PROVE NON PASSATE su ${fatte}` : `\nTUTTE LE PROVE OK (${fatte})`);
  process.exit(fallite ? 1 : 0);
})().catch((e) => { console.log("ERR prove fermate: " + (e.stack || e)); process.exit(1); });
