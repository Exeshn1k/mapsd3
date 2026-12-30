package com.sputnik.maps.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreDataTest {

    @Test
    fun metroData_isConsistentAndInsideScheme() {
        assertEquals(14, MetroData.lines.size)
        assertEquals(MetroData.lines.size, MetroData.lines.map { it.id }.distinct().size)
        assertEquals(MetroData.lines.size, MetroData.lineSummaries.size)
        val allStations = MetroData.lines.flatMap { it.stations }
        assertTrue("Expected at least 140 station records", allStations.size >= 140)
        assertTrue("All station ids must be unique", allStations.map { it.id }.distinct().size == allStations.size)
        allStations.forEach { station ->
            assertTrue("${station.name} x out of scheme", station.x in 0f..1000f)
            assertTrue("${station.name} y out of scheme", station.y in 0f..760f)
            assertTrue(station.lines.isNotEmpty())
        }
        MetroData.lines.forEach { line ->
            val summary = MetroData.lineSummaries.first { it.id == line.id }
            assertEquals(line.stations.size, summary.stationCount)
            assertNotNull(MetroData.lineById(line.id))
        }
        assertEquals("8A", MetroData.lineById("8А")?.id)
        assertTrue(MetroData.searchStations("арбат").any { it.name.contains("Арбат", ignoreCase = true) })
        assertTrue(MetroData.searchStations("").isEmpty())
        assertTrue("Circle lines expected", MetroData.lines.count { it.isCircle } >= 2)
    }

    @Test
    fun transitData_hasLiveBoardsAndSchedules() {
        assertTrue(TransitData.allStops().size >= 24)
        assertTrue(TransitData.allRoutes().size >= 8)
        TransitData.allStops().forEach { stop ->
            val departures = TransitData.departuresForStop(stop.id, 6)
            assertTrue("Stop ${stop.name} must have departures", departures.isNotEmpty())
            assertTrue(departures.all { it.minutes in 0..30 })
            assertTrue(departures.all { it.routeNumber.isNotBlank() && it.destination.isNotBlank() })
            assertTrue(TransitData.routesForStop(stop.id).isNotEmpty())
        }
        TransitData.allRoutes().forEach { route ->
            assertTrue(route.stops.size in 3..12)
            route.stops.forEach { stopId -> assertNotNull("Unknown stop $stopId", TransitData.stopById(stopId)) }
            val schedule = TransitData.scheduleForRoute(route.id)
            assertEquals(3, schedule.size)
            assertTrue(schedule.all { it.intervalMinutes > 0 && it.start.isNotBlank() && it.end.isNotBlank() })
            assertEquals(route.intervalMinutes, TransitData.scheduleForRoute(route.id)[0].intervalMinutes)
        }
        assertTrue(TransitData.searchStops("арбат").isNotEmpty())
    }

    @Test
    fun cityMap_dataIsPopulatedAndInsideScheme() {
        assertEquals(1000f, MapData.MAP_WIDTH)
        assertEquals(760f, MapData.MAP_HEIGHT)
        assertTrue(MapData.roads.size >= 20)
        assertTrue(MapData.places.size >= 30)
        assertTrue(MapData.parks.size >= 6)
        assertTrue(MapData.blocks.size >= 80)
        assertEquals(MapData.places.size, MapData.places.map { it.id }.distinct().size)
        MapData.places.forEach { place ->
            assertTrue("${place.name} x out of scheme", place.x in 0f..1000f)
            assertTrue("${place.name} y out of scheme", place.y in 0f..760f)
            assertTrue(place.rating in 0f..5f)
            assertTrue(place.address.isNotBlank())
        }
        assertEquals(MapData.places.size, MapData.placesByCategory(null).size)
        MapData.PlaceCategory.entries.forEach { category ->
            assertTrue("No places in category $category", MapData.placesByCategory(category).isNotEmpty())
        }
        assertNotNull(MapData.placeById("red-square"))
        assertTrue(MapData.searchPlaces("музей").isNotEmpty())
    }

    @Test
    fun navigationRoutes_coverAllTransportModesAndAreDeterministic() {
        val routes = MapData.routes("red-square", "zaryadye-park")
        assertEquals(3, routes.size)
        assertEquals(setOf(MapData.NavTransport.CAR, MapData.NavTransport.TRANSIT, MapData.NavTransport.WALK), routes.map { it.transport }.toSet())
        routes.forEach { route ->
            assertTrue("${route.title} needs at least 4 steps", route.steps.size >= 4)
            assertTrue(route.points.size >= 5)
            assertTrue(route.distanceKm > 1.0)
            assertTrue(route.durationMinutes > 0)
            assertTrue(route.steps.all { it.instruction.isNotBlank() && it.distanceMeters >= 0 })
            assertEquals(route, MapData.navRouteById(route.id))
            val stepDistance = route.steps.sumOf { it.distanceMeters }
            assertEquals("Step distances should add up", route.distanceKm * 1000.0, stepDistance.toDouble(), 60.0)
        }
        val again = MapData.routes("red-square", "zaryadye-park")
        assertEquals(routes.map { it.id }, again.map { it.id })
        assertTrue(MapData.routes("red-square", "red-square").isEmpty())
    }

    @Test
    fun longTripOffersTwoCarOptionsAndTransit() {
        val routes = MapData.routes("msu", "vdnh-park")
        assertEquals(3, routes.size)
        assertEquals(2, routes.count { it.transport == MapData.NavTransport.CAR })
        assertEquals(1, routes.count { it.transport == MapData.NavTransport.TRANSIT })
    }
}
