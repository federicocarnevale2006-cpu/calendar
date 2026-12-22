// La regola di sicurezza della finestra del PC (CSP, scritta in tauri.conf.json): con quella regola attiva l'app deve funzionare
// (si apre, mostra gli eventi, si apre e si salva un evento, impostazioni) senza che nulla venga bloccato.
const { openApp, checker, ev } = require("./harness.cjs");
const fs = require("fs"), path = require("path");
module.exports = async function () {
  const c = checker("regola di sicurezza PC");
  const csp = JSON.parse(fs.readFileSync(path.join(__dirname, "..", "src-tauri", "tauri.conf.json"), "utf8")).app.security.csp;
  c.check("la regola esiste", typeof csp === "string" && csp.includes("default-src 'self'"), true);
  c.check("niente script esterni ne' eval", /unsafe-eval|script-src[^;]*(unsafe-inline|\*|https:)/.test(csp), false);
  const a = await openApp({ port: 8797, csp, db: { events: [ev("e1", "Dentista", 12, "2026-10-05T10:00:00Z")] } });
  try {
    await a.page.click('button[aria-label="Nuovo evento"]'); await a.page.waitForTimeout(500);
    await a.page.fill('input[placeholder="Titolo"]', "Con regola attiva");
    await a.page.click('button:has-text("Salva")'); await a.page.waitForTimeout(2500);
    c.check("evento salvato sul server", a.db.writes.some((w) => w.table === "events" && w.row.title === "Con regola attiva"), true);
    await a.page.click('button[aria-label="Menu"]'); await a.page.waitForTimeout(400);
    await a.page.click("text=Impostazioni"); await a.page.waitForTimeout(800);
    c.check("impostazioni si aprono", await a.page.locator("text=Copia di sicurezza").count() > 0, true);
    c.check("nulla bloccato dalla regola", a.csperr, []);
    c.check("nessun errore", a.errors, []);
  } finally { await a.close(); }
  return c.ok;
};
