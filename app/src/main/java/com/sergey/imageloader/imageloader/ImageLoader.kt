package com.sergey.imageloader.imageloader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import androidx.annotation.DrawableRes
import com.sergey.imageloader.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class ImageLoader private constructor(context: Context) {

    private val memoryCache = MemoryCache(calculateMemoryCacheSizeKb(), CACHE_TTL_MS)
    private val diskCache = DiskCache(context.cacheDir, CACHE_TTL_MS)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val urlLocks = ConcurrentHashMap<String, Mutex>()

    fun load(url: String, @DrawableRes placeholderRes: Int, imageView: ImageView) {
        imageView.setImageResource(placeholderRes)
        
        val previousJob = imageView.getTag(R.id.image_loader_job_tag) as? Job
        previousJob?.cancel()

        imageView.setTag(R.id.image_loader_url_tag, url)

        val job = scope.launch {
            val (targetWidth, targetHeight) = resolveTargetSize(imageView)
            
            // Check again if we were cancelled or url changed (though cancel handles most)
            if (imageView.getTag(R.id.image_loader_url_tag) != url) return@launch

            val bitmap = withContext(Dispatchers.IO) {
                loadInternal(url, targetWidth, targetHeight)
            }
            if (bitmap != null && imageView.getTag(R.id.image_loader_url_tag) == url) {
                imageView.setImageBitmap(bitmap)
            }
        }
        imageView.setTag(R.id.image_loader_job_tag, job)
    }

    fun invalidateCache() {
        memoryCache.clear()
        diskCache.clear()
    }

    private suspend fun loadInternal(url: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        memoryCache.get(url)?.let { return it }

        val lock = urlLocks.getOrPut(url) { Mutex() }
        return lock.withLock {
            memoryCache.get(url)?.let { return@withLock it }

            var cachedFile = diskCache.getFile(url)
            if (cachedFile == null) {
                if (downloadToDisk(url)) {
                    cachedFile = diskCache.getFile(url)
                }
            }

            if (cachedFile != null) {
                val bitmap = decodeSampledBitmapFromFile(cachedFile, reqWidth, reqHeight)
                if (bitmap != null) {
                    memoryCache.put(url, bitmap)
                    return@withLock bitmap
                } else {
                    diskCache.remove(url)
                }
            }
            null
        }
    }

    private fun downloadToDisk(url: String): Boolean {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = NETWORK_TIMEOUT_MS
            readTimeout = NETWORK_TIMEOUT_MS
            instanceFollowRedirects = true
        }

        return try {
            val code = connection.responseCode
            if (code in 200..299) {
                connection.inputStream.use { input ->
                    diskCache.put(url, input)
                }
            } else {
                false
            }
        } catch (e: IOException) {
            Timber.w(e, "Image download failed: %s", url)
            false
        } finally {
            connection.disconnect()
        }
    }

    private fun calculateMemoryCacheSizeKb(): Int {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
        return maxMemoryKb / 8
    }

    private fun resolveTargetSize(imageView: ImageView): Pair<Int, Int> {
        val width = imageView.width
        val height = imageView.height
        if (width > 0 && height > 0) return width to height

        val lp = imageView.layoutParams
        if (lp != null && lp.width > 0 && lp.height > 0) return lp.width to lp.height

        val metrics = imageView.resources.displayMetrics
        val fallbackWidth = metrics.widthPixels.coerceAtMost(MAX_DECODE_PX)
        val fallbackHeight = metrics.heightPixels.coerceAtMost(MAX_DECODE_PX)
        return fallbackWidth to fallbackHeight
    }

    private fun decodeSampledBitmapFromFile(
        file: File,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
        options.inPreferredConfig = Bitmap.Config.RGB_565
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val height = options.outHeight
        val width = options.outWidth
        if (height <= 0 || width <= 0) {
            return 1
        }
        val targetWidth = if (reqWidth > 0) reqWidth else MAX_DECODE_PX
        val targetHeight = if (reqHeight > 0) reqHeight else MAX_DECODE_PX
        var inSampleSize = 1
        if (height > targetHeight || width > targetWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= targetHeight &&
                (halfWidth / inSampleSize) >= targetWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    companion object {
        private const val NETWORK_TIMEOUT_MS = 15_000
        private const val CACHE_TTL_MS = 4 * 60 * 60 * 1000L
        private const val MAX_DECODE_PX = 1024

        @Volatile
        private var instance: ImageLoader? = null

        @JvmStatic
        fun with(context: Context): ImageLoader {
            return instance ?: synchronized(this) {
                instance ?: ImageLoader(context).also { instance = it }
            }
        }

        @JvmStatic
        fun invalidateCache(context: Context) {
            with(context).invalidateCache()
        }
    }
}
