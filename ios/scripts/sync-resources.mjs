#!/usr/bin/env node
// Синхронизирует канонические ios/Resources/*.json с ресурсами таргета SputnikKit.
// SwiftPM разрешает ресурсы только внутри каталога таргета, поэтому файлы копируются в
// ios/SputnikMaps/Sources/SputnikKit/Resources. Запуск: node ios/scripts/sync-resources.mjs

import { copyFileSync, existsSync, mkdirSync, statSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const iosDir = resolve(here, "..");
const sourceDir = join(iosDir, "Resources");
const targetDir = join(iosDir, "SputnikMaps", "Sources", "SputnikKit", "Resources");
const files = ["DesignTokens.json", "metro.json", "transit.json", "map-data.json"];

mkdirSync(targetDir, { recursive: true });

let failed = false;
for (const file of files) {
  const from = join(sourceDir, file);
  if (!existsSync(from)) {
    console.error(`✗ Нет исходного файла: ${from}`);
    failed = true;
    continue;
  }
  const to = join(targetDir, file);
  copyFileSync(from, to);
  console.log(`✓ ${file} → ${to.replace(iosDir + "\\", "").replace(iosDir + "/", "")} (${statSync(from).size} байт)`);
}

if (failed) {
  process.exit(1);
}
console.log("Ресурсы синхронизированы. Теперь: node ios/scripts/check-ios.mjs");
