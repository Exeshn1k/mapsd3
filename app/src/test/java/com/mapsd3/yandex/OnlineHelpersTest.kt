package com.mapsd3.yandex

import com.mapsd3.ui.yandex.GeoPoint
import com.mapsd3.ui.yandex.OnlineRoute
import com.mapsd3.ui.yandex.OnlineRouteStep
import com.mapsd3.ui.yandex.OnlineStepKind
import com.mapsd3.ui.yandex.OnlineTravelMode
import com.mapsd3.ui.yandex.YandexMapMarker
import com.mapsd3.ui.yandex.YandexMapPolyline
import com.mapsd3.ui.yandex.YandexMarkerStyle
import com.mapsd3.ui.yandex.YandexPlace
import com.mapsd3.ui.yandex.boundsOf
import com.mapsd3.ui.yandex.formatKm
import com.mapsd3.ui.yandex.geoPointAlong
import com.mapsd3.ui.yandex.moscowCenter
import com.mapsd3.ui.yandex.parseDurationMinutes
import com.mapsd3.ui.yandex.polylineLengthKm
import com.mapsd3.ui.yandex.russiaCities
import com.mapsd3.ui.yandex.russiaSearchBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OnlineHelpersTest {

    // ---------------------------------------------------------------------
    // parseDurationMinutes
    // ---------------------------------------------------------------------

    @Test
    fun parseDurationMinutes_readsMinutes() {
        assertEquals(5, parseDurationMinutes("5 мин", 0.0))
    }

    @Test
    fun parseDurationMinutes_readsHoursAndMinutes() {
        assertEquals(80, parseDurationMinutes("1 ч 20 мин", 0.0))
    }

    @Test
    fun parseDurationMinutes_readsHoursOnly() {
        assertEquals(120, parseDurationMinutes("2 ч", 0.0))
    }

    @Test
    fun parseDurationMinutes_readsBareNumber() {
        assertEquals(12, parseDurationMinutes("12", 0.0))
    }

    @Test
    fun parseDurationMinutes_usesFallbackForBlankText() {
        assertEquals(7, parseDurationMinutes("", 7.0))
    }

    @Test
    fun parseDurationMinutes_zeroMinutesIsClampedToAtLeastOne() {
        assertEquals(1, parseDurationMinutes("0 мин", 0.0))
    }

    @Test
    fun parseDurationMinutes_emptyWithoutFallbackIsOne() {
        assertEquals(1, parseDurationMinutes("", 0.0))
    }

    // ---------------------------------------------------------------------
    // formatKm
    // ---------------------------------------------------------------------

    @Test
    fun formatKm_underOneKilometreShowsMetres() {
        assertEquals("450 м", formatKm(0.45))
    }

    @Test
    fun formatKm_roundsToOneDecimalWithComma() {
        // String.format(Locale.US, "%.1f", 2.35) -> "2.4" (2.35 is stored slightly above 2.35)
        assertEquals("2,4 км", formatKm(2.35))
    }

    @Test
    fun formatKm_tenKilometresKeepsOneDecimal() {
        assertEquals("10,0 км", formatKm(10.0))
    }

    @Test
    fun formatKm_oneKilometreIsKilometresNotMetres() {
        assertEquals("1,0 км", formatKm(1.0))
    }

    // ---------------------------------------------------------------------
    // polylineLengthKm
    // ---------------------------------------------------------------------

    @Test
    fun polylineLengthKm_emptyIsZero() {
        assertEquals(0.0, polylineLengthKm(emptyList()), 0.0)
    }

    @Test
    fun polylineLengthKm_singlePointIsZero() {
        assertEquals(0.0, polylineLengthKm(listOf(GeoPoint(55.7558, 37.6173))), 0.0)
    }

    @Test
    fun polylineLengthKm_moscowToSaintPetersburgIsAbout635Km() {
        val km = polylineLengthKm(
            listOf(
                GeoPoint(55.7558, 37.6173),
                GeoPoint(59.9343, 30.3351),
            ),
        )
        assertTrue("Expected ~635 km, got $km", abs(km - 635.0) <= 5.0)
    }

    @Test
    fun polylineLengthKm_threePointsEqualsSumOfTwoSegments() {
        val moscow = GeoPoint(55.7558, 37.6173)
        val tver = GeoPoint(56.8587, 35.9176)
        val spb = GeoPoint(59.9343, 30.3351)
        val whole = polylineLengthKm(listOf(moscow, tver, spb))
        val first = polylineLengthKm(listOf(moscow, tver))
        val second = polylineLengthKm(listOf(tver, spb))
        assertEquals(first + second, whole, 1e-9)
    }

    // ---------------------------------------------------------------------
    // geoPointAlong
    // ---------------------------------------------------------------------

    private fun assertPoint(expected: GeoPoint, actual: GeoPoint, eps: Double = 1e-4) {
        assertEquals("lat", expected.lat, actual.lat, eps)
        assertEquals("lon", expected.lon, actual.lon, eps)
    }

    @Test
    fun geoPointAlong_emptyReturnsMoscowCenter() {
        assertEquals(moscowCenter, geoPointAlong(emptyList(), 0.5f))
    }

    @Test
    fun geoPointAlong_singlePointReturnsIt() {
        val p = GeoPoint(56.0, 38.0)
        assertEquals(p, geoPointAlong(listOf(p), 0.3f))
        assertEquals(p, geoPointAlong(listOf(p), 1.7f))
    }

    @Test
    fun geoPointAlong_zeroReturnsFirstAndOneReturnsLast() {
        val points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 10.0), GeoPoint(0.0, 30.0))
        assertPoint(GeoPoint(0.0, 0.0), geoPointAlong(points, 0f))
        assertPoint(GeoPoint(0.0, 30.0), geoPointAlong(points, 1f))
    }

    @Test
    fun geoPointAlong_outOfRangeFractionsAreClamped() {
        val points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 10.0), GeoPoint(0.0, 30.0))
        assertPoint(GeoPoint(0.0, 0.0), geoPointAlong(points, -0.5f))
        assertPoint(GeoPoint(0.0, 30.0), geoPointAlong(points, 1.5f))
    }

    @Test
    fun geoPointAlong_halfOnEqualSegmentsIsMiddlePoint() {
        val points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 10.0), GeoPoint(0.0, 20.0))
        assertPoint(GeoPoint(0.0, 10.0), geoPointAlong(points, 0.5f))
    }

    /**
     * Segments are weighted by squared ground distance (with longitude scaled by cos(latitude)).
     * For (0,0)-(0,10)-(0,30) the real segment lengths are 10 and 20 degrees, so fractions
     * 0.25 / 0.5 / 0.75 land at lon 7.5 / 15 / 22.5.
     */
    @Test
    fun geoPointAlong_unequalSegments_useGroundDistanceWeights() {
        val points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 10.0), GeoPoint(0.0, 30.0))
        assertPoint(GeoPoint(0.0, 7.5), geoPointAlong(points, 0.25f))
        assertPoint(GeoPoint(0.0, 15.0), geoPointAlong(points, 0.5f))
        assertPoint(GeoPoint(0.0, 22.5), geoPointAlong(points, 0.75f))
    }

    // ---------------------------------------------------------------------
    // boundsOf
    // ---------------------------------------------------------------------

    @Test
    fun boundsOf_emptyIsNull() {
        assertNull(boundsOf(emptyList()))
    }

    @Test
    fun boundsOf_singlePointContainsPointWithNonZeroPadding() {
        val p = GeoPoint(55.7539, 37.6208)
        val bounds = boundsOf(listOf(p))
        assertNotNull(bounds)
        bounds!!
        assertTrue(bounds.southWest.lat < p.lat)
        assertTrue(bounds.northEast.lat > p.lat)
        assertTrue(bounds.southWest.lon < p.lon)
        assertTrue(bounds.northEast.lon > p.lon)
        assertEquals(0.0015, p.lat - bounds.southWest.lat, 1e-9)
        assertEquals(0.0015, bounds.northEast.lat - p.lat, 1e-9)
        assertEquals(0.0025, p.lon - bounds.southWest.lon, 1e-9)
        assertEquals(0.0025, bounds.northEast.lon - p.lon, 1e-9)
        assertPoint(p, bounds.center)
    }

    @Test
    fun boundsOf_multiplePointsCoverAllAndCenterIsMidpoint() {
        val points = listOf(
            GeoPoint(55.0, 30.0),
            GeoPoint(60.0, 40.0),
            GeoPoint(57.0, 35.0),
        )
        val bounds = boundsOf(points)!!
        points.forEach { p ->
            assertTrue("$p lat inside", p.lat in bounds.southWest.lat..bounds.northEast.lat)
            assertTrue("$p lon inside", p.lon in bounds.southWest.lon..bounds.northEast.lon)
        }
        // lat span 5 degrees -> padLat = max(0.0015, 5 * 0.08) = 0.4
        // lon span 10 degrees -> padLon = max(0.0025, 10 * 0.08) = 0.8
        assertEquals(54.6, bounds.southWest.lat, 1e-9)
        assertEquals(60.4, bounds.northEast.lat, 1e-9)
        assertEquals(29.2, bounds.southWest.lon, 1e-9)
        assertEquals(40.8, bounds.northEast.lon, 1e-9)
        assertPoint(GeoPoint(57.5, 35.0), bounds.center)
    }

    // ---------------------------------------------------------------------
    // russiaCities / russiaSearchBounds / moscowCenter
    // ---------------------------------------------------------------------

    @Test
    fun russiaCities_areNonEmptyAndWithinRussia() {
        assertTrue(russiaCities.isNotEmpty())
        russiaCities.forEach { city ->
            assertTrue("${city.name} lat=${city.point.lat}", city.point.lat in 41.0..82.0)
            assertTrue("${city.name} lon=${city.point.lon}", city.point.lon in 19.0..180.0)
            assertTrue("${city.name} zoom=${city.zoom}", city.zoom > 0f)
            assertTrue("${city.name} name", city.name.isNotBlank())
        }
    }

    @Test
    fun russiaCities_containMoscow() {
        val moscow = russiaCities.firstOrNull { it.name == "Москва" }
        assertNotNull("Москва must be present in russiaCities", moscow)
        assertEquals("Москва", russiaCities.first().name)
    }

    @Test
    fun russiaSearchBounds_coverRussianCities() {
        assertTrue(russiaSearchBounds.southWest.lat < russiaSearchBounds.northEast.lat)
        assertTrue(russiaSearchBounds.southWest.lon < russiaSearchBounds.northEast.lon)
        russiaCities.forEach { city ->
            assertTrue(
                "${city.name} inside russiaSearchBounds",
                city.point.lat in russiaSearchBounds.southWest.lat..russiaSearchBounds.northEast.lat &&
                    city.point.lon in russiaSearchBounds.southWest.lon..russiaSearchBounds.northEast.lon,
            )
        }
    }

    @Test
    fun moscowCenter_isInRussiaAndCloseToMoscowCityEntry() {
        assertTrue(moscowCenter.lat in 41.0..82.0)
        assertTrue(moscowCenter.lon in 19.0..180.0)
        val moscow = russiaCities.first { it.name == "Москва" }
        assertTrue(abs(moscowCenter.lat - moscow.point.lat) < 0.01)
        assertTrue(abs(moscowCenter.lon - moscow.point.lon) < 0.01)
    }

    // ---------------------------------------------------------------------
    // OnlineTravelMode
    // ---------------------------------------------------------------------

    @Test
    fun onlineTravelMode_hasThreeModesWithNonEmptyLabels() {
        assertEquals(3, OnlineTravelMode.entries.size)
        assertEquals(
            listOf(OnlineTravelMode.DRIVING, OnlineTravelMode.TRANSIT, OnlineTravelMode.WALKING),
            OnlineTravelMode.entries,
        )
        OnlineTravelMode.entries.forEach { mode ->
            assertTrue("${mode.name} label is blank", mode.label.isNotBlank())
        }
    }

    // ---------------------------------------------------------------------
    // Pure data classes (no MapKit classes touched)
    // ---------------------------------------------------------------------

    @Test
    fun yandexPlace_dataClassEqualityAndDefaults() {
        val place = YandexPlace(
            id = "p1",
            name = "Кафе",
            address = "Москва, ул. Тверская, 1",
            point = GeoPoint(55.765, 37.605),
        )
        assertEquals("", place.category)
        assertEquals("", place.workingHours)
        assertEquals("", place.uri)
        assertEquals("", place.distanceText)
        assertFalse(place.isOrganization)
        assertEquals(place, place.copy())
        assertEquals(place, place.copy(point = GeoPoint(55.765, 37.605)))
        assertTrue(place != place.copy(id = "p2"))
    }

    @Test
    fun onlineRoute_dataClassEqualityDefaultsAndCopy() {
        val step = OnlineRouteStep(
            instruction = "Начните движение",
            detail = "Маршрут построен Яндекс Картами",
            icon = OnlineStepKind.START,
        )
        val route = OnlineRoute(
            id = "driving:route-1",
            mode = OnlineTravelMode.DRIVING,
            title = "Быстрый маршрут",
            subtitle = "Свободно",
            durationMinutes = 12,
            durationText = "12 мин",
            distanceKm = 5.4,
            distanceText = "5,4 км",
            points = listOf(GeoPoint(55.75, 37.62), GeoPoint(55.76, 37.64)),
            steps = listOf(step),
        )
        assertEquals(0, route.transfers)
        assertFalse(route.isRecommended)
        assertEquals(route, route.copy())
        assertEquals(route, route.copy(steps = listOf(step.copy())))
        assertEquals(OnlineStepKind.START, route.steps.first().icon)
        assertTrue(route != route.copy(durationMinutes = 13))
    }

    @Test
    fun yandexMapMarker_dataClassDefaultsAndCopy() {
        val marker = YandexMapMarker(
            id = "place:1",
            point = GeoPoint(55.75, 37.62),
        )
        assertEquals(YandexMarkerStyle.PLACE, marker.style)
        assertNull(marker.title)
        assertFalse(marker.showLabel)
        assertNull(marker.label)
        assertNull(marker.tint)
        assertEquals(10f, marker.zIndex, 0f)
        assertEquals(marker, marker.copy())
        assertEquals(
            YandexMarkerStyle.SELECTED_PLACE,
            marker.copy(style = YandexMarkerStyle.SELECTED_PLACE).style,
        )
    }

    @Test
    fun yandexMapPolyline_dataClassDefaultsAndCopy() {
        val points = listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0))
        val line = YandexMapPolyline(
            id = "route:1",
            points = points,
            color = 0xFF2E9B62L,
        )
        assertEquals(7f, line.width, 0f)
        assertNull(line.outlineColor)
        assertFalse(line.dashed)
        assertEquals(5f, line.zIndex, 0f)
        assertEquals(line, line.copy(points = points.toList()))
        assertEquals(points, line.points)
    }
}
