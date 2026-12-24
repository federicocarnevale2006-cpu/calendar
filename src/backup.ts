// Copia di sicurezza: un file che resta SOLO sul tuo dispositivo (mai sul server, mai a terzi).
// Dentro ci sono calendari ed eventi e due preferenze innocue. NON ci sono password, chiavi, codici di accesso o indirizzo email.
// Il ripristino AGGIUNGE soltanto quello che manca: non cancella e non sovrascrive niente.
import type { Cal, Ev } from "./model";
import { cals, evMap, isHoliday, saveCal, saveEvent, settings, type MultiMark } from "./store";

export const BACKUP_FORMAT = 1;
const MAX_EVENTS = 100000, MAX_CALS = 500, MAX_BYTES = 50 * 1024 * 1024;

export interface BackupFile {
  app: "calendario"; formato: number; creato: string;
  preferenze: { weekStart: 0 | 1; multiMark: MultiMark };
  calendari: Cal[]; eventi: Ev[];
}

/** «2026-W45» (settimana ISO): il file automatico si chiama cosi' e in una settimana si riscrive lo stesso. */
export function weekId(d: Date): string {
  const t = new Date(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()));
  const dow = t.getUTCDay() || 7;
  t.setUTCDate(t.getUTCDate() + 4 - dow);
  const y = t.getUTCFullYear();
  const w = Math.ceil(((t.getTime() - Date.UTC(y, 0, 1)) / 86400000 + 1) / 7);
  return `${y}-W${String(w).padStart(2, "0")}`;
}
export const backupName = (d: Date) => `calendario-${weekId(d)}.json`;

export function buildBackup(now = new Date()): BackupFile {
  const strip = <T extends { user_id?: string; updated_at?: string }>(x: T): T => { const { user_id: _u, updated_at: _t, ...r } = x as any; return r; };
  const st = settings.value;
  return {
    app: "calendario", formato: BACKUP_FORMAT, creato: now.toISOString(),
    preferenze: { weekStart: st.weekStart === 0 ? 0 : 1, multiMark: st.multiMark },
    calendari: cals.value.filter((c) => !c.deleted).map(strip),
    eventi: [...evMap.value.values()].filter((e) => !e.deleted && !isHoliday(e)).map((e) => strip({ ...e, main: !!e.main })),
  };
}

const isStr = (x: unknown, max = 20000): x is string => typeof x === "string" && x.length <= max;
const isIso = (x: unknown): x is string => isStr(x, 40) && !isNaN(Date.parse(x));

/** Controlla il file riga per riga e tiene solo i campi noti: un file strano o manomesso non puo' inserire altro. */
export function parseBackup(text: string): { cals: Cal[]; evs: Ev[]; prefs: BackupFile["preferenze"] | null; skipped: number } {
  if (text.length > MAX_BYTES) throw new Error("file troppo grande");
  let j: any;
  try { j = JSON.parse(text); } catch { throw new Error("non è un file di copia valido"); }
  if (!j || j.app !== "calendario" || typeof j.formato !== "number" || j.formato > BACKUP_FORMAT) throw new Error("non è una copia del Calendario (o è di una versione più nuova)");
  if (!Array.isArray(j.calendari) || !Array.isArray(j.eventi) || j.calendari.length > MAX_CALS || j.eventi.length > MAX_EVENTS) throw new Error("file non valido");
  let skipped = 0;
  const outC: Cal[] = [], outE: Ev[] = [];
  for (const c of j.calendari) {
    if (!c || !isStr(c.id, 64) || !isStr(c.name, 200) || !isStr(c.color, 20)) { skipped++; continue; }
    outC.push({ id: c.id, name: c.name, color: c.color, visible: c.visible !== false, sort: Number.isFinite(c.sort) ? c.sort : 0, deleted: false });
  }
  for (const e of j.eventi) {
    if (!e || !isStr(e.id, 64) || !isStr(e.title, 2000) || !isIso(e.start_at) || !isIso(e.end_at)) { skipped++; continue; }
    outE.push({
      id: e.id, calendar_id: isStr(e.calendar_id, 64) ? e.calendar_id : null, title: e.title, all_day: !!e.all_day, start_at: e.start_at, end_at: e.end_at,
      tz: isStr(e.tz, 64) ? e.tz : "Europe/Rome", location: isStr(e.location) ? e.location : "", notes: isStr(e.notes, 100000) ? e.notes : "",
      color: isStr(e.color, 20) ? e.color : null, rrule: isStr(e.rrule, 500) ? e.rrule : null,
      exdates: Array.isArray(e.exdates) ? e.exdates.filter((x: unknown) => isStr(x, 10)).slice(0, 5000) : [],
      reminders: Array.isArray(e.reminders) ? e.reminders.filter((x: unknown) => Number.isFinite(x)).slice(0, 20) : [],
      deleted: false, main: !!e.main,
    });
  }
  const p = j.preferenze;
  const prefs = p && (p.weekStart === 0 || p.weekStart === 1) && ["split", "badge", "dots"].includes(p.multiMark) ? { weekStart: p.weekStart as 0 | 1, multiMark: p.multiMark as MultiMark } : null;
  return { cals: outC, evs: outE, prefs, skipped };
}

