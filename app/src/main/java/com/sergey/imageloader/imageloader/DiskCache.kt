package com.sergey.imageloader.imageloader

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import timber.log.Timber

internal class DiskCache(cacheDir: File, private val ttlMs: Long) {

    private val directory: File = File(cacheDir, "image_loader").apply { mkdirs() }

    fun getFile(url: String): File? {
        val key = hashKey(url)
        val imageFile = File(directory, "$key.img")
        val metaFile = File(directory, "$key.meta")

        if (!imageFile.exists() || !metaFile.exists()) {
            if (imageFile.exists() || metaFile.exists()) {
                imageFile.delete()
                metaFile.delete()
            }
            return null
        }

        val timestampMs = try {
            metaFile.readText().toLongOrNull()
        } catch (e: IOException) {
            Timber.w(e, "Failed to read cache metadata for %s", url)
            null
        }
        if (timestampMs == null || isExpired(timestampMs)) {
            imageFile.delete()
            metaFile.delete()
            return null
        }

        if (imageFile.length() == 0L) {
            imageFile.delete()
            metaFile.delete()
            return null
        }
        
        // Touch file to mark as recently used
        val now = System.currentTimeMillis()
        if (now - metaFile.lastModified() > TOUCH_INTERVAL_MS) {
            imageFile.setLastModified(now)
            metaFile.setLastModified(now)
        }

        return imageFile
    }

    fun put(url: String, input: InputStream): Boolean {
        val key = hashKey(url)
        val imageFile = File(directory, "$key.img")
        val metaFile = File(directory, "$key.meta")
        val tempFile = File(directory, "$key.tmp")

        try {
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
            if (!tempFile.renameTo(imageFile)) {
                tempFile.copyTo(imageFile, overwrite = true)
                tempFile.delete()
            }
            metaFile.writeText(System.currentTimeMillis().toString())
            trimToSize()
            return true
        } catch (e: IOException) {
            Timber.w(e, "Failed to write cache entry for %s", url)
            imageFile.delete()
            metaFile.delete()
            tempFile.delete()
            return false
        }
    }

    fun clear() {
        directory.listFiles()?.forEach { it.delete() }
    }

    fun remove(url: String) {
        val key = hashKey(url)
        File(directory, "$key.img").delete()
        File(directory, "$key.meta").delete()
        File(directory, "$key.tmp").delete()
    }

    private fun trimToSize() {
        val files = directory.listFiles() ?: return
        files.filter { it.name.endsWith(".tmp") }.forEach { it.delete() }
        val metaFiles = files.filter { it.name.endsWith(".meta") }

        val entries = metaFiles.mapNotNull { meta ->
            val key = meta.name.removeSuffix(".meta")
            val img = File(directory, "$key.img")
            if (!img.exists()) {
                meta.delete()
                null
            } else {
                val size = meta.length() + img.length()
                CacheEntry(key = key, size = size, lastModified = meta.lastModified())
            }
        }

        files.filter { it.name.endsWith(".img") }.forEach { img ->
            val meta = File(directory, img.name.removeSuffix(".img") + ".meta")
            if (!meta.exists()) {
                img.delete()
            }
        }

        var totalSize = entries.sumOf { it.size }

        if (totalSize <= MAX_CACHE_SIZE) return

        val sortedEntries = entries.sortedBy { it.lastModified }

        for (entry in sortedEntries) {
            if (totalSize <= MAX_CACHE_SIZE) break
            val img = File(directory, "${entry.key}.img")
            val meta = File(directory, "${entry.key}.meta")
            val removed = entry.size
            img.delete()
            meta.delete()
            totalSize -= removed
        }
    }

    private fun isExpired(timestampMs: Long): Boolean {
        return System.currentTimeMillis() - timestampMs > ttlMs
    }

    private fun hashKey(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return buildString(bytes.size * 2) {
            for (b in bytes) {
                append(String.format("%02x", b))
            }
        }
    }

    companion object {
        private const val MAX_CACHE_SIZE = 50 * 1024 * 1024L // 50 MB
        private const val TOUCH_INTERVAL_MS = 60_000L
    }

    private data class CacheEntry(
        val key: String,
        val size: Long,
        val lastModified: Long
    )
}
