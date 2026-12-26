// Prove delle Note nel browser: app compilata (note/dist) con un telefono finto. Nessun dato vero, nessuna rete.
const { chromium } = require("playwright");
const http = require("http"), fs = require("fs"), path = require("path");
const DIST = path.join(__dirname, "..", "dist");
const TIPI = { ".js": "text/javascript", ".css": "text/css", ".html": "text/html" };
let ok = 0, ko = 0;
const check = (nome, v, extra) => { if (v) ok++; else { ko++; console.log("KO", nome, extra ?? ""); } };

const finto = () => {
  const log = (window.__log = []);
  const n = (k, v) => log.push([k, ...v]);
  window.Telefono = {
    leggi: () => localStorage.getItem("archivio") || "", scrivi: (s) => { n("scrivi", []); localStorage.setItem("archivio", s); return true; },
    scegliFoto: () => setTimeout(() => window.__foto("abcdef123456"), 20), scattaFoto: () => n("scatta", []), togliFoto: (i) => n("togliFoto", [i]),
    fotoB64: () => "aGVsbG8=", mettiFoto: (i) => { n("mettiFoto", [i]); return true; },
    salvaCopia: (nome, b) => { window.__ultima = b; n("salvaCopia", [nome]); window.__salvato(true); }, scegliCopia: () => window.__copia(window.__ultima),
    calendario: (t, g, o) => { n("calendario", [t, g, o]); return !localStorage.getItem("senzaCalendario"); }, condividi: (t) => n("condividi", [t]), apri: (u) => n("apri", [u]),
    detta: (si) => { n("detta", [si]); if (si) setTimeout(() => window.__voceStato && window.__voceStato("ascolto"), 20); },
    promemoria: (j) => n("promemoria", [j]), daAprire: () => "", notificheOk: () => true, chiediNotifiche: () => {}, tema: () => {},
  };
};

