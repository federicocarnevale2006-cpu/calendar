/** calendario://nuovo?t=titolo&g=AAAA-MM-GG&h=HH:MM (dalle Note)  ->  giorno e ora dell'evento da compilare; null se mancano o sono strani. */
export function parseNewLink(url: string): { title: string; start: Date; allDay: boolean } | null {
  try {
    const u = new URL(url);
    if (u.protocol !== "calendario:" || u.hostname !== "nuovo") return null;
    const g = /^(20\d\d)-(\d\d)-(\d\d)$/.exec(u.searchParams.get("g") || ""), h = u.searchParams.get("h");
    const o = h === null ? null : /^([01]\d|2[0-3]):([0-5]\d)$/.exec(h);
    if (!g || (h !== null && !o)) return null;
    const start = new Date(+g[1], +g[2] - 1, +g[3], o ? +o[1] : 9, o ? +o[2] : 0);
    if (start.getMonth() !== +g[2] - 1 || start.getDate() !== +g[3]) return null;          // 31 febbraio
    return { title: (u.searchParams.get("t") || "").slice(0, 200), start, allDay: !o };
  } catch { return null; }
}
