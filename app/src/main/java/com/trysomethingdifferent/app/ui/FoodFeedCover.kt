package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class DishPicture {
    SLICED_NOODLE_SOUP, FRIED_SLICED_NOODLES, CHICKEN_LEG_RICE, FRIED_RICE,
    FRIED_NOODLES, BURGER, PIZZA, HOT_POT,
    MILK_TEA, FRUIT_TEA, TEA, DUMPLINGS,
}

internal fun pictureFor(item: RecommendationItem): DishPicture? {
    if (item.scene != Scene.FOOD) return null
    val title = item.title
    return when {
        item.foodCategory == FoodCategory.MILK_TEA -> DishPicture.MILK_TEA
        item.foodCategory == FoodCategory.FRUIT_TEA -> DishPicture.FRUIT_TEA
        item.foodCategory == FoodCategory.PURE_TEA -> DishPicture.TEA
        item.foodCategory != FoodCategory.MEAL -> null
        "刀削" in title && "炒" in title -> DishPicture.FRIED_SLICED_NOODLES
        "刀削" in title -> DishPicture.SLICED_NOODLE_SOUP
        "炒饭" in title -> DishPicture.FRIED_RICE
        "鸡腿" in title && "饭" in title -> DishPicture.CHICKEN_LEG_RICE
        "炒" in title && "面" in title -> DishPicture.FRIED_NOODLES
        "汉堡" in title || title.endsWith("堡") -> DishPicture.BURGER
        "比萨" in title || "披萨" in title -> DishPicture.PIZZA
        item.brand == "海底捞" -> DishPicture.HOT_POT
        "蒸饺" in title || "水饺" in title -> DishPicture.DUMPLINGS
        else -> null
    }
}

internal fun hasFoodFeedCover(item: RecommendationItem): Boolean = pictureFor(item) != null

private object FoodAtlas {
    @Volatile var bitmap: ImageBitmap? = null
        private set
    private val lock = Mutex()

    suspend fun load(context: Context): ImageBitmap? = bitmap ?: lock.withLock {
        bitmap ?: withContext(Dispatchers.IO) {
            try {
                context.assets.open("food-covers.jpg").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            } catch (_: IOException) {
                null
            }
        }.also { bitmap = it }
    }
}

@Composable
internal fun rememberMenuCoverImage(match: MenuSheetMatch): MenuCoverImage? = key(match) {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState(MenuCoverImages.cached(match)) { value = MenuCoverImages.load(context, match) }
    bitmap
}

@Composable
internal fun FoodFeedCover(
    item: RecommendationItem, crop: MenuCoverImage?, photo: ImageBitmap?,
    modifier: Modifier = Modifier, thumbnail: Boolean = false,
) {
    if (photo == null && crop == null) {
        IllustratedFoodCover(item, modifier)
        return
    }
    val isPhoto = photo != null
    val label = if (isPhoto) "同款实拍" else "菜单原图"
    val image = photo ?: requireNotNull(crop).image
    val imageModifier = if (isPhoto) Modifier.fillMaxSize() else with(LocalDensity.current) {
        Modifier.sizeIn(maxWidth = (image.width * 2.6f).toDp(), maxHeight = (image.height * 2.6f).toDp())
            .fillMaxSize().padding(if (thumbnail) 2.dp else 6.dp)
    }
    Box(modifier.background(if (isPhoto) Color(0xFFF8F5F1) else requireNotNull(crop).paper),
        contentAlignment = Alignment.Center) {
        Image(image, "${item.brand} · ${item.title}${if (isPhoto) "实拍" else "菜单图"}",
            imageModifier, contentScale = ContentScale.Fit, alpha = 0.93f)
        if (!thumbnail) CoverLabel(label, Modifier.align(Alignment.BottomEnd))
    }
}

internal data class MenuCoverImage(val image: ImageBitmap, val paper: Color)

private object MenuCoverImages {
    private val images = object : LruCache<MenuSheetMatch, MenuCoverImage>(8 * 1024 * 1024) {
        override fun sizeOf(key: MenuSheetMatch, value: MenuCoverImage) = value.image.width * value.image.height * 4
    }
    private val locks = Array(4) { Mutex() }
    fun cached(match: MenuSheetMatch): MenuCoverImage? = images.get(match)

    @Suppress("DEPRECATION")
    suspend fun load(context: Context, match: MenuSheetMatch): MenuCoverImage? {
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
                            MenuCoverImage(bitmap.asImageBitmap(), paper)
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

@Composable
private fun CoverLabel(label: String, modifier: Modifier) {
    Text(label, modifier = modifier.padding(8.dp)
        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
        color = Color.White, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun IllustratedFoodCover(item: RecommendationItem, modifier: Modifier) {
    val picture = pictureFor(item) ?: return
    val context = LocalContext.current.applicationContext
    val atlas by produceState(FoodAtlas.bitmap, context) { value = FoodAtlas.load(context) }
    Box(modifier.background(Butter)) {
        val image = atlas
        if (image != null) {
            Canvas(Modifier.fillMaxSize()) {
                if (size.minDimension <= 0f) return@Canvas
                val width = image.width / 4
                val height = image.height / 3
                val scale = maxOf(size.width / width, size.height / height)
                val cropW = (size.width / scale).roundToInt().coerceIn(1, width)
                val cropH = (size.height / scale).roundToInt().coerceIn(1, height)
                drawImage(
                    image,
                    srcOffset = IntOffset(picture.ordinal % 4 * width + (width - cropW) / 2,
                        picture.ordinal / 4 * height + (height - cropH) / 2),
                    srcSize = IntSize(cropW, cropH),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    alpha = 0.93f, filterQuality = FilterQuality.Medium,
                )
            }
            CoverLabel("风味示意", Modifier.align(Alignment.BottomEnd))
        }
    }
}