(async () => {
  await (await import("./logica-carica.mjs")).default(check);
  const srv = http.createServer((q, r) => {
    let p = path.join(DIST, q.url.split("?")[0]);
    if (q.url.startsWith("/foto/")) { r.writeHead(200, { "Content-Type": "image/svg+xml" }); return r.end('<svg xmlns="http://www.w3.org/2000/svg" width="300" height="160"><rect width="300" height="160" fill="#888"/></svg>'); }
    if (!p.startsWith(DIST) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) p = path.join(DIST, "index.html");
    r.writeHead(200, { "Content-Type": TIPI[path.extname(p)] || "text/html" }); r.end(fs.readFileSync(p));
  }).listen(8795);
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 390, height: 800 }, colorScheme: "dark" });
  await ctx.addInitScript(finto);
  const page = await ctx.newPage();
  const errori = [];
  page.on("pageerror", (e) => errori.push(e.message));
  page.on("console", (m) => { if (m.type() === "error") errori.push(m.text()); });
  await page.clock.install({ time: new Date("2026-12-26T11:00:00") });
  await page.goto("http://localhost:8795/");
  const b = (nome) => page.getByRole("button", { name: nome, exact: true });
  const log = (k) => page.evaluate((k) => window.__log.filter((x) => x[0] === k).map((x) => x.slice(1)), k);
  const archivio = () => page.evaluate(() => JSON.parse(localStorage.getItem("archivio") || "[]"));
  const attendi = () => page.clock.runFor(700);
  const indietro = async () => { await b("Indietro").click(); await attendi(); };

  check("all'inizio nessuna nota", await page.getByText("Tocca + per la prima nota").isVisible());
  // una nota con una data
  await b("Nuova nota").click();
  await page.getByLabel("Titolo").fill("Dentista");
  check("senza giorno non chiede niente", !(await page.getByText("Aggiungo al calendario?").count()));
  await page.getByLabel("Testo della nota").fill("sabato alle 10");
  check("con un giorno propone il calendario", await page.getByText("sabato 2 gennaio · 10:00").isVisible());
  check("non aggiunge da sola", (await log("calendario")).length === 0);
  await b("Aggiungi").click();
  check("aggiunge solo al tocco, con titolo, giorno e ora", JSON.stringify(await log("calendario")) === JSON.stringify([["Dentista", "2027-01-02", "10:00"]]), await log("calendario"));
  check("dopo non lo richiede", !(await page.getByText("Aggiungo al calendario?").count()));
  await indietro();
  check("la nota e' nell'elenco e salvata", await page.getByText("Dentista").isVisible() && (await archivio()).length === 1);
  // nota vuota: sparisce
  await b("Nuova nota").click(); await indietro();
  check("una nota vuota non resta", (await archivio()).length === 1);
  // lista, colore, etichetta, fissata
  await b("Lista").click();
  await page.getByLabel("Titolo").fill("Spesa");
  await b("Aggiungi voce").click(); await page.clock.runFor(100);
  await page.getByLabel("Voce", { exact: true }).first().fill("Latte");
  await page.getByLabel("Voce", { exact: true }).first().press("Enter"); await page.clock.runFor(100);
  await page.keyboard.type("Pane");
  await page.getByLabel("Fatto: Latte").check();
  await b("Colore").click(); await b("Sabbia").click(); await b("Chiudi").click();
  await b("Etichette").click(); await page.getByLabel("Nuova etichetta").fill("Casa"); await b("Crea").click(); await b("Chiudi").click();
  await b("Fissa in alto").click();
  await b("Condividi").click();
  check("condivide come testo", /Spesa\n☑ Latte\n☐ Pane/.test((await log("condividi"))[0]?.[0]), await log("condividi"));
  await indietro();
  let spesa = (await archivio()).find((n) => n.titolo === "Spesa");
  check("lista salvata con colore, etichetta, fissata", spesa.voci.length === 2 && spesa.voci[0].fatto && spesa.colore === 2 && spesa.etichette[0] === "Casa" && spesa.fissata, spesa);
  check("sezione Fissate e Altre", await page.getByRole("heading", { name: "Fissate" }).isVisible() && await page.getByRole("heading", { name: "Altre" }).isVisible());
  await page.screenshot({ path: "/tmp/note-casa.png" });
  // ricerca
  await page.getByLabel("Cerca nelle note").fill("pane");
  check("la ricerca trova nelle liste", await page.locator(".carta").count() === 1);
  await page.getByLabel("Cerca nelle note").fill("");
  // voce
  await b("Voce").click(); await page.clock.runFor(100);
  check("il microfono parte", (await log("detta")).some((x) => x[0] === true) && await page.getByText("Ti ascolto: parla pure").isVisible());
  await page.evaluate(() => window.__voce("chiamare Luca domani alle 18"));
  check("quello che dico diventa testo", await page.getByLabel("Testo della nota").inputValue() === "Chiamare Luca domani alle 18");
  await attendi();
  check("la domanda compare anche mentre detto", await page.getByText("Ti ascolto").isVisible() && await page.getByText("Aggiungo al calendario?").isVisible());
  await page.getByLabel("Testo della nota").fill("Chiamare Luca domani alle 18\ne il 29 ho il dentista"); await attendi();
  check("continuando a scrivere la domanda resta", await page.getByText("Aggiungo al calendario?").isVisible());
  await page.getByLabel("Testo della nota").fill("Il 29 ho il dentista" + "\nriga".repeat(60)); await attendi();
  check("nota lunga: la domanda resta a schermo", await page.getByText("Aggiungo al calendario?").isVisible() && await page.evaluate(() => { const r = document.querySelector(".proposta").getBoundingClientRect(); return r.top >= 0 && r.bottom <= innerHeight; }));
  await page.getByLabel("Testo della nota").fill("Chiamare Luca domani alle 18"); await attendi();
  await b("Fine").click();
  check("il microfono si chiude", (await log("detta")).at(-1)[0] === false);
  check("data anche nella nota vocale", await page.getByText("domenica 27 dicembre · 18:00").isVisible());
  await page.screenshot({ path: "/tmp/note-nota.png" });
  await b("No").click();
  check("dopo «No» non insiste", !(await page.getByText("Aggiungo al calendario?").count()));
  // promemoria
  await b("Promemoria").click();
  await page.getByLabel("Giorno del promemoria").fill("2026-12-27"); await page.getByLabel("Ora del promemoria").fill("09:00");
  await b("Avvisami").click(); await attendi();
  const p = JSON.parse((await log("promemoria")).at(-1)[0]);
  check("promemoria passato al telefono", p.length === 1 && p[0].quando === new Date("2026-12-27T09:00:00").getTime(), p);
  // foto
  await b("Foto").click(); await b("Scegli dalla galleria").click(); await page.clock.runFor(100);
  const foto = await page.getByAltText("Foto della nota").waitFor({ timeout: 5000 }).then(() => true, () => false);
  check("foto nella nota", foto);
  // tasto indietro di Android
  await b("Colore").click();
  check("indietro chiude prima il foglio", await page.evaluate(() => window.__indietro()));
  await page.clock.runFor(200);
  check("foglio chiuso, nota ancora aperta", !(await page.getByRole("dialog").count()) && await page.getByLabel("Titolo").isVisible());
  await page.evaluate(() => window.__indietro()); await attendi();
  check("indietro torna all'elenco, poi lascia uscire", await b("Nuova nota").isVisible() && !(await page.evaluate(() => window.__indietro())));
  // archivio e cestino
  await page.locator(".carta", { hasText: "Dentista" }).click(); await b("Archivia").click(); await attendi();
  check("archiviata: fuori dall'elenco", !(await page.locator(".carta", { hasText: "Dentista" }).count()));
  await b("Menu").click(); await page.locator(".menu button", { hasText: "Archivio" }).click();
  check("e si trova in Archivio", await page.locator(".carta", { hasText: "Dentista" }).count() === 1);
  await page.locator(".carta").click(); await b("Sposta nel cestino").click(); await attendi();
  await b("Menu").click(); await page.locator(".menu button", { hasText: "Cestino" }).click();
  await page.locator(".carta", { hasText: "Dentista" }).click();
  await b("Elimina per sempre").click(); await b("Elimina").click(); await attendi();
  check("eliminata per sempre solo dal cestino, con conferma", !(await archivio()).some((n) => n.titolo === "Dentista"));
  await b("Menu").click(); await page.locator(".menu button", { hasText: "Casa" }).click();
  check("etichetta nel menu", await page.locator(".carta").count() === 1);
  await b("Menu").click(); await page.locator(".menu button", { hasText: "Note" }).first().click();
  // copia e ripristino
  await b("Impostazioni").click();
  await page.getByLabel("Password della copia").fill("password-prova"); await page.getByLabel("Ripeti la password").fill("password-prova");
  await b("Salva copia").click();
  await page.getByText("Copia salvata in Download").waitFor({ timeout: 20000 });
  const prima = (await archivio()).length;
  await page.evaluate(() => localStorage.setItem("archivio", "[]"));
  await page.reload(); await page.evaluate((c) => (window.__ultima = c), await page.evaluate(() => "")).catch(() => {});
  // dopo la ricarica il file finto e' perso: si rifa' la copia e poi il ripristino nella stessa pagina
  await page.evaluate((s) => localStorage.setItem("archivio", s), JSON.stringify([{ id: "aaaaaaaaaaaa", titolo: "Vecchia", testo: "", voci: null, colore: -1, foto: ["abcdef123456"], etichette: [], fissata: false, archiviata: false, cestino: false, modificata: 1, promemoria: null, nelCalendario: "", ignorata: "" }]));
  await page.reload();
  await b("Impostazioni").click();
  await page.getByLabel("Password della copia").fill("password-prova"); await page.getByLabel("Ripeti la password").fill("password-prova");
  await b("Salva copia").click(); await page.getByText("Copia salvata in Download").waitFor({ timeout: 20000 });
  await page.evaluate(() => { window.__log.length = 0; });
  await b("Ripristina da un file…").click();
  await page.getByLabel("Password del file").fill("sbagliata-123"); await b("Ripristina").click();
  await page.getByText("Password sbagliata o file non valido").waitFor({ timeout: 20000 });
  check("password sbagliata: non ripristina", (await log("mettiFoto")).length === 0);
  await page.getByLabel("Password del file").fill("password-prova"); await b("Ripristina").click();
  await page.getByText("Le note della copia ci sono già").waitFor({ timeout: 20000 });
  check("password giusta: ripristina le foto", (await log("mettiFoto")).length === 1 && prima >= 1);
  // tema chiaro
  await b("Chiaro").click(); await attendi();
  check("tema chiaro", await page.evaluate(() => document.documentElement.dataset.tema === "chiaro"));
  await b("Scuro").click();
  check("campi senza contorno blu", await page.evaluate(() => { const i = document.querySelector("input, textarea"); if (!i) return false; i.focus(); return getComputedStyle(i).outlineStyle === "none"; }));
  // link: riquadro con il tasto, nella nota e nella schermata principale
  await b("Indietro").click(); await attendi();
  await b("Nuova nota").click(); await page.getByLabel("Testo della nota").fill("Buste: https://esempio.example.com/area, poi scrivi a mario@esempio.it"); await attendi();
  await b("Apri esempio.example.com").click();
  check("il link si apre col tasto", (await log("apri"))[0]?.[0] === "https://esempio.example.com/area", await log("apri"));
  check("le email non diventano link", await page.locator(".link").count() === 1);
  await b("Indietro").click(); await attendi();
  await b("Apri esempio.example.com").click();
  check("il tasto c'è anche nella schermata principale", (await log("apri")).length === 2);
  await page.screenshot({ path: "/tmp/note-link.png" });
  // trascinare: tieni premuto e sposta
  await page.evaluate(() => localStorage.setItem("archivio", JSON.stringify(["uno", "due", "tre"].map((t, i) => ({ id: "nota0000000" + i, titolo: t, testo: "", voci: null, colore: -1, foto: [], etichette: [], fissata: false, archiviata: false, cestino: false, modificata: 100 - i, promemoria: null, nelCalendario: "", ignorata: "" })))));
  await page.reload();
  const titoli = () => page.evaluate(() => [...document.querySelectorAll(".carta")].map((c) => [c.getBoundingClientRect(), c.textContent]).sort((a, b) => a[0].top - b[0].top || a[0].left - b[0].left).map((x) => x[1]).join(" "));
  check("note vecchie (senza posto) nell'ordine di prima", await titoli() === "uno due tre", await titoli());
  const centro = async (t) => { const r = await page.locator(".carta", { hasText: t }).first().boundingBox(); return [r.x + r.width / 2, r.y + r.height / 2]; };
  const trascina = async (da, a, attesa) => {
    const [x1, y1] = await centro(da), [x2, y2] = await centro(a);
    await page.mouse.move(x1, y1); await page.mouse.down(); await page.clock.runFor(attesa);
    await page.mouse.move(x2, y2, { steps: 6 }); await page.clock.runFor(50); await page.mouse.up(); await attendi();
  };
  await trascina("tre", "uno", 500);
  check("trascinata in cima", await titoli() === "tre due uno", await titoli());
  check("dopo il rilascio non si apre e non resta la copia", !(await page.getByLabel("Titolo").count()) && !(await page.locator(".volante").count()));
  const salvate = await archivio();
  check("l'ordine è salvato, le date non cambiano", salvate.slice().sort((a, b) => b.ordine - a.ordine).map((n) => n.titolo).join() === "tre,due,uno" && salvate.map((n) => n.modificata).join() === "100,99,98", salvate.map((n) => n.ordine));
  await page.reload();
  check("e resta dopo la riapertura", await titoli() === "tre due uno", await titoli());
  await page.locator(".carta", { hasText: "due" }).click();
  await page.getByLabel("Testo della nota").fill("modificata"); await indietro();
  check("modificare una nota non la sposta", await titoli() === "tre duemodificata uno", await titoli());
  await trascina("tre", "uno", 100);
  check("senza tenere premuto non sposta", await titoli() === "tre duemodificata uno", await titoli());
  // col dito (tocchi veri): tieni premuto e trascina; se invece scorri, la pagina scorre
  const dito = await ctx.browser().newContext({ viewport: { width: 390, height: 700 }, hasTouch: true, isMobile: true, colorScheme: "dark" });
  await dito.addInitScript(finto);
  const pg = await dito.newPage(); pg.on("pageerror", (e) => errori.push(e.message));
  await pg.goto("http://localhost:8795/");
  await pg.evaluate(() => localStorage.setItem("archivio", JSON.stringify(Array.from({ length: 24 }, (_, i) => ({ id: "nota000000" + (10 + i), titolo: "n" + i, testo: "riga\nriga", voci: null, colore: -1, foto: [], etichette: [], fissata: false, archiviata: false, cestino: false, modificata: 100 - i, promemoria: null, nelCalendario: "", ignorata: "" })))));
  await pg.reload();
  const cdp = await dito.newCDPSession(pg);
  const tocco = (type, x, y) => cdp.send("Input.dispatchTouchEvent", { type, touchPoints: type === "touchEnd" ? [] : [{ x, y }] });
  const mezzo = async (t) => { const r = await pg.getByText(t, { exact: true }).boundingBox(); return [r.x + 30, r.y + 8]; };
  const gesto = async (da, a, attesa) => {
    await tocco("touchStart", ...da); await pg.waitForTimeout(attesa);
    for (let i = 1; i <= 10; i++) { await tocco("touchMove", da[0] + (a[0] - da[0]) * i / 10, da[1] + (a[1] - da[1]) * i / 10); await pg.waitForTimeout(16); }
    await tocco("touchEnd"); await pg.waitForTimeout(700);
  };
  const primi = () => pg.evaluate(() => JSON.parse(localStorage.getItem("archivio")).sort((a, b) => (b.ordine ?? b.modificata) - (a.ordine ?? a.modificata)).slice(0, 4).map((n) => n.titolo).join());
  await gesto(await mezzo("n4"), await mezzo("n0"), 600);
  check("col dito: la nota va dove la lasci, senza scorrere né aprirsi", await primi() === "n4,n1,n0,n3" && await pg.evaluate(() => scrollY === 0) && !(await pg.getByLabel("Titolo").count()), [await primi(), await pg.evaluate(() => scrollY)]);
  // da una colonna all'altra: la scheda cambia contenitore mentre il dito e' ancora giu'
  await gesto(await mezzo("n0"), await mezzo("n4"), 600);
  check("col dito: passa all'altra colonna e si posa", await primi() === "n0,n1,n4,n3" && await pg.locator(".volante, .presa").count() === 0, [await primi(), await pg.locator(".volante, .presa").count()]);
  const posti = [await mezzo("n4"), await mezzo("n1"), await mezzo("n2"), await mezzo("n5")];
  await tocco("touchStart", ...await mezzo("n0")); await pg.waitForTimeout(600);
  for (const q of posti) { await tocco("touchMove", ...q); await pg.waitForTimeout(60); }
  await tocco("touchEnd"); await pg.waitForTimeout(700);
  check("col dito: avanti e indietro tra le colonne senza bloccarsi", await pg.locator(".volante, .presa").count() === 0 && (await primi()) !== "n0,n1,n4,n3" && await pg.evaluate(() => scrollY === 0), [await primi(), await pg.evaluate(() => scrollY)]);
  const prevPosti = await primi();
  await gesto([100, 500], [100, 150], 0);
  check("col dito: scorrendo la pagina scorre e niente si sposta", await pg.evaluate(() => scrollY > 50) && await primi() === prevPosti, await pg.evaluate(() => scrollY));
  // lo spazio vuoto sotto una colonna corta vale come posto
  const colonne = () => pg.evaluate(() => [...document.querySelectorAll(".griglia .colonna")].map((c) => [...c.querySelectorAll("[data-nota] b")].map((b) => b.textContent)));
  await pg.evaluate(() => { const base = JSON.parse(localStorage.getItem("archivio"))[0]; localStorage.setItem("archivio", JSON.stringify([["a", "riga\n".repeat(8)], ["b", "riga"], ["c", "x"], ["d", "riga\n".repeat(8)]].map(([t, testo], i) => ({ ...base, id: "vuoto000000" + i, titolo: t, testo, ordine: 50 - i, colonna: -1 })))); });
  await pg.reload(); await pg.getByText("d", { exact: true }).waitFor();
  const sotto = await pg.locator(".griglia .colonna").nth(0).locator("[data-nota]").last().boundingBox();
  await gesto(await mezzo("d"), [sotto.x + 60, sotto.y + sotto.height + 120], 600);
  check("col dito: lasciata nel vuoto sotto una colonna, va lì", JSON.stringify(await colonne()) === '[["a","c","d"],["b"]]', JSON.stringify(await colonne()));
  await pg.reload(); await pg.getByText("d", { exact: true }).waitFor();
  check("col dito: il posto resta anche riaprendo", JSON.stringify(await colonne()) === '[["a","c","d"],["b"]]', JSON.stringify(await colonne()));
  await dito.close();
  // aggiornamento: finestra in sovrimpressione
  await page.evaluate(() => window.__aggiorna("nuova", 99)); await attendi();
  const finestra = page.getByRole("dialog", { name: "Nuovo aggiornamento" });
  const r = await finestra.boundingBox();
  check("aggiornamento: finestra al centro", !!r && r.y > 100 && await finestra.getByText("1.0.99").count() === 1, r);
  await page.screenshot({ path: "/tmp/note-aggiorna.png" });
  await page.evaluate(() => { window.__aggiorna("scarico", 99); window.__scaricato(40); }); await attendi();
  check("aggiornamento: percentuale e tasto fermo mentre scarica", await finestra.getByText("Scaricamento 40%").count() === 1 && await finestra.getByRole("button", { name: "Scarica aggiornamento" }).isDisabled());
  await finestra.getByRole("button", { name: "Più tardi" }).click(); await attendi();
  check("aggiornamento: «Più tardi» la chiude", await finestra.count() === 0);
  // archivio guasto: non si scrive sopra
  await page.evaluate(() => localStorage.setItem("archivio", "non-json"));
  await page.reload();
  check("archivio illeggibile: avviso e niente scritture", await page.getByRole("alert").isVisible() && await page.evaluate(() => localStorage.getItem("archivio")) === "non-json");
  check("nessun errore nella pagina", !errori.length, errori);
  await browser.close(); srv.close();
  console.log(`${ok} ok, ${ko} ko`); process.exit(ko ? 1 : 0);
})().catch((e) => { console.log(e.message); process.exit(1); });
