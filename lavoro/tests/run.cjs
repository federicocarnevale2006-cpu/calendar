// Prove di Lavoro: calcoli e app compilata aperta in un browser con server e telefono finti. Se una non passa, l'APK non esce.
const http = require("http"), fs = require("fs"), path = require("path"), os = require("os");
const { chromium } = require("playwright");
const { PDFDocument, StandardFonts } = require("pdf-lib");
const DIST = path.join(__dirname, "..", "dist"), SUPA = "https://ittsmkvywqnoqyugfckh.supabase.co";
let fallite = 0, fatte = 0;
const ok = (c, n) => { fatte++; if (!c) { fallite++; console.log("ERR " + n); } };

(async () => {
  const { build } = await import("rolldown");
  const out = path.join(os.tmpdir(), "lavoro-logica.mjs");
  await build({ input: path.join(__dirname, "logica.ts"), output: { file: out, format: "esm", codeSplitting: false }, external: [/^pdfjs-dist/], logLevel: "warn" });
  const logica = await import("file://" + out);
  logica.default(ok);

  const pdf = async (righe) => {
    const d = await PDFDocument.create(), p = d.addPage([595.3, 841.9]), f = await d.embedFont(StandardFonts.Helvetica);
    righe.forEach((r, i) => p.drawText(r, { x: 20, y: 800 - i * 14, size: 9, font: f }));
    return Buffer.from(await d.save()).toString("base64");
  };
  const TIPI = { ".js": "text/javascript", ".css": "text/css", ".html": "text/html", ".woff2": "font/woff2" };
  const srv = http.createServer((q, r) => {
    let p = path.join(DIST, decodeURIComponent(q.url.split("?")[0]));
    if (!p.startsWith(DIST + path.sep) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) p = path.join(DIST, "index.html");
    r.writeHead(200, { "Content-Type": TIPI[path.extname(p)] || "application/octet-stream" }); r.end(fs.readFileSync(p));
  }).listen(8796);
  const browser = await chromium.launch(), ctx = await browser.newContext({ viewport: { width: 390, height: 844 }, hasTouch: true });
  const d0 = new Date("2026-03-20T12:00:00"); await ctx.clock.setFixedTime(d0);
  const chiave = "tl_" + "b".repeat(48), richieste = [], fuori = [], errori = [];
  const online = { copie: [], chiavi: [], rotta: false };
  await ctx.route("**/*", (route) => {
    const u = route.request().url();
    const rete = u.match(/\/rpc\/lavoro_(save|load|key_save)$/);
    if (u.startsWith(SUPA) && rete) {
      const h = { "access-control-allow-origin": "*", "access-control-allow-headers": "*" };
      if (route.request().method() !== "POST") return route.fulfill({ status: 200, headers: h });
      const b = JSON.parse(route.request().postData());
      if (online.rotta) return route.fulfill({ status: 500, headers: h, body: "" });
      if (rete[1] === "key_save") { online.chiavi.push(b); return route.fulfill({ status: 204, headers: h }); }
      if (rete[1] === "save") { online.copie.unshift({ data: b.p_data, updated_at: "2026-03-20T12:00:00Z" }); return route.fulfill({ status: 200, headers: h, json: "2026-03-20T12:00:00Z" }); }
      return route.fulfill({ status: 200, headers: h, json: online.copie });
    }
    if (u.startsWith("http://localhost:8796/")) return route.continue();
    if (u !== SUPA + "/rest/v1/rpc/work_days") { fuori.push(u); return route.abort(); }
    if (route.request().method() === "POST") richieste.push(JSON.parse(route.request().postData()));
    return route.fulfill({ status: 200, headers: { "access-control-allow-origin": "*", "access-control-allow-headers": "*" },
      json: [{ day: "2026-03-03", slots: ["09:30-13:30", "14:00-18:00"] }, { day: "2026-03-04", slots: [] }, { day: "2026-03-05", slots: [], kind: "malattia" }] });
  });
  await ctx.addInitScript(() => {
    window.Aggiorna = { controlla: () => { window.controlli = (window.controlli || 0) + 1; }, installa: () => { window.installato = true; } };
    window.tel = { scelti: [], salvati: [], aperti: 0, condivisi: [], promemoria: [], avvisi: [] };
    window.Telefono = { apri: () => window.tel.aperti++, scegliPdf: (t) => window.tel.scelti.push(t), salva: (n, b) => window.tel.salvati.push([n, b]), condividi: (n, b) => window.tel.condivisi.push([n, b]),
      promemoria: (s) => window.tel.promemoria.push(s), avvisi: (s, o) => { window.tel.avvisi.push(s); window.tel.mostra = o; }, confermati: () => { const v = localStorage.getItem("finti-confermati") || ""; localStorage.removeItem("finti-confermati"); return v; }, prova: () => { window.tel.prove = (window.tel.prove || 0) + 1; }, notificheOk: () => true, chiediNotifiche: () => {}, tema: () => {}, orizzontale: (s) => (window.tel.girato ||= []).push(s), statoAvvisi: () => JSON.stringify({ notifiche: true, esatta: true, batteria: false, prossima: 1798758600000, arrivata: 0 }), impostazioniApp: () => { window.tel.impostazioni = true; } };
  });
  const pg = await ctx.newPage();
  pg.on("pageerror", (e) => errori.push(String(e)));
  pg.on("console", (m) => { if (m.type() === "error") errori.push(m.text()); });
  const testo = () => pg.locator("main").innerText();
  const tab = (n) => pg.locator("nav").getByRole("button", { name: n, exact: true }).click();
  const riquadro = (nome) => pg.locator(".riquadro", { hasText: nome }).click();
  const opzioni = async (sez) => { await tab("Oggi"); await pg.getByRole("button", { name: "Opzioni", exact: true }).click(); if (sez) await riquadro(sez); };
  const soldi = async (parte = "Questo mese") => { await tab("Soldi"); await pg.locator(".segmenti button", { hasText: parte }).click(); };
  const chiudi = () => pg.getByRole("dialog").getByRole("button", { name: "Chiudi", exact: true }).click();
  const indietro = () => pg.evaluate(() => window.__indietro());
  await pg.goto("http://localhost:8796/");
  ok((await testo()).includes("Collega il Calendario") && richieste.length === 0, "senza codice non chiama il server");

  // aggiornamento: controlla da sola all'apertura e la finestra compare in qualsiasi schermata
  ok(await pg.evaluate(() => window.controlli) === 1, "controlla gli aggiornamenti all'apertura");
  await tab("Soldi");
  await pg.evaluate(() => window.__aggiorna("nuova", 9));
  await pg.evaluate(() => { window.__aggiorna("scarico", 9); window.__scaricato(40); });
  ok((await pg.getByRole("dialog").innerText()).includes("Scaricamento 40%"), "si vede a che punto e' lo scaricamento");
  await pg.evaluate(() => window.__aggiorna("nuova", 9));
  await pg.getByRole("dialog", { name: "Nuovo aggiornamento" }).getByText("1.0.9").waitFor();
  await pg.getByRole("button", { name: "Scarica aggiornamento" }).click();
  ok(await pg.evaluate(() => window.installato === true), "il tasto scarica l'aggiornamento");
  await pg.getByRole("button", { name: "Più tardi" }).click();
  ok(await pg.getByRole("dialog").count() === 0, "si puo' rimandare");
  await opzioni("Aggiornamenti");
  await pg.getByRole("button", { name: "Controlla ora" }).click();
  await pg.getByRole("dialog", { name: "Nuovo aggiornamento" }).waitFor();
  await pg.evaluate(() => window.__aggiorna("aggiornata", 1));
  ok(await pg.getByRole("dialog").count() === 0, "se e' aggiornata la finestra sparisce");
  await opzioni("Calendario");
  await pg.getByPlaceholder("Incolla il codice").fill("sbagliato");
  await pg.getByRole("button", { name: "Collega" }).click();
  ok((await testo()).includes("Codice non valido") && richieste.length === 0, "codice sbagliato rifiutato");
  await pg.getByPlaceholder("Incolla il codice").fill(chiave);
  await pg.getByRole("button", { name: "Collega" }).click();
  await pg.getByText("Collegato").waitFor();
  await soldi();
  await pg.getByText(/8\s*ore totali/i).first().waitFor().catch(() => {});
  ok((await testo()).match(/8\s*\n?\s*ore totali/), "ore totali dal turno");
  await tab("Turni");
  await pg.getByText("9:30–13:30 · 14:00–18:00").waitFor();
  ok(richieste.every((r) => r.p_key === chiave && Object.keys(r).length === 3), "al server vanno solo chiave e date");

  ok((await pg.locator(".riga").nth(4).innerText()).includes("Malattia"), "malattia letta dalla mail");
  // l'orario si sceglie dalla finestra dell'app: un tocco per l'ora, uno per i minuti
  const NOMI_ORA = ["Entrata", "Uscita", "Rientro", "Uscita dopo il rientro"];
  const orario = async (i, v) => {
    await pg.getByRole("button", { name: NOMI_ORA[i], exact: true }).click();
    const d = pg.getByRole("dialog", { name: "Orario: " + NOMI_ORA[i], exact: true });
    if (!v) return d.getByRole("button", { name: "Svuota" }).click();
    await d.getByRole("button", { name: "ore " + Number(v.slice(0, 2)), exact: true }).click();
    await d.getByRole("button", { name: "minuti " + v.slice(3), exact: true }).click();
    await d.getByRole("button", { name: "Fatto" }).click();
  };
  // correzione di un giorno: tolgo lo straordinario
  await pg.locator(".riga").nth(2).click();
  await pg.getByRole("button", { name: "Entrata", exact: true }).click();
  const scelta = pg.getByRole("dialog", { name: "Orario: Entrata" });
  ok(/09\s*:\s*30/.test(await scelta.innerText()) && await pg.locator("input[type=time]").count() === 0, "orario: finestra dell'app con l'ora di adesso");
  await scelta.getByRole("button", { name: "+ 5 min" }).click();
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-orario.png") });
  await scelta.getByRole("button", { name: "Annulla" }).click();
  ok((await pg.getByRole("button", { name: "Entrata", exact: true }).innerText()) === "09:30", "annulla non cambia niente");
  await orario(2, ""); await orario(3, "");
  await pg.getByRole("button", { name: "Salva" }).click();
  await soldi();
  ok((await testo()).match(/4\s*\n?\s*ore totali/), "correzione salvata");
  await tab("Turni"); await pg.getByText("corretto da te").waitFor();
  await pg.reload(); await tab("Turni"); await pg.getByText("corretto da te").waitFor();
  ok(!(await testo()).includes("14:00"), "la correzione resta dopo il riavvio e sopra il turno della mail");

  // orario di ogni giorno: conferma o correzione
  await pg.evaluate(() => { localStorage.setItem("lavoro-conferme-dal", JSON.stringify("2026-03-03")); localStorage.removeItem("lavoro-correzioni"); });
  await pg.reload();
  const attesa = pg.getByRole("region", { name: "Da confermare" });
  ok((await attesa.innerText()).includes("9:30–13:30") && (await attesa.innerText()).includes("14:00–18:00"), "chiede il giorno piu' vecchio");
  await attesa.getByRole("button", { name: "Coincide", exact: true }).click();
  ok((await attesa.innerText()).match(/mer 4/i), "coincide: passa al giorno dopo");
  await tab("Turni"); ok((await testo()).includes("✓ confermato"), "coincide: confermato"); await tab("Oggi");
  await attesa.getByRole("button", { name: "No, ho lavorato" }).click();
  await orario(0, "09:00"); await orario(1, "11:00");
  await pg.getByRole("button", { name: "Salva" }).click();
  const salvate = await pg.evaluate(() => JSON.parse(localStorage.getItem("lavoro-correzioni")));
  ok(salvate["2026-03-03"].fasce.length === 2 && salvate["2026-03-04"].tipo === "extra" && salvate["2026-03-04"].fasce.join() === "09:00-11:00", "l'orario scritto sostituisce il riposo");
  await attesa.getByRole("button", { name: "Riposo", exact: true }).click();
  ok((await pg.evaluate(() => JSON.parse(localStorage.getItem("lavoro-correzioni"))))["2026-03-05"].tipo === "riposo", "tasto Riposo al posto del turno");
  ok((await pg.evaluate(() => window.tel.avvisi)).some((s) => /^\d{13}:\d{8}:[a-z]+:[0-9+-]*(,\d{13}:\d{8}:[a-z]+:[0-9+-]*)*$/.test(s)) && await pg.evaluate(() => window.tel.mostra) === false, "notifiche: ben fatte e senza orari scritti se non lo scegli");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-conferma.png") });

  // prova della notifica: si vede la scheda ma non cambia niente
  const prima = await pg.evaluate(() => localStorage.getItem("lavoro-correzioni"));
  await opzioni("Notifiche");
  await pg.getByRole("button", { name: "Prova la notifica" }).click();
  ok(await pg.evaluate(() => window.tel.prove) === 1, "chiede la notifica di prova");
  const stato = pg.getByRole("region", { name: "Stato delle notifiche" });
  ok(await stato.getByText("✓ Notifiche permesse").count() === 1 && await stato.getByText(/La batteria può fermare/).count() === 1 && await stato.getByText("Ultima sveglia arrivata: nessuna").count() === 1, "stato delle notifiche letto dal telefono");
  await stato.getByRole("button", { name: "Apri le impostazioni dell'app" }).click();
  ok(await pg.evaluate(() => window.tel.impostazioni), "apre le impostazioni dell'app");
  await pg.evaluate(() => window.__oggi());
  await attesa.getByText("Prova: non salva niente").waitFor();
  await attesa.getByRole("button").first().click();
  ok(await pg.getByText("Prova: non salva niente").count() === 0 && await pg.evaluate(() => localStorage.getItem("lavoro-correzioni")) === prima, "la prova non salva");

  // tasto «Coincide» della notifica: vale solo se il turno e' ancora quello
  const corr = () => pg.evaluate(() => JSON.parse(localStorage.getItem("lavoro-correzioni")));
  await pg.evaluate(() => { localStorage.setItem("lavoro-correzioni", "{}"); localStorage.setItem("finti-confermati", "20260303:lavoro:0930-1330+1400-1800,20260304:riposo:,20260305:lavoro:0800-1200"); });
  await pg.reload(); await attesa.waitFor();
  const dn = await corr();
  ok(dn["2026-03-03"]?.confermato && dn["2026-03-04"]?.confermato && !dn["2026-03-05"], "conferme dalla notifica " + JSON.stringify(dn));
  await tab("Foglio");
  const controllo = pg.getByRole("region", { name: "Da controllare" });
  ok((await controllo.innerText()).includes("non confermato"), "controllo di fine mese");
  await controllo.locator("button").first().click();
  await chiudi();

  // busta paga
  await soldi();
  await pg.getByRole("button", { name: /Aggiungi busta/ }).click();
  const righe = logica.BUSTA_FINTA.split("\n");
  await pg.evaluate((b) => window.__pdf("busta", b), await pdf(righe));
  await pg.getByText("Busta di marzo 2026 aggiunta.").waitFor({ timeout: 20000 });
  ok((await testo()).includes("1000,00 €") || (await testo()).includes("1.000,00 €"), "netto mostrato");
  const memoria = await pg.evaluate(() => JSON.stringify(localStorage));
  ok(!/RSSMRA|IT00X|JVBER/.test(memoria), "in memoria niente codice fiscale, IBAN o PDF della busta");
  const mat = pg.getByRole("group", { name: "Maturato" }), prev = pg.getByRole("group", { name: "Previsione" }), dlg = pg.getByRole("dialog");
  ok(/maturato|messi da parte fino a marzo 2026/i.test(await testo()) && (await mat.innerText()).includes("100 €") && !(await testo()).includes("messa da parte per te"), "messi da parte: solo i numeri grandi");
  await mat.getByRole("button", { name: /Liberi/ }).click();
  ok(/Un tuo giorno vale 4 ore/.test(await dlg.innerText()), "giorni liberi: spiegazione al tocco");
  await chiudi();
  await mat.getByRole("button", { name: /TFR/ }).click();
  ok(/messa da parte/.test(await dlg.innerText()) && /marzo: 50,00 €/.test(await dlg.innerText()) && /Totale: 100,00 €/.test(await dlg.innerText()), "TFR: spiegazione mese per mese");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-perche.png") });
  ok(await indietro() === true && await dlg.count() === 0, "indietro chiude la finestra");
  ok((await prev.innerText()).includes("780 €"), "previsione anno prossimo");
  // un mese precedente aggiunto dopo va comunque al suo posto
  await pg.evaluate((b) => window.__pdf("busta", b), await pdf(righe.map((x) => x.replace("Marzo 2026", "Gennaio 2026"))));
  await pg.getByText("Busta di gennaio 2026 aggiunta.").waitFor({ timeout: 20000 });
  await soldi("Buste");
  const titoli = (await pg.locator("section .eti").allInnerTexts()).map((x) => x.toLowerCase()).filter((x) => /^(gennaio|marzo) 2026$/.test(x));
  ok(titoli.join() === "gennaio 2026,marzo 2026", "buste in ordine di mese " + titoli.join());
  const busta = pg.getByRole("region", { name: "marzo 2026" });
  ok(/da controllare|torna/i.test(await busta.locator(".esito").innerText()) && (await busta.locator(".controllo").count()) >= 2, "la busta mostra il controllo");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-controllo.png"), fullPage: true });
  ok((await busta.getByRole("button", { name: /Apri i turni di marzo/ }).count()) === 1, "dalla busta si va ai turni");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-maturato.png") });
  await soldi();
  ok((await testo()).includes("circa") && (await testo()).includes("€"), "stima con la paga della busta");

  // rapportino
  await tab("Foglio");
  await pg.getByRole("button", { name: "Carica il modulo vuoto" }).click();
  await pg.evaluate((b) => window.__pdf("modulo", b), Buffer.from("non un pdf").toString("base64"));
  await pg.getByText("Non è il modulo vuoto").waitFor();
  await pg.evaluate((b) => window.__pdf("modulo", b), await pdf(["MODULO"]));
  const mini = pg.getByRole("button", { name: "Apri l'anteprima del foglio" });
  const scuri = (l) => l.evaluate((c) => { const d = c.getContext("2d").getImageData(0, 0, c.width, c.height).data; let n = 0; for (let i = 0; i < d.length; i += 4) if (d[i + 3] > 0 && d[i] < 100) n++; return n; });
  await pg.waitForFunction(() => { const c = document.querySelector(".miniatura canvas"); return c && c.width > 500; }, null, { timeout: 20000 });
  ok(await scuri(mini.locator("canvas")) > 100 && await pg.evaluate(() => window.tel.salvati.length) === 0, "miniatura disegnata, niente salvato");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-Foglio.png") });
  await mini.click();
  const ant = pg.getByRole("dialog", { name: "Anteprima del foglio" });
  await ant.getByText("Preparo").waitFor({ state: "detached", timeout: 20000 });
  ok(!/Non riesco/.test(await ant.innerText()) && await scuri(ant.locator("canvas")) > 300, "anteprima grande disegnata");
  await ant.getByRole("button", { name: "Ingrandisci" }).click();
  await ant.getByRole("button", { name: "Rimpicciolisci" }).click();
  ok(await indietro() === true && await ant.count() === 0, "indietro chiude l'anteprima");
  await pg.getByRole("button", { name: "Scarica PDF" }).click();
  await pg.waitForFunction(() => window.tel.salvati.length === 1);
  const [nome, b64] = await pg.evaluate(() => window.tel.salvati[0]);
  ok(nome === "Rapportino marzo 2026.pdf", "nome del file");
  ok((await PDFDocument.load(Buffer.from(b64, "base64"))).getPageCount() === 1 && b64.length > 1500, "PDF creato");
  await pg.getByRole("button", { name: "Condividi" }).click();
  await pg.waitForFunction(() => window.tel.condivisi.length === 1);
  await pg.evaluate(() => window.__salvato(true)); await pg.getByRole("alertdialog").getByText("PDF scaricato").waitFor();
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-salvato.png") });
  await pg.getByRole("button", { name: "Apri il PDF" }).click();
  ok(await pg.evaluate(() => window.tel.aperti) === 1 && await pg.getByRole("alertdialog").count() === 0, "conferma del download e apertura");
  await pg.evaluate(() => window.__salvato(false)); await pg.getByText("PDF non salvato").waitFor();
  await pg.getByRole("button", { name: "Chiudi" }).click();

  // la mia firma: si disegna una volta e finisce su ogni rapportino
  const immagini = async (k) => Buffer.from(await pg.evaluate((n) => window.tel.salvati[n][1], k), "base64").toString("latin1").includes("/Subtype /Image");
  ok(!(await immagini(0)), "senza firma nessuna immagine nel PDF");
  await pg.getByRole("button", { name: "Metti la tua firma" }).click();
  const firma = pg.getByRole("dialog", { name: "La tua firma" });
  { await pg.waitForTimeout(300); const v = await pg.evaluate(() => window.tel.girato?.join()); ok(v === "true", "firma: lo schermo si mette di lato " + v); }
  const inPiedi = pg.viewportSize(); await pg.setViewportSize({ width: 800, height: 360 });
  await firma.getByRole("button", { name: "Salva la firma" }).click();
  ok(await firma.getByText("Scrivi la firma nel riquadro.").count() === 1, "firma vuota rifiutata");
  const q = await firma.getByLabel("Riquadro per la firma").boundingBox();
  await pg.mouse.move(q.x + 30, q.y + q.height * 0.7); await pg.mouse.down();
  for (let i = 1; i <= 12; i++) await pg.mouse.move(q.x + 30 + i * 18, q.y + q.height * (i % 2 ? 0.3 : 0.7), { steps: 3 });
  await pg.mouse.up();
  ok(q.width > 600 && q.width / q.height > 2.9 && q.width / q.height < 3.1 && q.y + q.height < 320, "di lato il riquadro è largo e non deformato " + JSON.stringify(q));
  const tela = firma.getByLabel("Riquadro per la firma");
  const inchiostro = () => tela.evaluate((c) => c.getContext("2d").getImageData(0, 0, c.width, c.height).data.filter((v, i) => i % 4 === 3 && v > 0).length);
  const uno = await inchiostro();
  await pg.mouse.move(q.x + q.width - 150, q.y + 40); await pg.mouse.down(); await pg.mouse.move(q.x + q.width - 40, q.y + q.height - 40, { steps: 5 }); await pg.mouse.up();
  const due = await inchiostro();
  await firma.getByRole("button", { name: "Cancella ultimo" }).click();
  ok(due > uno && await inchiostro() === uno, `toglie solo l'ultimo tratto (${uno}, ${due})`);
  await firma.getByRole("button", { name: "Cancella tutto" }).click();
  ok(await inchiostro() === 0, "cancella tutto");
  await firma.getByRole("button", { name: "Cancella ultimo" }).click();
  ok(await inchiostro() === uno, "dopo «cancella tutto» si può tornare indietro");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-firma-disegno.png") });
  await firma.getByRole("button", { name: "Salva la firma" }).click();
  await pg.setViewportSize(inPiedi);
  await pg.waitForTimeout(300);
  ok(await pg.evaluate(() => window.tel.girato.join()) === "true,false", "chiusa la firma lo schermo torna libero");
  ok(await firma.count() === 0 && await pg.getByRole("img", { name: "La tua firma" }).count() === 1, "firma salvata e mostrata");
  await pg.waitForTimeout(1500);
  await pg.getByRole("button", { name: "Scarica PDF" }).click();
  await pg.waitForFunction(() => window.tel.salvati.length === 2);
  ok(await immagini(1), "la firma è nel PDF");
  require("fs").writeFileSync(path.join(os.tmpdir(), "lavoro-firmato.pdf"), Buffer.from(await pg.evaluate(() => window.tel.salvati[1][1]), "base64"));
  await pg.evaluate(() => window.__salvato(true)); await pg.getByRole("button", { name: "Fatto" }).click();
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-firma.png"), fullPage: true });
  await pg.evaluate(() => window.tel.salvati.splice(1));                    // le prove dopo contano da qui
  ok(!require("fs").readFileSync(path.join(__dirname, "..", "src", "copia.ts"), "utf8").includes('"firma"'), "la firma resta fuori dalle copie");

  // netto vero nel mese con la busta, straordinari mancanti
  await soldi();
  ok(/netto in busta/i.test(await testo()) && (await testo()).match(/1\.?000,00 €/) && /dai turni dell'app circa/.test(await testo()), "netto vero al posto della stima");

  // ore in più, domande per l'agenzia, riepilogo dell'anno
  await tab("Turni");
  await pg.getByRole("button", { name: "+ Ore in più" }).click();
  const piu = pg.getByRole("region", { name: "Ore in più" });
  const primaPiu = await piu.locator("strong").innerText();
  await piu.getByRole("button", { name: "Un'ora in più" }).click();
  ok(/11 ore/.test(await piu.innerText()) && (await piu.locator("strong").innerText()) !== primaPiu, "ore in più: il netto cambia");
  await piu.getByRole("button", { name: "Domenica o festivo" }).click();
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-piu.png") });
  await chiudi();
  await soldi();
  await riquadro("Da chiedere");
  const chiedere = pg.getByRole("dialog", { name: "Da chiedere all'agenzia" });
  ok(/niente da chiedere|mancano|non controllati/i.test(await chiedere.innerText()), "domande per l'agenzia");
  await chiudi();
  await soldi("Anno");
  const tot = pg.getByRole("region", { name: "Totale dell'anno" });
  ok(/netto del 2026/i.test(await tot.innerText()) && (await pg.locator(".mesi").count()) >= 2, "riepilogo dell'anno");
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-anno.png"), fullPage: true });
  await pg.locator(".mesi", { hasText: /marzo/i }).click();
  ok(/marzo 2026/i.test(await testo()) && await pg.locator(".riga").count() === 31, "dal mese si aprono i giorni");
  ok((await pg.locator(".settimana").count()) === 6 && /ore/i.test(await pg.locator(".settimana").first().innerText()), "giorni divisi per settimana");
  await pg.getByRole("button", { name: "Mese prima" }).click();
  await pg.getByRole("button", { name: "Vai a oggi" }).click();
  ok(await pg.locator(".riga.oggi").count() === 1, "vai a oggi");
  await pg.locator(".riga.oggi").click();
  await pg.getByRole("button", { name: "Entrata", exact: true }).click();
  ok(await pg.getByRole("dialog").count() === 2 && await indietro() === true && await pg.getByRole("dialog").count() === 1, "indietro: prima l'orario");
  ok(await indietro() === true && await pg.getByRole("dialog").count() === 0, "poi il giorno");
  ok(await indietro() === true && await pg.locator(".testata h1").innerText() === "Com'è andata?" || await pg.locator(".testata h1").innerText().then((x) => x.startsWith("Oggi")), "poi torna a Oggi");
  ok(await indietro() === false, "da Oggi il tasto indietro esce");

  // scorrere col dito cambia mese (e anno nel riepilogo); in verticale, corto o con una finestra aperta no
  const scorri = (dx, dy = 0) => pg.evaluate(([dx, dy]) => {
    const el = document.querySelector("main"), dito = (x, y) => new Touch({ identifier: 1, target: el, clientX: x, clientY: y });
    el.dispatchEvent(new TouchEvent("touchstart", { bubbles: true, touches: [dito(200, 300)] }));
    el.dispatchEvent(new TouchEvent("touchend", { bubbles: true, touches: [], changedTouches: [dito(200 + dx, 300 + dy)] }));
  }, [dx, dy]);
  const titolo = () => pg.locator(".mese b").first().innerText().then((x) => x.toLowerCase());
  const diventa = async (t, nome) => { await pg.waitForTimeout(150); ok(await titolo() === t, nome + " (" + await titolo() + ")"); };
  for (const p of ["Turni", "Foglio", "Soldi"]) {
    await tab(p); if (p === "Soldi") await soldi();
    await diventa("marzo 2026", p + ": mese di oggi");
    await scorri(-120); await diventa("aprile 2026", p + ": verso sinistra va avanti");
    await scorri(120); await diventa("marzo 2026", p + ": verso destra torna");
    await scorri(120); await diventa("febbraio 2026", p + ": verso destra va indietro");
    await scorri(-120); await diventa("marzo 2026", p + ": e di nuovo avanti");
  }
  await tab("Turni");
  await scorri(-30); await scorri(-90, 200); await diventa("marzo 2026", "tocco corto o in verticale non cambia");
  await pg.locator(".riga").first().click(); await scorri(-150);
  await diventa("marzo 2026", "con la finestra aperta non cambia");
  await chiudi();
  await soldi("Anno"); await diventa("2026", "anno di oggi");
  await scorri(120); await diventa("2025", "anno: scorrendo si torna indietro");
  await scorri(-120); await diventa("2026", "anno: e avanti");
  await tab("Oggi");
  await pg.evaluate(() => window.__salvato(true));
  await pg.getByRole("alertdialog").waitFor();
  ok(await indietro() === true && (await pg.getByRole("alertdialog").count()) === 0, "indietro chiude l'avviso di salvataggio");

  // copia cifrata e ripristino
  await opzioni("Copie");
  const campo = pg.getByLabel("Password del file");
  await campo.fill("corta"); await pg.getByRole("button", { name: "Salva copia" }).click();
  ok((await testo()).includes("almeno 8") && await pg.evaluate(() => window.tel.salvati.length) === 1, "password troppo corta");
  await campo.fill("password di prova"); await pg.getByRole("button", { name: "Salva copia" }).click();
  await pg.waitForFunction(() => window.tel.salvati.length === 2, null, { timeout: 20000 });
  const [nomeCopia, copia] = await pg.evaluate(() => window.tel.salvati[1]);
  const byte = Buffer.from(copia, "base64");
  ok(/^Lavoro copia 2026-03-20\.lavoro$/.test(nomeCopia) && byte.subarray(0, 7).toString() === "LAVORO1" && !/ROSSI|correzioni|tl_/.test(byte.toString("latin1")), "copia cifrata");
  await pg.evaluate(() => window.__salvato(true)); await pg.getByRole("alertdialog").getByText("Copia salvata").waitFor();
  await pg.getByRole("button", { name: "Fatto" }).click();
  const prima2 = await pg.evaluate(() => localStorage.getItem("lavoro-buste"));
  await pg.evaluate(() => localStorage.setItem("lavoro-buste", "[]"));
  await pg.evaluate((b) => window.__pdf("copia", b), copia);
  await campo.fill("password sbagliata"); await pg.getByRole("button", { name: "Sostituisci i dati" }).click();
  await pg.getByText("Password sbagliata").waitFor({ timeout: 20000 });
  ok(await pg.evaluate(() => localStorage.getItem("lavoro-buste")) === "[]", "password sbagliata: non cambia nulla");
  const rotta = Buffer.from(byte); rotta[rotta.length - 1] ^= 1;
  await pg.evaluate((b) => window.__pdf("copia", b), rotta.toString("base64"));
  await campo.fill("password di prova"); await pg.getByRole("button", { name: "Sostituisci i dati" }).click();
  await pg.getByText("file non valido").waitFor({ timeout: 20000 });
  await pg.evaluate((b) => window.__pdf("copia", b), copia);
  await Promise.all([pg.waitForEvent("load", { timeout: 20000 }), pg.getByRole("button", { name: "Sostituisci i dati" }).click()]);
  ok(await pg.evaluate(() => localStorage.getItem("lavoro-buste")) === prima2, "ripristino dalla copia");

  // copia online: cifrata, si salva da sola, si recupera con la password o col codice del Calendario
  await opzioni("Copie");
  const online1 = pg.locator("section", { has: pg.locator(".eti", { hasText: /copia online/i }) });
  await pg.getByLabel("Scegli una password").fill("password online"); await pg.getByLabel("Ripetila").fill("password online");
  ok(online.copie.length === 0, "senza attivarla non esce niente");
  await pg.getByRole("button", { name: "Attiva la copia online" }).click();
  await online1.getByText("Attiva: si salva da sola").waitFor({ timeout: 20000 });
  await pg.waitForTimeout(500);
  ok(online.copie.length === 1 && online.chiavi.length === 1 && !/ROSSI|correzioni|password online/.test(online.copie[0].data), "copia online cifrata");
  const bustePrima = await pg.evaluate(() => localStorage.getItem("lavoro-buste"));
  const altro = async () => { await pg.evaluate(() => { localStorage.removeItem("lavoro-nuvola"); localStorage.setItem("lavoro-buste", "[]"); }); await pg.reload(); await opzioni("Copie"); };
  await altro();
  await pg.getByLabel("Password della copia online").fill("password sbagliata");
  await pg.getByRole("button", { name: "Recupera", exact: true }).click();
  await online1.getByText("Password sbagliata").waitFor({ timeout: 20000 });
  ok(await pg.evaluate(() => localStorage.getItem("lavoro-buste")) === "[]" && online.copie.length === 1, "telefono vuoto: non sovrascrive la copia online");
  await pg.getByLabel("Password della copia online").fill("password online");
  await Promise.all([pg.waitForEvent("load", { timeout: 20000 }), pg.getByRole("button", { name: "Recupera", exact: true }).click()]);
  ok(await pg.evaluate(() => localStorage.getItem("lavoro-buste")) === bustePrima, "recupero online con la password");
  await altro();
  await pg.getByRole("button", { name: "Ho dimenticato la password" }).click();
  await pg.getByLabel("Codice di recupero").fill(online.chiavi[0].p_k);
  await Promise.all([pg.waitForEvent("load", { timeout: 20000 }), pg.getByRole("button", { name: "Recupera col codice" }).click()]);
  await opzioni("Copie");
  await online1.getByText("scegli una password nuova").waitFor();
  ok(await pg.evaluate(() => localStorage.getItem("lavoro-buste")) === bustePrima, "recupero col codice del Calendario");

  await opzioni("Dati del foglio");
  ok(await pg.locator("label", { hasText: "Dipendente" }).locator("input").inputValue() === "ROSSI MARIO", "dati del foglio presi dalla busta");
  ok((await pg.evaluate(() => window.tel.promemoria)).includes(true), "promemoria impostato");
  await opzioni(); await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-opzioni.png") });
  for (const n of ["Oggi", "Turni", "Soldi"]) { await tab(n); await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-" + n + ".png") }); }
  // controllo busta: i giorni di ogni voce si aprono e si correggono da li'
  await pg.evaluate(() => {
    const c = {};
    for (let i = 1; i <= 31; i++) c["2026-03-" + String(i).padStart(2, "0")] = { tipo: "riposo", fasce: [] };
    c["2026-03-08"] = { tipo: "lavoro", fasce: ["9:00-19:00"] };
    localStorage.setItem("lavoro-correzioni", JSON.stringify(c));
    localStorage.setItem("lavoro-buste", JSON.stringify([{ mese: "2026-03", netto: 1000, suppl: 10, domeniche: 4, sciopero: 0, notte: 0 }]));
  });
  await pg.reload(); await soldi("Buste");
  const card = pg.getByRole("region", { name: "marzo 2026" });
  await card.locator(".controllo", { hasText: "Straordinari" }).getByRole("button", { name: /Vedi il giorno/ }).click();
  await card.locator(".controllo", { hasText: "Domeniche" }).getByRole("button", { name: /Vedi i 5 giorni/ }).click();
  await pg.screenshot({ path: path.join(os.tmpdir(), "lavoro-giorni.png"), fullPage: true });
  await card.locator(".dubbio").first().click();
  ok(/8 marzo 2026/i.test(await pg.getByRole("dialog").innerText()), "dal controllo si apre il giorno");
  await chiudi();

  ok(fuori.length === 0, "nessun altro collegamento: " + fuori.join(" "));
  ok(errori.length === 0, "nessun errore nella pagina: " + errori.join(" | "));
  await browser.close(); srv.close();
  console.log(`${fatte - fallite}/${fatte} prove OK`); process.exit(fallite ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(1); });
