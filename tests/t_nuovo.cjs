// L'evento che arriva dalle Note: indirizzo controllato, valori strani scartati.
const { checker } = require("./harness.cjs");
const path = require("path");
module.exports = async function () {
  const c = checker("evento dalle Note");
  const out = require("esbuild").buildSync({ entryPoints: [path.join(__dirname, "..", "src", "nuovo.ts")], bundle: true, format: "cjs", write: false }).outputFiles[0].text;
  const m = { exports: {} }; new Function("module", "exports", out)(m, m.exports);
  const f = m.exports.parseNewLink, q = (r) => r && [r.title, r.start.getDate(), r.start.getHours(), r.start.getMinutes(), r.allDay];
  c.check("con ora", q(f("calendario://nuovo?t=Cena%20%26%20co&g=2027-01-02&h=20:30")), ["Cena & co", 2, 20, 30, false]);
  c.check("tutto il giorno", q(f("calendario://nuovo?t=x&g=2027-01-02")), ["x", 2, 9, 0, true]);
  c.check("il + del widget", f("calendario://nuovo"), null);
  c.check("data impossibile", f("calendario://nuovo?g=2027-02-31"), null);
  c.check("ora impossibile", f("calendario://nuovo?g=2027-01-02&h=25:00"), null);
  c.check("altro indirizzo", f("https://nuovo?g=2027-01-02"), null);
  return c.ok;
};
