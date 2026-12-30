#!/usr/bin/env node
// mapsd3 OSS geo BFF — zero-dependency proxy/normalizer for MapLibre clients.
// Upstream URLs and keys come from environment; nothing is logged or hardcoded.
// See docs/GEO_OSS_MIGRATION.md §5 for the contract.

import http from "node:http";
import { URL } from "node:url";

const PORT = Number(process.env.PORT || 8787);
const PHOTON_URL = (process.env.GEO_PHOTON_URL || "https://photon.komoot.io").replace(/\/+$/, "");
const NOMINATIM_URL = (process.env.GEO_NOMINATIM_URL || "https://nominatim.openstreetmap.org").replace(/\/+$/, "");
const VALHALLA_URL = (process.env.GEO_VALHALLA_URL || "https://valhalla1.openstreetmap.de").replace(/\/+$/, "");
const OSRM_URL = (process.env.GEO_OSRM_URL || "https://router.project-osrm.org").replace(/\/+$/, "");
const OSRM_FOOT_URL = (process.env.GEO_OSRM_FOOT_URL || "https://routing.openstreetmap.de/routed-foot").replace(/\/+$/, "");
const OSRM_BIKE_URL = (process.env.GEO_OSRM_BIKE_URL || "https://routing.openstreetmap.de/routed-bike").replace(/\/+$/, "");
const OTP_URL = (process.env.GEO_OTP_URL || "").replace(/\/+$/, "");
const OSM_TILE_URL = process.env.OSM_TILE_URL || "https://tile.openstreetmap.org/{z}/{x}/{y}.png";
const HAS_MAPTILER = Boolean((process.env.MAPTILER_API_KEY || "").trim());
const USER_AGENT = "mapsd3-geo-bff/1.3 (https://github.com/Exeshn1k/mapsd3)";
const ATTRIBUTION = "© OpenStreetMap contributors";

async function fetchJson(url, options = {}, timeoutMs = 8000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, {
      ...options,
      signal: controller.signal,
      headers: {
        "User-Agent": USER_AGENT,
        Accept: "application/json, application/geo+json, */*",
        "Accept-Language": "ru-RU,ru;q=0.9,en;q=0.7",
        ...(options.headers || {}),
      },
    });
    const text = await res.text();
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return JSON.parse(text);
  } finally {
    clearTimeout(timer);
  }
}

function normPlaceFromPhoton(feature) {
  const coords = feature?.geometry?.coordinates;
  if (!Array.isArray(coords) || coords.length < 2) return null;
  const [lon, lat] = coords.map(Number);
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) return null;
  const p = feature.properties || {};
  const street = [p.street, p.housenumber].filter(Boolean).join(" ");
  const city = [p.postcode, p.city].filter(Boolean).join(" ");
  const name = String(p.name || street || p.city || "").trim();
  if (!name) return null;
  const addressParts = [street && street !== name ? street : "", city, p.state, p.country].filter(Boolean);
  const id = p.osm_id ? `photon:${p.osm_type || ""}:${p.osm_id}` : `photon:${lat},${lon}:${name}`;
  return {
    id,
    name,
    address: [...new Set(addressParts)].join(", "),
    lat,
    lon,
    category: [p.osm_key, p.osm_value].filter(Boolean).join(":"),
    source: "photon",
  };
}

function normPlaceFromNominatim(o) {
  const lat = Number(o.lat);
  const lon = Number(o.lon);
  if (!Number.isFinite(lat) || !Number.isFinite(lon)) return null;
  const display = String(o.display_name || "").trim();
  const name = String(o.name || display.split(",")[0] || "").trim();
  if (!name) return null;
  return {
    id: `nominatim:${o.place_id || `${o.osm_type || ""}:${o.osm_id || ""}`}`,
    name,
    address: display,
    lat,
    lon,
    category: [o.category, o.type].filter(Boolean).join(":"),
    source: "nominatim",
  };
}

