package com.mapsd3.transport

import com.mapsd3.data.TransitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoscowLiveStopResolverTest {

    private fun detail(vararg stops: MoscowStop): MoscowRouteDetail = MoscowRouteDetail(
        id = "r1",
        number = "м1",
        mode = TransitMode.BUS,
        color = 0xFF006B5EL,
        directions = listOf(
            MoscowDirection(
                from = "A",
                to = "B",
                paths = listOf(
                    MoscowRoutePath(id = "p1", stops = stops.toList(), shape = emptyList(), color = 0xFF006B5EL),
                ),
            ),
        ),
    )

    @Test
    fun findNearestStop_picksClosestWithinThreshold() {
        val route = detail(
            MoscowStop("far", "Дальняя", 55.7900, 37.6200),
            MoscowStop("near", "Ближняя", 55.7541, 37.6208),
            MoscowStop("middle", "Средняя", 55.7600, 37.6208),
        )
        val nearest = MoscowLiveStopResolver.findNearestStop(route, 55.7539, 37.6208)
        assertEquals("near", nearest?.stop?.id)
        assertTrue("distance=${nearest?.distanceMeters}", (nearest?.distanceMeters ?: 9999.0) < 40.0)
    }

    @Test
    fun findNearestStop_returnsNullWhenEverythingIsTooFar() {
        val route = detail(MoscowStop("far", "Дальняя", 55.9000, 37.9000))
        assertNull(MoscowLiveStopResolver.findNearestStop(route, 55.7539, 37.6208))
        assertNull(MoscowLiveStopResolver.findNearestStop(route, 55.9003, 37.9000, maxMeters = 10.0))
    }

    @Test
    fun haversineMeters_matchesKnownMoscowScale() {
        val d = MoscowLiveStopResolver.haversineMeters(55.7539, 37.6208, 55.7539, 37.6308)
        assertTrue("d=$d", d in 620.0..640.0)
        assertEquals(0.0, MoscowLiveStopResolver.haversineMeters(55.75, 37.62, 55.75, 37.62), 1e-6)
    }
}
