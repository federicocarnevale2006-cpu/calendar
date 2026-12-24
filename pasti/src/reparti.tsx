// Disegnino di ogni reparto della spesa (linee, stesso stile dell'ingranaggio).
const DISEGNI: Record<string, string> = {
  "Frutta e verdura": "M12 8c-5-3-8 1-7 6s4 8 7 6c3 2 6-1 7-6s-2-9-7-6zM12 8c0-3 1.5-5 4-5",
  "Banco frigo": "M7 3h10M8 3v4l-2 3v10a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V10l-2-3V3M6 13h12",
  "Carne e pesce": "M3 12c3-5 8-6 12-3l5-3-1 6 1 6-5-3c-4 3-9 2-12-3zM8 11h.01",
  "Dispensa": "M7 3h10v3H7zM6 8a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2zM6 11h12M6 16h12",
  "Altro": "M5 8h14l-1 13H6zM9 8V6a3 3 0 0 1 6 0v2",
};
export function Reparto({ nome }: { nome: string }) {
  return (
    <h3 class="reparto">
      <span aria-hidden="true"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d={DISEGNI[nome] ?? DISEGNI.Altro} /></svg></span>
      {nome}
    </h3>
  );
}
