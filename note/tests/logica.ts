import { trovaData } from "../src/date";
import { trovaLink } from "../src/link";
import { controlla, disponi, filtra, inLista, inTesto, nuova, riordina, vuota } from "../src/modello";
import { cifra, decifra } from "../src/copia";

export default async function (check: (nome: string, ok: boolean, extra?: unknown) => void) {
  const sab = new Date(2026, 11, 26, 11, 0);                          // sabato 26/12/2026
  const d = (t: string, quando = sab) => { const r = trovaData(t, quando); return r ? r.giorno + (r.ora ? " " + r.ora : "") : null; };
  const casi: [string, string | null][] = [
    ["Dentista sabato alle 10", "2027-01-02 10:00"], ["sabato prossimo cena", "2027-01-02"], ["tra tre sabati", "2027-01-16"], ["fra 2 sabati alle 21", "2027-01-09 21:00"],
    ["Lunedì riunione", "2026-12-28"], ["lunedi alle 8 e mezza", "2026-12-28 08:30"], ["il prossimo venerdì", "2027-01-01"], ["domani alle 18:45", "2026-12-27 18:45"],
    ["dopodomani", "2026-12-28"], ["stasera alle 9 di sera", "2026-12-26 21:00"], ["oggi a mezzogiorno", "2026-12-26 12:00"],
    ["il 15 gennaio visita", "2027-01-15"], ["il 27 dicembre", "2026-12-27"], ["sabato 9 gennaio alle 20.30", "2027-01-09 20:30"], ["entro il 3/2", "2027-02-03"],
    ["pago il 15", "2027-01-15"], ["sabato 9, pizza", "2027-01-09"], ["tra una settimana", "2027-01-02"], ["tra 3 giorni", "2026-12-29"], ["tra un mese", "2027-01-26"],
    ["Comprare latte e pane", null], ["1/2 kg di farina", null], ["sconto del 15% il 20% in più", null], ["ogni sabato palestra", null], ["sabato scorso ero stanco", null],
    ["il 31 febbraio", null],
    ["Il 29 ho il dentista", "2026-12-29"], ["il 29 alle 10 visita medica", "2026-12-29 10:00"], ["giorno 29 devo andare in posta", "2026-12-29"], ["l'11 pago la rata", "2027-01-11"],
    ["il 30 porto la macchina", "2026-12-30"], ["il 15 per cento", null], ["il 20 % di sconto", null], ["il 3 kg costa meno", null], ["il 2,5 non basta", null], ["sono alle 10 di 15 esercizi", null], ["Wi-Fi 451299960", null], ["la domenicale", null], ["oggigiorno", null],
    ["venerdì e poi sabato", "2027-01-01"],
  ];
  for (const [t, atteso] of casi) check(`data: ${t}`, d(t) === atteso, d(t));
  check("data: di venerdì, «sabato» è domani", d("sabato", new Date(2027, 0, 1, 9)) === "2027-01-02");
  check("data: la chiave non cambia col passare dei giorni", trovaData("sabato alle 10", sab)!.chiave === trovaData("sabato alle 10", new Date(2026, 11, 28))!.chiave);

  const l1 = (t: string) => trovaLink(t).map((x) => x.url).join(" ");
  for (const [t, atteso] of [["vai su https://esempio.it/a?b=1.", "https://esempio.it/a?b=1"], ["www.esempio.com,", "https://www.esempio.com/"], ["buste.esempio.it/", "https://buste.esempio.it/"],
    ["mario.rossi@esempio.it", ""], ["https://banca.it@cattivo.it", ""], ["javascript:alert(1)", ""], ["file:///x", ""], ["relazione.docx e 2.5", ""]] as const)
    check("link: " + t, l1(t) === atteso, l1(t));
  const a = { ...nuova(), titolo: "Caffè", etichette: ["Casa"], modificata: 2 }, b = { ...nuova(true), voci: [{ t: "latte", fatto: true }], archiviata: true, modificata: 3 };
  check("vuota", vuota(nuova()) && !vuota(a) && !vuota(b));
  check("filtro: note senza archivio", filtra([a, b], { t: "note" }, "").length === 1);
  check("filtro: la ricerca guarda anche in archivio e ignora gli accenti", filtra([a, b], { t: "note" }, "latte").length === 1 && filtra([a, b], { t: "note" }, "caffe")[0] === a);
  check("filtro: etichetta e cestino", filtra([a, b], { t: "etichetta", nome: "Casa" }, "").length === 1 && filtra([{ ...a, cestino: true }], { t: "note" }, "").length === 0);
  const tre = [1, 2, 3].map((i) => ({ ...nuova(), id: "nota0000000" + i, ordine: 10 }));
  const r2 = riordina(tre, [[tre[2].id, tre[0].id, tre[1].id]]);
  check("riordino anche con posti uguali", filtra(r2, { t: "note" }, "").map((n) => n.id.slice(-1)).join("") === "312");
  const colonne = (n: typeof tre) => disponi(filtra(n, { t: "note" }, "")).map((c) => c.map((x) => x.id.slice(-1)).join("")).join("|");
  const r3 = riordina(tre, [[], [tre[1].id, tre[0].id, tre[2].id]]);
  check("colonne: restano dove le metti, anche tutte da una parte", colonne(r3) === "|213", colonne(r3));
  const n4 = { ...nuova(), id: "nota00000004", ordine: 1e15 }, n5 = { ...nuova(), id: "nota00000005", ordine: 2e15 };
  check("colonne: le note nuove vanno dove ce ne sono meno", colonne([...r3, n4]) === "4|213" && colonne([...r3, n4, n5]) === "54|213", colonne([...r3, n4, n5]));
  const l = inLista({ ...nuova(), testo: "uno\n\ndue" });
  check("da testo a lista e ritorno", l.voci!.length === 2 && inTesto(l).testo === "uno\ndue");
  check("forma: le note buone passano", controlla([a, b]).length === 2);
  for (const [nome, cattiva] of [["colore", { ...a, colore: 99 }], ["foto con percorso", { ...a, foto: ["../../x"] }], ["id doppio", null], ["manca testo", { ...a, testo: 3 }]] as const) {
    let no = false; try { controlla(cattiva ? [cattiva] : [a, a]); } catch { no = true; } check("forma: rifiuta " + nome, no);
  }
  const file = await cifra({ note: [a, b], foto: { abcdef123456: "aGVsbG8=" } }, "password-lunga");
  check("copia: non si legge senza password", !new TextDecoder().decode(file).includes("Caff"));
  const r = await decifra(file, "password-lunga");
  check("copia: torna uguale", r.note.length === 2 && r.note[0].titolo === "Caffè" && r.foto.abcdef123456 === "aGVsbG8=");
  for (const [nome, f, p] of [["password sbagliata", file, "altra-password"], ["file toccato", file.map((x, i) => i === 50 ? x ^ 1 : x), "password-lunga"]] as const) {
    let no = false; try { await decifra(f, p); } catch { no = true; } check("copia: rifiuta " + nome, no);
  }
}
