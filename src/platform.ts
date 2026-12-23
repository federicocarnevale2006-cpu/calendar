// Differenze fra telefono (Capacitor, Android) e PC (Tauri, Windows). Nel browser semplice tutto questo non fa niente.
import { Capacitor, registerPlugin } from "@capacitor/core";
import { signal } from "@preact/signals";
import { APK_RAW_URL, APK_URL, APP_BUILD, APP_VERSION, EXE_RAW_URL, EXE_URL, SUPABASE_KEY, SUPABASE_URL, VERSION_URL } from "./config";
import { addDays, hm } from "./date";
import type { Occ } from "./model";

export const isAndroid = Capacitor.getPlatform() === "android";
export const isTauri = typeof window !== "undefined" && "__TAURI_INTERNALS__" in window;

function hash(s: string): number {
  let h = 0;
  for (let i = 0; i < s.length; i++) h = (Math.imul(31, h) + s.charCodeAt(i)) | 0;
  return Math.abs(h) % 2000000000;
}

export interface Reminder { id: number; at: Date; title: string; body: string }

const DAYW = ["dom", "lun", "mar", "mer", "gio", "ven", "sab"], MONW = ["gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic"];
/** «Oggi», «Domani» o «lun 3 nov»: il giorno dell'evento visto dal momento dell'avviso (come la parte nativa di Android). */
function dayWord(occ: Date, at: Date): string {
  const a = new Date(at.getFullYear(), at.getMonth(), at.getDate()), b = new Date(occ.getFullYear(), occ.getMonth(), occ.getDate());
  const d = Math.round((b.getTime() - a.getTime()) / 86400000);
  return d === 0 ? "Oggi" : d === 1 ? "Domani" : `${DAYW[b.getDay()]} ${b.getDate()} ${MONW[b.getMonth()]}`;
}
export function remindersFor(occs: Occ[], now: Date): Reminder[] {
  const out: Reminder[] = [];
  for (const o of occs) {
    for (const m of o.ev.reminders || []) {
      const start = o.allDay ? new Date(o.start.getFullYear(), o.start.getMonth(), o.start.getDate(), 9, 0) : o.start;
      const at = new Date(start.getTime() - m * 60000);
      if (at <= now) continue;
      const day = dayWord(o.start, at);
      const ahead = m >= 1440 && m % 1440 === 0 ? (m === 1440 ? "1 giorno" : `${m / 1440} giorni`) : m >= 60 ? (m % 60 ? `${Math.floor(m / 60)} h ${m % 60} min` : `${m / 60} h`) : `${m} min`;
      const when = o.allDay ? `${day} · Tutto il giorno` : m <= 0 ? `Adesso · ${hm(o.start)}` : day !== "Oggi" ? `${day} alle ${hm(o.start)}` : `${hm(o.start)} (fra ${ahead})`;
      out.push({ id: hash(`${o.key}_${m}`), at, title: o.ev.title || "(senza titolo)", body: [when, o.ev.location].filter(Boolean).join(" · ") });
    }
  }
  return out.sort((a, b) => a.at.getTime() - b.at.getTime());
}

// ---- Android: i promemoria li programma la parte nativa (CalReminders.java), anche ad app chiusa e per gli eventi
// arrivati dal PC o dalla mail dei turni. Qui solo il permesso per le notifiche e la pulizia di quelli programmati dalle
// versioni precedenti (altrimenti arriverebbero doppi).
let androidReady = false;
export async function scheduleAndroid(_rem: Reminder[]) {
  if (!isAndroid || androidReady) return;
  const { LocalNotifications } = await import("@capacitor/local-notifications");
  const perm = await LocalNotifications.checkPermissions();
  if (perm.display !== "granted") await LocalNotifications.requestPermissions();
  const pend = await LocalNotifications.getPending();
  if (pend.notifications.length) await LocalNotifications.cancel({ notifications: pend.notifications.map((n) => ({ id: n.id })) });
  androidReady = true;
}

// ---- Windows: l'app resta nell'area di notifica e controlla lei i promemoria ------------------------------
const fired = new Set<number>();
export async function tickTauri(rem: Reminder[], now: Date) {
  if (!isTauri) return;
  const due = rem.filter((r) => r.at <= addDays(now, 0) && now.getTime() - r.at.getTime() < 120000 && !fired.has(r.id));
  if (!due.length) return;
  const n = await import("@tauri-apps/plugin-notification");
  let ok = await n.isPermissionGranted();
  if (!ok) ok = (await n.requestPermission()) === "granted";
  for (const r of due) {
    fired.add(r.id);
    if (ok) n.sendNotification({ title: r.title, body: r.body });
  }
}
/** Promemoria scattati nell'ultimo minuto (per Windows, che li controlla ogni 20 secondi). */
export function dueWindow(rem: Reminder[], now: Date): Reminder[] {
  return rem.filter((r) => r.at.getTime() <= now.getTime() + 20000);
}