/** Aggiunge solo cio' che manca (o che avevi tolto): niente viene cancellato o sovrascritto. */
export async function restoreMissing(text: string): Promise<{ addedEvents: number; addedCals: number; alreadyThere: number; skipped: number }> {
  const { cals: bc, evs, skipped } = parseBackup(text);
  let addedCals = 0, addedEvents = 0, alreadyThere = 0;
  const haveCal = new Map(cals.value.map((c) => [c.id, c]));
  for (const c of bc) {
    const h = haveCal.get(c.id);
    if (h && !h.deleted) continue;
    await saveCal(c); addedCals++;
  }
  for (const e of evs) {
    const h = evMap.value.get(e.id);
    if (h && !h.deleted) { alreadyThere++; continue; }
    await saveEvent(e); addedEvents++;
  }
  return { addedEvents, addedCals, alreadyThere, skipped };
}

// ---- copia automatica settimanale (solo app per PC) ---------------------------------------------------------
const LAST = "calendario_backup_last";
export interface LastBackup { week: string; at: string; path: string; n: number }
export function lastBackup(): LastBackup | null {
  try { const j = JSON.parse(localStorage.getItem(LAST) || "null"); return j && typeof j.week === "string" ? j : null; } catch { return null; }
}
/** Una copia a settimana, scritta solo se ci sono dati (mai una copia vuota) e solo dopo che i dati sono stati caricati. */
export async function weeklyBackup(write: (name: string, json: string) => Promise<string>, now = new Date()): Promise<"fatto" | "gia" | "vuoto"> {
  const last = lastBackup();
  if (last && last.week === weekId(now)) return "gia";
  const b = buildBackup(now);
  if (!b.calendari.length && !b.eventi.length) return "vuoto";
  const path = await write(backupName(now), JSON.stringify(b, null, 1));
  try { localStorage.setItem(LAST, JSON.stringify({ week: weekId(now), at: now.toISOString(), path, n: b.eventi.length } satisfies LastBackup)); } catch { /* ok */ }
  return "fatto";
}
export async function backupNow(write: ((name: string, json: string) => Promise<string>) | null, now = new Date()): Promise<string> {
  const b = buildBackup(now), json = JSON.stringify(b, null, 1);
  if (write) {
    const path = await write(backupName(now), json);
    try { localStorage.setItem(LAST, JSON.stringify({ week: weekId(now), at: now.toISOString(), path, n: b.eventi.length } satisfies LastBackup)); } catch { /* ok */ }
    return path;
  }
  const file = new File([json], backupName(now), { type: "application/json" });
  const nav = navigator as Navigator & { canShare?: (d: object) => boolean };
  if (nav.canShare && nav.canShare({ files: [file] })) { await navigator.share({ files: [file], title: "Copia del Calendario" }); return "condivisa"; }
  const a = document.createElement("a"); a.href = URL.createObjectURL(file); a.download = file.name; document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 10000);
  return file.name;
}

// ---- copia di Pasti (gia' cifrata dal telefono: qui non si puo' leggere) --------------------------------------------
const LAST_PASTI = "calendario_backup_pasti";
/** Salva sul PC l'ultima copia di Pasti, se e' cambiata. */
export async function pastiBackup(read: () => Promise<{ data: string; updated_at: string } | null>, write: (name: string, json: string) => Promise<string>): Promise<"fatto" | "gia" | "vuoto"> {
  const r = await read();
  if (!r) return "vuoto";
  try { if (localStorage.getItem(LAST_PASTI) === r.updated_at) return "gia"; } catch { /* si riscrive */ }
  await write(`calendario-pasti-${weekId(new Date(r.updated_at))}.json`, r.data);
  try { localStorage.setItem(LAST_PASTI, r.updated_at); } catch { /* ok */ }
  return "fatto";
}
