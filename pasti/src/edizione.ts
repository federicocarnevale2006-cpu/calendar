// Edizione «Ricette» (per condividere l'app): solo ricette, menu e spesa. Niente turni, niente server, niente internet,
// niente aggiornamenti automatici. Si sceglie quando si compila (VITE_RICETTE=1) e non si puo' cambiare dall'app.
export const RICETTE: boolean = (import.meta as unknown as { env?: Record<string, string> }).env?.VITE_RICETTE === "1";