function decodePolyline(encoded, precision = 6) {
  if (!encoded) return [];
  const factor = 10 ** precision;
  const out = [];
  let index = 0;
  let lat = 0;
  let lon = 0;
  while (index < encoded.length) {
    let shift = 0;
    let value = 0;
    let byte;
    do {
      byte = encoded.charCodeAt(index++) - 63;
      value |= (byte & 0x1f) << shift;
      shift += 5;
    } while (byte >= 0x20);
    lat += value & 1 ? ~(value >> 1) : value >> 1;
    shift = 0;
    value = 0;
    do {
      byte = encoded.charCodeAt(index++) - 63;
      value |= (byte & 0x1f) << shift;
      shift += 5;
    } while (byte >= 0x20);
    lon += value & 1 ? ~(value >> 1) : value >> 1;
    out.push({ lat: lat / factor, lon: lon / factor });
  }
  return out;
}

function normValhallaRoutes(root, mode) {
  if (!root?.trip) throw new Error("valhalla: no trip");
  const summary = root.trip.summary || {};
  const geometry = [];
  const steps = [];
  for (const leg of root.trip.legs || []) {
    geometry.push(...decodePolyline(leg.shape, 6));
    for (const m of leg.maneuvers || []) {
      if (m.instruction) steps.push({ instruction: m.instruction, distanceMeters: Number(m.length || 0) * 1000 });
    }
  }
  if (geometry.length < 2) throw new Error("valhalla: empty geometry");
  return [{
    id: `valhalla:${mode}:${geometry[0].lat.toFixed(5)},${geometry[0].lon.toFixed(5)}`,
    mode: mode.toUpperCase(),
    distanceKm: Number(summary.length || 0),
    durationMinutes: Math.max(1, Math.ceil(Number(summary.time || 0) / 60)),
    summary: steps[0]?.instruction || "Маршрут Valhalla",
    geometry,
    steps,
    source: "valhalla",
    degraded: false,
    degradationReason: null,
  }];
}

function normOsrmRoutes(root, mode) {
  if (root?.code !== "Ok") throw new Error(`osrm: ${root?.code || "error"}`);
  const out = [];
  for (const [i, r] of (root.routes || []).entries()) {
    const geometry = (r.geometry?.coordinates || []).map(([lon, lat]) => ({ lat, lon }));
    if (geometry.length < 2) continue;
    const steps = [];
    for (const leg of r.legs || []) {
      for (const s of leg.steps || []) {
        const type = s.maneuver?.type || "";
        const modifier = s.maneuver?.modifier || "";
        const action = type === "depart" ? "Начните движение"
          : type === "arrive" ? "Прибытие"
          : type === "turn" ? (modifier === "left" ? "Поверните налево" : modifier === "right" ? "Поверните направо" : "Поверните")
          : type === "roundabout" || type === "rotary" ? "Круговое движение"
          : "Следуйте";
        const street = s.name ? ` по ${s.name}` : "";
        steps.push({ instruction: `${action}${street}`, distanceMeters: Number(s.distance || 0) });
      }
    }
    out.push({
      id: `osrm:${mode}:${i}:${geometry[0].lat.toFixed(5)},${geometry[0].lon.toFixed(5)}`,
      mode: mode.toUpperCase(),
      distanceKm: Number(r.distance || 0) / 1000,
      durationMinutes: Math.max(1, Math.ceil(Number(r.duration || 0) / 60)),
      summary: "Резервный маршрут OSRM",
      geometry,
      steps,
      source: "osrm",
      degraded: true,
      degradationReason: "valhalla_fallback_osrm",
    });
  }
  return out;
}

function normOtp(root) {
  if (root?.errors?.length) throw new Error(`otp: ${root.errors[0]?.message || "GraphQL error"}`);
  const itineraries = root?.data?.plan?.itineraries || [];
  const out = [];
  for (const [i, it] of itineraries.entries()) {
    const geometry = [];
    const steps = [];
    let distanceM = 0;
    for (const leg of it.legs || []) {
      geometry.push(...decodePolyline(leg.legGeometry?.points || "", 5));
      const legDistance = Number(leg.distance || 0);
      distanceM += legDistance;
      const mode = String(leg.mode || "").toUpperCase();
      const toName = leg.to?.name || "";
      const shortName = leg.route?.shortName || "";
      const instruction = mode === "WALK"
        ? `Пешком до «${toName}»`
        : `${shortName ? `Транспорт ${shortName}` : mode}: до «${toName}»`;
      steps.push({ instruction, distanceMeters: legDistance });
    }
    if (geometry.length < 2) continue;
    out.push({
      id: `otp:${i}`,
      mode: "TRANSIT",
      distanceKm: distanceM / 1000,
      durationMinutes: Math.max(1, Math.ceil(Number(it.duration || 0) / 60)),
      summary: it.startTime ? `OTP · отправление ${it.startTime}` : "Маршрут OTP",
      geometry,
      steps,
      source: "otp",
      degraded: false,
      degradationReason: null,
    });
  }
  return out;
}

