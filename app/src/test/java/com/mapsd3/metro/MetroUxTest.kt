package com.mapsd3.metro

import com.mapsd3.data.MetroData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class MetroUxTest {

    // ---------------------------------------------------------------------
    // City registry / resolver
    // ---------------------------------------------------------------------

    @Test
    fun cityRegistry_hasOnlyRealMoscowSourceAndHonestUnavailableEntries() {
        val cities = MetroCityRegistry.cities
        assertEquals(listOf("moscow"), cities.map { it.id })

        val moscow = MetroCityRegistry.defaultCity()
        assertEquals(MetroCityRegistry.MOSCOW_ID, moscow.id)
        assertEquals("Москва", moscow.name)
        assertEquals("Москва и Московская область", moscow.region)
        assertTrue(moscow.isAvailable)
        assertNull(moscow.unavailableReason)
        assertEquals(MetroCityRegistry.MOSCOW_SOURCE_ID, moscow.sourceId)
        assertEquals(moscow, MetroCityRegistry.byId("moscow"))

        val source = MetroCityRegistry.sourceFor("moscow")
        assertNotNull(source)
        assertEquals(moscow, source!!.city)
        assertEquals(MetroData.lines.size, source.lines().size)
        assertEquals(MetroData.lines.map { it.id }, source.lines().map { it.id })

        assertNull(MetroCityRegistry.byId("spb"))
        assertNull(MetroCityRegistry.byId("kazan"))
        assertNull(MetroCityRegistry.sourceFor("spb"))
        assertNull(MetroCityRegistry.sourceFor("kazan"))

        // Любая недоступная запись обязана иметь причину и не иметь источника (без выдуманных схем).
        cities.filter { !it.isAvailable }.forEach { city ->
            assertNull(MetroCityRegistry.sourceFor(city.id))
            assertNotNull(city.unavailableReason)
        }
    }

    @Test
    fun resolver_detectsMoscowInsideBboxAndNullOutside() {
        assertEquals("moscow", MetroCityResolver.detect(55.7539, 37.6208)?.id)
        assertEquals("moscow", MetroCityResolver.detect(54.95, 36.50)?.id)
        assertEquals("moscow", MetroCityResolver.detect(56.25, 38.70)?.id)
        assertEquals("moscow", MetroCityResolver.detect(55.75, 37.62)?.id)

        // Санкт-Петербург, Казань и границы вне bbox — честный null.
        assertNull(MetroCityResolver.detect(59.9343, 30.3351))
        assertNull(MetroCityResolver.detect(55.7963, 49.1088))
        assertNull(MetroCityResolver.detect(54.94, 37.62))
        assertNull(MetroCityResolver.detect(56.26, 37.62))
        assertNull(MetroCityResolver.detect(55.75, 36.49))
        assertNull(MetroCityResolver.detect(55.75, 38.71))
        assertNull(MetroCityResolver.detect(null, 37.62))
        assertNull(MetroCityResolver.detect(55.75, null))
        assertNull(MetroCityResolver.detect(Double.NaN, 37.62))
        assertNull(MetroCityResolver.detect(55.75, Double.POSITIVE_INFINITY))
    }

    // ---------------------------------------------------------------------
    // Readability policy
    // ---------------------------------------------------------------------

    @Test
    fun zoomTiers_matchContractThresholds() {
        assertEquals(MetroZoomTier.OVERVIEW, MetroReadabilityPolicy.tierFor(0.9f))
        assertEquals(MetroZoomTier.OVERVIEW, MetroReadabilityPolicy.tierFor(1.28f))
        assertEquals(MetroZoomTier.OVERVIEW, MetroReadabilityPolicy.tierFor(1.449f))
        assertEquals(MetroZoomTier.MID, MetroReadabilityPolicy.tierFor(1.45f))
        assertEquals(MetroZoomTier.MID, MetroReadabilityPolicy.tierFor(1.9f))
        assertEquals(MetroZoomTier.MID, MetroReadabilityPolicy.tierFor(2.149f))
        assertEquals(MetroZoomTier.DETAIL, MetroReadabilityPolicy.tierFor(2.15f))
        assertEquals(MetroZoomTier.DETAIL, MetroReadabilityPolicy.tierFor(4.0f))
    }

    @Test
    fun labels_followZoomTierPolicy() {
        // OVERVIEW: приоритетные подписи — выбранная станция, пересадки и активная линия;
        // остальные станции добавляются вторым проходом по свободному месту.
        assertFalse(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.OVERVIEW, false, false, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.OVERVIEW, true, false, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.OVERVIEW, true, true, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.OVERVIEW, false, false, true))

        // MID: пересадки, активная линия, выбранная станция — приоритетные; остальные — по месту.
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.MID, true, false, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.MID, false, true, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.MID, false, false, true))
        assertFalse(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.MID, false, false, false))

        // DETAIL: все станции (дальше решает collision avoidance).
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.DETAIL, false, false, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.DETAIL, true, false, false))
        assertTrue(MetroReadabilityPolicy.shouldShowLabel(MetroZoomTier.DETAIL, false, false, true))
    }

    @Test
    fun lineAlpha_dimsInactiveLinesOnlyWhenActiveLineExists() {
        MetroZoomTier.entries.forEach { tier ->
            assertEquals(1f, MetroReadabilityPolicy.lineAlpha(tier, isActiveLine = true, hasActiveLine = true), 0f)
            assertEquals(1f, MetroReadabilityPolicy.lineAlpha(tier, isActiveLine = false, hasActiveLine = false), 0f)
            assertEquals(1f, MetroReadabilityPolicy.lineAlpha(tier, isActiveLine = true, hasActiveLine = false), 0f)
            val inactive = MetroReadabilityPolicy.lineAlpha(tier, isActiveLine = false, hasActiveLine = true)
            assertTrue("$tier inactive alpha=$inactive must be in 0.25..0.45", inactive in 0.25f..0.45f)
        }
        assertTrue(
            MetroReadabilityPolicy.lineAlpha(MetroZoomTier.OVERVIEW, false, true) <
                MetroReadabilityPolicy.lineAlpha(MetroZoomTier.DETAIL, false, true),
        )
    }

    @Test
    fun lineWidth_scalesWithTierAndActiveLine() {
        MetroZoomTier.entries.forEach { tier ->
            val active = MetroReadabilityPolicy.lineWidthMultiplier(tier, isActiveLine = true, hasActiveLine = true)
            val inactive = MetroReadabilityPolicy.lineWidthMultiplier(tier, isActiveLine = false, hasActiveLine = true)
            val normal = MetroReadabilityPolicy.lineWidthMultiplier(tier, isActiveLine = false, hasActiveLine = false)
            assertTrue("$tier active=$active inactive=$inactive", active > inactive)
            assertTrue("$tier active=$active normal=$normal", active > normal)
            assertTrue(inactive > 0f && normal > 0f)
        }
        assertTrue(
            MetroReadabilityPolicy.lineWidthMultiplier(MetroZoomTier.OVERVIEW, false, false) <
                MetroReadabilityPolicy.lineWidthMultiplier(MetroZoomTier.DETAIL, false, false),
        )
    }

    @Test
    fun labelPriority_placesSelectedAndMajorNodesFirst() {
        val selected = MetroReadabilityPolicy.labelPlacementPriority(true, false, false)
        val activeInterchange = MetroReadabilityPolicy.labelPlacementPriority(false, true, true)
        val active = MetroReadabilityPolicy.labelPlacementPriority(false, false, true)
        val interchange = MetroReadabilityPolicy.labelPlacementPriority(false, true, false)
        val plain = MetroReadabilityPolicy.labelPlacementPriority(false, false, false)

        assertTrue(selected > activeInterchange)
        assertTrue(activeInterchange > active)
        assertTrue(activeInterchange > interchange)
        assertTrue(active > plain)
        assertTrue(interchange > plain)
        // Selected station stays the highest priority regardless of other flags.
        assertTrue(
            MetroReadabilityPolicy.labelPlacementPriority(true, false, false) >
                MetroReadabilityPolicy.labelPlacementPriority(false, true, true),
        )
    }

    // ---------------------------------------------------------------------
    // Line code badges
    // ---------------------------------------------------------------------

    @Test
    fun badgePolicy_adaptsForWideCodesWithoutClipping() {
        assertEquals(1f, MetroLineBadgePolicy.fontScale("1"), 0.0001f)
        assertTrue(MetroLineBadgePolicy.fontScale("8А") < 1f)
        assertTrue(MetroLineBadgePolicy.fontScale("D4А") < MetroLineBadgePolicy.fontScale("8А"))
        assertTrue(MetroLineBadgePolicy.minWidthDp("D4А", 26f) > 26f)
        assertTrue(MetroLineBadgePolicy.minWidthDp("D4А", 26f) > MetroLineBadgePolicy.minWidthDp("8А", 26f))

        val numbers = MetroData.lines.map { it.number }
        assertTrue("Expected 3-character line code in MosMetro data", numbers.any { it.length >= 3 })
        numbers.forEach { number ->
            val fontSize = MetroLineBadgePolicy.fontSizeSp(number, 26f)
            assertTrue("$number fontSize=$fontSize", fontSize in 8f..16f)
            assertTrue(MetroLineBadgePolicy.minWidthDp(number, 26f) >= 26f)
            val wideFont = MetroLineBadgePolicy.fontSizeSp(number, 46f)
            assertTrue("$number wide fontSize=$wideFont", wideFont in 8f..24f)
        }
    }

    // ---------------------------------------------------------------------
    // Contrast
    // ---------------------------------------------------------------------

    @Test
    fun contrastRatio_blackOnWhiteIs21() {
        assertEquals(21.0, MetroColorContrast.contrastRatio(0xFF000000L, 0xFFFFFFFFL), 0.01)
        assertEquals(1.0, MetroColorContrast.contrastRatio(0xFF777777L, 0xFF777777L), 0.0001)
        assertTrue(MetroColorContrast.isDark(0xFF0E1518L))
        assertFalse(MetroColorContrast.isDark(0xFFFFFFFFL))
    }

    @Test
    fun allLinesMeetContrastOnLightAndDarkPaper() {
        val lightPapers = listOf(0xFFFFFFFFL, 0xFFF6F8F4L)
        val darkPaper = 0xFF0E1518L
        assertEquals(22, MetroData.lines.size)
        MetroData.lines.forEach { line ->
            lightPapers.forEach { bg ->
                val ensured = MetroColorContrast.ensureContrast(
                    color = line.color,
                    background = bg,
                    minRatio = MetroColorContrast.MIN_LINE_CONTRAST,
                    darkTheme = false,
                )
                val ratio = MetroColorContrast.contrastRatio(ensured, bg)
                assertTrue("Line ${line.number} contrast on light ${bg.toString(16)} is $ratio", ratio >= 3.0 - 1e-6)
            }
            val ensuredDark = MetroColorContrast.ensureContrast(
                color = line.color,
                background = darkPaper,
                minRatio = MetroColorContrast.MIN_LINE_CONTRAST,
                darkTheme = true,
            )
            val darkRatio = MetroColorContrast.contrastRatio(ensuredDark, darkPaper)
            assertTrue("Line ${line.number} contrast on dark is $darkRatio", darkRatio >= 3.0 - 1e-6)

            val badgeText = MetroColorContrast.textOn(line.color, line.textColor)
            val textRatio = MetroColorContrast.contrastRatio(badgeText, line.color)
            assertTrue("Line ${line.number} badge text contrast is $textRatio", textRatio >= 4.5 - 1e-6)
        }
    }

    @Test
    fun ensureContrast_keepsReadableColorAndFixesLowContrast() {
        assertEquals(0xFF000000L, MetroColorContrast.ensureContrast(0xFF000000L, 0xFFFFFFFFL))
        val yellow = 0xFFFFDD00L
        assertTrue(MetroColorContrast.contrastRatio(yellow, 0xFFFFFFFFL) < 3.0)
        val fixedLight = MetroColorContrast.ensureContrast(yellow, 0xFFFFFFFFL, 3.0, darkTheme = false)
        assertTrue(MetroColorContrast.contrastRatio(fixedLight, 0xFFFFFFFFL) >= 3.0 - 1e-6)

        val grey = 0xFF585F67L
        assertTrue(MetroColorContrast.contrastRatio(grey, 0xFF0E1518L) < 3.0)
        val fixedDark = MetroColorContrast.ensureContrast(grey, 0xFF0E1518L, 3.0, darkTheme = true)
        assertTrue(MetroColorContrast.contrastRatio(fixedDark, 0xFF0E1518L) >= 3.0 - 1e-6)

        val white = 0xFFFFFFFFL
        assertEquals(white, MetroColorContrast.textOn(0xFF000000L, white))
        val bright = 0xFFFFEE00L
        assertEquals(0xFF000000L, MetroColorContrast.textOn(bright, white))
    }

    // ---------------------------------------------------------------------
    // Interchange hubs / geometry / hit-test
    // ---------------------------------------------------------------------

    @Test
    fun hubs_coverEveryStationOnceAndMergeInterchanges() {
        val lines = MetroData.lines
        val hubs = MetroHubLayout.build(lines)
        val allStations = lines.flatMap { it.stations }
        val hubStationIds = hubs.flatMap { it.members }.map { it.stationId }

        assertEquals(allStations.size, hubStationIds.size)
        assertEquals("Each station must belong to exactly one hub", allStations.size, hubStationIds.distinct().size)
        assertEquals("Hub ids must be unique", hubs.size, hubs.map { it.id }.distinct().size)
        assertTrue("Interchange stations should be merged into hubs", hubs.count { it.isMultiMember } >= 10)
        assertTrue("Expected hubs with multiple names (e.g. Охотный Ряд / Театральная)", hubs.any { it.names.size >= 2 })

        hubs.forEach { hub ->
            assertTrue(hub.members.isNotEmpty())
            assertTrue("${hub.name} x", hub.x in 0f..1000f)
            assertTrue("${hub.name} y", hub.y in 0f..760f)
            assertTrue(hub.labelFor(null, null).isNotBlank())
            hub.members.forEach { member ->
                val distance = hypot((hub.x - member.anchorX).toDouble(), (hub.y - member.anchorY).toDouble())
                assertTrue(
                    "Hub '${hub.name}' is too spread: $distance",
                    distance <= MetroHubLayout.HUB_LINK_DISTANCE * 2.0,
                )
            }
        }

        val stationToHub = hubs.flatMap { hub -> hub.members.map { it.stationId to hub } }.toMap()
        val okhotny = allStations.first { it.name == "Охотный Ряд" }
        val hub = stationToHub.getValue(okhotny.id)
        assertTrue(hub.isInterchange)
        assertTrue(hub.isMultiMember)
        assertTrue(hub.lineIds.containsAll(listOf("1", "2", "3")))
        assertEquals("Охотный Ряд", hub.labelFor(okhotny.id, null))
        val line2Member = hub.members.first { it.lineId == "2" }
        assertEquals(line2Member.stationName, hub.labelFor(null, "2"))
        assertEquals(hub.name, hub.labelFor(null, null))
    }

    @Test
    fun memberOffsets_areOnRingAndAdaptToTier() {
        assertEquals(0f to 0f, MetroHubLayout.memberOffsetDp(0, 1, 9f))
        val (x0, y0) = MetroHubLayout.memberOffsetDp(0, 4, 9f)
        assertEquals(0f, x0, 0.001f)
        assertEquals(-9f, y0, 0.001f)
        for (count in 2..6) {
            for (index in 0 until count) {
                val (x, y) = MetroHubLayout.memberOffsetDp(index, count, 10f)
                assertEquals(10.0, hypot(x.toDouble(), y.toDouble()), 0.01)
            }
        }
        assertTrue(
            MetroHubLayout.ringRadiusDp(MetroZoomTier.OVERVIEW) <
                MetroHubLayout.ringRadiusDp(MetroZoomTier.MID),
        )
        assertTrue(
            MetroHubLayout.ringRadiusDp(MetroZoomTier.MID) <
                MetroHubLayout.ringRadiusDp(MetroZoomTier.DETAIL),
        )
    }

    @Test
    fun hitPolicy_picksNearestShiftedMemberAndPrefersActiveLine() {
        val first = MetroHubMember(
            lineId = "1",
            lineNumber = "1",
            lineColor = 0xFFD41317L,
            stationId = "s1",
            stationName = "Первая",
            lineIds = listOf("1", "2"),
            isInterchange = true,
            anchorX = 0f,
            anchorY = 0f,
        )
        val second = first.copy(
            lineId = "2",
            lineNumber = "2",
            lineColor = 0xFF4AAF50L,
            stationId = "s2",
            stationName = "Вторая",
        )
        val candidates = listOf(
            MetroHitCandidate(first, 10f, 10f),
            MetroHitCandidate(second, 40f, 10f),
        )
        assertEquals("s1", MetroHitPolicy.nearest(candidates, 12f, 10f, 30f, null)?.member?.stationId)
        assertEquals("s2", MetroHitPolicy.nearest(candidates, 38f, 10f, 30f, null)?.member?.stationId)
        assertNull(MetroHitPolicy.nearest(candidates, 200f, 200f, 30f, null))
        assertNull(MetroHitPolicy.nearest(emptyList(), 0f, 0f, 30f, null))

        // Active line gets a small preference when two stations are almost equally close.
        val biasCandidates = listOf(
            MetroHitCandidate(second, 0f, 0f),
            MetroHitCandidate(first, 1f, 0f),
        )
        assertEquals("s1", MetroHitPolicy.nearest(biasCandidates, 0f, 0f, 30f, activeLineId = "1")?.member?.stationId)
    }
}
