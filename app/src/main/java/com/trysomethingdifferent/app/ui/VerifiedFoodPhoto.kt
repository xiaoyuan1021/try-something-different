package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal data class VerifiedFoodPhoto(
    val itemId: String, val brand: String, val title: String, val serving: String, val asset: String,
    val photoTitle: String, val author: String, val license: String, val licenseUrl: String,
    val sourceUrl: String, val changes: String, val displayServing: String,
) {
    val caption: String get() = "实拍 · $displayServing"

    fun matches(item: RecommendationItem) = displayServing.isNotBlank() && item.scene == Scene.FOOD && item.deal == null &&
        item.id == itemId && item.brand == brand && item.title == title
}

private object VerifiedPhotoAssets {
    @Volatile var catalog: Map<String, VerifiedFoodPhoto>? = null
        private set
    private val lock = Mutex()
    private val images = object : LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    suspend fun catalog(context: Context) = catalog ?: lock.withLock {
        catalog ?: withContext(Dispatchers.IO) {
            try {
                val entries = context.assets.open("verified-food-photos.json").bufferedReader().use {
                    JSONObject(it.readText()).getJSONArray("photos")
                }
                (0 until entries.length()).map { index ->
                    val row = entries.getJSONObject(index)
                    VerifiedFoodPhoto(row.getString("itemId"), row.getString("brand"), row.getString("title"),
                        row.getString("serving"), row.getString("asset"), row.getString("photoTitle"),
                        row.getString("author"), row.getString("license"), row.getString("licenseUrl"),
                        row.getString("sourceUrl"), row.getString("changes"), row.optString("displayServing"))
                }.groupBy { it.itemId }.mapNotNull { (id, photos) -> photos.singleOrNull()?.let { id to it } }.toMap()
            } catch (_: IOException) {
                emptyMap()
            } catch (_: JSONException) {
                emptyMap()
            }
        }.also { catalog = it }
    }

    fun cached(photo: VerifiedFoodPhoto): ImageBitmap? = images.get(photo.asset)
    suspend fun image(context: Context, photo: VerifiedFoodPhoto): ImageBitmap? = cached(photo) ?: withContext(Dispatchers.IO) {
        try {
            context.assets.open(photo.asset).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                ?.also { images.put(photo.asset, it) }
        } catch (_: IOException) {
            null
        }
    }
}

@Composable
internal fun rememberVerifiedPhoto(item: RecommendationItem): VerifiedFoodPhoto? {
    if (item.scene != Scene.FOOD || item.brand == null || item.deal != null) return null
    val context = LocalContext.current.applicationContext
    val catalog by produceState(VerifiedPhotoAssets.catalog, context) { value = VerifiedPhotoAssets.catalog(context) }
    return catalog?.get(item.id)?.takeIf { it.matches(item) }
}

@Composable
internal fun rememberVerifiedBitmap(photo: VerifiedFoodPhoto): ImageBitmap? = key(photo.asset) {
    val context = LocalContext.current.applicationContext
    val image by produceState(VerifiedPhotoAssets.cached(photo), context) { value = VerifiedPhotoAssets.image(context, photo) }
    image
}

@Composable
internal fun VerifiedFoodPhotoDetails(item: RecommendationItem) {
    val photo = rememberVerifiedPhoto(item) ?: return
    val context = LocalContext.current
    var opened by remember(photo) { mutableStateOf(false) }
    var failed by remember(photo) { mutableStateOf(false) }
    TextButton(onClick = { opened = true }) { Text("查看实拍与来源") }
    if (opened) AlertDialog(onDismissRequest = { opened = false },
        title = { Text(photo.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rememberVerifiedBitmap(photo)?.let {
                    Image(it, photo.title, Modifier.fillMaxWidth().heightIn(max = 145.dp), contentScale = ContentScale.Fit)
                }
                MutedText(photo.serving)
                MutedText("${photo.photoTitle} · ${photo.author}")
                MutedText(photo.changes)
                TextButton(onClick = { failed = !openLink(context, photo.sourceUrl) }) { Text("摄影原图") }
                TextButton(onClick = { failed = !openLink(context, photo.licenseUrl) }) { Text(photo.license) }
                if (failed) MutedText("暂时无法打开来源链接。")
            }
        },
        confirmButton = { TextButton(onClick = { opened = false }) { Text("关闭") } })
}