async function otpPlan(from, to) {
  const endpoint = OTP_URL.endsWith("/gtfs/v1") ? OTP_URL : `${OTP_URL}/gtfs/v1`;
  const query = `
    query Plan($fromLat: Float!, $fromLon: Float!, $toLat: Float!, $toLon: Float!) {
      plan(from: {lat: $fromLat, lon: $fromLon}, to: {lat: $toLat, lon: $toLon},
           transportModes: [{mode: WALK}, {mode: TRANSIT}]) {
        itineraries {
          duration startTime
          legs {
            mode startTime endTime duration distance
            legGeometry { points }
            from { name } to { name }
            route { shortName longName }
          }
        }
      }
    }`;
  const variables = { fromLat: from.lat, fromLon: from.lon, toLat: to.lat, toLon: to.lon };
  return fetchJson(endpoint, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ query, variables }) });
}

function osmStyleJson() {
  return {
    version: 8,
    name: "mapsd3 OSM raster (BFF)",
    sources: {
      osm: {
        type: "raster",
        tiles: [OSM_TILE_URL],
        tileSize: 256,
        minzoom: 0,
        maxzoom: 19,
        attribution: ATTRIBUTION,
      },
    },
    layers: [{ id: "osm", type: "raster", source: "osm" }],
  };
}

function send(res, status, body) {
  const payload = JSON.stringify(body);
  res.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(payload);
}

async function readJson(req) {
  let raw = "";
  for await (const chunk of req) {
    raw += chunk;
    if (raw.length > 256 * 1024) throw new Error("body too large");
  }
  return raw ? JSON.parse(raw) : {};
}

