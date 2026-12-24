// PC: la versione nuova si scarica da sola e compare la finestra «Riavvia ora» (programma Tauri finto).
const { openApp, checker } = require("./harness.cjs");
const crypto = require("crypto");
module.exports = async function () {
  const c = checker("aggiornamento PC");
  const exe = Buffer.from("MZ programma finto di prova");
  const a = await openApp({
    port: 8798, viewport: { width: 1200, height: 800 },
    init: () => {
      window.chiamate = [];
      window.__TAURI_INTERNALS__ = { invoke: async (cmd) => { window.chiamate.push(cmd); return cmd === "install_update" ? true : null; }, transformCallback: () => 0, metadata: { currentWindow: { label: "main" }, currentWebview: { label: "main" } } };
    },
    rotte: async (ctx) => {
      await ctx.route("https://raw.githubusercontent.com/**", (r) => r.request().url().includes("version.json")
        ? r.fulfill({ headers: { "access-control-allow-origin": "*" }, json: { build: 999, version: "1.0.999", exe_sha256: crypto.createHash("sha256").update(exe).digest("hex"), exe_firma: "firma-finta" } })
        : r.fulfill({ headers: { "access-control-allow-origin": "*" }, body: exe }));
    },
  });
  try {
    await a.page.getByText("La versione 1.0.999 è pronta").waitFor({ timeout: 20000 }).catch(() => {});
    c.check("compare la finestra", await a.page.getByText("La versione 1.0.999 è pronta").count(), 1);
    await a.page.getByRole("button", { name: "Riavvia ora" }).click(); await a.page.waitForTimeout(500);
    c.check("il tasto riavvia", await a.page.evaluate(() => window.chiamate.includes("restart_app")), true);
  } finally { await a.close(); }
  return c.ok;
};
