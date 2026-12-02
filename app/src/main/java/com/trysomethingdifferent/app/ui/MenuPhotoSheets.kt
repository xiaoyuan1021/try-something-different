package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import java.io.IOException
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal enum class MenuSheetScene(val token: String, val label: String) {
    MEAL("meal", "正餐"), DRINK("drink", "饮品");

    companion object {
        fun forCategory(category: FoodCategory?): MenuSheetScene =
            if (category == null || category == FoodCategory.MEAL) MEAL else DRINK
    }
}

internal enum class MenuSheetKind(val label: String) {
    GUIDE("图鉴"), PRICE_LIST("门店价目表"), FLAVOUR_AND_ENERGY("口味与热量参考"),
}

@ConsistentCopyVisibility
internal data class MenuSheetRect private constructor(val x: Double, val y: Double, val w: Double, val h: Double) {
    fun pixels(imageWidth: Int, imageHeight: Int): IntRect {
        val left = floor(x * imageWidth).toInt().coerceIn(0, imageWidth - 1)
        val top = floor(y * imageHeight).toInt().coerceIn(0, imageHeight - 1)
        val right = ceil((x + w) * imageWidth).toInt().coerceIn(left + 1, imageWidth)
        val bottom = ceil((y + h) * imageHeight).toInt().coerceIn(top + 1, imageHeight)
        return IntRect(left, top, right, bottom)
    }

    companion object {
        fun of(values: List<Double>): MenuSheetRect? {
            if (values.size != 4 || values.any { !it.isFinite() }) return null
            val (x, y, w, h) = values
            if (x !in 0.0..<1.0 || y !in 0.0..<1.0 || w <= 0 || h <= 0 ||
                x + w > 1.000001 || y + h > 1.000001
            ) return null
            return MenuSheetRect(x, y, w, h)
        }
    }
}

internal data class MenuSheetProduct(
    val itemId: String,
    val label: String,
    val rect: MenuSheetRect,
    val coverRect: MenuSheetRect? = null,
    val menuRow: Boolean = false,
    val coverServing: String? = null,
) {
    val locationCaption: String get() = if (menuRow) "已标出${label}的价目行" else "图中已标出$label"
}

internal data class MenuPhotoSheet(
    val id: String,
    val brand: String,
    val title: String,
    val kind: MenuSheetKind,
    val credit: String,
    val scene: MenuSheetScene,
    val width: Int,
    val height: Int,
    val products: List<MenuSheetProduct> = emptyList(),
)

internal data class MenuSheetMatch(val sheet: MenuPhotoSheet, val product: MenuSheetProduct)

internal class MenuSheetCatalog(sheets: List<MenuPhotoSheet>) {
    private val pages = sheets.distinctBy(MenuPhotoSheet::id)
    private val cropsByItem = pages.flatMap { sheet -> sheet.products.map { MenuSheetMatch(sheet, it) } }
        .groupBy { it.product.itemId }

    fun pages(scene: MenuSheetScene): List<MenuPhotoSheet> = pages.filter { it.scene == scene }

    fun coverFor(item: RecommendationItem): MenuSheetMatch? = coverIn(matchesFor(item))

    fun sourcesFor(item: RecommendationItem): List<MenuSheetMatch> {
        val matches = matchesFor(item)
        val cover = coverIn(matches)
        return matches.sortedWith(compareBy<MenuSheetMatch>(
            { it != cover }, { it.product.menuRow }, { it.sheet.kind != MenuSheetKind.PRICE_LIST },
        ))
    }

    fun match(item: RecommendationItem): MenuSheetMatch? = sourcesFor(item).firstOrNull()

    private fun matchesFor(item: RecommendationItem): List<MenuSheetMatch> {
        val category = item.foodCategory ?: return emptyList()
        if (item.scene != Scene.FOOD || item.brand == null || item.deal != null) return emptyList()
        val scene = MenuSheetScene.forCategory(category)
        return cropsByItem[item.id].orEmpty().filter {
            it.product.label == item.title && it.sheet.brand == item.brand && it.sheet.scene == scene
        }
    }

    private fun coverIn(matches: List<MenuSheetMatch>): MenuSheetMatch? =
        matches.singleOrNull { !it.product.menuRow && it.product.coverRect != null }
}

@Composable
internal fun rememberMenuSheetCatalog(): MenuSheetCatalog? {
    val context = LocalContext.current.applicationContext
    val catalog by produceState(MenuSheetAssets.cachedCatalog, context) {
        value = MenuSheetAssets.catalog(context)
    }
    return catalog
}

