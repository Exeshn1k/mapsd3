package com.mapsd3.transport

import org.json.JSONArray
import org.json.JSONObject

/**
 * Live Moscow Metro trains from the MosMetro app backend (prodapp.mosmetro.ru).
 *
 * The public schema gives numeric station ids (see MetroStation.apiId); the wagons endpoint
 * returns trains currently approaching the station with their wagon load:
 *   GET https://prodapp.mosmetro.ru/api/stations/v2/{stationId}/wagons
 */
object MosMetroApi {
    private const val BASE = "https://prodapp.mosmetro.ru/api"

    suspend fun fetchTrains(stationId: Int): List<MosMetroTrain> {
        val raw = HttpJson.get("$BASE/stations/v2/$stationId/wagons")
        return parseTrains(JSONObject(raw))
    }

    internal fun parseTrains(root: JSONObject): List<MosMetroTrain> {
        if (!root.optBoolean("success", false)) return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        val result = ArrayList<MosMetroTrain>()
        val keys = data.keys()
        while (keys.hasNext()) {
            val array: JSONArray = data.optJSONArray(keys.next()) ?: continue
            for (i in 0 until array.length()) {
                val train = array.optJSONObject(i) ?: continue
                val wagons = train.optJSONObject("wagons")
                var rank = 0
                var count = 0
                if (wagons != null) {
                    count = wagons.length()
                    val wagonKeys = wagons.keys()
                    while (wagonKeys.hasNext()) {
                        val status = wagons.optString(wagonKeys.next()).lowercase()
                        val r = when (status) {
                            "high" -> 4
                            "mediumhigh", "medium_high" -> 3
                            "medium" -> 2
                            "low" -> 1
                            else -> 0
                        }
                        if (r > rank) rank = r
                    }
                }
                result += MosMetroTrain(
                    id = train.optString("id"),
                    prevStationId = train.optInt("prevStation"),
                    nextStationId = train.optInt("nextStation"),
                    arrivalSeconds = train.optInt("arrivalTime", 0).coerceAtLeast(0),
                    way = train.optString("way").trim(),
                    wagonCount = count,
                    loadLabel = when (rank) {
                        4 -> "высокая загрузка"
                        3 -> "загрузка выше средней"
                        2 -> "средняя загрузка"
                        1 -> "низкая загрузка"
                        else -> "загрузка неизвестна"
                    },
                    loadRank = rank,
                )
            }
        }
        return result.distinctBy { it.id }.sortedWith(compareBy({ it.arrivalSeconds }, { it.id }))
    }

    fun etaLabel(seconds: Int): String = when {
        seconds <= 10 -> "прибывает"
        seconds < 60 -> "через $seconds сек"
        else -> "через ${(seconds + 59) / 60} мин"
    }
}
