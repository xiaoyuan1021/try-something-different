package com.trysomethingdifferent.app.outings

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Trace
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Mist
import com.trysomethingdifferent.app.ui.Mark
import com.trysomethingdifferent.app.ui.Forest
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal data class OutingGuide(
    val topic: String,
    val tip: String,
    val transport: String,
    val links: List<GuideLink>,
    val intro: String?,
    val photos: List<OutingPhoto>,
    val food: List<OutingFood>,
    val socialRoutes: List<SocialRoute>,
) {
    val photo: OutingPhoto? get() = photos.firstOrNull()
}

internal data class SocialRoute(
    val platform: GuideSource,
    val title: String,
    val url: String,
    val tip: String,
    val stops: List<String>,
)

internal data class OutingFood(
    val name: String,
    val description: String,
    val sourceUrl: String,
    val sourceLabel: String,
)

internal data class OutingPhoto(
    val asset: String,
    val caption: String,
    val originalTitle: String,
    val author: String,
    val source: String,
    val license: String,
    val licenseUrl: String,
)

@Composable
internal fun rememberOutingGuide(id: String): OutingGuide? {
    return rememberOutingGuideCatalog()[id]
}

@Composable
internal fun rememberOutingGuides(ids: List<String>): Map<String, OutingGuide> {
    val guides = rememberOutingGuideCatalog()
    return remember(guides, ids) {
        ids.mapNotNull { id -> guides[id]?.let { id to it } }.toMap()
    }
}

@Composable
private fun rememberOutingGuideCatalog(): Map<String, OutingGuide> {
    val context = LocalContext.current.applicationContext
    val catalog by produceState(OutingAssets.cachedGuides.orEmpty(), context) {
        value = OutingAssets.guides(context)
    }
    return catalog
}

private fun outingGuide(entry: JSONObject): OutingGuide? = try {
    OutingGuide(
        topic = entry.getString("topic"),
        tip = entry.getString("tip"),
        transport = entry.getString("transport"),
        links = entry.optJSONArray("links")?.objects().orEmpty().mapNotNull { link ->
            val url = link.getString("url")
            if (httpsHost(url) == null) null else GuideLink(link.getString("title"), url, link.getString("publisher"))
        },
        intro = entry.optString("intro").takeIf(String::isNotBlank),
        photos = (listOfNotNull(entry.optJSONObject("photo")?.let(::outingPhoto)) +
            entry.optJSONArray("photos")?.objects().orEmpty().mapNotNull(::outingPhoto)).distinctBy(OutingPhoto::asset),
        food = entry.optJSONArray("food")?.objects().orEmpty().mapNotNull(::outingFood),
        socialRoutes = entry.optJSONArray("social")?.objects().orEmpty().mapNotNull(::socialRoute),
    )
} catch (_: JSONException) {
    null
}

private fun socialRoute(entry: JSONObject): SocialRoute? {
    val platform = GuideSource.entries.firstOrNull { it.domain != null && it.title == entry.optString("platform") } ?: return null
    val title = entry.optString("title").takeIf(String::isNotBlank) ?: return null
    val url = entry.optString("url")
    val host = httpsHost(url) ?: return null
    if (!platform.accepts(host, url)) return null
    val tip = entry.optString("tip").takeIf(String::isNotBlank) ?: return null
    val labels = entry.optJSONArray("stops")
    val stops = (0 until (labels?.length() ?: 0)).mapNotNull { index ->
        labels?.optString(index)?.trim()?.takeIf(String::isNotBlank)
    }.distinct().take(4)
    return SocialRoute(platform, title, url, tip, stops)
}

private fun outingFood(entry: JSONObject): OutingFood? {
    val name = entry.optString("name").takeIf(String::isNotBlank) ?: return null
    val description = entry.optString("description").takeIf(String::isNotBlank) ?: return null
    val sourceUrl = entry.optString("sourceUrl")
    if (httpsHost(sourceUrl) == null) return null
    return OutingFood(name, description, sourceUrl, entry.optString("sourceLabel"))
}

private val photoFileName = Regex("[a-z_]+\\.jpg")

