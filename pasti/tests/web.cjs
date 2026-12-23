// Prove della versione web per iPhone (pasti/dist compilata con VITE_RICETTE=1 VITE_WEB=1): pagina installabile,
// regole strette, e funzionamento SENZA RETE dopo il primo caricamento. Se una non passa, la pagina non esce.
const http = require("http"), fs = require("fs"), path = require("path");
const pw = require("playwright"), chromium = pw[process.env.BROWSER || "chromium"];
const DIST = path.join(__dirname, "..", "dist");
let fallite = 0, fatte = 0;
const ok = (c, n) => { fatte++; if (!c) { fallite++; console.log("ERR " + n); } };

(async () => {
  const html = fs.readFileSync(path.join(DIST, "index.html"), "utf8");
  ok(/connect-src 'none'/.test(html) && !/supabase/i.test(html), "regole: nessun collegamento ad altri indirizzi");
  ok(/rel="manifest"/.test(html) && /apple-touch-icon/.test(html) && /apple-mobile-web-app-capable/.test(html), "installabile da Safari");
  const man = JSON.parse(fs.readFileSync(path.join(DIST, "manifest.webmanifest"), "utf8"));
  ok(man.display === "standalone" && man.start_url === "./" && man.icons.length >= 2 && man.icons.every((i) => fs.existsSync(path.join(DIST, i.src))), "manifest e icone");
  ok(fs.existsSync(path.join(DIST, "icone", "icona-180.png")), "icona per iPhone");
  const sw = fs.readFileSync(path.join(DIST, "sw.js"), "utf8");
  const file = JSON.parse(sw.match(/const FILE = (\[.*\]);/)[1]);
  ok(file.length > 80 && file.every((f) => f === "./" || fs.existsSync(path.join(DIST, f))), "il service worker elenca solo file che esistono");
  ok(file.filter((f) => f.startsWith("foto/")).length === Object.keys(require("../src/foto.json")).length, "tutte le foto restano sul telefono");
  ok(!/fetch\(/.test(sw.replace(/addEventListener\("fetch"/, "")), "il service worker non scarica da internet oltre al suo elenco");

  const TIPI = { ".js": "text/javascript", ".css": "text/css", ".html": "text/html", ".jpg": "image/jpeg", ".png": "image/png", ".webmanifest": "application/manifest+json" };
  const srv = http.createServer((q, r) => {
    let p = path.join(DIST, decodeURIComponent(q.url.split("?")[0]));
    if (!p.startsWith(DIST + path.sep) || !fs.existsSync(p) || fs.statSync(p).isDirectory()) p = path.join(DIST, "index.html");
    r.writeHead(200, { "Content-Type": TIPI[path.extname(p)] || "application/octet-stream" }); r.end(fs.readFileSync(p));
  }).listen(8797);
  const browser = await chromium.launch(), ctx = await browser.newContext({ viewport: { width: 390, height: 844 } });
  const fuori = [], errori = [];
  await ctx.route("**/*", (route) => { const u = route.request().url(); if (u.startsWith("http://localhost:8797/")) return route.continue(); fuori.push(u); return route.abort(); });
  const pg = await ctx.newPage();
  pg.on("pageerror", (e) => errori.push(String(e)));
  pg.on("console", (m) => { if (m.type() === "error") errori.push(m.text()); });
  await pg.goto("http://localhost:8797/");
  await pg.locator(".piatto").first().waitFor();
  await pg.evaluate(() => navigator.serviceWorker.ready);
  await pg.reload(); await pg.locator(".piatto").first().waitFor();
  const nome = await pg.locator(".piatto b").first().innerText();

  // senza rete: l'app si riapre, con ricette, foto e menu
  await ctx.setOffline(true);
  await pg.reload(); await pg.locator(".piatto").first().waitFor();
  ok(/pranzo a casa/i.test(await pg.locator("main").innerText()), "senza rete: si riapre");
  ok((await pg.locator(".piatto b").first().innerText()) === nome, "senza rete: stesso menu");
  await pg.locator("nav").getByText("Ricette").click();
  await pg.locator(".riga img").first().waitFor();
  ok(await pg.locator(".riga img").first().evaluate((i) => i.complete && i.naturalWidth > 0), "senza rete: le foto ci sono");
  await pg.locator(".riga").first().click();
  ok((await pg.locator("main").innerText()).includes("Ingredienti"), "senza rete: si apre una ricetta");
  await pg.goBack();
  await pg.locator("nav").getByText("Spesa").click();
  await pg.locator(".voce input").first().click();
  await pg.reload(); await pg.locator("nav").waitFor();
  await pg.locator("nav").getByText("Spesa").click();
  ok((await pg.locator(".voce input:checked").count()) === 1, "senza rete: le spunte restano salvate");
  // il tasto Condividi usa il menu del telefono (iPhone) e non manda niente da solo
  await pg.evaluate(() => { window.cond = []; navigator.share = async (d) => { window.cond.push(d.text); }; });
  await pg.getByRole("button", { name: "Condividi la lista" }).click();
  ok((await pg.evaluate(() => window.cond)).length === 1 && (await pg.evaluate(() => window.cond[0])).startsWith("Spesa"), "Condividi apre il menu del telefono");
  await ctx.setOffline(false);

  ok(fuori.length === 0, "nessuna richiesta fuori dall'app: " + fuori.join(","));
  ok(errori.length === 0, "nessun errore: " + errori.join(" | "));
  await browser.close(); srv.close();
  console.log(fallite ? `${fallite} PROVE WEB FALLITE su ${fatte}` : `TUTTE LE PROVE WEB OK (${fatte})`);
  process.exit(fallite ? 1 : 0);
})().catch((e) => { console.log("ERRORE", e); process.exit(1); });
