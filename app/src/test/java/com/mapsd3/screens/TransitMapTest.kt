package com.mapsd3.screens

import com.mapsd3.data.MetroData
import com.mapsd3.data.TransitData
import com.mapsd3.data.TransitMode
import com.mapsd3.ui.screens.TransitMapGeo
import com.mapsd3.ui.screens.transitModeColor
import com.mapsd3.ui.screens.transitModeLabel
import com.mapsd3.ui.screens.transitModeLetter
import com.mapsd3.ui.screens.transitRoutePoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitMapTest {

    @Test
    fun stopsMapToCentralMoscowGeoCoordinates() {
        val stop = TransitData.stopById("okhotny_ryad")
        assertNotNull(stop)
        val point = TransitMapGeo.stopPoint(stop!!)
        assertTrue("lat=${point.lat}", point.lat in 55.70..55.82)
        assertTrue("lon=${point.lon}", point.lon in 37.50..37.75)
        // Every stop has a finite geo point.
        TransitData.stops.forEach { s ->
            val p = TransitMapGeo.stopPoint(s)
            assertTrue("stop ${s.id} lat=${p.lat}", p.lat.isFinite() && p.lat in 55.0..56.5)
            assertTrue("stop ${s.id} lon=${p.lon}", p.lon.isFinite() && p.lon in 37.0..38.5)
        }
    }

    @Test
    fun everyStopHasRoutesAndRouteGeometryContainsAllStops() {
        TransitData.stops.forEach { stop ->
            val routes = TransitData.routesForStop(stop.id)
            assertTrue("Expected routes serving ${stop.id}", routes.isNotEmpty())
            routes.forEach { route ->
                val points = transitRoutePoints(route)
                assertEquals("Route ${route.id} must include every stop with valid geometry", route.stops.size, points.size)
                assertEquals(route.stops, points.map { it.first.id })
            }
        }
    }

    @Test
    fun transitModePresentationIsComplete() {
        TransitMode.entries.forEach { mode ->
            assertTrue(transitModeLetter(mode).isNotBlank())
            assertTrue(transitModeLabel(mode).isNotBlank())
            assertTrue(transitModeColor(mode) != 0L)
        }
    }

    @Test
    fun metroDataHasRealGeoCoordinatesForEveryStation() {
        var count = 0
        MetroData.lines.forEach { line ->
            assertTrue("Line ${line.number} has no stations", line.stations.isNotEmpty())
            line.stations.forEach { station ->
                count++
                assertTrue("${station.name} lat=${station.lat}", station.lat in 55.2..56.3)
                assertTrue("${station.name} lon=${station.lon}", station.lon in 36.9..38.4)
            }
        }
        assertEquals(448, count)
        assertEquals("Калужско-Рижская", MetroData.lineById("5")?.name)
        assertEquals(24, MetroData.lineById("5")?.stations?.size)
    }
}
