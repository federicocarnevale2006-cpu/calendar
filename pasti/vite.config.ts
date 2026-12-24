import { defineConfig, Plugin } from "vite";
import preact from "@preact/preset-vite";
import { createHash } from "node:crypto";
import { readdirSync, readFileSync, statSync, writeFileSync } from "node:fs";
import { join, relative } from "node:path";

/** Versione web per iPhone (VITE_WEB=1): pagina installabile (manifest), regole piu' strette e funzionamento senza rete (sw.js). */
function web(): Plugin {
  const OUT = join(import.meta.dirname, "dist");
  return {
    name: "pasti-web",
    transformIndexHtml(html) {
      if (process.env.VITE_WEB !== "1") return html;
      return html
        // nessun server: la pagina non puo' collegarsi a niente, solo al suo service worker
        .replace(/connect-src [^;]*;/, "connect-src 'none'; manifest-src 'self'; worker-src 'self';")
        .replace("<title>Pasti</title>", `<title>Pasti</title>
  <link rel="manifest" href="./manifest.webmanifest" />
  <link rel="apple-touch-icon" href="./icone/icona-180.png" />
  <meta name="apple-mobile-web-app-capable" content="yes" />
  <meta name="mobile-web-app-capable" content="yes" />
  <meta name="apple-mobile-web-app-title" content="Pasti" />
  <meta name="apple-mobile-web-app-status-bar-style" content="default" />
  <meta name="theme-color" content="#f3f8f2" />`);
    },
    closeBundle() {
      if (process.env.VITE_WEB !== "1") return;
      const tutti: string[] = [];
      const giro = (d: string) => { for (const f of readdirSync(d)) { const p = join(d, f); if (statSync(p).isDirectory()) giro(p); else tutti.push(relative(OUT, p).split("\\").join("/")); } };
      giro(OUT);
      writeFileSync(join(OUT, "manifest.webmanifest"), JSON.stringify({
        name: "Pasti", short_name: "Pasti", description: "Ricette, menu e spesa", lang: "it", start_url: "./", scope: "./", display: "standalone",
        background_color: "#f3f8f2", theme_color: "#f3f8f2",
        icons: [{ src: "icone/icona-192.png", sizes: "192x192", type: "image/png" }, { src: "icone/icona-512.png", sizes: "512x512", type: "image/png" }],
      }));
      const elenco = ["./", ...tutti.filter((f) => f !== "sw.js")];
      const h = createHash("sha256"); for (const f of tutti.sort()) { h.update(f); h.update(readFileSync(join(OUT, f))); }
      // le pagine e le foto si salvano sul telefono: dopo il primo caricamento l'app funziona anche senza rete; nuova versione = nuova cache
      writeFileSync(join(OUT, "sw.js"), `const V = "pasti-${h.digest("hex").slice(0, 12)}";
const FILE = ${JSON.stringify(elenco)};
self.addEventListener("install", (e) => { e.waitUntil(caches.open(V).then((c) => c.addAll(FILE)).then(() => self.skipWaiting())); });
self.addEventListener("activate", (e) => { e.waitUntil(caches.keys().then((k) => Promise.all(k.filter((x) => x !== V).map((x) => caches.delete(x)))).then(() => self.clients.claim())); });
self.addEventListener("fetch", (e) => {
  if (e.request.method !== "GET" || new URL(e.request.url).origin !== location.origin) return;
  e.respondWith(caches.match(e.request, { ignoreSearch: true }).then((r) => r || caches.match("./")));
});
`);
    },
  };
}
export default defineConfig({ root: import.meta.dirname, base: "./", plugins: [preact(), web()], build: { outDir: "dist", emptyOutDir: true } });
