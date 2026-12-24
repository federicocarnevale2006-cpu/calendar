// Script dei turni: legge la tabella della mail e manda al server solo data, riposo e fasce orarie.
const fs = require("fs"), path = require("path"), vm = require("vm");
const { checker } = require("./harness.cjs");
module.exports = async function () {
  const c = checker("turni");
  const src = fs.readFileSync(path.join(__dirname, "..", "src", "gmailScript.ts"), "utf8");
  const tpl = src.match(/String\.raw`([\s\S]*?)`;/)[1].replace("__PROMEMORIA__", "1440");
  const mail = "<table><tr><td>Mon 02/11/2026</td><td>XY</td><td>Riposo</td></tr>"
    + "<tr><td>Tue 03/11/2026</td><td>XY</td><td>14:00-18:00</td><td>09:30-13:30</td></tr>"
    + "<tr><td>Wed 04/11/2026</td><td>XY</td><td>8:00 - 12:00</td><td>12:30 – 16:30</td></tr></table><p>Ufficio aperto 09:00-17:00</p>";
  const inviati = [], props = {};
  let codice = 500, richieste = 0;
  const msg = (id, at) => ({ id, internalDate: at, payload: { headers: [{ name: "From", value: "a@example.com" }], mimeType: "text/html", body: { data: mail } } });
  const ctx = {
    Gmail: { Users: { Messages: { list: () => ({ messages: [{ id: "b" }, { id: "a" }] }), get: (_, id) => msg(id, id === "a" ? "1" : "2") } } },
    PropertiesService: { getScriptProperties: () => ({ getProperty: (k) => props[k], setProperty: (k, v) => { props[k] = v; } }) },
    Utilities: { newBlob: (d) => ({ getDataAsString: () => d }), base64DecodeWebSafe: (d) => d },
    UrlFetchApp: { fetch: (_, o) => { richieste++; if (codice === 200) inviati.push(JSON.parse(o.payload)); return { getResponseCode: () => codice, getContentText: () => "" }; } },
    Logger: { log() {} },
  };
  vm.createContext(ctx);
  vm.runInContext(tpl.replace('"__MITTENTE__"', '"a@example.com"'), ctx);
  ctx.controllaTurni();
  c.check("se il server non risponde si ferma alla prima mail", [richieste, JSON.parse(props.fatte3)], [1, []]);
  codice = 200; ctx.controllaTurni();
  c.check("poi le manda tutte", JSON.parse(props.fatte3), ["a", "b"]);
  c.check("date, riposi e fasce in ordine", inviati[0].p_days, [
    { date: "2026-11-02", rest: true, slots: [] },
    { date: "2026-11-03", rest: false, slots: ["09:30-13:30", "14:00-18:00"] },
    { date: "2026-11-04", rest: false, slots: ["08:00-12:00", "12:30-16:30"] },
  ]);
  const testo = ctx.leggiTurni("", "Thu 05/11/2026 XY 08:00-12:00 per informazioni chiamare 09:00-17:00");
  c.check("gli orari in fondo al testo non contano", testo[0].slots, ["08:00-12:00"]);
  const notte = ctx.leggiTurni("", "Mon 28/12/2026 XY 20:00-24:00\nTue 29/12/2026 XY 09:00-13:00 20:00 - 24:00");
  c.check("turno che finisce alle 24:00", notte.map((g) => g.slots), [["20:00-00:00"], ["09:00-13:00", "20:00-00:00"]]);
  const strano = ctx.leggiTurni("", "Wed 30/12/2026 XY 22:00-26:00");
  c.check("un orario che non si capisce non diventa un giorno libero", [strano[0].rest, "slots" in strano[0]], [false, false]);
  return c.ok;
};
