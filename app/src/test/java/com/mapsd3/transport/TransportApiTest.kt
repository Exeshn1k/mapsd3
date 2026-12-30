package com.mapsd3.transport

import com.mapsd3.data.TransitMode
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransportApiTest {

    @Test
    fun spbOrgpVehicles_parseLivePayload() {
        val raw = """
            [
              {"RouteId":1119,"VehicleId":4256,"Direction":268,"Location":{"Latitude":59.89696868670602,"Longitude":30.318331461778083},
               "RouteShortName":"29","TransportType":"tram","Velocity":11,"DateTime":"2026-12-30T05:01:44Z","RouteDirection":1,"VehicleLabel":"1403"},
              {"RouteId":1291,"VehicleId":35865,"Direction":138,"Location":{"Latitude":59.888525,"Longitude":30.523592},
               "RouteShortName":"326","TransportType":"bus","Velocity":115,"DateTime":"2026-12-30T05:10:15Z","RouteDirection":1,"VehicleLabel":"8279"},
              {"RouteId":9609,"VehicleId":37375,"Location":{"Latitude":59.9423,"Longitude":30.2760},
               "RouteShortName":"90","TransportType":"trolley","DateTime":"2026-12-30T06:20:53Z","RouteDirection":0,"VehicleLabel":"3021"}
            ]
        """.trimIndent()
        val vehicles = SpbOrgpApi.parseVehicles(JSONArray(raw))
        assertEquals(3, vehicles.size)
        val tram = vehicles.first { it.routeNumber == "29" }
        assertEquals("1119:4256", tram.id)
        assertEquals(TransitMode.TRAM, tram.mode)
        assertEquals(59.89696868670602, tram.lat, 1e-9)
        assertEquals("1403", tram.vehicleLabel)
        assertEquals(TransitMode.BUS, vehicles.first { it.routeNumber == "326" }.mode)
        assertEquals(TransitMode.TROLLEYBUS, vehicles.first { it.routeNumber == "90" }.mode)
    }

    @Test
    fun spbOrgpRouteDetail_parsesStopsShapeAndPrice() {
        val root = JSONObject(
            """
            {"Number":"29","TransportType":"tram","Price":88.00,
             "Directions":[{"Direction":1,"Items":[
               {"Order":0,"StartStopId":44162,"StartStopName":"Мясокомбинат","StartStopLatitude":59.830113,"StartStopLongitude":30.348595,"StartStopRoad":"округ Гагаринское",
                "FinishStopId":16629,"FinishStopName":"Ул. Ленсовета","FinishStopLatitude":59.829447,"FinishStopLongitude":30.347889,"FinishStopRoad":"округ Гагаринское",
                "Shape":"30.348595 59.830113, 30.348002 59.829492, 30.347889 59.829447"},
               {"Order":1,"StartStopId":16629,"StartStopName":"Ул. Ленсовета","StartStopLatitude":59.829447,"StartStopLongitude":30.347889,
                "FinishStopId":16952,"FinishStopName":"Ст. метро Звёздная","FinishStopLatitude":59.833334,"FinishStopLongitude":30.349762,
                "Shape":"30.347889 59.829447, 30.349762 59.833334"}
             ]}]
            }
            """.trimIndent(),
        )
        val detail = SpbOrgpApi.parseRouteDetail(root, 1119)
        assertEquals("29", detail.number)
        assertEquals(TransitMode.TRAM, detail.mode)
        assertEquals("88", detail.price)
        assertEquals(listOf("Мясокомбинат", "Ул. Ленсовета", "Ст. метро Звёздная"), detail.stops.map { it.name })
        assertEquals(4, detail.shape.size)
        assertEquals(59.830113, detail.shape.first().lat, 1e-9)
        assertEquals(30.348595, detail.shape.first().lon, 1e-9)
    }

    @Test
    fun spbOrgpStopBoard_parsesScheduledArrivals() {
        val root = JSONObject(
            """
            {"Id":16629,"Name":"Ул. Ленсовета","Routes":[
              {"ArrivalTime":"18:42:00","FinishStopName":"Ст. метро Звёздная","ShortName":"29","TransportType":"tram"},
              {"ArrivalTime":"18:31:00","FinishStopName":"Метро Московская","ShortName":"18","TransportType":"bus"}
            ]}
            """.trimIndent(),
        )
        val board = SpbOrgpApi.parseStopBoard(root, 16629)
        assertEquals("Ул. Ленсовета", board.name)
        assertEquals(listOf("18", "29"), board.arrivals.map { it.routeNumber })
        assertEquals("18:31", board.arrivals.first().arrivalTime)
    }

    @Test
    fun moscowAppSuggestions_parseRouteList() {
        val root = JSONObject(
            """
            {"data":[{"id":"0115458b-2a04-464a-9ded-33ef9e6fb58e","type":"route","name":"Автобус",
              "description":"14-й микрорайон – СТО ВАЗ","route":{"number":"1","color":"#C2E6FF"}}],
             "page":1,"perPage":10}
            """.trimIndent(),
        )
        val suggestions = MoscowAppApi.parseSuggestions(root)
        assertEquals(1, suggestions.size)
        assertEquals("1", suggestions[0].number)
        assertEquals("Автобус", suggestions[0].typeLabel)
        assertEquals(TransitMode.BUS, suggestions[0].mode)
        assertEquals(0xFFC2E6FF, suggestions[0].color)
    }

    @Test
    fun encodedPolyline_decodesToWgs84() {
        // Google's reference example: (38.5, -120.2), (40.7, -120.95), (43.252, -126.453)
        val points = MoscowAppApi.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].lat, 1e-5)
        assertEquals(-120.2, points[0].lon, 1e-5)
        assertEquals(40.7, points[1].lat, 1e-5)
        assertEquals(-120.95, points[1].lon, 1e-5)
        assertEquals(43.252, points[2].lat, 1e-5)
        assertEquals(-126.453, points[2].lon, 1e-5)
    }

    @Test
    fun moscowStopForecast_convertsSecondsAndSortsByArrival() {
        val root = JSONObject(
            """
            {"id":"09cab89e-47a7-4932-9c12-7378cdc6bb98","name":"14-й микрорайон","routePath":[
              {"id":"route-1","type":"bus","number":"1","lastStopName":"СТО ВАЗ","color":"#C2E6FF",
               "externalForecast":[{"time":244,"byTelemetry":0},{"time":1324,"byTelemetry":0}]},
              {"id":"route-400","type":"bus","number":"400к","lastStopName":"Метро Сходненская","color":"#FF9BD2",
               "externalForecast":[{"time":23,"byTelemetry":1},{"time":1504,"byTelemetry":0}]},
              {"id":"route-empty","type":"bus","number":"99","lastStopName":"Нет данных","color":"#C2E6FF","externalForecast":[]}
            ]}
            """.trimIndent(),
        )
        val forecast = MoscowAppApi.parseStopForecast(root, "09cab89e")
        assertEquals("14-й микрорайон", forecast.stopName)
        assertEquals(listOf("400к", "1"), forecast.arrivals.map { it.routeNumber })
        assertEquals(listOf(1, 26), forecast.arrivals.first().minutes)
        assertEquals(listOf(5, 23), forecast.arrivals.last().minutes)
    }

    @Test
    fun mosMetroTrains_parseWagonsLoadAndEtaLabel() {
        val root = JSONObject(
            """
            {"success":true,"data":{"47":[
              {"id":"740_0221_740_0220","way":"ГП2","prevStation":47,"nextStation":46,"arrivalTime":0,"trainIndex":0,
               "wagons":{"1":"mediumHigh","2":"low","3":"medium","4":"low","5":"low"}},
              {"id":"740_0222_740_0221","way":"ГП2","prevStation":47,"nextStation":46,"arrivalTime":75,"trainIndex":0,
               "wagons":{"1":"low","2":"low"}}
            ]}}
            """.trimIndent(),
        )
        val trains = MosMetroApi.parseTrains(root)
        assertEquals(2, trains.size)
        assertEquals(5, trains[0].wagonCount)
        assertEquals(3, trains[0].loadRank)
        assertEquals("загрузка выше средней", trains[0].loadLabel)
        assertEquals(1, trains[1].loadRank)
        assertEquals("прибывает", MosMetroApi.etaLabel(0))
        assertEquals("через 45 сек", MosMetroApi.etaLabel(45))
        assertEquals("через 2 мин", MosMetroApi.etaLabel(75))
        assertTrue(MosMetroApi.parseTrains(JSONObject("""{"success":false}""")).isEmpty())
    }

    @Test
    fun moscowRouteDetail_selectsStopsAndColor() {
        val root = JSONObject(
            """
            {"id":"r1","number":"1","type":"bus","color":"#C2E6FF",
             "directions":[{"firstStopName":"A","lastStopName":"B","routePaths":[
               {"id":"p1","encodedPolyline":"_p~iF~ps|U_ulLnnqC","stops":[
                 {"id":"s1","num":1,"name":"A","lat":55.9,"lon":37.1},
                 {"id":"s2","num":2,"name":"B","lat":55.91,"lon":37.11}
               ]}
             ]}]}
            """.trimIndent(),
        )
        val detail = MoscowAppApi.parseRouteDetail(root)
        assertEquals("1", detail.number)
        assertEquals(TransitMode.BUS, detail.mode)
        assertEquals(0xFFC2E6FF, detail.color)
        assertEquals("A", detail.directions.single().from)
        assertEquals(2, detail.directions.single().paths.single().stops.size)
        assertFalse(detail.directions.single().paths.single().shape.isEmpty())
    }
}