@Composable
internal fun rememberMenuSheetImage(sheet: MenuPhotoSheet?): ImageBitmap? {
    if (sheet == null) return null
    return key(sheet.id) {
        val context = LocalContext.current.applicationContext
        val bitmap by produceState(MenuSheetAssets.cached(sheet.id), context, sheet.id) {
            value = MenuSheetAssets.image(context, sheet)
        }
        bitmap
    }
}

private object MenuSheetAssets {
    @Volatile var cachedCatalog: MenuSheetCatalog? = null
        private set
    private val catalogLock = Mutex()
    private val imageLocks = Array(6) { Mutex() }
    private val decodeSlots = Semaphore(2)
    private val bytes = minOf(Runtime.getRuntime().maxMemory() / 8, 36L * 1024 * 1024).toInt()
    private val images = object : LruCache<String, ImageBitmap>(bytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.asAndroidBitmap().allocationByteCount
    }

    suspend fun catalog(context: Context): MenuSheetCatalog = cachedCatalog ?: catalogLock.withLock {
        cachedCatalog ?: withContext(Dispatchers.IO) {
            val pages = try {
                val document = context.assets.open("menu-sheets.json").bufferedReader(Charsets.UTF_8).use {
                    JSONArray(it.readText())
                }
                (0 until document.length()).mapNotNull { document.optJSONObject(it)?.menuSheet() }
            } catch (_: IOException) {
                emptyList()
            } catch (_: JSONException) {
                emptyList()
            }
            MenuSheetCatalog(pages)
        }.also { cachedCatalog = it }
    }

    fun cached(id: String): ImageBitmap? = images.get(id)

    suspend fun image(context: Context, sheet: MenuPhotoSheet): ImageBitmap? {
        cached(sheet.id)?.let { return it }
        val lock = imageLocks[(sheet.id.hashCode() and Int.MAX_VALUE) % imageLocks.size]
        return lock.withLock {
            cached(sheet.id) ?: decodeSlots.withPermit {
                withContext(Dispatchers.IO) { decode(context, sheet) }?.also { images.put(sheet.id, it) }
            }
        }
    }

    private fun decode(context: Context, sheet: MenuPhotoSheet): ImageBitmap? = try {
        val path = "menu-sheets/${sheet.id}.jpg"
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth != sheet.width || bounds.outHeight != sheet.height) {
            null
        } else {
            val pixelBudget = minOf(6_000_000, bytes / 4)
            var sample = 1
            while (
                maxOf(sheet.width, sheet.height) > 4096 * sample ||
                sheet.width.toLong() * sheet.height > pixelBudget.toLong() * sample * sample
            ) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.assets.open(path).use { BitmapFactory.decodeStream(it, null, options)?.asImageBitmap() }
        }
    } catch (_: IOException) {
        null
    }
}

private val sheetId = Regex("^[a-zA-Z0-9_-]{1,80}$")

private fun JSONObject.menuSheet(): MenuPhotoSheet? {
    val id = optString("id")
    val brand = optString("brand")
    val title = optString("title")
    val kind = MenuSheetKind.entries.firstOrNull { it.label == optString("kind") } ?: return null
    val credit = optString("credit")
    val scene = MenuSheetScene.entries.firstOrNull { it.token == optString("scene") } ?: return null
    val width = optInt("width")
    val height = optInt("height")
    if (!sheetId.matches(id) || brand.isBlank() || title.isBlank() || credit.isBlank() ||
        width !in 1..12_000 || height !in 1..12_000
    ) return null
    val products = optJSONArray("products") ?: JSONArray()
    return MenuPhotoSheet(id, brand, title, kind, credit, scene, width, height,
        (0 until products.length()).mapNotNull { products.optJSONObject(it)?.menuProduct(kind) }.distinctBy { it.itemId },
    )
}

private fun JSONObject.menuProduct(kind: MenuSheetKind): MenuSheetProduct? {
    val menuRow = when {
        !has("target") -> false
        optString("target") == "menuRow" && kind == MenuSheetKind.PRICE_LIST && !optBoolean("cover") && !has("coverRect") -> true
        else -> return null
    }
    val id = optString("itemId")
    val label = optString("label")
    val rect = optJSONArray("rect") ?: return null
    val bounds = MenuSheetRect.of((0 until rect.length()).map { rect.optDouble(it) }) ?: return null
    val coverRect = if (optBoolean("cover")) {
        if (has("coverRect")) optJSONArray("coverRect")?.let { crop ->
            MenuSheetRect.of((0 until crop.length()).map { crop.optDouble(it) })
        } else bounds
    } else null
    val coverServing = if (has("coverServing")) {
        if (coverRect == null) return null
        (opt("coverServing") as? String)?.takeIf { it.isNotBlank() } ?: return null
    } else null
    return if (id.isBlank() || label.isBlank()) null else MenuSheetProduct(id, label, bounds, coverRect, menuRow, coverServing)
}
