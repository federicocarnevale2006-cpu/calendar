// Disegna la prima pagina di un PDF su un canvas. Tutto dentro l'app: anche i caratteri sono inclusi, niente rete.
import normale from "../node_modules/pdfjs-dist/standard_fonts/LiberationSans-Regular.ttf?inline";
import grassetto from "../node_modules/pdfjs-dist/standard_fonts/LiberationSans-Bold.ttf?inline";

const byte = (url: string) => Uint8Array.from(atob(url.slice(url.indexOf(",") + 1)), (c) => c.charCodeAt(0));
class Caratteri {
  async fetch({ filename }: { filename: string }) { return byte(/bold/i.test(filename) ? grassetto : normale); }
}

export async function disegna(dati: Uint8Array, tela: HTMLCanvasElement, larghezza: number): Promise<void> {
  const worker = await import("pdfjs-dist/legacy/build/pdf.worker.mjs" as string);
  (globalThis as unknown as { pdfjsWorker: unknown }).pdfjsWorker = worker;
  const pdfjs = await import("pdfjs-dist/legacy/build/pdf.mjs" as string);
  const compito = pdfjs.getDocument({ data: dati.slice(), isEvalSupported: false, enableXfa: false, disableFontFace: true, useSystemFonts: false,
    useWorkerFetch: false, standardFontDataUrl: "incluso/", BinaryDataFactory: Caratteri });
  try {
    const pagina = await (await compito.promise).getPage(1);
    const vista = pagina.getViewport({ scale: larghezza / pagina.getViewport({ scale: 1 }).width });
    tela.width = Math.round(vista.width); tela.height = Math.round(vista.height);
    await pagina.render({ canvas: tela, viewport: vista }).promise;
  } finally { await compito.destroy(); }
}