export async function writeTrofeoLink(json: string): Promise<string> {
  if (!isTauri) throw new Error("solo dall'app per PC");
  const { invoke } = await import("@tauri-apps/api/core");
  return (await invoke("write_trofeo_link", { json })) as string;
}
export async function writeTrofeoEvents(json: string): Promise<void> {
  if (!isTauri) return;
  const { invoke } = await import("@tauri-apps/api/core");
  await invoke("write_trofeo_events", { json });
}
export async function writeBackupPC(name: string, json: string): Promise<string> {
  if (!isTauri) throw new Error("solo dall'app per PC");
  const { invoke } = await import("@tauri-apps/api/core");
  return (await invoke("write_backup", { name, json })) as string;
}
export async function setTrofeoLinkEmail(email: string): Promise<boolean> {
  if (!isTauri) return false;
  const { invoke } = await import("@tauri-apps/api/core");
  try { return (await invoke("set_trofeo_link_email", { email })) as boolean; } catch { return false; }
}
export async function readTrofeoLink(): Promise<string | null> {
  if (!isTauri) return null;
  const { invoke } = await import("@tauri-apps/api/core");
  try {
    return (await invoke("read_trofeo_link")) as string | null;
  } catch {
    return null;
  }
}

export async function autostart(on?: boolean): Promise<boolean> {
  if (!isTauri) return false;
  const a = await import("@tauri-apps/plugin-autostart");
  if (on === true) await a.enable();
  if (on === false) await a.disable();
  return a.isEnabled();
}

// ---- aggiornamenti: l'app sul telefono e sul PC controlla se sul sito c'e' una versione piu' nuova ---------
export const update = signal<{ version: string; url: string; sha?: string } | null>(null);
export const apkState = signal<"" | "download" | "permesso" | "aperto" | string>("");
export async function checkUpdate(): Promise<boolean> {
  if (!isAndroid && !isTauri) return false;                     // la versione web e' sempre l'ultima
  try {
    const r = await fetch(VERSION_URL + "?t=" + Date.now(), { cache: "no-store" });
    if (!r.ok) return false;
    const j = await r.json();
    if (Number(j.build) > APP_BUILD) {
      update.value = { version: String(j.version || ""), url: isAndroid ? APK_URL : EXE_URL, sha: typeof j.apk_sha256 === "string" ? j.apk_sha256 : undefined };
      return true;
    }
  } catch { /* senza rete: si riprova al prossimo avvio */ }
  return false;
}

// ---- Android: scarica l'APK dentro l'app, lo controlla (SHA-256) e apre l'installazione ---------------------------
export async function installUpdateAndroid(): Promise<void> {
  const u = update.value;
  if (!isAndroid || !u || apkState.value === "download") return;
  if (!u.sha) { await openUrl(u.url); return; }               // senza impronta di controllo non si installa da soli
  apkState.value = "download";
  try {
    const r = await CalWidgets.installApk({ url: APK_RAW_URL, sha256: u.sha });
    apkState.value = r.opened ? "aperto" : "permesso";
  } catch (e: any) { apkState.value = "Non riuscito: " + String(e?.message || e); }
}

