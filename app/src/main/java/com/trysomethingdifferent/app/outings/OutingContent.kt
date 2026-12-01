package com.trysomethingdifferent.app.outings

import android.content.Context
import android.graphics.BitmapFactory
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Lilac
import com.trysomethingdifferent.app.ui.Mark
import com.trysomethingdifferent.app.ui.Plum
import java.io.IOException
import kotlinx.coroutines.Dispatchers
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
    val guides = rememberOutingGuidesJson()
    return remember(guides, id) { guides?.optJSONObject(id)?.let(::outingGuide) }
}

@Composable
internal fun rememberOutingGuides(ids: List<String>): Map<String, OutingGuide> {
    val guides = rememberOutingGuidesJson()
    return remember(guides, ids) {
        ids.mapNotNull { id -> guides?.optJSONObject(id)?.let(::outingGuide)?.let { id to it } }.toMap()
    }
}

@Composable
private fun rememberOutingGuidesJson(): JSONObject? {
    val context = LocalContext.current
    return remember(context) {
        try {
            context.assets.open("outing-guides.json").bufferedReader(Charsets.UTF_8).use {
                JSONObject(it.readText())
            }
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }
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
internal fun OutingPhotoCover(photo: OutingPhoto, detailed: Boolean, thumbnail: Boolean = false) = key(photo.asset) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, context, photo.asset, thumbnail) {
        value = withContext(Dispatchers.IO) { readPhoto(context, photo.asset, thumbnail) }
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(if (detailed) 1.65f else 2.2f).background(Lilac),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image == null) {
            Mark(Glyph.Location, color = Plum)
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

private fun readPhoto(context: Context, name: String, thumbnail: Boolean): ImageBitmap? = try {
    val options = BitmapFactory.Options().apply { inSampleSize = if (thumbnail) 2 else 1 }
    context.assets.open("outing-photos/$name").use { BitmapFactory.decodeStream(it, null, options)?.asImageBitmap() }
} catch (_: IOException) {
    null
}
