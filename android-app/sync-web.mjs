import { cpSync, existsSync, mkdirSync, rmSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const root = resolve(here, "..");
const www = resolve(here, "www");

rmSync(www, { recursive: true, force: true });
mkdirSync(www, { recursive: true });

for (const file of ["index.html", "manifest.webmanifest", "sw.js"]) {
  const src = resolve(root, file);
  if (existsSync(src)) cpSync(src, resolve(www, file));
}
if (existsSync(resolve(root, "icons"))) {
  cpSync(resolve(root, "icons"), resolve(www, "icons"), { recursive: true });
}
console.log("Synced web assets to", www);
