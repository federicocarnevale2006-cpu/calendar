// Copia di sicurezza: il file non contiene segreti, il ripristino AGGIUNGE soltanto e rifiuta i file strani.
const { openApp, checker, ev } = require("./harness.cjs");
const fs = require("fs");
module.exports = async function () {
  const c = checker("copia di sicurezza");
  const T = "2026-10-05T10:00:00Z";
  const a = await openApp({ port: 8795, db: { events: [ev("e1", "Dentista", 12, T), ev("e2", "Cena", 13, T, { main: true }), ev("e3", "Tolto", 14, T, { deleted: true })] } });
  let file;
  try {
    await a.page.click('button[aria-label="Menu"]'); await a.page.waitForTimeout(400); await a.page.click("text=Impostazioni"); await a.page.waitForTimeout(800);
    const [dl] = await Promise.all([a.page.waitForEvent("download"), a.page.click("text=Copia di sicurezza")]);
    file = "/tmp/copia_prova.json"; fs.copyFileSync(await dl.path(), file);
    const txt = fs.readFileSync(file, "utf8"), j = JSON.parse(txt);
    c.check("nome del file", /^calendario-\d{4}-W\d\d\.json$/.test(dl.suggestedFilename()), true);
    c.check("eventi (senza quello tolto)", j.eventi.map((e) => e.title).sort(), ["Cena", "Dentista"]);
    c.check("evento principale conservato", j.eventi.find((e) => e.title === "Cena").main, true);
    c.check("nessun segreto/identita'", /user_id|prova@example|tok|password|refresh|11111111-1111/.test(txt), false);
    c.check("nessun errore", a.errors, []);
  } finally { await a.close(); }

  // ripristino in un'app con un solo evento gia' presente (e1) e uno tolto da te (e2): torna e2, e1 non si tocca
  const b = await openApp({ port: 8796, db: { events: [ev("e1", "Dentista MODIFICATO", 12, T), ev("e2", "Cena", 13, T, { deleted: true })] } });
  try {
    await b.page.click('button[aria-label="Menu"]'); await b.page.waitForTimeout(400); await b.page.click("text=Impostazioni"); await b.page.waitForTimeout(800);
    b.db.writes.length = 0;
    await b.page.setInputFiles('input[aria-label="Ripristina da una copia"]', file);
    await b.page.waitForTimeout(3000);
    const w = b.db.writes.filter((x) => x.table === "events");
    c.check("scritto solo l'evento mancante", w.map((x) => x.row.id), ["e2"]);
    c.check("e1 (modificato da te) intatto", b.db.events.find((x) => x.id === "e1").title, "Dentista MODIFICATO");
    c.check("nessuna cancellazione", b.db.writes.filter((x) => x.del).length, 0);

    // file strano: rifiutato, niente scritto
    b.db.writes.length = 0;
    fs.writeFileSync("/tmp/strano.json", JSON.stringify({ app: "altro", eventi: [{ id: "x", title: "x" }] }));
    await b.page.setInputFiles('input[aria-label="Ripristina da una copia"]', "/tmp/strano.json");
    await b.page.waitForTimeout(1500);
    c.check("file non valido: niente scritto", b.db.writes.length, 0);
    fs.writeFileSync("/tmp/strano2.json", "{non json");
    await b.page.setInputFiles('input[aria-label="Ripristina da una copia"]', "/tmp/strano2.json");
    await b.page.waitForTimeout(1500);
    c.check("testo rotto: niente scritto", b.db.writes.length, 0);
    c.check("nessun errore", b.errors, []);
  } finally { await b.close(); }
  // copia di Pasti sul PC: si scrive cosi' com'e' (cifrata), solo se e' cambiata
  const { build } = await import("rolldown");
  const out = require("path").join(require("os").tmpdir(), "pasti-pc.mjs");
  await build({ input: require("path").join(__dirname, "..", "src", "backup.ts"), output: { file: out, format: "esm" }, platform: "browser", external: (id) => id === "./store", logLevel: "silent" });
  fs.writeFileSync(out, fs.readFileSync(out, "utf8").replace(/^import .* from ["']\.\/store["'];?$/m, "const cals={},evMap={},isHoliday=0,saveCal=0,saveEvent=0,settings={};"));
  const { pastiBackup } = await import("file://" + out);
  const scritti = [], mem = {};
  global.localStorage = { getItem: (k) => mem[k] ?? null, setItem: (k, v) => { mem[k] = v; } };
  try {
    const riga = { data: '{"v":1}', updated_at: "2026-12-24T10:00:00Z" }, w = async (n, j) => { scritti.push([n, j]); return n; };
    const esiti = [await pastiBackup(async () => null, w), await pastiBackup(async () => riga, w), await pastiBackup(async () => riga, w)];
    c.check("copia di Pasti sul PC: scritta una volta", [esiti, scritti], [["vuoto", "fatto", "gia"], [["calendario-pasti-2026-W52.json", '{"v":1}']]]);
  } finally { delete global.localStorage; }
  return c.ok;
};
