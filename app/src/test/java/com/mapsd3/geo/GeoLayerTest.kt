package com.mapsd3.geo

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoLayerTest {

    private fun encodePolyline(points: List<Pair<Double, Double>>, precision: Int = 6): String {
        val factor = Math.pow(10.0, precision.toDouble())
        val sb = StringBuilder()
        var prevLat = 0L
        var prevLon = 0L
        for ((latD, lonD) in points) {
            val lat = Math.round(latD * factor)
            val lon = Math.round(lonD * factor)
            fun enc(value: Long) {
                var v = if (value < 0) (value shl 1).inv() else (value shl 1)
                while (v >= 0x20) {
                    sb.append(((0x20 or (v and 0x1f).toInt()) + 63).toChar())
                    v = v shr 5
                }
                sb.append(((v and 0x1f).toInt() + 63).toChar())
            }
            enc(lat - prevLat)
            enc(lon - prevLon)
            prevLat = lat
            prevLon = lon
        }
        return sb.toString()
    }

    @Test
    fun config_isKeylessByDefaultAndBuildsOsmStyle() {
        assertEquals("oss", GeoConfig.provider)
        assertTrue(GeoConfig.useOss)
        assertTrue(GeoConfig.osmTileUrl.startsWith("https://tile.openstreetmap.org/"))
        val style = JSONObject(GeoConfig.osmRasterStyleJson())
        assertEquals(8, style.getInt("version"))
        val source = style.getJSONObject("sources").getJSONObject("osm")
        assertEquals("raster", source.getString("type"))
        assertEquals("https://tile.openstreetmap.org/{z}/{x}/{y}.png", source.getJSONArray("tiles").getString(0))
        assertTrue(source.getString("attribution").contains("OpenStreetMap"))
        assertEquals(2, style.getJSONArray("layers").length())
        // With no MapTiler key and no style override, the local raster JSON must be used.
        if (!GeoConfig.hasMaptiler && GeoConfig.styleUrlOverride.isBlank()) {
            assertNull(GeoConfig.effectiveStyleUrl())
        }
        assertFalse(GeoConfig.hasOtp && GeoConfig.otpBaseUrl.isBlank())
    }

    @Test
    fun photonAndNominatimParsers_normalizePlaces() {
        val photon = JSONObject(
            """
            {"type":"FeatureCollection","features":[
              {"type":"Feature","geometry":{"type":"Point","coordinates":[37.6208,55.7539]},
               "properties":{"name":"Красная площадь","street":"Красная площадь","city":"Москва","state":"Москва","country":"Россия","osm_key":"tourism","osm_value":"attraction","osm_type":"W","osm_id":123}},
              {"type":"Feature","geometry":{"type":"Point","coordinates":[37.64,55.76]},
               "properties":{"street":"Тверская улица","housenumber":"7","city":"Москва","osm_key":"highway","osm_value":"residential","osm_type":"W","osm_id":456}}
            ]}
            """.trimIndent(),
        )
        val places = GeoParsers.parsePhoton(photon)
        assertEquals(2, places.size)
        assertEquals("Красная площадь", places[0].name)
        assertEquals("photon:W:123", places[0].id)
        assertEquals("tourism:attraction", places[0].category)
        assertEquals(55.7539, places[0].lat, 1e-9)
        assertEquals("Тверская улица 7", places[1].name)
        assertTrue(places[1].address.contains("Москва"))

        val reverse = JSONObject("""{"features":[{"geometry":{"type":"Point","coordinates":[30.31,59.93]},"properties":{"name":"Дворцовая площадь","city":"Санкт-Петербург","country":"Россия"}}]}""")
        assertEquals("Дворцовая площадь", GeoParsers.parsePhotonReverse(reverse)?.name)

        val nominatim = JSONArray(
            """
            [{"place_id":433588926,"lat":"55.7535908","lon":"37.6211014","display_name":"Красная площадь, Москва, Россия","name":"Красная площадь","category":"tourism","type":"attraction"}]
            """.trimIndent(),
        )
        val nomPlaces = GeoParsers.parseNominatim(nominatim)
        assertEquals(1, nomPlaces.size)
        assertEquals("nominatim:433588926", nomPlaces[0].id)
        assertEquals("nominatim", nomPlaces[0].source)
        assertEquals(55.7535908, nomPlaces[0].lat, 1e-9)
        assertEquals("nominatim:433588926", GeoParsers.parseNominatimReverse(nominatim.getJSONObject(0))?.id)
    }

    @Test
    fun valhallaParser_decodesPrecision6ShapeAndSteps() {
        val shape = encodePolyline(listOf(55.7539 to 37.6208, 55.7560 to 37.6280, 55.7601 to 37.6483), 6)
        val root = JSONObject(
            """
            {"trip":{"summary":{"length":2.345,"time":1680},"legs":[{
              "shape":${JSONObject.quote(shape)},
              "maneuvers":[
                {"instruction":"Идите на восток по Красной площади","length":0.4},
                {"instruction":"Поверните направо на Тверскую улицу","length":1.945}
              ]
            }]}}
            """.trimIndent(),
        )
        val routes = GeoParsers.parseValhalla(root, GeoMode.FOOT)
        assertEquals(1, routes.size)
        val r = routes[0]
        assertEquals("valhalla", r.source)
        assertFalse(r.degraded)
        assertEquals(2.345, r.distanceKm, 1e-9)
        assertEquals(28, r.durationMinutes)
        assertEquals(3, r.geometry.size)
        assertEquals(55.7539, r.geometry.first().lat, 1e-4)
        assertEquals(37.6483, r.geometry.last().lon, 1e-4)
        assertEquals(2, r.steps.size)
        assertEquals(400.0, r.steps[0].distanceMeters, 1e-6)
    }

    @Test
    fun osrmParser_handlesGeoJsonAndMarksDegraded() {
        val root = JSONObject(
            """
            {"code":"Ok","routes":[{
              "distance":1234.5,"duration":420.0,
              "geometry":{"type":"LineString","coordinates":[[37.6208,55.7539],[37.6483,55.7601]]},
              "legs":[{"steps":[
                {"name":"Тверская улица","distance":300.0,"maneuver":{"type":"depart"}},
                {"name":"","distance":934.5,"maneuver":{"type":"arrive"}}
              ]}]
            }]}
            """.trimIndent(),
        )
        val routes = GeoParsers.parseOsrm(root, GeoMode.CAR)
        assertEquals(1, routes.size)
        assertEquals("osrm", routes[0].source)
        assertTrue(routes[0].degraded)
        assertEquals("valhalla_fallback_osrm", routes[0].degradationReason)
        assertEquals(1.2345, routes[0].distanceKm, 1e-9)
        assertEquals(7, routes[0].durationMinutes)
        assertEquals(2, routes[0].geometry.size)
        assertTrue(routes[0].steps[0].instruction.contains("Тверская улица"))
    }

    @Test
    fun otpGraphQlParser_buildsTransitRoute() {
        val points = encodePolyline(listOf(55.7539 to 37.6208, 55.7601 to 37.6483), 5)
        val root = JSONObject(
            """
            {"data":{"plan":{"itineraries":[{
              "duration":1320,"startTime":"2026-12-30T10:15:00",
              "legs":[
                {"mode":"WALK","distance":300.0,"legGeometry":{"points":${JSONObject.quote(points)}},"from":{"name":"Красная площадь"},"to":{"name":"Охотный Ряд"}},
                {"mode":"SUBWAY","distance":4200.0,"legGeometry":{"points":${JSONObject.quote(points)}},"from":{"name":"Охотный Ряд"},"to":{"name":"Тверская"},"route":{"shortName":"1"}}
              ]
            }]}}}
            """.trimIndent(),
        )
        val routes = GeoParsers.parseOtpGraphQl(root)
        assertEquals(1, routes.size)
        assertEquals("otp", routes[0].source)
        assertEquals(22, routes[0].durationMinutes)
        assertEquals(4.5, routes[0].distanceKm, 1e-9)
        assertEquals(2, routes[0].steps.size)
        assertTrue(routes[0].steps[0].instruction.startsWith("Пешком"))
        assertTrue(routes[0].steps[1].instruction.contains("1"))
        assertTrue(routes[0].geometry.size >= 2)
    }

    @Test
    fun bffJsonParser_acceptsNormalizedPlaceAndRoute() {
        val placesRoot = JSONObject(
            """
            {"places":[{"id":"p1","name":"Казань","address":"Татарстан, Россия","lat":55.7963,"lon":49.1088,"category":"city","source":"photon"}],
             "source":"photon","degraded":true,"reason":"cache_fallback"}
            """.trimIndent(),
        )
        val places = GeoParsers.parseBffPlaces(placesRoot)
        assertEquals(1, places.size)
        assertEquals("p1", places[0].id)

        val routesRoot = JSONObject(
            """
            {"routes":[{"id":"r1","mode":"CAR","distanceKm":12.5,"durationMinutes":21,"summary":"Тест",
              "geometry":[{"lat":55.7,"lon":37.6},{"lat":55.8,"lon":37.7}],
              "steps":[{"instruction":"Прямо","distanceMeters":1200}],"source":"osrm","degraded":true,"degradationReason":"valhalla_fallback_osrm"}],
             "source":"osrm","degraded":true,"reason":"valhalla_fallback_osrm"}
            """.trimIndent(),
        )
        val routes = GeoParsers.parseBffRoutes(routesRoot)
        assertEquals(1, routes.size)
        assertEquals(GeoMode.CAR, routes[0].mode)
        assertEquals(2, routes[0].geometry.size)
        assertEquals("valhalla_fallback_osrm", routes[0].degradationReason)
    }

    @Test
    fun cache_ttlStaleAndDiskPersistence() {
        var now = 1_000_000L
        val dir = Files.createTempDirectory("mapsd3-geo-cache").toFile()
        val cache = GeoCache(dir = dir, clock = { now })
        cache.put("k", "payload", ttlMs = 100)
        val fresh = cache.get("k")
        assertNotNull(fresh)
        assertFalse(fresh!!.stale)
        now += 150
        val stale = cache.get("k")
        assertNotNull(stale)
        assertTrue(stale!!.stale)
        // New cache instance reads the same disk entry.
        val secondary = GeoCache(dir = dir, clock = { now })
        assertTrue(secondary.get("k")!!.stale)
        // Disk payload is JSON with keys; ensure no metadata leak into payload.
        assertEquals("payload", stale.payload)
    }

    @Test
    fun repository_fallsBackToFreshAndStaleCacheAndKeepsDegradationReason() = runBlocking {
        var now = 5_000_000L
        val cache = GeoCache(clock = { now })
        val backend = FakeGeoBackend()
        val repo = GeoRepository(backend, cache)
        backend.fail = false
        val live = repo.search("Казань")
        assertTrue(live is GeoResult.Success)
        assertEquals(1, (live as GeoResult.Success).value.size)
        backend.fail = true
        now += 10_000
        val cached = repo.search("Казань") as GeoResult.Success
        assertTrue(cached.degraded)
        assertEquals("cache_fallback", cached.reason)
        now += GeoRepository.SEARCH_TTL_MS + 1
        val stale = repo.search("Казань") as GeoResult.Success
        assertTrue(stale.degraded)
        assertEquals("cache_stale", stale.reason)
        // Route cache fallback
        backend.fail = false
        val liveRoute = repo.route(GeoLatLon(55.75, 37.62), GeoLatLon(55.76, 37.64), GeoMode.CAR)
        assertTrue(liveRoute is GeoResult.Success)
        backend.fail = true
        val cachedRoute = repo.route(GeoLatLon(55.75, 37.62), GeoLatLon(55.76, 37.64), GeoMode.CAR) as GeoResult.Success
        assertEquals("cache_fallback", cachedRoute.reason)
        // No cache: structured failure, never invented data.
        val missing = repo.search("Неизвестное место") as GeoResult.Failure
        assertEquals(GeoErrorCode.OFFLINE, missing.code)
        val transit = repo.transit(GeoLatLon(55.75, 37.62), GeoLatLon(55.76, 37.64))
        assertTrue(transit is GeoResult.Failure)
        assertTrue((transit as GeoResult.Failure).message.contains("otp"))
    }

    @Test
    fun gtfsSchedule_returnsOnlyRealDeparturesSortedByTime() {
        val files = mapOf(
            "stops.txt" to "stop_id,stop_name\nS1,\"Красная площадь, Москва\"\nS2,Тверская\n",
            "routes.txt" to "route_id,route_short_name,route_long_name\nR1,м1,Москва\nR2,1,Москва\n",
            "trips.txt" to "route_id,service_id,trip_id,trip_headsign\nR1,WK,T1,В сторону центра\nR2,WK,T2,В сторону вокзала\n",
            "stop_times.txt" to "trip_id,arrival_time,departure_time,stop_id,stop_sequence\nT1,10:05:00,10:05:00,S1,1\nT2,10:02:00,10:02:00,S1,1\nT2,09:00:00,09:00:00,S2,1\nT1,25:10:00,25:10:00,S1,2\n",
        )
        val schedule = GtfsSchedule.parse(files)
        assertFalse(schedule.isEmpty)
        assertEquals("Красная площадь, Москва", schedule.stopNames["S1"])
        val departures = schedule.departures("S1", minuteOfDay = 10 * 60, limit = 5)
        assertEquals(listOf("1", "м1", "м1"), departures.map { it.routeShortName })
        assertEquals(listOf(2, 5, 25 * 60 + 10 - 600), departures.map { it.minutesUntil })
        assertEquals("10:02", departures[0].departureTime)
        assertTrue(departures.all { it.stopId == "S1" })
        assertTrue(schedule.departures("unknown", 600).isEmpty())
        assertTrue(schedule.departures("S2", 10 * 60).isEmpty())
        assertNull(GtfsSchedule.parseGtfsTime("bad"))
        assertEquals(25 * 3600 + 10 * 60, GtfsSchedule.parseGtfsTime("25:10:00"))
    }

    @Test
    fun codec_roundTripsPlacesAndRoutes() {
        val place = GeoPlace("id1", "Казань", "Татарстан", 55.7963, 49.1088, "city", "photon")
        assertEquals(place, GeoCodec.decodePlaces(GeoCodec.encodePlaces(listOf(place))).single())
        val route = GeoRoute(
            id = "r1", mode = GeoMode.CAR, distanceKm = 12.5, durationMinutes = 20, summary = "Тест",
            geometry = listOf(GeoLatLon(55.7, 37.6), GeoLatLon(55.8, 37.7)),
            steps = listOf(GeoStep("Прямо", 1000.0)), source = "osrm", degraded = true, degradationReason = "valhalla_fallback_osrm",
        )
        val decoded = GeoCodec.decodeRoutes(GeoCodec.encodeRoutes(listOf(route))).single()
        assertEquals(route.id, decoded.id)
        assertEquals(route.geometry, decoded.geometry)
        assertEquals(route.steps, decoded.steps)
        assertEquals("valhalla_fallback_osrm", decoded.degradationReason)
    }

    private class FakeGeoBackend : GeoBackend {
        var fail = false
        override suspend fun search(query: String, limit: Int, bias: GeoLatLon?): GeoResult<List<GeoPlace>> {
            if (fail) return GeoResult.Failure(GeoErrorCode.OFFLINE, "нет сети")
            return GeoResult.Success(listOf(GeoPlace("p1", query, "Россия", 55.79, 49.12, "city", "photon")))
        }

        override suspend fun reverse(lat: Double, lon: Double): GeoResult<GeoPlace> {
            if (fail) return GeoResult.Failure(GeoErrorCode.OFFLINE, "нет сети")
            return GeoResult.Success(GeoPlace("p1", "Точка", "Адрес", lat, lon))
        }

        override suspend fun route(from: GeoLatLon, to: GeoLatLon, mode: GeoMode): GeoResult<List<GeoRoute>> {
            if (fail) return GeoResult.Failure(GeoErrorCode.OFFLINE, "нет сети")
            return GeoResult.Success(
                listOf(
                    GeoRoute(
                        id = "r", mode = mode, distanceKm = 1.0, durationMinutes = 3,
                        geometry = listOf(from, to), source = "valhalla",
                    ),
                ),
            )
        }

        override suspend fun transit(from: GeoLatLon, to: GeoLatLon): GeoResult<List<GeoRoute>> =
            GeoResult.Failure(GeoErrorCode.NOT_CONFIGURED, "otp_not_configured")

        override suspend fun health(): GeoBackendHealth = GeoBackendHealth(true)
    }
}
