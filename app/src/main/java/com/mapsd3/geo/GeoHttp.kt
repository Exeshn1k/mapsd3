package com.mapsd3.geo

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** HTTP JSON client for OSS providers and our BFF. Keeps keys out of URLs/logs. */
internal object GeoHttp {
    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String =
        request(url, method = "GET", body = null, headers = headers)

    suspend fun postJson(url: String, body: JSONObject, headers: Map<String, String> = emptyMap()): String =
        request(url, method = "POST", body = body.toString(), headers = headers)

    suspend fun postText(url: String, body: String, contentType: String, headers: Map<String, String> = emptyMap()): String =
        request(url, method = "POST", body = body, headers = headers + ("Content-Type" to contentType))

    private suspend fun request(
        url: String,
        method: String,
        body: String?,
        headers: Map<String, String>,
    ): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", GeoConfig.USER_AGENT)
            setRequestProperty("Accept", "application/json, application/geo+json, text/plain, */*")
            setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.7")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw GeoHttpException(code, text.take(300))
            text
        } catch (e: GeoHttpException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw IOException("timeout", e)
        } catch (e: UnknownHostException) {
            throw e
        } finally {
            connection.disconnect()
        }
    }
}

internal fun Throwable.toGeoFailure(context: String): GeoResult.Failure = when (this) {
    is GeoHttpException -> GeoResult.Failure(
        code = if (statusCode == 503) GeoErrorCode.NOT_CONFIGURED else GeoErrorCode.UPSTREAM_ERROR,
        message = "$context: HTTP $statusCode",
    )
    is SocketTimeoutException -> GeoResult.Failure(GeoErrorCode.TIMEOUT, "$context: таймаут")
    is UnknownHostException -> GeoResult.Failure(GeoErrorCode.OFFLINE, "$context: нет сети")
    is IOException -> GeoResult.Failure(
        code = if (message == "timeout") GeoErrorCode.TIMEOUT else GeoErrorCode.OFFLINE,
        message = "$context: ${message ?: "сетевая ошибка"}",
    )
    is GeoParseException -> GeoResult.Failure(GeoErrorCode.PARSE_ERROR, "$context: ${message ?: "некорректный ответ"}")
    else -> GeoResult.Failure(GeoErrorCode.UPSTREAM_ERROR, "$context: ${message ?: "ошибка"}")
}
