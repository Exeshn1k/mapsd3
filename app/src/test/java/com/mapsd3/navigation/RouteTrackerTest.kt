package com.mapsd3.navigation

import com.mapsd3.geo.GeoLatLon
import com.mapsd3.geo.GeoStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTrackerTest {

    private val route = listOf(
        GeoLatLon(55.7500, 37.6000),
        GeoLatLon(55.7500, 37.6100),
        GeoLatLon(55.7560, 37.6100),
    )

    @Test
    fun haversineMeters_matchesKnownMoscowDistance() {
        // ~0.01 degrees of longitude at 55.75N is about 627 m.
        val distance = RouteTracker.haversineMeters(route[0], route[1])
        assertTrue("distance=$distance", distance in 620.0..640.0)
        assertEquals(0.0, RouteTracker.haversineMeters(route[0], route[0]), 1e-6)
    }

    @Test
    fun match_midpointOnRouteProgressAndRemainingGeometry() {
        val middle = GeoLatLon(55.7500, 37.6050)
        val match = RouteTracker.match(route, middle)
        assertNotNull(match)
        match!!
        // First leg is ~627 m of the ~1294 m L-shaped route, so its midpoint is ~24%.
        assertTrue("progress=${match.progress}", match.progress in 0.22f..0.26f)
        assertTrue("off route=${match.distanceToRouteMeters}", match.distanceToRouteMeters < 1.0)
        assertFalse(RouteTracker.isOffRoute(match))
        assertFalse(RouteTracker.isArrived(match))
        // Remaining geometry starts at the snapped point and ends at the destination.
        assertEquals(middle.lat, match.snappedPoint.lat, 1e-6)
        assertEquals(middle.lon, match.snappedPoint.lon, 1e-6)
        assertEquals(route.last(), match.remainingGeometry.last())
        assertTrue(match.remainingGeometry.size >= 2)
        assertTrue(match.remainingMeters > 0.0)
    }

    @Test
    fun match_farAwayDoesNotAdvanceProgressAndIsOffRoute() {
        val straight = listOf(GeoLatLon(55.7500, 37.6000), GeoLatLon(55.7500, 37.6100), GeoLatLon(55.7500, 37.6200))
        val far = GeoLatLon(55.7600, 37.6100) // ~1.1 km north of the route midpoint
        val match = RouteTracker.match(straight, far)!!
        assertTrue("progress=${match.progress}", match.progress in 0.48f..0.52f)
        assertTrue("distance=${match.distanceToRouteMeters}", match.distanceToRouteMeters > RouteTracker.OFF_ROUTE_METERS)
        assertTrue(RouteTracker.isOffRoute(match))
        assertFalse(RouteTracker.isArrived(match))
        // A stationary location produces the same match every time: no timer-driven progress exists.
        val again = RouteTracker.match(straight, far)!!
        assertEquals(match.progress, again.progress, 1e-6f)
        assertEquals(match.distanceAlongMeters, again.distanceAlongMeters, 1e-6)
    }

    @Test
    fun match_atDestinationIsArrived() {
        val match = RouteTracker.match(route, route.last())!!
        assertEquals(1f, match.progress, 1e-4f)
        assertTrue(RouteTracker.isArrived(match))
        assertFalse(RouteTracker.isOffRoute(match))
        assertEquals(0.0, match.remainingMeters, 1.0)
    }

    @Test
    fun stepIndex_usesStepDistancesNotUniformSplit() {
        val steps = listOf(
            GeoStep("Долгий первый шаг", 900.0),
            GeoStep("Короткий второй шаг", 100.0),
            GeoStep("Финиш", 0.0),
        )
        assertEquals(0, RouteTracker.stepIndex(steps, 0.2f))
        assertEquals(0, RouteTracker.stepIndex(steps, 0.85f))
        assertEquals(1, RouteTracker.stepIndex(steps, 0.95f))
        assertEquals(2, RouteTracker.stepIndex(steps, 1f))
        // Empty steps degrade gracefully.
        assertEquals(0, RouteTracker.stepIndex(emptyList(), 0.5f))
    }

    @Test
    fun emptyGeometryReturnsNull() {
        assertEquals(null, RouteTracker.match(emptyList(), GeoLatLon(55.75, 37.62)))
    }
}
