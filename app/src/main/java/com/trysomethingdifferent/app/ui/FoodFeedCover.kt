package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
internal fun rememberMenuCoverImage(match: MenuSheetMatch): FoodCoverImage? = key(match) {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState(MenuCoverImages.cached(match)) { value = MenuCoverImages.load(context, match) }
    bitmap
}

@Composable
internal fun FoodFeedCover(
    cover: FoodCoverImage,
    description: String,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
) {
    val image = cover.image
    val bounds = if (cover.isMenuCrop) with(LocalDensity.current) {
        Modifier.sizeIn(maxWidth = (image.width * 2.6f).toDp(), maxHeight = (image.height * 2.6f).toDp())
    } else Modifier
    Box(modifier.background(cover.paper), contentAlignment = Alignment.Center) {
        Image(image, description, bounds.fillMaxSize().padding(if (thumbnail) 2.dp else 6.dp),
            contentScale = ContentScale.Fit)
    }
}

internal data class FoodCoverImage(
    val image: ImageBitmap, val paper: Color, val caption: String, val isMenuCrop: Boolean = false,
)

private val MenuSheetMatch.coverCaption: String
    get() {
        val source = when (sheet.kind) {
            MenuSheetKind.FLAVOUR_AND_ENERGY -> "测评图鉴裁图"
            MenuSheetKind.GUIDE -> "图鉴裁图"
            MenuSheetKind.PRICE_LIST -> "菜单裁图"
        }
        return product.coverServing?.let { "$source · $it" } ?: source
    }

private object MenuCoverImages {
    private val images = object : LruCache<MenuSheetMatch, FoodCoverImage>(8 * 1024 * 1024) {
        override fun sizeOf(key: MenuSheetMatch, value: FoodCoverImage) = value.image.width * value.image.height * 4
    }
    private val locks = Array(4) { Mutex() }
    fun cached(match: MenuSheetMatch): FoodCoverImage? = images.get(match)

    @Suppress("DEPRECATION")
    suspend fun load(context: Context, match: MenuSheetMatch): FoodCoverImage? {
        val sheet = match.sheet
        val bounds = match.product.coverRect ?: return null
        return locks[(match.hashCode() and Int.MAX_VALUE) % locks.size].withLock {
            cached(match) ?: withContext(Dispatchers.IO) {
                try {
                    context.assets.open("menu-sheets/${sheet.id}.jpg").use { stream ->
                        val decoder = BitmapRegionDecoder.newInstance(stream, false) ?: return@use null
                        try {
                            if (decoder.width != sheet.width || decoder.height != sheet.height) return@use null
                            val box = bounds.pixels(decoder.width, decoder.height)
                            val rect = Rect(box.left, box.top, box.right, box.bottom)
                            val bitmap = decoder.decodeRegion(rect, null) ?: return@use null
                            // Sample the paper along both page edges; a single corner may contain a poster border.
                            val edgeColors = listOf(0.1f, 0.3f, 0.5f, 0.7f, 0.9f).flatMap { point ->
                                val x = ((bitmap.width - 1) * point).roundToInt()
                                listOf(Color(bitmap.getPixel(x, 0)), Color(bitmap.getPixel(x, bitmap.height - 1)))
                            }.sortedBy { it.luminance() }
                            val paper = edgeColors[edgeColors.size * 2 / 3]
                            FoodCoverImage(bitmap.asImageBitmap(), paper, match.coverCaption, isMenuCrop = true)
                        } finally {
                            decoder.recycle()
                        }
                    }
                } catch (_: IOException) {
                    null
                }
            }?.also { images.put(match, it) }
        }
    }
}
