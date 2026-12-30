package com.mapsd3.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.math.min

/**
 * Loads OSM raster tiles for the widget: memory cache -> fresh disk cache (7 days) -> network
 * (`tile.openstreetmap.org` with the required User-Agent) -> stale disk cache as a fallback.
 * Tiles are decoded and filtered entirely off the main thread.
 */
class WidgetTileLoader(private val context: Context) {

    data class Outcome(
        val bitmaps: Map<WidgetTile, Bitmap>,
        val requested: Int,
        val networkAttempted: Int,
        val networkSucceeded: Int,
        val cacheHits: Int,
        val staleFallbacks: Int,
        val missing: Int,
    ) {
        /** True when network was needed but not a single tile could be downloaded. */
        val offline: Boolean get() = networkAttempted > 0 && networkSucceeded == 0
    }

    private val cacheDir: File
        get() = File(context.cacheDir, CACHE_DIR_NAME).also { if (!it.exists()) it.mkdirs() }

    fun load(tiles: List<WidgetTile>, networkDeadlineMs: Long = NETWORK_DEADLINE_MS): Outcome {
        val unique = tiles.distinct()
        if (unique.isEmpty()) return Outcome(emptyMap(), 0, 0, 0, 0, 0, 0)

        val now = System.currentTimeMillis()
        val loaded = ConcurrentHashMap<WidgetTile, Bitmap>()
        val staleFiles = HashMap<WidgetTile, File>()
        val pending = ArrayList<WidgetTile>()
        var cacheHits = 0

        for (tile in unique) {
            val name = WidgetTileMath.cacheFileName(tile)
            val fromMemory = memoryCache.get(name)
            if (fromMemory != null && !fromMemory.isRecycled) {
                loaded[tile] = fromMemory
                cacheHits++
                continue
            }
            val file = File(cacheDir, name)
            if (file.isFile) {
                val fresh = now - file.lastModified() in 0L..CACHE_TTL_MS
                if (fresh) {
                    val bitmap = decodeFile(file)
                    if (bitmap != null) {
                        memoryCache.put(name, bitmap)
                        loaded[tile] = bitmap
                        cacheHits++
                        continue
                    }
                } else {
                    staleFiles[tile] = file
                }
            }
            pending.add(tile)
        }

        val attempted = pending.size
        if (pending.isNotEmpty()) {
            val pool = Executors.newFixedThreadPool(min(MAX_PARALLEL_DOWNLOADS, pending.size)) { runnable ->
                Thread(runnable, "mapsd3-widget-tiles").apply { isDaemon = true }
            }
            try {
                val deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(networkDeadlineMs.coerceAtLeast(0L))
                val futures = pending.map { tile ->
                    tile to pool.submit<Bitmap?> { download(tile) }
                }
                for ((tile, future) in futures) {
                    val remainingNanos = deadlineNanos - System.nanoTime()
                    val bitmap = try {
                        if (remainingNanos > 0L) future.get(remainingNanos, TimeUnit.NANOSECONDS) else null
                    } catch (e: TimeoutException) {
                        future.cancel(true)
                        null
                    } catch (e: Exception) {
                        future.cancel(true)
                        null
                    }
                    if (bitmap != null) {
                        loaded[tile] = bitmap
                    } else if (!future.isDone) {
                        future.cancel(true)
                    }
                }
            } finally {
                pool.shutdownNow()
            }
        }
        // Only tiles actually downloaded within the deadline count as network success.
        val networkSucceeded = pending.count { loaded.containsKey(it) }

        var staleFallbacks = 0
        for (tile in pending) {
            if (loaded.containsKey(tile)) continue
            val stale = staleFiles[tile] ?: continue
            val bitmap = decodeFile(stale)
            if (bitmap != null && !bitmap.isRecycled) {
                loaded[tile] = bitmap
                staleFallbacks++
            }
        }

        val missing = unique.count { !loaded.containsKey(it) }
        return Outcome(
            bitmaps = loaded,
            requested = unique.size,
            networkAttempted = attempted,
            networkSucceeded = networkSucceeded,
            cacheHits = cacheHits,
            staleFallbacks = staleFallbacks,
            missing = missing,
        )
    }

    private fun decodeFile(file: File): Bitmap? = try {
        if (file.length() <= 0L) null else BitmapFactory.decodeFile(file.absolutePath)
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "tile decode out of memory: ${file.name}")
        null
    } catch (e: Exception) {
        null
    }

    private fun download(tile: WidgetTile): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(WidgetTileMath.tileUrl(tile)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "image/png,image/*;q=0.8,*/*;q=0.5")
            }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "tile ${tile.zoom}/${tile.x}/${tile.y}: HTTP $code")
                return null
            }
            val bytes = connection.inputStream.use { readLimited(it, MAX_TILE_BYTES) } ?: return null
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            if (bitmap.width <= 0 || bitmap.height <= 0) return null
            writeCache(tile, bytes)
            memoryCache.put(WidgetTileMath.cacheFileName(tile), bitmap)
            bitmap
        } catch (e: Exception) {
            Log.w(TAG, "tile ${tile.zoom}/${tile.x}/${tile.y} failed: ${e.javaClass.simpleName}")
            null
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "tile ${tile.zoom}/${tile.x}/${tile.y} out of memory")
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return if (total == 0) null else out.toByteArray()
    }

    private fun writeCache(tile: WidgetTile, bytes: ByteArray) {
        runCatching {
            val dir = cacheDir
            val name = WidgetTileMath.cacheFileName(tile)
            val target = File(dir, name)
            val temp = File(dir, "$name.${System.nanoTime()}.tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                target.delete()
                if (!temp.renameTo(target)) temp.delete()
            }
        }.onFailure { Log.w(TAG, "cannot cache tile: ${it.javaClass.simpleName}") }
    }

    companion object {
        private const val TAG = "MiniMapWidget"
        private const val CACHE_DIR_NAME = "widget_tiles"
        private const val MEMORY_CACHE_ENTRIES = 48
        private const val MAX_PARALLEL_DOWNLOADS = 4
        private const val MAX_TILE_BYTES = 2 * 1024 * 1024

        private val memoryCache = object : LruCache<String, Bitmap>(MEMORY_CACHE_ENTRIES) {}

        /** 7 days: tiles younger than this are used without touching the network. */
        const val CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L

        /** Required by the OSM tile usage policy. */
        const val USER_AGENT = "mapsd3-widget/1.5 (Android; https://github.com/Exeshn1k/mapsd3)"

        const val CONNECT_TIMEOUT_MS = 5_000
        const val READ_TIMEOUT_MS = 8_000

        /** Total time a widget update may spend waiting for tile downloads. */
        const val NETWORK_DEADLINE_MS = 6_000L
    }
}
