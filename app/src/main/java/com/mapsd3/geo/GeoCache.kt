package com.mapsd3.geo

import java.io.File
import java.security.MessageDigest
import org.json.JSONObject

data class GeoCacheHit(val payload: String, val stale: Boolean)

/**
 * Small two-level TTL cache: in-memory LRU + optional on-disk JSON files in cacheDir/geo.
 * Disk writes are atomic (temp file + rename), stale entries are returned with [GeoCacheHit.stale].
 */
class GeoCache(
    private val dir: File? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val maxMemoryEntries: Int = 64,
    private val maxDiskFiles: Int = 200,
) {
    private data class Entry(val payload: String, val expiresAt: Long, val storedAt: Long)

    private val memory = object : LinkedHashMap<String, Entry>(maxMemoryEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean = size > maxMemoryEntries
    }

    @Synchronized
    fun get(key: String): GeoCacheHit? {
        val now = clock()
        val mem = memory[key]
        if (mem != null) {
            return GeoCacheHit(mem.payload, stale = now > mem.expiresAt)
        }
        val file = fileFor(key) ?: return null
        if (!file.isFile) return null
        val entry = readDisk(file) ?: return null
        memory[key] = entry
        return GeoCacheHit(entry.payload, stale = now > entry.expiresAt)
    }

    @Synchronized
    fun put(key: String, payload: String, ttlMs: Long) {
        val now = clock()
        val entry = Entry(payload, expiresAt = now + ttlMs, storedAt = now)
        memory[key] = entry
        val file = fileFor(key) ?: return
        runCatching {
            dir?.mkdirs()
            val temp = File(file.parentFile, file.name + ".tmp")
            temp.writeText(
                JSONObject()
                    .put("payload", payload)
                    .put("expiresAt", entry.expiresAt)
                    .put("storedAt", entry.storedAt)
                    .toString(),
                Charsets.UTF_8,
            )
            if (!temp.renameTo(file)) {
                file.writeText(temp.readText(Charsets.UTF_8), Charsets.UTF_8)
                temp.delete()
            }
            pruneDisk()
        }
    }

    @Synchronized
    fun clear() {
        memory.clear()
        runCatching { dir?.listFiles()?.forEach { it.delete() } }
    }

    private fun fileFor(key: String): File? {
        val root = dir ?: return null
        return File(root, sha256(key) + ".json")
    }

    private fun readDisk(file: File): Entry? = runCatching {
        val o = JSONObject(file.readText(Charsets.UTF_8))
        val payload = o.optString("payload")
        val expiresAt = o.optLong("expiresAt", 0L)
        val storedAt = o.optLong("storedAt", 0L)
        if (payload.isBlank() || expiresAt <= 0L) null else Entry(payload, expiresAt, storedAt)
    }.getOrNull()

    private fun pruneDisk() {
        val root = dir ?: return
        val files = root.listFiles()?.filter { it.isFile && it.name.endsWith(".json") } ?: return
        if (files.size <= maxDiskFiles) return
        files.sortedBy { it.lastModified() }.take(files.size - maxDiskFiles).forEach { it.delete() }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
