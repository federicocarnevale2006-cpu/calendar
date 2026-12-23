// Prove dell'edizione «Ricette» (quella da condividere): senza turni, server, internet e aggiornamenti. Se una non passa, l'APK non esce.
// Si lancia dopo la compilazione con VITE_RICETTE=1 (pasti/dist).
const http = require("http"), fs = require("fs"), path = require("path");
const pw = require("playwright"), chromium = pw[process.env.BROWSER || "chromium"];
const DIST = path.join(__dirname, "..", "dist");
let fallite = 0, fatte = 0;
const ok = (c, n) => { fatte++; if (!c) { fallite++; console.log("ERR " + n); } };

(async () => {
  // 1. nel codice compilato non c'e' traccia del server, dei turni o dell'aggiornamento
  const js = fs.readdirSync(path.join(DIST, "assets")).filter((f) => f.endsWith(".js")).map((f) => fs.readFileSync(path.join(DIST, "assets", f), "utf8")).join("\n");
  for (const parola of ["supabase", "meal_shifts", "rpc/", "tl_[0-9a-f]", "Collega il Calendario", "Nuovo aggiornamento", "Turni dal Calendario"])
    ok(!new RegExp(parola.replace("/", "\\/"), "i").test(js), "nel codice non c'e': " + parola);

  const TIPI = { ".js": "text/javascript", ".css": "text/css", ".html": "text/html", ".jpg": "image/jpeg" };
  const srv = http.createServer((q, r) => {
    let p = path.join(DIST, decodeURIComponent(q.url.split("?")[0]));
    if (!p.startsWith(DIST + path.sep) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) p = path.join(DIST, "index.html");
    r.writeHead(200, { "Content-Type": TIPI[path.extname(p)] || "application/octet-stream" }); r.end(fs.readFileSync(p));
  }).listen(8796);
  const browser = await chromium.launch(), ctx = await browser.newContext({ viewport: { width: 390, height: 844 } });
  const fuori = [], errori = [];
  await ctx.route("**/*", (route) => { const u = route.request().url(); if (u.startsWith("http://localhost:8796/")) return route.continue(); fuori.push(u); return route.abort(); });
  await ctx.addInitScript(() => {
    window.chiamate = []; window.tel = { condiviso: [], avvisi: [] };
    window.Aggiorna = { controlla: () => window.chiamate.push("controlla"), installa: () => window.chiamate.push("installa") };
    window.Telefono = { condividi: (t) => window.tel.condiviso.push(t), promemoria: (e) => window.tel.avvisi.push(e), notificheOk: () => true, chiediNotifiche: () => window.chiamate.push("notifiche") };
  });
  const pg = await ctx.newPage();
  pg.on("pageerror", (e) => errori.push(String(e)));
  pg.on("console", (m) => { if (m.type() === "error") errori.push(m.text()); });
  const testo = () => pg.locator("main").innerText();
  await pg.goto("http://localhost:8796/");
  await pg.locator(".piatto").first().waitFor();

  let t = await testo();
  ok(!/Collega|Turno dal Calendario|al lavoro/i.test(t) && /Pranzo a casa/i.test(t) && /Cena a casa/i.test(t), "Oggi: solo pasti a casa, niente turni");
  ok(/Non hai idee\?/.test(t) && !/Giorno libero/.test(t), "Oggi: «Non hai idee?» sempre disponibile");
  await pg.getByRole("button", { name: /Non hai idee/ }).click();
  const a = await pg.locator(".piatto b").innerText();
  await pg.getByRole("button", { name: "Un'altra idea" }).click();
  ok((await pg.locator(".piatto b").innerText()) !== a, "un'altra idea");
  await pg.goBack();

  const prima = await pg.locator(".piatto b").first().innerText();
  await pg.getByRole("button", { name: "Cambia piatto" }).first().click();
  ok((await pg.locator(".piatto b").first().innerText()) !== prima, "Cambia piatto");
  await pg.locator(".piatto").first().click();
  ok((await testo()).includes("Ingredienti") && (await testo()).includes("Come si fa"), "apre la ricetta");
  await pg.goBack();

  await pg.locator("nav").getByText("Settimana").click();
  t = await testo();
  ok((await pg.locator("section").count()) === 7 && !/Cucino una volta|al lavoro/i.test(t), "Settimana: 7 giorni, niente «Cucino una volta»");
  await pg.locator("nav").getByText("Ricette").click();
  ok((await testo()).includes("Non ho idee"), "Ricette");
  await pg.getByPlaceholder("Cerca piatto o ingrediente").fill("lasagne");
  ok((await pg.locator(".riga").count()) >= 1, "ricerca");
  await pg.locator("nav").getByText("Spesa").click();
  await pg.getByRole("button", { name: "Condividi la lista" }).click();
  ok((await pg.evaluate(() => window.tel.condiviso.at(-1))).startsWith("Spesa"), "la spesa si condivide solo col tasto");

  await pg.locator("nav").getByText("Oggi").click();
  await pg.getByRole("button", { name: "Opzioni" }).click();
  t = await testo();
  ok(!/Turni dal Calendario|Aggiornamenti|Promemoria|Collega/i.test(t), "Opzioni: niente turni, aggiornamenti, promemoria");
  ok(/Porzioni per la spesa/.test(t) && /Cosa non mangio/.test(t) && /Crediti foto/.test(t), "Opzioni: porzioni, esclusioni, crediti");
  await pg.getByRole("button", { name: "Pesce" }).click();
  await pg.reload(); await pg.locator("nav").waitFor();

  ok(fuori.length === 0, "nessuna richiesta fuori dall'app: " + fuori.join(","));
  ok((await pg.evaluate(() => window.chiamate)).length === 0, "nessuna chiamata di aggiornamento o notifiche");
  ok((await pg.evaluate(() => window.tel.avvisi)).every((x) => x === ""), "nessun promemoria programmato");
  ok(errori.length === 0, "nessun errore nella pagina: " + errori.join(" | "));
  await browser.close(); srv.close();
  console.log(fallite ? `${fallite} PROVE RICETTE FALLITE su ${fatte}` : `TUTTE LE PROVE RICETTE OK (${fatte})`);
  process.exit(fallite ? 1 : 0);
})().catch((e) => { console.log("ERRORE", e); process.exit(1); });
