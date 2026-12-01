package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal enum class FeaturedFoodSource(val label: String, val badge: String, val linkLabel: String) {
    DOUYIN("抖音", "抖音实拍", "查看抖音原帖"),
    XIAOHONGSHU("小红书", "小红书实拍", "查看小红书原帖"),
    BRAND("品牌官网", "品牌商品图", "查看品牌详情"),
}

internal data class FeaturedFoodPhotoRef(
    val itemIds: List<String>,
    val subject: String,
    val source: FeaturedFoodSource,
    val author: String,
    val sourceUrl: String,
    val imageUrl: String,
)

internal fun indexFeaturedFoodPhotos(rows: List<FeaturedFoodPhotoRef>): Map<String, List<FeaturedFoodPhotoRef>> {
    val byId = mutableMapOf<String, MutableList<FeaturedFoodPhotoRef>>()
    for (row in rows) {
        if (row.subject.isBlank() || row.author.isBlank() ||
            publicPhotoUri(row.sourceUrl) == null || publicPhotoUri(row.imageUrl) == null
        ) continue
        row.itemIds.filter(String::isNotBlank).distinct().forEach { id ->
            byId.getOrPut(id, ::mutableListOf).add(row)
        }
    }
    return byId.mapValues { (_, matches) ->
        matches.sortedBy { it.source == FeaturedFoodSource.BRAND }
            .distinctBy(FeaturedFoodPhotoRef::imageUrl)
    }
}

internal suspend fun <T : Any> firstFeaturedFoodPhoto(
    candidates: List<FeaturedFoodPhotoRef>,
    load: suspend (FeaturedFoodPhotoRef) -> T?,
): Pair<FeaturedFoodPhotoRef, T>? {
    for (candidate in candidates) {
        val loaded = load(candidate)
        if (loaded != null) return candidate to loaded
    }
    return null
}

internal fun supportsFeaturedFoodMediaType(header: String?): Boolean {
    val type = header?.substringBefore(';')?.trim()?.lowercase()
    return type == "application/octet-stream" || type?.startsWith("image/") == true
}

private fun publicPhotoUri(value: String): URI? {
    val uri = try {
        URI(value)
    } catch (_: URISyntaxException) {
        return null
    }
    val host = uri.host?.lowercase() ?: return null
    return uri.takeIf {
        uri.scheme.equals("https", ignoreCase = true) && uri.userInfo == null && uri.fragment == null &&
            uri.port in setOf(-1, 443) && '.' in host && host.last().isLetter() &&
            !host.endsWith(".localhost") && !host.endsWith(".local")
    }
}

internal object FeaturedFoodPhotos {
    private const val MAX_BYTES = 3 * 1024 * 1024
    private const val MAX_SIDE = 5000
    private const val DECODE_SIDE = 1024
    private const val PHOTO_TIMEOUT_MS = 7000L
    private const val RETRY_DELAY_MS = 60_000L

    @Volatile private var index: Map<String, List<FeaturedFoodPhotoRef>>? = null
    private val indexLock = Mutex()
    private val imageLocks = Array(8) { Mutex() }
    private val downloadSlots = Semaphore(2)
    private val failedUntil = LruCache<String, Long>(128)
    private val photos = object : LruCache<String, ImageBitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.asAndroidBitmap().allocationByteCount
    }

    fun cached(itemId: String): Pair<FeaturedFoodPhotoRef, ImageBitmap>? =
        index?.get(itemId)?.firstNotNullOfOrNull { ref -> photos.get(ref.imageUrl)?.let { ref to it } }

    suspend fun photo(context: Context, itemId: String): Pair<FeaturedFoodPhotoRef, ImageBitmap>? =
        firstFeaturedFoodPhoto(candidates(context)[itemId].orEmpty()) { ref -> image(ref.imageUrl) }

    private suspend fun candidates(context: Context): Map<String, List<FeaturedFoodPhotoRef>> =
        index ?: indexLock.withLock {
            index ?: withContext(Dispatchers.IO) {
                try {
                    val document = context.assets.open("featured-food-photos.json").bufferedReader(Charsets.UTF_8).use {
                        JSONArray(it.readText())
                    }
                    indexFeaturedFoodPhotos((0 until document.length()).mapNotNull { position ->
                        document.optJSONObject(position)?.toPhotoRef()
                    })
                } catch (_: IOException) {
                    emptyMap()
                } catch (_: JSONException) {
                    emptyMap()
                }
            }.also { index = it }
        }

    private fun JSONObject.toPhotoRef(): FeaturedFoodPhotoRef? {
        val ids = optJSONArray("itemIds") ?: return null
        val source = FeaturedFoodSource.entries.firstOrNull { it.label == opt("source") } ?: return null
        return FeaturedFoodPhotoRef(
            itemIds = (0 until ids.length()).mapNotNull { ids.opt(it) as? String },
            subject = opt("subject") as? String ?: return null,
            source = source,
            author = opt("author") as? String ?: return null,
            sourceUrl = opt("sourceUrl") as? String ?: return null,
            imageUrl = opt("imageUrl") as? String ?: return null,
        )
    }

    private suspend fun image(address: String): ImageBitmap? {
        photos.get(address)?.let { return it }
        val lock = imageLocks[(address.hashCode() and Int.MAX_VALUE) % imageLocks.size]
        return lock.withLock {
            photos.get(address) ?: downloadSlots.withPermit {
                if ((failedUntil.get(address) ?: 0L) > SystemClock.elapsedRealtime()) return@withPermit null
                val loaded = withContext(Dispatchers.IO) {
                    val coroutine = currentCoroutineContext()
                    try {
                        readImage(address) { coroutine.ensureActive() }
                    } catch (_: IOException) {
                        null
                    }
                }
                if (loaded == null) {
                    failedUntil.put(address, SystemClock.elapsedRealtime() + RETRY_DELAY_MS)
                } else {
                    failedUntil.remove(address)
                    photos.put(address, loaded)
                }
                loaded
            }
        }
    }

    private fun readImage(address: String, checkCancelled: () -> Unit): ImageBitmap? {
        val uri = publicPhotoUri(address) ?: return null
        checkCancelled()
        val start = SystemClock.elapsedRealtime()
        val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
            instanceFollowRedirects = false
            useCaches = false
            setRequestProperty("Accept", "image/*")
        }
        val bytes = try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK ||
                !supportsFeaturedFoodMediaType(connection.contentType)
            ) return null
            val length = connection.contentLengthLong
            if (length > MAX_BYTES) return null
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    checkCancelled()
                    if (SystemClock.elapsedRealtime() - start >= PHOTO_TIMEOUT_MS) return null
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (output.size() + read > MAX_BYTES) return null
                    output.write(buffer, 0, read)
                }
                if (length >= 0 && length != output.size().toLong()) return null
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
        checkCancelled()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outMimeType?.startsWith("image/") != true ||
            bounds.outWidth !in 1..MAX_SIDE || bounds.outHeight !in 1..MAX_SIDE ||
            bounds.outWidth.toLong() * bounds.outHeight > 16_000_000L
        ) return null
        val side = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (side > DECODE_SIDE * sample) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }
}
