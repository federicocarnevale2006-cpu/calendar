// «Giorno speciale» (compleanno, anniversario): un tocco imposta tutto il giorno, ogni anno, colore rosa e avvisi in anticipo.
const { openApp, checker } = require("./harness.cjs");
module.exports = async function () {
  const c = checker("giorno speciale");
  const a = await openApp({ port: 8798, db: { events: [] } });
  try {
    await a.page.click('button[aria-label="Nuovo evento"]'); await a.page.waitForTimeout(500);
    await a.page.fill('input[placeholder="Titolo"]', "Compleanno di Marco");
    await a.page.click('button:has-text("Dettagli")'); await a.page.waitForTimeout(500);
    await a.page.click('button[aria-label="Giorno speciale"]'); await a.page.waitForTimeout(400);
    c.check("segnato come impostato", await a.page.locator("text=Impostato: tutto il giorno").count() > 0, true);
    await a.page.click('button:has-text("Salva")'); await a.page.waitForTimeout(2500);
    const r = a.db.writes.filter((w) => w.table === "events").map((w) => w.row).find((x) => x.title === "Compleanno di Marco");
    c.check("tutto il giorno", r?.all_day, true);
    c.check("ogni anno", /FREQ=YEARLY/.test(r?.rrule || ""), true);
    c.check("colore rosa", r?.color, "#ec4899");
    c.check("avvisi: giorno stesso, 1 giorno, 1 settimana", (r?.reminders || []).slice().sort((x, y) => x - y), [0, 1440, 10080]);
    c.check("nessun errore", a.errors, []);
  } finally { await a.close(); }
  return c.ok;
};
