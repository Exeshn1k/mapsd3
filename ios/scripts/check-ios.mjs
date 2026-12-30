#!/usr/bin/env node
// Проверка iOS-заготовки без Xcode и Swift-компилятора:
//   1) схемы JSON в ios/Resources (типы, количество, ссылочная целостность, диапазоны);
//   2) копии ресурсов внутри SputnikKit байт-в-байт совпадают с ios/Resources;
//   3) enum'ы и сохранённые свойства Codable-моделей в Swift совпадают с JSON;
//   4) баланс скобок, наличие import и отсутствие табов в Swift-файлах.
// Запуск: node ios/scripts/check-ios.mjs

import { existsSync, readFileSync, readdirSync, statSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const iosDir = resolve(here, "..");
const pkgDir = join(iosDir, "SputnikMaps");
const resDir = join(iosDir, "Resources");
const kitDir = join(pkgDir, "Sources", "SputnikKit");

let failures = 0;
function check(condition, message) {
  if (!condition) {
    failures += 1;
    console.error("  ✗ " + message);
  }
}
function section(title) {
  console.log("\n" + title);
}
function readJson(name) {
  return JSON.parse(readFileSync(join(resDir, name), "utf8"));
}
const HEX = /^#[0-9A-Fa-f]{6}$/;
const isStr = (v) => typeof v === "string";
const isNum = (v) => typeof v === "number" && Number.isFinite(v);
const isBool = (v) => typeof v === "boolean";
const isInt = (v) => Number.isInteger(v);
const isPointList = (v, min) => Array.isArray(v) && v.length >= min && v.every((p) => Array.isArray(p) && p.length === 2 && p.every(isNum));

// ---------------------------------------------------------------------------
// 1. JSON-схемы
// ---------------------------------------------------------------------------

const metro = readJson("metro.json");
const transit = readJson("transit.json");
const map = readJson("map-data.json");
const tokens = readJson("DesignTokens.json");

section("metro.json");
{
  check(isStr(metro.roles), "roles — строка");
  check(Array.isArray(metro.lines) && metro.lines.length === 14, `линий 14 (сейчас ${metro.lines?.length})`);
  check(Array.isArray(metro.summaries) && metro.summaries.length === 14, "summaries: 14");
  check(Array.isArray(metro.interchangeNames) && metro.interchangeNames.every(isStr), "interchangeNames: строки");

  const lineIds = new Set(metro.lines.map((l) => l.id));
  let stationTotal = 0;
  for (const line of metro.lines) {
    check(["id", "number", "name", "color", "textColor", "isCircle", "description", "stations"].every((k) => k in line), `линия ${line.id}: набор полей`);
    check(HEX.test(line.color) && HEX.test(line.textColor), `линия ${line.id}: HEX-цвета`);
    check(isBool(line.isCircle), `линия ${line.id}: isCircle`);
    check(Array.isArray(line.stations) && line.stations.length >= 4, `линия ${line.id}: станции`);
    stationTotal += line.stations.length;
    for (const s of line.stations) {
      check(["id", "name", "x", "y", "lines", "isInterchange", "district"].every((k) => k in s), `станция ${s.id}: набор полей`);
      check(isNum(s.x) && s.x >= 0 && s.x <= 1000 && isNum(s.y) && s.y >= 0 && s.y <= 760, `станция ${s.id}: координаты в схеме`);
      check(Array.isArray(s.lines) && s.lines.length >= 1 && s.lines.every((id) => lineIds.has(id)), `станция ${s.id}: ссылки на линии`);
      check(s.lines.includes(line.id), `станция ${s.id}: содержит свою линию ${line.id}`);
    }
  }
  check(stationTotal === 156, `станций по линиям 156 (сейчас ${stationTotal})`);
  for (const sum of metro.summaries) {
    const line = metro.lines.find((l) => l.id === sum.id);
    check(Boolean(line), `summary ${sum.id}: линия существует`);
    if (line) {
      check(sum.stationCount === line.stations.length, `summary ${sum.id}: stationCount = ${line.stations.length}`);
      check(sum.color === line.color && sum.number === line.number && sum.name === line.name, `summary ${sum.id}: цвет/номер/название совпадают`);
    }
    check(/^\d{2}:\d{2}$/.test(sum.firstTrain) && /^\d{2}:\d{2}$/.test(sum.lastTrain), `summary ${sum.id}: время ЧЧ:ММ`);
    check(isInt(sum.intervalSeconds) && sum.intervalSeconds > 0, `summary ${sum.id}: intervalSeconds`);
  }
}

section("transit.json");
const MODES = ["BUS", "TRAM", "TROLLEYBUS", "METRO", "MCC", "ELECTRIC_BUS"];
{
  check(Array.isArray(transit.stops) && transit.stops.length === 28, `остановок 28 (сейчас ${transit.stops?.length})`);
  check(Array.isArray(transit.routes) && transit.routes.length === 10, `маршрутов 10 (сейчас ${transit.routes?.length})`);
  const stopIds = new Set(transit.stops.map((s) => s.id));
  for (const s of transit.stops) {
    check(["id", "name", "x", "y", "modes", "district"].every((k) => k in s), `остановка ${s.id}: набор полей`);
    check(isNum(s.x) && s.x >= 0 && s.x <= 1000 && isNum(s.y) && s.y >= 0 && s.y <= 760, `остановка ${s.id}: координаты`);
    check(Array.isArray(s.modes) && s.modes.length >= 1 && s.modes.every((m) => MODES.includes(m)), `остановка ${s.id}: modes`);
  }
  const usedStops = new Set();
  for (const r of transit.routes) {
    check(["id", "number", "mode", "name", "color", "stops", "intervalMinutes", "firstDeparture", "lastDeparture", "fare", "isNight"].every((k) => k in r), `маршрут ${r.id}: набор полей`);
    check(MODES.includes(r.mode), `маршрут ${r.id}: mode ${r.mode}`);
    check(HEX.test(r.color), `маршрут ${r.id}: цвет`);
    check(Array.isArray(r.stops) && r.stops.length >= 2 && r.stops.every((id) => stopIds.has(id)), `маршрут ${r.id}: все остановки существуют`);
    check(new Set(r.stops).size === r.stops.length, `маршрут ${r.id}: остановки не повторяются`);
    check(isInt(r.intervalMinutes) && r.intervalMinutes > 0, `маршрут ${r.id}: intervalMinutes`);
    check(/^\d{2}:\d{2}$/.test(r.firstDeparture) && /^\d{2}:\d{2}$/.test(r.lastDeparture), `маршрут ${r.id}: время ЧЧ:ММ`);
    check(isInt(r.fare) && r.fare > 0 && isBool(r.isNight), `маршрут ${r.id}: fare/isNight`);
    r.stops.forEach((id) => usedStops.add(id));
  }
  check(transit.stops.every((s) => usedStops.has(s.id)), "у каждой остановки есть хотя бы один маршрут");
}

section("map-data.json");
{
  check(map.width === 1000 && map.height === 760, "размер схемы 1000×760");
  check(Array.isArray(map.roads) && map.roads.length === 25, `дорог 25 (сейчас ${map.roads?.length})`);
  check(Array.isArray(map.waterBodies) && map.waterBodies.length === 5, "водоёмов 5");
  check(Array.isArray(map.parks) && map.parks.length === 8, "парков 8");
  check(Array.isArray(map.blocks) && map.blocks.length === 97, "кварталов 97");
  check(Array.isArray(map.places) && map.places.length === 38, "мест 38");

  const roadKinds = new Set(map.roads.map((r) => r.kind));
  for (const r of map.roads) {
    check(isStr(r.name) && ["HIGHWAY", "ARTERIAL", "STREET", "EMBANKMENT"].includes(r.kind), `дорога ${r.name}: kind`);
    check(isPointList(r.points, 2), `дорога ${r.name}: points`);
  }
  for (const w of map.waterBodies) {
    check(isStr(w.name) && isNum(w.width) && w.width > 0 && isPointList(w.points, 2), `водоём ${w.name}`);
  }
  for (const p of map.parks) {
    check(isStr(p.name) && isPointList(p.points, 3), `парк ${p.name}`);
  }
  const blockKinds = new Set(map.blocks.map((b) => b.kind));
  for (const b of map.blocks) {
    check(["x", "y", "w", "h", "kind"].every((k) => k in b) && b.w > 0 && b.h > 0, "квартал: поля и размеры");
    check(["RESIDENTIAL", "COMMERCIAL", "INDUSTRIAL", "CULTURAL"].includes(b.kind), `квартал: kind ${b.kind}`);
  }
  const categories = new Set(map.places.map((p) => p.category));
  const placeIds = new Set();
  for (const p of map.places) {
    check(["id", "name", "category", "x", "y", "address", "rating", "description", "openUntil"].every((k) => k in p), `место ${p.id}: набор полей`);
    check(!placeIds.has(p.id), `место ${p.id}: уникальный id`);
    placeIds.add(p.id);
    check(["ATTRACTION", "METRO", "MUSEUM", "CAFE", "PARK", "SHOP", "STATION", "PHARMACY"].includes(p.category), `место ${p.id}: category`);
    check(isNum(p.rating) && p.rating >= 0 && p.rating <= 5, `место ${p.id}: rating`);
    check(isNum(p.x) && p.x >= 0 && p.x <= 1000 && isNum(p.y) && p.y >= 0 && p.y <= 760, `место ${p.id}: координаты`);
  }
  check(placeIds.has("red-square"), "есть стартовая точка red-square для заглушки маршрута");
  check(roadKinds.size === 4 && blockKinds.size === 4 && categories.size === 8, "все виды дорог/кварталов/категорий встречаются в данных");
}

section("DesignTokens.json");
{
  check(["generatedBy", "colorSpace", "roles", "contrasts", "themes"].every((k) => k in tokens), "корневые поля");
  check(Array.isArray(tokens.roles) && tokens.roles.length === 48, `ролей 48 (сейчас ${tokens.roles?.length})`);
  check(JSON.stringify(tokens.contrasts) === JSON.stringify(["standard", "medium", "high"]), "contrasts = standard/medium/high");
  check(Array.isArray(tokens.themes) && tokens.themes.length === 6, "тем 6");
  check(JSON.stringify(tokens.themes.map((t) => t.id)) === JSON.stringify(["emerald", "lavender", "sunset", "ocean", "mint", "berry"]), "порядок id тем");
  for (const theme of tokens.themes) {
    check(["id", "name", "tagline", "seed", "schemes"].every((k) => k in theme), `тема ${theme.id}: поля`);
    check(HEX.test(theme.seed), `тема ${theme.id}: seed`);
    for (const c of tokens.contrasts) {
      for (const mode of ["light", "dark"]) {
        const scheme = theme.schemes?.[c]?.[mode];
        const keys = scheme ? Object.keys(scheme) : [];
        check(keys.length === 48 && JSON.stringify(keys) === JSON.stringify(tokens.roles), `${theme.id}/${c}/${mode}: 48 ролей в порядке tokens.roles`);
        if (scheme) {
          for (const [role, value] of Object.entries(scheme)) {
            check(HEX.test(value), `${theme.id}/${c}/${mode}/${role}: HEX (${value})`);
          }
        }
      }
    }
  }
}

// ---------------------------------------------------------------------------
// 2. Копии ресурсов внутри SputnikKit
// ---------------------------------------------------------------------------

section("Ресурсы таргета SputnikKit");
for (const file of ["DesignTokens.json", "metro.json", "transit.json", "map-data.json"]) {
  const canonical = join(resDir, file);
  const copy = join(kitDir, "Resources", file);
  check(existsSync(copy), `нет копии ${file} (запустите node ios/scripts/sync-resources.mjs)`);
  if (existsSync(copy)) {
    check(Buffer.compare(readFileSync(canonical), readFileSync(copy)) === 0, `${file}: копия отличается от ios/Resources (перезапустите sync-resources.mjs)`);
  }
}

// ---------------------------------------------------------------------------
// 3. Swift: сканирование и сопоставление с JSON
// ---------------------------------------------------------------------------

function stripSwift(text) {
  // Заменяет комментарии и строковые литералы пробелами (длина и переводы строк сохраняются).
  let out = "";
  let i = 0;
  let blockDepth = 0;
  while (i < text.length) {
    const c = text[i];
    const n = text[i + 1];
    if (blockDepth > 0) {
      if (c === "/" && n === "*") { blockDepth += 1; out += "  "; i += 2; continue; }
      if (c === "*" && n === "/") { blockDepth -= 1; out += "  "; i += 2; continue; }
      out += c === "\n" ? "\n" : " "; i += 1; continue;
    }
    if (c === "/" && n === "/") {
      while (i < text.length && text[i] !== "\n") { out += " "; i += 1; }
      continue;
    }
    if (c === "/" && n === "*") { blockDepth = 1; out += "  "; i += 2; continue; }
    if (c === '"') {
      out += " "; i += 1;
      while (i < text.length && text[i] !== '"') {
        if (text[i] === "\\") {
          out += text[i + 1] === "\n" ? " \n" : "  ";
          i += 2;
          continue;
        }
        out += text[i] === "\n" ? "\n" : " ";
        i += 1;
      }
      if (i < text.length) { out += " "; i += 1; }
      continue;
    }
    out += c; i += 1;
  }
  return out;
}

function swiftFiles(dir) {
  const result = [];
  for (const entry of readdirSync(dir)) {
    const full = join(dir, entry);
    if (statSync(full).isDirectory()) result.push(...swiftFiles(full));
    else if (entry.endsWith(".swift")) result.push(full);
  }
  return result;
}

const files = swiftFiles(join(iosDir, "SputnikMaps"));
const sources = new Map();
for (const file of files) {
  const raw = readFileSync(file, "utf8");
  sources.set(file, { raw, code: stripSwift(raw) });
}

section("Swift: баланс скобок, импорты, форматирование");
{
  const open = "([{";
  const close = { ")": "(", "]": "[", "}": "{" };
  for (const file of files) {
    const { raw, code } = sources.get(file);
    const name = relative(iosDir, file);
    const stack = [];
    let line = 1;
    let broken = false;
    for (const ch of code) {
      if (ch === "\n") line += 1;
      if (open.includes(ch)) stack.push({ ch, line });
      else if (ch in close) {
        const top = stack.pop();
        if (!top || top.ch !== close[ch]) {
          check(false, `${name}:${line}: несогласованная скобка '${ch}'`);
          broken = true;
          break;
        }
      }
    }
    if (!broken && stack.length > 0) {
      const top = stack[stack.length - 1];
      check(false, `${name}:${top.line}: не закрыта скобка '${top.ch}'`);
    }
    check(/^import\s+\w+/m.test(raw), `${name}: нет ни одного import`);
    check(!raw.includes("\t"), `${name}: содержит табуляцию`);
    if (!raw.endsWith("\n")) check(false, `${name}: нет перевода строки в конце файла`);
  }
  console.log(`  проверено файлов: ${files.length}`);
}

function sourceByName(suffix) {
  for (const [file, value] of sources) {
    if (file.replace(/\\/g, "/").endsWith(suffix)) return value;
  }
  return null;
}

const models = sourceByName("Sources/SputnikKit/Models.swift");
const theme = sourceByName("Sources/SputnikKit/Theme.swift");
check(Boolean(models), "не найден Models.swift");
check(Boolean(theme), "не найден Theme.swift");

function enumCasesFromRaw(source, enumName) {
  // Берёт текст enum от объявления до закрывающей скобки на нулевом отступе.
  const re = new RegExp(`enum\\s+${enumName}\\b[^{]*\\{([\\s\\S]*?)\\n\\}`);
  const match = source.raw.match(re);
  return match ? match[1] : null;
}

function rawValueCases(source, enumName) {
  const block = enumCasesFromRaw(source, enumName);
  if (!block) return [];
  return [...block.matchAll(/case\s+\w+\s*=\s*"([^"]+)"/g)].map((m) => m[1]);
}

function plainCases(source, enumName) {
  const block = enumCasesFromRaw(source, enumName);
  if (!block) return [];
  // Только объявления case в начале строки (не switch-ветки `case .foo:`).
  return [...block.matchAll(/^\s*case\s+(\w+)\s*$/gm)].map((m) => m[1]);
}

/** Возвращает имена сохранённых свойств `public let` на верхнем уровне struct из очищенного кода. */
function structStoredProperties(source, structName) {
  const code = source.code;
  const re = new RegExp(`\\bstruct\\s+${structName}\\b[^{]*\\{`, "g");
  const match = re.exec(code);
  if (!match) return null;
  let index = match.index + match[0].length - 1; // позиция '{'
  let depth = 0;
  let end = -1;
  let topLevel = "";
  for (let i = index; i < code.length; i += 1) {
    const ch = code[i];
    if (ch === "{") depth += 1;
    else if (ch === "}") {
      depth -= 1;
      if (depth === 0) { end = i; break; }
    } else if (depth === 1) {
      topLevel += ch;
    }
  }
  if (end < 0) return null;
  return [...topLevel.matchAll(/public\s+let\s+(\w+)\s*:/g)].map((m) => m[1]);
}

function checkStruct(source, structName, expectedKeys, label) {
  const props = structStoredProperties(source, structName);
  if (props === null) {
    check(false, `не найден struct ${structName}`);
    return;
  }
  const same = props.length === expectedKeys.length && [...props].sort().join("|") === [...expectedKeys].sort().join("|");
  check(same, `${label ?? structName}: Swift-поля [${props.join(", ")}] ≠ JSON [${expectedKeys.join(", ")}]`);
  console.log(`  ${same ? "✓" : "✗"} ${label ?? structName}: ${expectedKeys.length} полей`);
}

section("Swift: Codable-модели ↔ JSON");
if (models) {
  checkStruct(models, "MetroData", Object.keys(metro));
  checkStruct(models, "MetroLine", Object.keys(metro.lines[0]));
  checkStruct(models, "MetroStation", Object.keys(metro.lines[0].stations[0]));
  checkStruct(models, "MetroLineSummary", Object.keys(metro.summaries[0]));
  checkStruct(models, "TransitData", Object.keys(transit));
  checkStruct(models, "TransitStop", Object.keys(transit.stops[0]));
  checkStruct(models, "TransitRoute", Object.keys(transit.routes[0]));
  checkStruct(models, "MapData", Object.keys(map));
  checkStruct(models, "Road", Object.keys(map.roads[0]));
  checkStruct(models, "WaterBody", Object.keys(map.waterBodies[0]));
  checkStruct(models, "ParkArea", Object.keys(map.parks[0]));
  checkStruct(models, "BuildingBlock", Object.keys(map.blocks[0]));
  checkStruct(models, "Place", Object.keys(map.places[0]));
  checkStruct(models, "MapPoint", ["x", "y"]);
  checkStruct(models, "LiveVehicle", [
    "id", "routeId", "routeNumber", "routeName", "mode", "color", "x", "y", "destination",
    "destinationStopId", "nextStopId", "nextStopName", "etaNextStopMinutes", "etaDestinationMinutes",
    "progress", "directionForward", "speedKmh", "occupancyPercent",
  ]);
  checkStruct(models, "StopArrival", [
    "stopId", "routeId", "routeNumber", "routeName", "mode", "color", "destination",
    "vehicleId", "etaMinutes", "clockTime", "followingTimes", "isLive",
  ]);
  checkStruct(models, "ThemeTokens", Object.keys(tokens));
  checkStruct(models, "ThemePreset", Object.keys(tokens.themes[0]));
  checkStruct(models, "ThemeContrastSchemes", Object.keys(tokens.themes[0].schemes));
  checkStruct(models, "ThemeModeSchemes", Object.keys(tokens.themes[0].schemes.standard));
  checkStruct(models, "ThemeScheme", ["roles"], "ThemeScheme (плюс singleValueContainer)");
}

section("Swift: enum'ы ↔ JSON");
if (models && theme) {
  const roleCases = plainCases(theme, "ThemeRole");
  check(JSON.stringify(roleCases) === JSON.stringify(tokens.roles), "ThemeRole: case'ы и порядок совпадают с tokens.roles");

  const themeIds = plainCases(theme, "ThemeId");
  check(JSON.stringify(themeIds) === JSON.stringify(tokens.themes.map((t) => t.id)), "ThemeId: case'ы совпадают с id тем");

  const transitModes = rawValueCases(models, "TransitMode");
  check(JSON.stringify([...transitModes].sort()) === JSON.stringify([...MODES].sort()), `TransitMode raw values: [${transitModes}]`);

  const categories = rawValueCases(models, "PlaceCategory");
  const dataCategories = [...new Set(map.places.map((p) => p.category))];
  check(categories.length === 8 && JSON.stringify([...categories].sort()) === JSON.stringify([...dataCategories].sort()), `PlaceCategory raw values: [${categories}]`);

  const roadKinds = rawValueCases(models, "RoadKind");
  check(JSON.stringify([...roadKinds].sort()) === JSON.stringify([...new Set(map.roads.map((r) => r.kind))].sort()), `RoadKind raw values: [${roadKinds}]`);

  const blockKinds = rawValueCases(models, "BlockKind");
  check(JSON.stringify([...blockKinds].sort()) === JSON.stringify([...new Set(map.blocks.map((b) => b.kind))].sort()), `BlockKind raw values: [${blockKinds}]`);

  for (const key of tokens.contrasts) {
    check(theme.raw.includes(`return "${key}"`), `ContrastLevel.key: нет ветки для "${key}"`);
  }
  console.log("  ✓ ThemeRole, ThemeId, TransitMode, PlaceCategory, RoadKind, BlockKind, ContrastLevel");
}

// ---------------------------------------------------------------------------
// Итог
// ---------------------------------------------------------------------------

console.log("");
if (failures > 0) {
  console.error(`Проверка не пройдена: ${failures} ошибок.`);
  process.exit(1);
}
console.log("Все проверки пройдены: JSON-схемы, копии ресурсов, соответствие Swift-моделей и баланс скобок.");
