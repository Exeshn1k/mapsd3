#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Regenerate core/src/main/kotlin/com/mapsd3/data/MetroData.kt from the official MosMetro schema.

Source: https://prodapp.mosmetro.ru/api/schema/v1.0 (the same public schema used by the
MosMetro app; no API key required). The script orders every line through the schema's
`connections`, builds interchange groups from `transitions`, projects real station
coordinates into the 1000 x 760 schematic canvas and writes a compact Kotlin file.

Usage:
    python tools/generate-metro-data.py [path-to-cached-schema.json]
"""
from __future__ import annotations

import json
import math
import re
import sys
import urllib.request
from collections import defaultdict, deque
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "core" / "src" / "main" / "kotlin" / "com" / "mapsd3" / "data" / "MetroData.kt"
SCHEMA_URL = "https://prodapp.mosmetro.ru/api/schema/v1.0"
CACHE = Path(r"D:\Android\mosmetro-schema.json")

# Display labels and presentation order used by the app.
DISPLAY_NUMBER = {
    "13": "8А",   # Солнцевская линия
    "14": "D1",   # МЦД-1
    "15": "D2",   # МЦД-2
    "16": "14",   # МЦК (исторически линия 14)
    "17": "15",   # Некрасовская линия
    "36": "D3",   # МЦД-3
    "37": "D4",   # МЦД-4
    "38": "D4А",  # МЦД-4А (ответвление)
    "75": "16",   # Троицкая линия
    "83": "17",   # Рублёво-Архангельская линия
}
DISPLAY_ORDER = {
    "1": 1, "2": 2, "3": 3, "4": 4, "5": 5, "6": 6, "7": 7, "8": 8, "13": 9,
    "9": 10, "10": 11, "11": 12, "12": 13, "17": 14, "75": 15, "83": 16,
    "16": 17, "14": 18, "15": 19, "36": 20, "37": 21, "38": 22,
}
CIRCLE_IDS = {"6", "11", "16"}


def load_schema() -> dict:
    try:
        req = urllib.request.Request(
            SCHEMA_URL,
            headers={"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:137.0) Gecko/20100101 Firefox/137.0"},
        )
        with urllib.request.urlopen(req, timeout=30) as r:
            return json.loads(r.read().decode("utf-8"))["data"]
    except Exception as exc:  # offline fallback for regeneration
        if CACHE.exists():
            print("network failed (%s), using cached %s" % (exc, CACHE))
            return json.loads(CACHE.read_text(encoding="utf-8"))["data"]
        raise


def order_line(line: dict, nodes: list[int], adj: dict[int, list[int]]) -> list[int]:
    """Return the station order along a line (handles simple paths, cycles and one branch)."""
    node_set = set(nodes)
    start = line.get("stationStartId")
    end = line.get("stationEndId")
    if line["id"] in CIRCLE_IDS:
        # Cycle: start at startId and walk in either direction until we return.
        start = start if start in node_set else nodes[0]
        order = [start]
        prev = None
        cur = start
        while True:
            nxt = [n for n in adj[cur] if n in node_set and n != prev]
            if not nxt:
                break
            # Prefer an unvisited neighbour; on the last step this closes the loop.
            unvisited = [n for n in nxt if n not in order]
            nxt_node = unvisited[0] if unvisited else nxt[0]
            if nxt_node == start:
                break
            order.append(nxt_node)
            prev, cur = cur, nxt_node
        return order

    # Simple path: BFS from start to end.
    if start not in node_set:
        start = next(n for n in nodes if len([x for x in adj[n] if x in node_set]) == 1)
    if end not in node_set:
        leaves = [n for n in nodes if len([x for x in adj[n] if x in node_set]) == 1]
        end = leaves[-1] if leaves else start
    parent = {start: None}
    q = deque([start])
    while q:
        cur = q.popleft()
        if cur == end:
            break
        for n in adj[cur]:
            if n in node_set and n not in parent:
                parent[n] = cur
                q.append(n)
    if end not in parent:
        # Fallback: walk in node order.
        return nodes
    path = []
    cur = end
    while cur is not None:
        path.append(cur)
        cur = parent[cur]
    order = list(reversed(path))

    # Attach any leftover branch stations right after the station they connect to.
    remaining = [n for n in nodes if n not in order]
    while remaining:
        progressed = False
        for n in list(remaining):
            parents = [m for m in adj[n] if m in order]
            if parents:
                idx = order.index(parents[0])
                order.insert(idx + 1, n)
                remaining.remove(n)
                progressed = True
        if not progressed:
            order.extend(remaining)
            break
    return order


def luminance(rgb: int) -> float:
    r = (rgb >> 16) & 0xFF
    g = (rgb >> 8) & 0xFF
    b = rgb & 0xFF
    return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0


def kstr(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def main() -> None:
    schema = load_schema()
    stations = [s for s in schema["stations"] if not s.get("perspective")]
    lines = [l for l in schema["lines"] if not l.get("perspective")]
    by_id = {s["id"]: s for s in stations}
    line_by_id = {l["id"]: l for l in lines}
    nodes_by_line: dict[int, list[int]] = defaultdict(list)
    for s in stations:
        nodes_by_line[s["lineId"]].append(s["id"])

    # Line adjacency from connections.
    raw_adj: dict[int, list[int]] = defaultdict(list)
    for c in schema["connections"]:
        a, b = c["stationFromId"], c["stationToId"]
        if a in by_id and b in by_id and by_id[a]["lineId"] == by_id[b]["lineId"]:
            raw_adj[a].append(b)
            raw_adj[b].append(a)

    # Interchange groups from transitions (union-find).
    parent = {s["id"]: s["id"] for s in stations}

    def find(x: int) -> int:
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    def union(a: int, b: int) -> None:
        ra, rb = find(a), find(b)
        if ra != rb:
            parent[rb] = ra

    for t in schema["transitions"]:
        a, b = t["stationFromId"], t["stationToId"]
        if a in parent and b in parent:
            union(a, b)
    groups: dict[int, list[int]] = defaultdict(list)
    for s in stations:
        groups[find(s["id"])].append(s["id"])
    group_lines: dict[int, list[str]] = {}
    for root, members in groups.items():
        lset = sorted({str(by_id[m]["lineId"]) for m in members})
        group_lines[root] = lset

    # Project real coordinates into the 1000 x 760 world with preserved aspect ratio.
    lats = [s["location"]["lat"] for s in stations]
    lons = [s["location"]["lon"] for s in stations]
    mean_lat = sum(lats) / len(lats)
    cos_lat = math.cos(math.radians(mean_lat))
    min_lon, max_lon = min(lons), max(lons)
    min_lat, max_lat = min(lats), max(lats)
    span_x = (max_lon - min_lon) * cos_lat
    span_y = max_lat - min_lat
    margin_x, margin_y = 60.0, 45.0
    scale = min((1000 - 2 * margin_x) / span_x, (760 - 2 * margin_y) / span_y)
    offset_x = (1000 - span_x * scale) / 2.0
    offset_y = (760 - span_y * scale) / 2.0

    def project(lat: float, lon: float) -> tuple[float, float]:
        x = offset_x + (lon - min_lon) * cos_lat * scale
        y = offset_y + (max_lat - lat) * scale
        return round(x, 2), round(y, 2)

    # Order and write each line.
    out: list[str] = []
    out.append("package com.mapsd3.data")
    out.append("")
    out.append("/**")
    out.append(" * Станция метро на схеме (географические координаты, спроецированные в canvas 1000 x 760).")
    out.append(" *")
    out.append(" * [apiId] — числовой id станции в официальной схеме MosMetro (prodapp.mosmetro.ru/api/schema/v1.0);")
    out.append(" * по нему загружаются ближайшие поезда в реальном времени. [lines] — все линии пересадочного узла.")
    out.append(" */")
    out.append("data class MetroStation(")
    out.append("    val id: String,")
    out.append("    val apiId: Int,")
    out.append("    val name: String,")
    out.append("    val x: Float,")
    out.append("    val y: Float,")
    out.append("    val lines: List<String>,")
    out.append("    val isInterchange: Boolean = false,")
    out.append("    val district: String = \"\",")
    out.append("    val lat: Double = 0.0,")
    out.append("    val lon: Double = 0.0")
    out.append(")")
    out.append("")
    out.append("/** Линия метро. Для кольцевых линий [isCircle] = true, станции идут по замкнутому кругу. */")
    out.append("data class MetroLine(")
    out.append("    val id: String,")
    out.append("    val number: String,")
    out.append("    val name: String,")
    out.append("    val color: Long,")
    out.append("    val textColor: Long,")
    out.append("    val stations: List<MetroStation>,")
    out.append("    val isCircle: Boolean = false,")
    out.append("    val description: String")
    out.append(")")
    out.append("")
    out.append("/** Краткая сводка по линии для списков и карточек. */")
    out.append("data class MetroLineSummary(")
    out.append("    val id: String,")
    out.append("    val number: String,")
    out.append("    val name: String,")
    out.append("    val color: Long,")
    out.append("    val stationCount: Int,")
    out.append("    val description: String")
    out.append(")")
    out.append("")
    out.append("/**")
    out.append(" * Официальная схема Московского метрополитена (включая МЦК и МЦД).")
    out.append(" *")
    out.append(" * Сгенерировано из https://prodapp.mosmetro.ru/api/schema/v1.0 скриптом")
    out.append(" * tools/generate-metro-data.py. Названия линий и станций, цвета, пересадки и координаты — из схемы;")
    out.append(" * интервалы движения и время работы в схеме отсутствуют и в приложении не выдумываются.")
    out.append(" */")
    out.append("object MetroData {")
    out.append("")
    out.append("    val lines: List<MetroLine> = listOf(")

    ordered_lines = sorted(lines, key=lambda l: DISPLAY_ORDER.get(str(l["id"]), 99))
    summary_count = 0
    for li, line in enumerate(ordered_lines):
        lid = line["id"]
        lid_s = str(lid)
        nodes = nodes_by_line[lid]
        order = order_line(line, nodes, raw_adj)
        if len(order) != len(nodes):
            print("WARN line %s ordered %d of %d stations" % (lid, len(order), len(nodes)))
        number = DISPLAY_NUMBER.get(lid_s, lid_s)
        name = re.sub(r"\s+линия$", "", line["name"]["ru"].strip())
        if number in ("14", "D1", "D2", "D3", "D4", "D4А"):
            # Keep official names for MCC/MCD lines ("МЦК", "МЦД-1", ...).
            name = line["name"]["ru"].strip()
        color = int(line["color"].lstrip("#"), 16) & 0xFFFFFF
        text_color = 0x000000 if luminance(color) > 0.62 else 0xFFFFFF
        circle = lid_s in CIRCLE_IDS
        desc = "Официальная схема MosMetro · %d %s" % (
            len(order),
            "станция" if len(order) % 10 == 1 and len(order) % 100 != 11
            else "станции" if len(order) % 10 in (2, 3, 4) and len(order) % 100 not in (12, 13, 14)
            else "станций",
        )
        out.append("        MetroLine(")
        out.append("            id = %s," % kstr(lid_s))
        out.append("            number = %s," % kstr(number))
        out.append("            name = %s," % kstr(name))
        out.append("            color = 0xFF%06XL," % color)
        out.append("            textColor = 0xFF%06XL," % text_color)
        out.append("            isCircle = %s," % ("true" if circle else "false"))
        out.append("            description = %s," % kstr(desc))
        out.append("            stations = listOf(")
        for sid in order:
            st = by_id[sid]
            x, y = project(st["location"]["lat"], st["location"]["lon"])
            root = find(sid)
            node_lines = group_lines[root]
            is_interchange = len(node_lines) > 1
            station_name = st["name"]["ru"].strip()
            lines_kotlin = ", ".join(kstr(x) for x in node_lines)
            out.append(
                "                MetroStation(id = %s, apiId = %d, name = %s, x = %.2ff, y = %.2ff, lines = listOf(%s), isInterchange = %s, lat = %.6f, lon = %.6f),"
                % (kstr("%s_%d" % (lid_s, sid)), sid, kstr(station_name), x, y, lines_kotlin, "true" if is_interchange else "false", st["location"]["lat"], st["location"]["lon"])
            )
            summary_count += 1
        out.append("            ),")
        out.append("        ),")
        # separate lines for readability
        if li != len(ordered_lines) - 1:
            out.append("")
    out.append("    )")
    out.append("")
    out.append("    val lineSummaries: List<MetroLineSummary> = lines.map { line ->")
    out.append("        MetroLineSummary(")
    out.append("            id = line.id,")
    out.append("            number = line.number,")
    out.append("            name = line.name,")
    out.append("            color = line.color,")
    out.append("            stationCount = line.stations.size,")
    out.append("            description = line.description,")
    out.append("        )")
    out.append("    }")
    out.append("")
    out.append("    private val stationsById: Map<String, MetroStation> by lazy {")
    out.append("        lines.asSequence().flatMap { it.stations.asSequence() }.associateBy { it.id }")
    out.append("    }")
    out.append("")
    out.append("    /** Названия пересадочных узлов (без дублей) — для экспорта и подсказок. */")
    out.append("    val interchangeNames: List<String> by lazy {")
    out.append("        stationsById.values.filter { it.isInterchange }.map { it.name }.distinct().sorted()")
    out.append("    }")
    out.append("")
    out.append("    private val stationsByApiId: Map<Int, MetroStation> by lazy {")
    out.append("        lines.asSequence().flatMap { it.stations.asSequence() }.associateBy { it.apiId }")
    out.append("    }")
    out.append("")
    out.append("    /** Находит линию по id (например, «1», «13», «16»). */")
    out.append("    fun lineById(id: String): MetroLine? = lines.firstOrNull { it.id == id || it.number == id }")
    out.append("")
    out.append("    /** Находит станцию по её уникальному id. */")
    out.append("    fun stationById(id: String): MetroStation? = stationsById[id]")
    out.append("")
    out.append("    /** Находит станцию по числовому id официальной схемы MosMetro. */")
    out.append("    fun stationByApiId(apiId: Int): MetroStation? = stationsByApiId[apiId]")
    out.append("")
    out.append("    /**")
    out.append("     * Поиск станций по названию: без учёта регистра, «ё» приравнивается к «е».")
    out.append("     * Одноимённые станции пересадочного узла возвращаются один раз (с полным списком [MetroStation.lines]).")
    out.append("     * Совпадения с начала названия идут первыми; пустой запрос возвращает пустой список.")
    out.append("     */")
    out.append("    fun searchStations(query: String): List<MetroStation> {")
    out.append("        val normalized = normalize(query)")
    out.append("        if (normalized.isEmpty()) return emptyList()")
    out.append("        return stationsById.values")
    out.append("            .filter { normalize(it.name).contains(normalized) }")
    out.append("            .distinctBy { normalize(it.name) }")
    out.append("            .sortedWith(")
    out.append("                compareBy<MetroStation> { !normalize(it.name).startsWith(normalized) }")
    out.append("                    .thenBy { it.name }")
    out.append("            )")
    out.append("    }")
    out.append("")
    out.append("    private fun normalize(value: String): String =")
    out.append("        value.trim().lowercase().replace('ё', 'е')")
    out.append("}")
    out.append("")

    OUT.write_text("\n".join(out), encoding="utf-8", newline="\n")
    print("wrote %s: %d lines, %d stations" % (OUT, len(ordered_lines), summary_count))


if __name__ == "__main__":
    main()
