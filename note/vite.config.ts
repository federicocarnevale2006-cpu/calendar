import { defineConfig } from "vite";
import preact from "@preact/preset-vite";
export default defineConfig({ root: import.meta.dirname, base: "./", plugins: [preact()], build: { outDir: "dist", emptyOutDir: true, chunkSizeWarningLimit: 2000 } });