// ---- PC: aggiornamento automatico (come Trofeo LCD) ------------------------------------------------------------
// L'app scarica da sola il file .exe nuovo, controlla l'impronta SHA-256 pubblicata dalla compilazione e lo passa al
// programma, che lo mette al posto di quello vecchio. Con la finestra chiusa (area di notifica) si riavvia subito;
// con la finestra aperta chiede «Riavvia» (o si riavvia da sola quando la si chiude).
export const pcUpdate = signal<{ version: string; state: "download" | "ready" | "error"; msg?: string } | null>(null);
let pcBusy = false;
async function sha256hex(buf: ArrayBuffer): Promise<string> {
  const h = new Uint8Array(await crypto.subtle.digest("SHA-256", buf));
  return Array.from(h, (b) => b.toString(16).padStart(2, "0")).join("");
}
/** "none" niente di nuovo, "ready" installata (serve il riavvio), "restarting" si riavvia da sola, "manual" va scaricata a mano. */
export async function autoUpdatePC(): Promise<"none" | "ready" | "restarting" | "manual"> {
  if (!isTauri || pcBusy || pcUpdate.value?.state === "ready") return "none";
  pcBusy = true;
  try {
    const r = await fetch(VERSION_URL + "?t=" + Date.now(), { cache: "no-store" });
    if (!r.ok) throw new Error("controllo non riuscito");
    const j = await r.json();
    if (!(Number(j.build) > APP_BUILD)) return "none";
    const version = String(j.version || "");
    if (!j.exe_sha256 || !j.exe_firma || typeof crypto === "undefined" || !crypto.subtle) {      // senza firma non si installa da soli
      update.value = { version, url: EXE_URL };
      return "manual";
    }
    pcUpdate.value = { version, state: "download" };
    const res = await fetch(EXE_RAW_URL + "?b=" + j.build, { cache: "no-store" });
    if (!res.ok) throw new Error("scaricamento non riuscito");
    const ab = await res.arrayBuffer();
    if ((await sha256hex(ab)) !== String(j.exe_sha256).toLowerCase()) throw new Error("file non ancora pronto sul server");
    const buf = new Uint8Array(ab);
    const { invoke } = await import("@tauri-apps/api/core");
    const visible = (await invoke("install_update", buf, { headers: { "x-build": String(Number(j.build)), "x-firma": String(j.exe_firma) } })) as boolean;
    pcUpdate.value = { version, state: "ready" };
    return visible ? "ready" : "restarting";
  } catch (e: any) {
    const v = pcUpdate.value?.version;
    pcUpdate.value = v ? { version: v, state: "error", msg: String(e?.message || e) } : null;
    throw e;
  } finally {
    pcBusy = false;
  }
}
export async function restartApp() {
  if (!isTauri) return;
  const { invoke } = await import("@tauri-apps/api/core");
  await invoke("restart_app");
}
/** La versione appena installata funziona: il file vecchio si puo' togliere. Ritorna la versione precedente se e' appena cambiata. */
export async function confirmUpdate(): Promise<string | null> {
  if (!isTauri) return null;
  try {
    const { invoke } = await import("@tauri-apps/api/core");
    await invoke("confirm_update");
  } catch { /* versione senza aggiornamento automatico */ }
  let prev: string | null = null;
  try {
    prev = localStorage.getItem("app-version");
    localStorage.setItem("app-version", APP_VERSION);
  } catch { /* */ }
  return prev && prev !== APP_VERSION ? prev : null;
}

/** Apre un indirizzo nel browser del sistema (non dentro l'app). */
export async function openUrl(url: string) {
  if (isTauri) {
    const { openUrl: o } = await import("@tauri-apps/plugin-opener");
    await o(url);
  } else if (isAndroid) {
    location.href = url;                                         // indirizzo esterno: Android lo apre nel browser
  } else {
    window.open(url, "_blank", "noopener");
  }
}

export async function haptic() {
  if (!isAndroid) return;
  try {
    const { Haptics, ImpactStyle } = await import("@capacitor/haptics");
    await Haptics.impact({ style: ImpactStyle.Light });
  } catch { /* nessuna vibrazione */ }
}

// ---- widget della schermata Home (Android): l'app passa eventi, festivita' e la chiave per aggiornarsi da soli -----
const CalWidgets = registerPlugin<{
  setData(o: Record<string, unknown>): Promise<void>;
  setPending(o: { ops: unknown[]; url: string; anon: string }): Promise<void>;
  takeSent(): Promise<{ sent?: Record<string, number>; keyBad?: boolean }>;
  pushStatus(): Promise<PushStatus>;
  discordStatus(): Promise<{ access: boolean; channel: string; keyword?: string; enabled: boolean }>;
  discordConfig(o: { channel?: string; keyword?: string; enabled?: boolean }): Promise<void>;
  discordOpenAccess(): Promise<void>;
  discordDone(o: { id: number }): Promise<void>;
  discordTest(o: { text: string }): Promise<{ shown: boolean }>;
  installApk(o: { url: string; sha256: string }): Promise<{ opened: boolean }>;
}>("CalWidgets");
export interface PushStatus {
  pending?: number; scheduled?: boolean; hasKey?: boolean;
  sched?: string; sched_t?: number; wdiag?: string; wnote?: string; sched2?: string; sched2_t?: number; run?: string; run_t?: number; ok?: string; ok_t?: number;
}
/** Stato dell'invio ad app chiusa (Impostazioni). */
export async function nativePushStatus(): Promise<PushStatus | null> {
  if (!isAndroid) return null;
  try { return await CalWidgets.pushStatus(); } catch { return null; }
}
export async function pushWidgets(data: Record<string, unknown>) {
  if (!isAndroid) return;
  try { await CalWidgets.setData(data); } catch (e) { console.warn("widget", e); }
}