async function handle(req, res) {
  const url = new URL(req.url, "http://localhost");
  const path = url.pathname;
  if (req.method === "GET" && path === "/healthz") {
    return send(res, 200, { status: "ok", providers: { photon: true, nominatim: true, valhalla: true, osrm: true, otp: Boolean(OTP_URL), maptiler: HAS_MAPTILER } });
  }
  if (req.method === "GET" && path === "/api/geo/style") return send(res, 200, osmStyleJson());

  if (req.method === "GET" && (path === "/api/geo/search" || path === "/api/geo/reverse")) {
    try {
      if (path === "/api/geo/search") {
        const q = (url.searchParams.get("q") || "").trim();
        const limit = Math.min(20, Math.max(1, Number(url.searchParams.get("limit") || 10)));
        if (!q) return send(res, 200, { places: [], source: "photon", degraded: false });
        const lat = url.searchParams.get("lat");
        const lon = url.searchParams.get("lon");
        const bias = lat && lon ? `&lat=${encodeURIComponent(lat)}&lon=${encodeURIComponent(lon)}&zoom=12` : "";
        try {
          const photon = await fetchJson(`${PHOTON_URL}/api/?q=${encodeURIComponent(q)}&limit=${limit}&lang=ru${bias}`);
          const places = (photon.features || []).map(normPlaceFromPhoton).filter(Boolean);
          if (places.length) return send(res, 200, { places, source: "photon", degraded: false });
        } catch { /* fallback to Nominatim */ }
        try {
          const nom = await fetchJson(`${NOMINATIM_URL}/search?format=jsonv2&limit=${limit}&accept-language=ru&q=${encodeURIComponent(q)}`);
          const places = (Array.isArray(nom) ? nom : []).map(normPlaceFromNominatim).filter(Boolean);
          return send(res, 200, { places, source: "nominatim", degraded: true, reason: "photon_fallback_nominatim" });
        } catch {
          return send(res, 502, { error: "upstream_error", provider: "photon+nominatim" });
        }
      }
      const lat = Number(url.searchParams.get("lat"));
      const lon = Number(url.searchParams.get("lon"));
      if (!Number.isFinite(lat) || !Number.isFinite(lon)) return send(res, 400, { error: "bad_coordinates" });
      try {
        const photon = await fetchJson(`${PHOTON_URL}/reverse?lat=${lat}&lon=${lon}&limit=1&lang=ru`);
        const place = (photon.features || []).map(normPlaceFromPhoton).find(Boolean);
        if (place) return send(res, 200, { place, source: "photon", degraded: false });
      } catch { /* fallback */ }
      try {
        const nom = await fetchJson(`${NOMINATIM_URL}/reverse?format=jsonv2&lat=${lat}&lon=${lon}&accept-language=ru`);
        const place = normPlaceFromNominatim(nom);
        if (!place) return send(res, 404, { error: "not_found" });
        return send(res, 200, { place, source: "nominatim", degraded: true, reason: "photon_fallback_nominatim" });
      } catch {
        return send(res, 502, { error: "upstream_error", provider: "photon+nominatim" });
      }
    } catch {
      return send(res, 500, { error: "internal_error" });
    }
  }

  if (req.method === "POST" && path === "/api/geo/route") {
    try {
      const body = await readJson(req);
      const mode = body.mode === "bike" || body.mode === "foot" ? body.mode : "car";
      const from = body.from;
      const to = body.to;
      if (!from || !to) return send(res, 400, { error: "bad_request" });
      const costing = mode === "bike" ? "bicycle" : mode === "foot" ? "pedestrian" : "auto";
      try {
        const root = await fetchJson(`${VALHALLA_URL}/route`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            locations: [{ lat: from.lat, lon: from.lon }, { lat: to.lat, lon: to.lon }],
            costing,
            directions_options: { units: "kilometers", language: "ru-RU" },
          }),
        });
        const routes = normValhallaRoutes(root, mode);
        return send(res, 200, { routes, source: "valhalla", degraded: false });
      } catch { /* fallback OSRM */ }
      try {
        const base = mode === "foot" ? OSRM_FOOT_URL : mode === "bike" ? OSRM_BIKE_URL : OSRM_URL;
        const profile = mode === "foot" ? "foot" : mode === "bike" ? "bike" : "driving";
        const coords = `${from.lon},${from.lat};${to.lon},${to.lat}`;
        const root = await fetchJson(`${base}/route/v1/${profile}/${coords}?overview=full&geometries=geojson&steps=true&alternatives=false`);
        const routes = normOsrmRoutes(root, mode);
        if (!routes.length) return send(res, 404, { error: "route_not_found" });
        return send(res, 200, { routes, source: "osrm", degraded: true, reason: "valhalla_fallback_osrm" });
      } catch {
        return send(res, 502, { error: "upstream_error", provider: "valhalla+osrm" });
      }
    } catch {
      return send(res, 400, { error: "bad_request" });
    }
  }

  if (req.method === "POST" && path === "/api/geo/transit") {
    if (!OTP_URL) return send(res, 503, { error: "otp_unavailable", fallback: "schedule", degraded: true });
    try {
      const body = await readJson(req);
      if (!body.from || !body.to) return send(res, 400, { error: "bad_request" });
      const root = await otpPlan(body.from, body.to);
      const routes = normOtp(root);
      return send(res, 200, { routes, source: "otp", degraded: false });
    } catch (e) {
      return send(res, 502, { error: "upstream_error", provider: "otp" });
    }
  }

  return send(res, 404, { error: "not_found" });
}

const server = http.createServer((req, res) => {
  handle(req, res).catch(() => send(res, 500, { error: "internal_error" }));
});
server.listen(PORT, () => {
  console.log(`mapsd3 geo-bff listening on http://127.0.0.1:${PORT} (OTP ${OTP_URL ? "configured" : "not configured"}, MapTiler ${HAS_MAPTILER ? "configured" : "not configured"})`);
});
