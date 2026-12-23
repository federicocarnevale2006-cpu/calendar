// Promemoria fissi delle sessioni di D&D: giorno prima alle 8, 8 ore, 4 ore, 1 ora, 15 minuti.
const { checker } = require("./harness.cjs");
const path = require("path");
module.exports = async function () {
  const c = checker("promemoria sessioni");
  const out = require("esbuild").buildSync({ entryPoints: [path.join(__dirname, "..", "src", "sessions.ts")], bundle: true, format: "cjs", write: false }).outputFiles[0].text;
  const m = { exports: {} }; new Function("module", "exports", out)(m, m.exports);
  const f = m.exports.sessionReminders;
  // lunedi' 21 dicembre 2026 ore 20:00 -> il giorno prima (domenica 20) alle 8 = 36 ore = 2160 minuti
  c.check("sera 20:00", f(new Date(2026, 11, 21, 20, 0)), [15, 60, 240, 480, 2160]);
  c.check("pomeriggio 15:30", f(new Date(2026, 11, 21, 15, 30)), [15, 60, 240, 480, 1890]);
  c.check("mattina 07:00 (8 ore prima = la sera prima)", f(new Date(2026, 11, 21, 7, 0)), [15, 60, 240, 480, 1380]);
  // cambio ora legale (25 ottobre 2026): i minuti si calcolano sull'orologio reale, non su 24h fisse
  const a = f(new Date(2026, 9, 25, 20, 0)).pop();
  c.check("cambio d'ora: giorno prima alle 8", new Date(new Date(2026, 9, 25, 20, 0).getTime() - a * 60000).getHours(), 8);
  return c.ok;
};
