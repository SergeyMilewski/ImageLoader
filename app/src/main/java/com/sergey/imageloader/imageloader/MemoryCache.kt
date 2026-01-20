package com.sergey.imageloader.imageloader

import android.graphics.Bitmap
import android.util.LruCache

internal class MemoryCache(maxSizeKb: Int, private val ttlMs: Long) {

    private data class Entry(val bitmap: Bitmap, val timestampMs: Long)

    private val cache = object : LruCache<String, Entry>(maxSizeKb) {
        override fun sizeOf(key: String, value: Entry): Int {
            return (value.bitmap.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): Bitmap? {
        val entry = cache.get(key) ?: return null
        if (isExpired(entry.timestampMs)) {
            cache.remove(key)
            return null
        }
        return entry.bitmap
    }

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, Entry(bitmap, System.currentTimeMillis()))
    }

    fun clear() {
        cache.evictAll()
    }

    private fun isExpired(timestampMs: Long): Boolean {
        return System.currentTimeMillis() - timestampMs > ttlMs
    }
}