private fun outingPhoto(entry: JSONObject): OutingPhoto? {
    val asset = entry.optString("asset")
    val source = entry.optString("source")
    val licenseUrl = entry.optString("licenseUrl")
    if (!asset.matches(photoFileName) || httpsHost(source) == null || httpsHost(licenseUrl) == null) return null
    val caption = entry.optString("caption").takeIf(String::isNotBlank) ?: return null
    val originalTitle = entry.optString("originalTitle").takeIf(String::isNotBlank) ?: return null
    val author = entry.optString("author").takeIf(String::isNotBlank) ?: return null
    val license = entry.optString("license").takeIf(String::isNotBlank) ?: return null
    return OutingPhoto(
        asset = asset,
        caption = caption,
        originalTitle = originalTitle,
        author = author,
        source = source,
        license = license,
        licenseUrl = licenseUrl,
    )
}

@Composable
internal fun OutingPhotoCover(
    photo: OutingPhoto,
    detailed: Boolean,
    thumbnail: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(if (detailed) 1.65f else 2.2f),
) = key(photo.asset, thumbnail) {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState(OutingAssets.cachedPhoto(photo.asset, thumbnail), context, photo.asset, thumbnail) {
        value = OutingAssets.photo(context, photo.asset, thumbnail)
    }
    Box(
        modifier.background(Mist),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image == null) {
            Mark(Glyph.Location, color = Forest)
        } else {
            Image(
                bitmap = image,
                contentDescription = photo.caption,
                modifier = Modifier.fillMaxSize(),
                contentScale = if (detailed) ContentScale.Fit else ContentScale.Crop,
            )
        }
    }
}

private object OutingAssets {
    @Volatile
    var cachedGuides: Map<String, OutingGuide>? = null
        private set
    private val guideLock = Mutex()
    private data class PhotoKey(val name: String, val thumbnail: Boolean)
    private val photoLocks = Array(8) { Mutex() }
    private val decodeSlots = Semaphore(2)

    // Keep both gallery thumbnails and recently visited full covers within one byte budget.
    private val photoBytes = minOf(Runtime.getRuntime().maxMemory() / 12, 24L * 1024 * 1024).toInt()
    private val photos = object : LruCache<PhotoKey, ImageBitmap>(photoBytes) {
        override fun sizeOf(key: PhotoKey, value: ImageBitmap): Int = value.asAndroidBitmap().allocationByteCount
    }

    suspend fun guides(context: Context): Map<String, OutingGuide> = cachedGuides ?: guideLock.withLock {
        cachedGuides ?: withContext(Dispatchers.IO) {
            Trace.beginSection("Outing guides file")
            val loaded = try {
                val document = context.assets.open("outing-guides.json").bufferedReader(Charsets.UTF_8).use {
                    JSONObject(it.readText())
                }
                document.keys().asSequence().mapNotNull { id ->
                    document.optJSONObject(id)?.let(::outingGuide)?.let { id to it }
                }.toMap()
            } catch (_: IOException) {
                emptyMap()
            } catch (_: JSONException) {
                emptyMap()
            } finally {
                Trace.endSection()
            }
            cachedGuides = loaded
            loaded
        }
    }

    fun cachedPhoto(name: String, thumbnail: Boolean): ImageBitmap? = photos.get(PhotoKey(name, thumbnail))

    suspend fun photo(context: Context, name: String, thumbnail: Boolean): ImageBitmap? {
        val key = PhotoKey(name, thumbnail)
        photos.get(key)?.let { return it }
        return photoLocks[(key.hashCode() and Int.MAX_VALUE) % photoLocks.size].withLock {
            photos.get(key) ?: decodeSlots.withPermit {
                withContext(Dispatchers.IO) {
                    val options = BitmapFactory.Options().apply { inSampleSize = if (thumbnail) 2 else 1 }
                    Trace.beginSection("Outing photo decode")
                    try {
                        context.assets.open("outing-photos/$name").use { stream ->
                            BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                        }?.also { photos.put(key, it) }
                    } catch (_: IOException) {
                        null
                    } finally {
                        Trace.endSection()
                    }
                }
            }
        }
    }
}
