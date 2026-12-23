// Sessioni di D&D: promemoria fissi (minuti prima dell'inizio): il giorno prima alle 8 di mattina, 8 ore, 4 ore, 1 ora e 15 minuti prima.
export const SESSION_FIXED_REMINDERS = [480, 240, 60, 15];

export function sessionReminders(start: Date): number[] {
  const dayBefore8 = new Date(start.getFullYear(), start.getMonth(), start.getDate() - 1, 8, 0, 0, 0);
  const m = Math.round((start.getTime() - dayBefore8.getTime()) / 60000);
  return [...new Set([m, ...SESSION_FIXED_REMINDERS])].filter((x) => x > 0).sort((a, b) => a - b);
}
