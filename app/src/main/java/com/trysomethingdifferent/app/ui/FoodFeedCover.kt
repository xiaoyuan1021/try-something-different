package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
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
internal fun FoodFeedCover(item: RecommendationItem, modifier: Modifier = Modifier) {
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
                    filterQuality = FilterQuality.Medium,
                )
            }
            Text(
                "风味示意", modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.57f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                color = Color.White, style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
