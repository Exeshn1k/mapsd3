package com.sputnik.maps.export

import com.sputnik.maps.data.MapData
import com.sputnik.maps.data.MetroData
import com.sputnik.maps.data.TransitData
import java.io.File

/**
 * Exports the offline datasets to plain JSON so the iOS app (or any other client)
 * can be bootstrapped from the exact same source of truth as the Android app.
 *
 * Run with: ./gradlew :core:exportIosData
 */
fun main(args: Array<String>) {
    val outDir = File(args.firstOrNull() ?: "../ios/Resources")
    outDir.mkdirs()
    outDir.resolve("metro.json").writeText(metroJson(), Charsets.UTF_8)
    outDir.resolve("transit.json").writeText(transitJson(), Charsets.UTF_8)
    outDir.resolve("map-data.json").writeText(mapJson(), Charsets.UTF_8)
    println("Exported metro.json, transit.json, map-data.json to ${outDir.absolutePath}")
}

private fun String.jstr(): String = buildString {
    append('"')
    for (c in this@jstr) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c.code < 0x20) append("\\u%04x".format(c.code)) else append(c)
        }
    }
    append('"')
}

private fun String.q(): String = jstr()

private fun Long.hex(): String = "#%06X".format(this and 0xFFFFFF)

private fun pairs(points: List<Pair<Float, Float>>): String =
    points.joinToString(prefix = "[", postfix = "]") { "[${it.first.f()},${it.second.f()}]" }

private fun Float.f(): String = if (this == toLong().toFloat()) toLong().toString() else toString()

private fun metroJson(): String = buildString {
    append("{\n  \"roles\": \"offline schematic scheme\",\n  \"lines\": [\n")
    MetroData.lines.forEachIndexed { li, line ->
        append("    {\n")
        append("      \"id\": ${line.id.q()}, \"number\": ${line.number.q()}, \"name\": ${line.name.q()},\n")
        append("      \"color\": ${line.color.hex().q()}, \"textColor\": ${line.textColor.hex().q()}, \"isCircle\": ${line.isCircle},\n")
        append("      \"description\": ${line.description.q()},\n")
        append("      \"stations\": [\n")
        line.stations.forEachIndexed { si, s ->
            append("        {\"id\": ${s.id.q()}, \"name\": ${s.name.q()}, \"x\": ${s.x.f()}, \"y\": ${s.y.f()}, ")
            append("\"lines\": ${s.lines.joinToString(prefix = "[", postfix = "]") { it.q() }}, ")
            append("\"isInterchange\": ${s.isInterchange}, \"district\": ${s.district.q()}}")
            append(if (si == line.stations.lastIndex) "\n" else ",\n")
        }
        append("      ]\n    }")
        append(if (li == MetroData.lines.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"summaries\": [\n")
    MetroData.lineSummaries.forEachIndexed { i, s ->
        append("    {\"id\": ${s.id.q()}, \"number\": ${s.number.q()}, \"name\": ${s.name.q()}, \"color\": ${s.color.hex().q()}, ")
        append("\"stationCount\": ${s.stationCount}, \"firstTrain\": ${s.firstTrain.q()}, \"lastTrain\": ${s.lastTrain.q()}, ")
        append("\"intervalSeconds\": ${s.intervalSeconds}, \"description\": ${s.description.q()}}")
        append(if (i == MetroData.lineSummaries.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"interchangeNames\": ${MetroData.interchangeNames.joinToString(prefix = "[", postfix = "]") { it.q() }}\n}\n")
}

private fun transitJson(): String = buildString {
    append("{\n  \"stops\": [\n")
    val stops = TransitData.allStops()
    stops.forEachIndexed { i, s ->
        append("    {\"id\": ${s.id.q()}, \"name\": ${s.name.q()}, \"x\": ${s.x.f()}, \"y\": ${s.y.f()}, ")
        append("\"modes\": ${s.modes.joinToString(prefix = "[", postfix = "]") { it.name.q() }}, \"district\": ${s.district.q()}}")
        append(if (i == stops.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"routes\": [\n")
    val routes = TransitData.allRoutes()
    routes.forEachIndexed { i, r ->
        append("    {\"id\": ${r.id.q()}, \"number\": ${r.number.q()}, \"mode\": ${r.mode.name.q()}, \"name\": ${r.name.q()}, ")
        append("\"color\": ${r.color.hex().q()}, \"stops\": ${r.stops.joinToString(prefix = "[", postfix = "]") { it.q() }}, ")
        append("\"intervalMinutes\": ${r.intervalMinutes}, \"firstDeparture\": ${r.firstDeparture.q()}, \"lastDeparture\": ${r.lastDeparture.q()}, ")
        append("\"fare\": ${r.fare}, \"isNight\": ${r.isNight}}")
        append(if (i == routes.lastIndex) "\n" else ",\n")
    }
    append("  ]\n}\n")
}

private fun mapJson(): String = buildString {
    append("{\n  \"width\": ${MapData.MAP_WIDTH.f()}, \"height\": ${MapData.MAP_HEIGHT.f()},\n")
    append("  \"roads\": [\n")
    MapData.roads.forEachIndexed { i, r ->
        append("    {\"name\": ${r.name.q()}, \"kind\": ${r.kind.name.q()}, \"points\": ${pairs(r.points)}}")
        append(if (i == MapData.roads.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"waterBodies\": [\n")
    MapData.waterBodies.forEachIndexed { i, w ->
        append("    {\"name\": ${w.name.q()}, \"width\": ${w.width.f()}, \"points\": ${pairs(w.points)}}")
        append(if (i == MapData.waterBodies.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"parks\": [\n")
    MapData.parks.forEachIndexed { i, p ->
        append("    {\"name\": ${p.name.q()}, \"points\": ${pairs(p.points)}}")
        append(if (i == MapData.parks.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"blocks\": [\n")
    MapData.blocks.forEachIndexed { i, b ->
        append("    {\"x\": ${b.x.f()}, \"y\": ${b.y.f()}, \"w\": ${b.w.f()}, \"h\": ${b.h.f()}, \"kind\": ${b.kind.name.q()}}")
        append(if (i == MapData.blocks.lastIndex) "\n" else ",\n")
    }
    append("  ],\n  \"places\": [\n")
    MapData.places.forEachIndexed { i, p ->
        append("    {\"id\": ${p.id.q()}, \"name\": ${p.name.q()}, \"category\": ${p.category.name.q()}, \"x\": ${p.x.f()}, \"y\": ${p.y.f()}, ")
        append("\"address\": ${p.address.q()}, \"rating\": ${p.rating.f()}, \"description\": ${p.description.q()}, \"openUntil\": ${p.openUntil.q()}}")
        append(if (i == MapData.places.lastIndex) "\n" else ",\n")
    }
    append("  ]\n}\n")
}
