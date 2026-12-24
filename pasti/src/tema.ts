// Chiaro o nero. «Come il telefono» segue il tema di Android; la scelta fatta in Opzioni vince.
export type Tema = "auto" | "chiaro" | "scuro";

const sistema = matchMedia("(prefers-color-scheme: dark)");
let scelto: Tema = "auto";

function metti() {
  const scuro = scelto === "scuro" || (scelto !== "chiaro" && sistema.matches);
  document.documentElement.dataset.tema = scuro ? "scuro" : "chiaro";
  document.querySelector('meta[name="theme-color"]')?.setAttribute("content", scuro ? "#000000" : "#f3f8f2");
  // anche le barre di Android (ora, batteria, gesti) prendono lo stesso colore
  (window as unknown as { Telefono?: { tema?: (scuro: boolean) => void } }).Telefono?.tema?.(scuro);
}
sistema.addEventListener("change", metti);

export function applicaTema(t: Tema) { scelto = t; metti(); }