// ---- Android: le modifiche in attesa partono anche ad app chiusa ----------------------------------------------
// L'app passa a Android una copia della sua coda; Android la invia da solo quando torna la rete (anche dopo aver chiuso
// l'app dalle finestre recenti). Alla riapertura l'app legge cosa e' gia' partito e lo toglie dalla sua coda.
export async function nativePending(ops: unknown[]) {
  if (!isAndroid) return;
  try { await CalWidgets.setPending({ ops, url: SUPABASE_URL, anon: SUPABASE_KEY }); } catch (e) { console.warn("coda Android", e); }
}
export async function nativeTakeSent(): Promise<{ sent: Record<string, number>; keyBad: boolean } | null> {
  if (!isAndroid) return null;
  try {
    const r = await CalWidgets.takeSent();
    return { sent: r?.sent || {}, keyBad: !!r?.keyBad };
  } catch { return null; }
}

/** Dal widget («+» = nuovo evento): calendario://nuovo */
export async function onDeepLink(handler: (url: string) => void) {
  if (!isAndroid) return;
  const { App } = await import("@capacitor/app");
  await App.addListener("appUrlOpen", (e) => handler(e.url));
  try {
    const l = await App.getLaunchUrl();
    if (l?.url) handler(l.url);
  } catch { /* nessun indirizzo d'avvio */ }
}

/** Android: l'app torna in primo piano (piu' affidabile dell'evento del browser). */
export async function onResume(handler: () => void) {
  if (!isAndroid) return;
  const { App } = await import("@capacitor/app");
  await App.addListener("resume", handler);
  await App.addListener("appStateChange", (st) => { if (st.isActive) handler(); });
}

/** Tasto indietro di Android: chiude il pannello aperto invece di uscire dall'app. */
export async function onBack(handler: () => boolean) {
  if (!isAndroid) return;
  const { App } = await import("@capacitor/app");
  await App.addListener("backButton", () => {
    if (!handler()) void App.minimizeApp();
  });
}

export async function statusBar(dark: boolean) {
  if (!isAndroid) return;
  try {
    const { StatusBar, Style } = await import("@capacitor/status-bar");
    await StatusBar.setStyle({ style: dark ? Style.Dark : Style.Light });
    await StatusBar.setBackgroundColor({ color: dark ? "#000000" : "#f6f6f8" });
  } catch { /* versione di Android senza controllo della barra */ }
}

// ---- Sessioni da Discord (solo Android, tutto sul telefono) --------------------------------------------------------
export const discord = {
  status: async () => (isAndroid ? await CalWidgets.discordStatus() : null),
  config: async (o: { channel?: string; keyword?: string; enabled?: boolean }) => { if (isAndroid) await CalWidgets.discordConfig(o); },
  openAccess: async () => { if (isAndroid) await CalWidgets.discordOpenAccess(); },
  done: async (id: number) => { if (isAndroid) await CalWidgets.discordDone({ id }); },
  test: async (text: string) => (isAndroid ? (await CalWidgets.discordTest({ text })).shown : false),
};

/** calendario://sessione?t=titolo&s=inizio_ms&e=fine_ms  ->  evento da compilare (controllato: valori strani si scartano). */
export function parseSessionLink(url: string): { title: string; start?: Date; end?: Date; pid?: number } | null {
  try {
    const u = new URL(url);
    if (u.protocol !== "calendario:" || u.hostname !== "sessione") return null;
    const title = (u.searchParams.get("t") || "").slice(0, 200);
    const ok = (v: string | null) => { const n = Number(v); return v && Number.isFinite(n) && Math.abs(n - Date.now()) < 3 * 365 * 86400000 ? new Date(n) : undefined; };
    const start = ok(u.searchParams.get("s")), end0 = ok(u.searchParams.get("e"));
    const end = start && end0 && end0 > start && end0.getTime() - start.getTime() < 24 * 3600000 ? end0 : undefined;
    const p = Number(u.searchParams.get("p"));
    return { title, start, end, pid: Number.isInteger(p) && p >= 0 && p < 1e6 ? p : undefined };
  } catch { return null; }
}
