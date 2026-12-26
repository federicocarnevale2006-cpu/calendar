// Compila le prove della logica e le esegue.
import { build } from "vite";
export default async function (check) {
  const out = await build({ configFile: false, logLevel: "silent", build: { write: false, ssr: new URL("./logica.ts", import.meta.url).pathname } });
  const m = await import("data:text/javascript;base64," + Buffer.from(out.output[0].code).toString("base64"));
  await m.default(check);
}
