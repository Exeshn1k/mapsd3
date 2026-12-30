// Generates M3 color schemes for every app theme, contrast level and light/dark mode.
// Usage: cd tools && node generate-themes.mjs
import * as m from '@material/material-color-utilities';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, '..');

export const themes = [
  { id: 'emerald', name: 'Изумруд', tagline: 'Свежий взгляд на город', seed: '#00796B' },
  { id: 'lavender', name: 'Лаванда', tagline: 'Мягкий вечерний вайб', seed: '#6750A4' },
  { id: 'sunset', name: 'Закат', tagline: 'Тёплые улицы и краски', seed: '#C4472D' },
  { id: 'ocean', name: 'Океан', tagline: 'Глубина и ясность', seed: '#0B5CAD' },
  { id: 'mint', name: 'Мята', tagline: 'Лёгкость на каждый день', seed: '#2E8B57' },
  { id: 'berry', name: 'Ягода', tagline: 'Смелый акцент в толпе', seed: '#A6265E' },
];

export const roles = [
  'primary', 'onPrimary', 'primaryContainer', 'onPrimaryContainer', 'inversePrimary',
  'secondary', 'onSecondary', 'secondaryContainer', 'onSecondaryContainer',
  'tertiary', 'onTertiary', 'tertiaryContainer', 'onTertiaryContainer',
  'background', 'onBackground',
  'surface', 'onSurface', 'surfaceVariant', 'onSurfaceVariant', 'surfaceTint',
  'inverseSurface', 'inverseOnSurface',
  'error', 'onError', 'errorContainer', 'onErrorContainer',
  'outline', 'outlineVariant', 'scrim',
  'surfaceBright', 'surfaceContainer', 'surfaceContainerHigh', 'surfaceContainerHighest',
  'surfaceContainerLow', 'surfaceContainerLowest', 'surfaceDim',
  'primaryFixed', 'primaryFixedDim', 'onPrimaryFixed', 'onPrimaryFixedVariant',
  'secondaryFixed', 'secondaryFixedDim', 'onSecondaryFixed', 'onSecondaryFixedVariant',
  'tertiaryFixed', 'tertiaryFixedDim', 'onTertiaryFixed', 'onTertiaryFixedVariant',
];

const contrasts = [
  { key: 0, api: 0.0, name: 'standard' },
  { key: 1, api: 0.5, name: 'medium' },
  { key: 2, api: 1.0, name: 'high' },
];

function argb(theme, isDark, level) {
  const seed = m.argbFromHex(theme.seed);
  const scheme = new m.SchemeTonalSpot(m.Hct.fromInt(seed), isDark, level);
  const d = m.MaterialDynamicColors;
  const out = {};
  for (const role of roles) {
    const dynamic = d[role];
    const value = dynamic.getArgb(scheme);
    out[role] = '#' + (value & 0xffffff).toString(16).padStart(6, '0').toUpperCase();
  }
  return out;
}

function ktColor(hex) {
  return `Color(0xFF${hex.slice(1)})`;
}

function schemeFn(name, map) {
  const lines = roles.map((r) => `        ${r} = ${ktColor(map[r])},`);
  return `    private fun ${name}(): ColorScheme = ColorScheme(\n${lines.join('\n')}\n    )\n`;
}

const fns = [];
const cases = [];
const json = { generatedBy: 'tools/generate-themes.mjs', colorSpace: 'HCT / TonalSpot', roles, contrasts: contrasts.map((c) => c.name), themes: [] };

for (const theme of themes) {
  const entry = { id: theme.id, name: theme.name, tagline: theme.tagline, seed: theme.seed, schemes: {} };
  const contrastBranches = [];
  for (const c of contrasts) {
    const lightName = `${theme.id}Light${c.key}`;
    const darkName = `${theme.id}Dark${c.key}`;
    const light = argb(theme, false, c.api);
    const dark = argb(theme, true, c.api);
    fns.push(schemeFn(lightName, light));
    fns.push(schemeFn(darkName, dark));
    contrastBranches.push(`            ${c.key} -> if (dark) ${darkName}() else ${lightName}()`);
    entry.schemes[c.name] = { light, dark };
  }
  cases.push(`        "${theme.id}" -> when (contrast) {\n${contrastBranches.join('\n')}\n            else -> if (dark) ${theme.id}Dark0() else ${theme.id}Light0()\n        }`);
  json.themes.push(entry);
}

const kt = `// GENERATED FILE — do not edit by hand. Run \`node tools/generate-themes.mjs\` to regenerate.
package com.sputnik.maps.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Exact Material 3 color roles produced by Material Color Utilities (SchemeTonalSpot)
 * for every theme preset, contrast level (0 = standard, 1 = medium, 2 = high) and mode.
 * The same source data is exported to ios/Resources/DesignTokens.json for the iOS port.
 */
object ThemePalettes {

    fun scheme(themeId: String, dark: Boolean, contrast: Int): ColorScheme = when (themeId) {
${cases.join('\n')}
        else -> if (dark) emeraldDark0() else emeraldLight0()
    }

${fns.join('\n')}
}
`;

const ktPath = path.join(root, 'app', 'src', 'main', 'java', 'com', 'sputnik', 'maps', 'ui', 'theme', 'ThemePalettes.kt');
fs.mkdirSync(path.dirname(ktPath), { recursive: true });
fs.writeFileSync(ktPath, kt);

const iosDir = path.join(root, 'ios', 'Resources');
fs.mkdirSync(iosDir, { recursive: true });
fs.writeFileSync(path.join(iosDir, 'DesignTokens.json'), JSON.stringify(json, null, 2));
fs.mkdirSync(path.join(root, 'docs'), { recursive: true });
fs.writeFileSync(path.join(root, 'docs', 'design-tokens.json'), JSON.stringify(json, null, 2));

console.log(`Generated ${fns.length} color schemes for ${themes.length} themes -> ${ktPath}`);
