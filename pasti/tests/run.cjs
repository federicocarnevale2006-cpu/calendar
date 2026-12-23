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
  const chiave = "tl_" + "a".repeat(48), richieste = [], fuori = [], errori = [];
  const giorno = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`; };
  let stato = 200;
  await ctx.route("**/*", (route) => {
    const u = route.request().url();
    if (u.startsWith("http://localhost:8795/")) return route.continue();
    if (u !== SUPA + "/rest/v1/rpc/meal_shifts") { fuori.push(u); return route.abort(); }
    if (route.request().method() === "POST") richieste.push(JSON.parse(route.request().postData()));
    return route.fulfill({ status: stato, headers: { "access-control-allow-origin": "*", "access-control-allow-headers": "*" },
      json: stato === 200 ? [{ day: giorno(0), slots: ["08:00-12:00", "12:30-16:30"] }, { day: giorno(1), slots: ["08:00-12:00", "12:30-16:30"] }, { day: giorno(2), slots: [] }] : { message: "no" } });
  });
  // parte Android finta per l'aggiornamento
  await ctx.addInitScript(() => { window.chiamate = []; window.Aggiorna = { controlla: () => window.chiamate.push("controlla"), installa: () => window.chiamate.push("installa") }; });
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
  await pg.getByRole("button", { name: "Giorno libero" }).click();
  await pg.getByPlaceholder("Cerca piatto o ingrediente").fill("lasagne");
  ok((await pg.locator(".riga").count()) === 1, "filtro e ricerca");
  await pg.getByRole("button", { name: /Non ho idee/ }).click();
  const a = await pg.locator(".piatto b").innerText();
  await pg.getByRole("button", { name: "Un'altra idea" }).click();
  ok((await pg.locator(".piatto b").innerText()) !== a, "un'altra idea");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-idea.png") });
  await pg.locator("nav").getByText("Spesa").click();
  await pg.locator(".voce input").first().check();
  await pg.reload();
  await pg.locator("nav").getByText("Spesa").click();
  ok(await pg.locator(".voce input").first().isChecked(), "spunte salvate");
  await pg.screenshot({ path: path.join(os.tmpdir(), "p-spesa.png") });

  stato = 400;
  await pg.locator("nav").getByText("Oggi").click();
  await pg.reload();
  await pg.getByText("Il codice non è più valido").waitFor();
  ok((await testo()).includes("12:30–16:30"), "codice revocato: avvisa e tiene gli ultimi turni");
  await pg.getByRole("button", { name: "Opzioni" }).click();
  await pg.getByRole("button", { name: "Scollega" }).click();
  ok(await pg.evaluate(() => JSON.parse(localStorage.getItem("pasti-chiave")) === "" && localStorage.getItem("pasti-turni") === "{}"), "scollega cancella codice e turni");
  await pg.getByText("Crediti foto").click();
  ok((await testo()).includes("CC BY-SA"), "crediti");
  const rotte = await pg.evaluate(async () => { const l = [...document.images]; l.forEach((i) => (i.loading = "eager")); await Promise.all(l.map((i) => i.decode().catch(() => {}))); return l.filter((i) => !i.naturalWidth).length; });
  ok(rotte === 0, "foto presenti");

  await pg.reload();
  await pg.waitForFunction(() => window.chiamate.length > 0, null, { timeout: 5000 }).catch(() => {});
  ok((await pg.evaluate(() => window.chiamate.join())) === "controlla", "all'avvio controlla gli aggiornamenti");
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
