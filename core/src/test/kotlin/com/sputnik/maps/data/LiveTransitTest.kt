package com.sputnik.maps.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class LiveTransitTest {

    private val epoch = 1000L
    private val minuteOfDay = 10 * 60
    private val clockRegex = Regex("^\\d{2}:\\d{2}$")

    private fun assertVehicleShape(v: LiveVehicle) {
        val route = TransitData.routeById(v.routeId)
        assertNotNull("Unknown route ${v.routeId}", route)
        route!!
        assertEquals(route.number, v.routeNumber)
        assertEquals(route.name, v.routeName)
        assertEquals(route.mode, v.mode)
        assertEquals(route.color, v.color)
        assertTrue("${v.id} x out of scheme: ${v.x}", v.x.isFinite() && v.x in -0.5f..1000.5f)
        assertTrue("${v.id} y out of scheme: ${v.y}", v.y.isFinite() && v.y in -0.5f..760.5f)
        assertTrue("${v.id} unknown nextStopId ${v.nextStopId}", TransitData.stopById(v.nextStopId) != null)
        assertTrue("${v.id} unknown destinationStopId ${v.destinationStopId}", TransitData.stopById(v.destinationStopId) != null)
        assertTrue("${v.id} blank nextStopName", v.nextStopName.isNotBlank())
        assertTrue("${v.id} blank destination", v.destination.isNotBlank())
        assertTrue("${v.id} etaNextStopMinutes=${v.etaNextStopMinutes}", v.etaNextStopMinutes >= 0)
        assertTrue("${v.id} etaDestinationMinutes=${v.etaDestinationMinutes}", v.etaDestinationMinutes >= 1)
        assertTrue("${v.id} speedKmh=${v.speedKmh} out of 10..45", v.speedKmh in 10..45)
        assertTrue("${v.id} occupancyPercent=${v.occupancyPercent} out of 0..100", v.occupancyPercent in 0..100)
        assertTrue("${v.id} progress=${v.progress} out of 0..1", v.progress.isFinite() && v.progress in 0f..1f)
    }

    @Test
    fun vehiclesAt_returnsTwoValidVehiclesPerRoute() {
        val routes = TransitData.allRoutes()
        assertEquals("TransitData is expected to contain 10 routes", 10, routes.size)

        for (t in listOf(0L, epoch, 123_456L, 1_700_000_000L)) {
            val vehicles = LiveTransit.vehiclesAt(t)
            assertEquals("Two vehicles per route", routes.size * 2, vehicles.size)
            assertEquals("Vehicle ids must be unique", vehicles.size, vehicles.map { it.id }.distinct().size)

            routes.forEach { route ->
                val onRoute = vehicles.filter { it.routeId == route.id }
                assertEquals("Route ${route.id} must have exactly 2 vehicles at t=$t", 2, onRoute.size)
                assertEquals(setOf("${route.id}#0", "${route.id}#1"), onRoute.map { it.id }.toSet())
            }

            vehicles.forEach { v ->
                assertTrue("${v.id} prefix must be routeId#", v.id.startsWith("${v.routeId}#"))
                assertVehicleShape(v)
            }
        }
    }

    @Test
    fun vehiclesAt_moveOverFiveSecondsAndReverseAfterHalfCycle() {
        val base = LiveTransit.vehiclesAt(epoch)
        val after5s = LiveTransit.vehiclesAt(epoch + 5)
        assertEquals("Vehicle ids must be stable over time", base.map { it.id }.toSet(), after5s.map { it.id }.toSet())

        val byIdAfter5s = after5s.associateBy { it.id }
        val movedCount = base.count { a ->
            val b = byIdAfter5s.getValue(a.id)
            hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()) > 1.0
        }
        assertTrue("At least most vehicles must change coordinates in 5s, moved=$movedCount/20", movedCount >= 11)

        val halfway = LiveTransit.vehiclesAt(epoch + LiveTransit.HALF_CYCLE_SECONDS.toLong())
        assertEquals(base.size, halfway.size)
        assertEquals(base.map { it.id }.toSet(), halfway.map { it.id }.toSet())
        val byIdHalfway = halfway.associateBy { it.id }

        var noticeablyMoved = 0
        base.forEach { a ->
            val b = byIdHalfway.getValue(a.id)
            assertEquals("Same vehicle keeps its route", a.routeId, b.routeId)
            assertTrue(
                "Direction should flip after HALF_CYCLE_SECONDS for ${a.id}",
                a.directionForward != b.directionForward,
            )
            val distance = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble())
            if (distance > 20.0) noticeablyMoved++
        }
        assertTrue(
            "At least 10 vehicles must noticeably change position after HALF_CYCLE_SECONDS, got $noticeablyMoved/20",
            noticeablyMoved >= 10,
        )
    }

    @Test
    fun vehiclesAt_isDeterministicAndVehicleByIdMatches() {
        val first = LiveTransit.vehiclesAt(epoch)
        val second = LiveTransit.vehiclesAt(epoch)
        assertEquals(first, second)

        first.forEach { v ->
            assertEquals(v, LiveTransit.vehicleById(v.id, epoch))
        }
        assertNull(LiveTransit.vehicleById("unknown#0", epoch))

        TransitData.allRoutes().forEach { route ->
            val forRoute = LiveTransit.vehiclesForRoute(route.id, epoch)
            assertEquals(2, forRoute.size)
            assertEquals(first.filter { it.routeId == route.id }, forRoute)
        }
    }

    private fun assertArrivalValid(arrival: StopArrival, stopId: String, minute: Int) {
        assertEquals(stopId, arrival.stopId)
        val route = TransitData.routeById(arrival.routeId)
        assertNotNull("Unknown route ${arrival.routeId}", route)
        route!!
        assertEquals(route.number, arrival.routeNumber)
        assertEquals(route.name, arrival.routeName)
        assertEquals(route.mode, arrival.mode)
        assertEquals(route.color, arrival.color)
        assertTrue("${arrival.stopId}/${arrival.routeId} blank destination", arrival.destination.isNotBlank())
        assertTrue(
            "vehicleId ${arrival.vehicleId} must belong to route ${arrival.routeId}",
            arrival.vehicleId.startsWith("${arrival.routeId}#"),
        )
        assertTrue("etaMinutes=${arrival.etaMinutes} out of 0..30", arrival.etaMinutes in 0..30)
        assertEquals(
            "clockTime must match formatClock(minuteOfDay + etaMinutes)",
            LiveTransit.formatClock(minute + arrival.etaMinutes),
            arrival.clockTime,
        )
        assertTrue("clockTime format: ${arrival.clockTime}", Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(arrival.clockTime))
        assertEquals("followingTimes must have 2 entries", 2, arrival.followingTimes.size)
        arrival.followingTimes.forEach { time ->
            assertTrue("following time '$time' must match HH:mm", clockRegex.matches(time))
        }
        val interval = route.intervalMinutes
        assertEquals(LiveTransit.formatClock(minute + arrival.etaMinutes + interval), arrival.followingTimes[0])
        assertEquals(LiveTransit.formatClock(minute + arrival.etaMinutes + interval * 2), arrival.followingTimes[1])
        assertTrue("isLive should be true", arrival.isLive)
    }

    @Test
    fun stopArrivals_areValidSortedAndCoverAllStopsAndRoutes() {
        val seenRoutes = mutableSetOf<String>()
        TransitData.allStops().forEach { stop ->
            val arrivals = LiveTransit.stopArrivals(stop.id, epoch, minuteOfDay)
            assertTrue("Stop ${stop.id} (${stop.name}) must have arrivals", arrivals.isNotEmpty())
            assertEquals(
                "Each serving route should appear once at ${stop.id}",
                TransitData.routesForStop(stop.id).map { it.id }.toSet(),
                arrivals.map { it.routeId }.toSet(),
            )
            arrivals.forEach { assertArrivalValid(it, stop.id, minuteOfDay) }
            arrivals.zipWithNext().forEach { (a, b) ->
                assertTrue(
                    "Arrivals at ${stop.id} must be sorted by etaMinutes: ${a.etaMinutes} before ${b.etaMinutes}",
                    a.etaMinutes <= b.etaMinutes,
                )
            }
            seenRoutes += arrivals.map { it.routeId }
        }
        assertTrue("Arrivals across stops must include multiple routes", seenRoutes.size >= 2)
        assertEquals("All routes should be reachable via some stop", TransitData.allRoutes().map { it.id }.toSet(), seenRoutes)

        // Another time of day should also produce valid, sorted boards.
        val otherMinute = 23 * 60 + 50
        TransitData.allStops().forEach { stop ->
            val arrivals = LiveTransit.stopArrivals(stop.id, epoch + 77, otherMinute)
            assertTrue("Stop ${stop.id} must have arrivals near midnight", arrivals.isNotEmpty())
            arrivals.forEach { assertArrivalValid(it, stop.id, otherMinute) }
            arrivals.zipWithNext().forEach { (a, b) -> assertTrue(a.etaMinutes <= b.etaMinutes) }
        }

        assertTrue("Unknown stop must yield empty arrivals", LiveTransit.stopArrivals("no_such_stop", epoch, minuteOfDay).isEmpty())
    }

    @Test
    fun formatClock_normalizesMinutesOfDay() {
        assertEquals("00:00", LiveTransit.formatClock(0))
        assertEquals("23:59", LiveTransit.formatClock(1439))
        assertEquals("00:00", LiveTransit.formatClock(1440))
        assertEquals("23:59", LiveTransit.formatClock(-1))
        assertEquals("12:05", LiveTransit.formatClock(725))
        assertEquals("00:10", LiveTransit.formatClock(1440 + 10))
    }

    @Test
    fun realTimeArrivals_remainValidLaterForSameStopAndRoute() {
        var foundStop: TransitStop? = null
        var foundRouteId: String? = null
        var foundAt = -1L

        outer@ for (t in 0L..240L step 5L) {
            for (stop in TransitData.allStops()) {
                val arrivals = LiveTransit.stopArrivals(stop.id, epoch + t, minuteOfDay)
                val candidate = arrivals.firstOrNull { it.etaMinutes > 2 }
                if (candidate != null) {
                    foundStop = stop
                    foundRouteId = candidate.routeId
                    foundAt = epoch + t
                    break@outer
                }
            }
        }

        assertNotNull("Expected some stop/route with ETA > 2", foundStop)
        val stop = foundStop!!
        val routeId = foundRouteId!!
        val initial = LiveTransit.stopArrivals(stop.id, foundAt, minuteOfDay).filter { it.routeId == routeId }
        assertEquals(1, initial.size)
        assertTrue(initial.single().etaMinutes > 2)
        assertArrivalValid(initial.single(), stop.id, minuteOfDay)

        for (delta in listOf(60L, 90L, 120L)) {
            val laterMinute = minuteOfDay + delta.toInt()
            val later = LiveTransit.stopArrivals(stop.id, foundAt + delta, laterMinute)
            assertTrue("Board at ${stop.id} must stay non-empty at +$delta s", later.isNotEmpty())
            later.zipWithNext().forEach { (a, b) -> assertTrue(a.etaMinutes <= b.etaMinutes) }
            later.forEach { assertArrivalValid(it, stop.id, laterMinute) }

            val sameRoute = later.filter { it.routeId == routeId }
            assertEquals("Route $routeId should appear exactly once at ${stop.id} (+$delta s)", 1, sameRoute.size)
            assertArrivalValid(sameRoute.single(), stop.id, laterMinute)
        }
    }
}
