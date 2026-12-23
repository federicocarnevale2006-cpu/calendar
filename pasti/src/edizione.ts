// Edizione «Ricette» (per condividere l'app): solo ricette, menu e spesa. Niente turni, niente server, niente internet,
// niente aggiornamenti automatici. Si sceglie quando si compila (VITE_RICETTE=1) e non si puo' cambiare dall'app.
export const RICETTE: boolean = (import.meta as unknown as { env?: Record<string, string> }).env?.VITE_RICETTE === "1";
// Versione web per iPhone (VITE_WEB=1): la stessa edizione «Ricette», da aprire in Safari e mettere nella schermata Home.
export const WEB: boolean = (import.meta as unknown as { env?: Record<string, string> }).env?.VITE_WEB === "1";
