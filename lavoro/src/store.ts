// Tutto resta sul telefono (memoria privata dell'app). Dal server si leggono SOLO i turni, con la chiave di sola lettura.
import { signal } from "@preact/signals";
import { NOMI } from "./copia";
import { firma } from "./conferme";
import { Correzione, PAGA_INIZIALE, Paga, Giorno, giorno, giorniDi, spostaMese, ymd } from "./ore";
import type { Anagrafica, Busta } from "./busta";

export const SUPABASE_URL = "https://ittsmkvywqnoqyugfckh.supabase.co";
export const SUPABASE_KEY = "sb_publishable_XGU1Aw_MuNkJV67cp1wLoQ_FATnQfLJ";      // chiave pubblica, fatta per stare nelle app
const ASSENZE = ["malattia", "sciopero", "ferie", "permesso"];
export const CHIAVE_OK = /^tl_[0-9a-f]{48}$/;

function salvato<T>(nome: string, vuoto: T) {
  let v = vuoto;
  try { const s = localStorage.getItem("lavoro-" + nome); if (s) v = JSON.parse(s) as T; } catch { /* dati rovinati: si riparte */ }
  const sig = signal<T>(v);
  return { get value() { return sig.value; }, set value(x: T) { sig.value = x; try { localStorage.setItem("lavoro-" + nome, JSON.stringify(x)); } catch { errore.value = "Memoria piena: dato non salvato."; } } };
}
export const errore = signal("");
export const prova = signal(false);                    // scheda di prova: non salva niente
export const chiave = salvato<string>("chiave", "");
export const turni = salvato<Record<string, string[]>>("turni", {});
export const motivi = salvato<Record<string, string>>("motivi", {});           // malattia, sciopero... scritti nella mail
export const correzioni = salvato<Record<string, Correzione>>("correzioni", {});
export const paga = salvato<Paga>("paga", PAGA_INIZIALE);
if (paga.value.percNotte === undefined) paga.value = { ...paga.value, percNotte: PAGA_INIZIALE.percNotte };   // salvata prima della 1.0.11
export const oreGiorno = salvato<number>("ore-giorno", 4);
export const anagrafica = salvato<Anagrafica>("anagrafica", { dipendente: "", azienda: "", matr: "", contratto: "", telefono: "", riferimento: "", assunzione: "", ccnl: "", sede: "" });
export const buste = salvato<Busta[]>("buste", []);
export const modulo = salvato<string>("modulo", "");
export const firmaMia = salvato<string>("firma", "");                        // PNG disegnato dall'utente; fuori dalle copie di sicurezza
export const promemoria = salvato<boolean>("promemoria", true);
export const chiedi = salvato<boolean>("chiedi", true);                       // notifica giornaliera
export const chiediRiposi = salvato<boolean>("chiedi-riposi", true);
export const chiediDal = salvato<string>("conferme-dal", "");                  // prima di questo giorno non si chiede
if (!chiediDal.value) chiediDal.value = ymd(new Date());
export const mostraOre = salvato<boolean>("mostra-ore", false);             // orari scritti nella notifica
export const ultimaCopia = salvato<string>("ultima-copia", "");
// copia online: sale e chiave ricavata dalla password (la password non viene salvata)
export type Nuvola = { s: string; k: string; impronta: string; il: number; r?: boolean } | null;
export const nuvola = salvato<Nuvola>("nuvola", null);
export const nuvolaDaScegliere = salvato<boolean>("nuvola-nuova", false);
/** Scrive direttamente in memoria, senza avviare la copia: la pagina viene ricaricata subito dopo un recupero. */
export function scriviNuvola(n: Nuvola, daScegliere: boolean) {
  localStorage.setItem("lavoro-nuvola", JSON.stringify(n));
  localStorage.setItem("lavoro-nuvola-nuova", JSON.stringify(daScegliere));
}
export const aggiornato = salvato<number>("aggiornato", 0);

export const giorniMese = (mese: string): Giorno[] => giorniDi(mese).map((d) => giorno(d, turni.value[d], correzioni.value[d], { oreGiorno: oreGiorno.value }, motivi.value[d]));

/** Legge un mese di turni. I giorni che il server non ha restano come erano. */
export async function leggiTurni(mese: string): Promise<void> {
  const k = chiave.value;
  if (!k) return;
  try {
    const g = giorniDi(mese);
    const r = await fetch(`${SUPABASE_URL}/rest/v1/rpc/work_days`, {
      method: "POST", headers: { apikey: SUPABASE_KEY, "Content-Type": "application/json" }, body: JSON.stringify({ p_key: k, p_from: g[0], p_to: g[g.length - 1] }),
    });
    if (!r.ok) { errore.value = r.status === 400 ? "Il codice non è più valido: creane uno nuovo nel Calendario." : "Turni non letti, riprovo più tardi."; return; }
    const righe = (await r.json()) as { day: string; slots: string[] | null; kind?: string | null }[];
    if (chiave.value !== k) return;                                                   // scollegato nel frattempo
    const t = { ...turni.value };
    const m = { ...motivi.value };
    for (const x of righe) {
      if (!/^\d{4}-\d\d-\d\d$/.test(x.day) || !Array.isArray(x.slots)) continue;
      t[x.day] = x.slots.map(String);
      if (x.kind && ASSENZE.includes(x.kind)) m[x.day] = x.kind; else delete m[x.day];
    }
    motivi.value = m;
    turni.value = t;
    aggiornato.value = Date.now();
    errore.value = "";
  } catch { errore.value = "Senza rete: uso gli ultimi turni salvati."; }
}
/** «Coincide»: l'orario di quel giorno resta fermo, anche se poi la mail cambia. */
export function conferma(g: Giorno): void {
  if (g.tipo === "ignoto") return;
  const fasce = g.tipo === "lavoro" || g.tipo === "extra" ? turni.value[g.day] ?? [] : [];
  correzioni.value = { ...correzioni.value, [g.day]: { tipo: g.tipo, fasce, confermato: true } };
}
export const riposo = (day: string) => { correzioni.value = { ...correzioni.value, [day]: { tipo: "riposo", fasce: [] } }; };
/** Conferme date dal tasto della notifica: valgono solo se il turno e' ancora quello mostrato. */
export function applicaConfermati(voci: string[]): void {
  for (const v of voci) {
    const d = v.match(/^(\d{4})(\d\d)(\d\d):/);
    if (!d) continue;
    const day = `${d[1]}-${d[2]}-${d[3]}`, g = giorniMese(day.slice(0, 7)).find((x) => x.day === day);
    if (g && !g.corretto && firma(g) === v) conferma(g);
  }
}
export function perLaCopia(): Record<string, unknown> {
  const out: Record<string, unknown> = {};
  const tutti = { turni, motivi, correzioni, paga, "ore-giorno": oreGiorno, anagrafica, buste, modulo, promemoria, chiedi, "chiedi-riposi": chiediRiposi, "conferme-dal": chiediDal, "mostra-ore": mostraOre };
  for (const n of NOMI) out[n] = tutti[n].value;
  return out;
}
/** Sostituisce i dati dell'app con quelli della copia (gia' controllati). Poi si ricarica la pagina. */
export function ripristina(d: Record<string, unknown>): void {
  for (const n of NOMI) if (n in d) localStorage.setItem("lavoro-" + n, JSON.stringify(d[n]));
}
export const meseOra = () => ymd(new Date()).slice(0, 7);
export const mesePrima = () => spostaMese(meseOra(), -1);
