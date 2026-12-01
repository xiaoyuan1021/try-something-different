package com.trysomethingdifferent.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal enum class FoodPicture(val asset: String, val exactProduct: Boolean = false) {
    BEEF_NOODLES("beef_noodles"),
    KNIFE_NOODLE_SOUP("knife_soup"),
    FRIED_NOODLES("fried_noodles"),
    FRIED_VERMICELLI("fried_vermicelli"),
    SHAXIAN_NOODLES("shaxian_noodles"),
    FRIED_RICE("fried_rice"),
    CHICKEN_LEG_RICE("chicken_rice"),
    CHICKEN_SOUP("chicken_soup"),
    BURGER("burger"),
    PIZZA("pizza"),
    PASTA("pasta"),
    HOT_POT("hot_pot"),
    FRIED_CHICKEN("fried_chicken"),
    FRIED_WINGS("wing"),
    NUGGETS("nuggets"),
    DUMPLINGS("dumplings"),
    WONTON("wonton"),
    LIANGPI("liangpi"),
    ROUJIAMO("roujiamo"),
    CONGEE("congee"),
    PEARL_MILK_TEA("milk_tea"),
    MILK_TEA("plain_milk_tea"),
    MATCHA_MILK("matcha_milk"),
    MATCHA_BOBA("matcha_boba"),
    FRUIT_TEA("fruit_tea"),
    MANGO_POMELO_SAGO("mango_sago"),
    PASSION_FRUIT_TEA("passion_fruit_tea"),
    LEMON_TEA("lemon_tea"),
    TEA("tea"),
    MIXUE_LEMONADE("mixue_lemonade", exactProduct = true),
    MIXUE_PEARL_MILK_TEA("mixue_pearl_milk_tea", exactProduct = true),
}

internal fun foodPictureFor(item: RecommendationItem): FoodPicture? {
    if (item.scene != Scene.FOOD) return null
    return when (item.id) {
        "chain_mixue_lemonade" -> FoodPicture.MIXUE_LEMONADE
        "chain_mixue_boba_milk_tea" -> FoodPicture.MIXUE_PEARL_MILK_TEA
        else -> categoryPictureFor(item)
    }
}

private fun categoryPictureFor(item: RecommendationItem): FoodPicture? {
    val title = item.title
    return when (item.foodCategory) {
        FoodCategory.MILK_TEA -> {
            val pearls = title.hasAny("珍珠", "波霸", "啵啵", "黑糖粉圆")
            when {
                "抹茶" in title -> if (pearls) FoodPicture.MATCHA_BOBA else FoodPicture.MATCHA_MILK
                pearls -> FoodPicture.PEARL_MILK_TEA
                else -> FoodPicture.MILK_TEA
            }
        }
        FoodCategory.FRUIT_TEA -> when {
            title.hasAny("杨枝甘露", "楊枝甘露") -> if ("固体" in title) null else FoodPicture.MANGO_POMELO_SAGO
            "柠檬" in title -> FoodPicture.LEMON_TEA
            "百香果" in title -> FoodPicture.PASSION_FRUIT_TEA
            else -> FoodPicture.FRUIT_TEA
        }
        FoodCategory.PURE_TEA -> FoodPicture.TEA
        FoodCategory.MEAL, null -> mealPicture(title, item.brand)
    }
}

private fun mealPicture(title: String, brand: String?): FoodPicture? = when {
    "蒸饺" in title -> FoodPicture.DUMPLINGS
    title.hasAny("扁肉", "馄饨") -> FoodPicture.WONTON
    title.hasAny("比萨", "披萨") -> FoodPicture.PIZZA
    title.hasAny("汉堡", "牛堡", "腿堡", "鱼堡", "鸡肉堡", "芝士堡") ||
        title.hasAny("巨无霸", "麦香鱼", "麦香鸡") -> FoodPicture.BURGER
    title.hasAny("意面", "意式肉酱面", "意大利风情肉酱面") -> FoodPicture.PASTA
    title.hasAny("炒细米粉", "炒河粉", "炒米粉") -> FoodPicture.FRIED_VERMICELLI
    "炒饭" in title -> FoodPicture.FRIED_RICE
    "刀削" in title -> if ("炒" in title) FoodPicture.FRIED_NOODLES else FoodPicture.KNIFE_NOODLE_SOUP
    brand == "兰州拉面" && "牛肉面" in title -> FoodPicture.BEEF_NOODLES
    "拌面" in title && brand == "沙县小吃" -> FoodPicture.SHAXIAN_NOODLES
    title.hasAny("炒面", "炒拉面") -> FoodPicture.FRIED_NOODLES
    "饭" in title && "鸡腿" in title -> FoodPicture.CHICKEN_LEG_RICE
    "老母鸡汤" in title -> FoodPicture.CHICKEN_SOUP
    "鸡翅" in title -> FoodPicture.FRIED_WINGS
    title.hasAny("鸡块", "鸡米花", "馋嘴鸡贝贝") -> FoodPicture.NUGGETS
    title.hasAny("原味鸡", "炸鸡", "脆皮", "四方腿", "鸡柳") -> FoodPicture.FRIED_CHICKEN
    "凉皮" in title -> FoodPicture.LIANGPI
    "肉夹馍" in title -> FoodPicture.ROUJIAMO
    "粥" in title -> FoodPicture.CONGEE
    brand == "海底捞" || "火锅" in title -> FoodPicture.HOT_POT
    else -> null
}

private fun String.hasAny(vararg terms: String): Boolean = terms.any { it in this }

@Composable
internal fun hasFoodFeedCover(item: RecommendationItem): Boolean =
    foodPictureFor(item) != null || rememberMenuSheetMatch(item) != null || rememberFeaturedFoodPhoto(item) != null

private data class FoodPhotoCredit(
    val subject: String,
    val author: String,
    val sourceUrl: String,
    val originalTitle: String? = null,
    val license: String? = null,
    val licenseUrl: String? = null,
    val featuredSource: FeaturedFoodSource? = null,
    val exactProduct: Boolean = false,
)

private data class FoodPhoto(val bitmap: ImageBitmap, val credit: FoodPhotoCredit)

@Composable
private fun rememberFeaturedFoodPhoto(item: RecommendationItem): FoodPhoto? {
    if (item.scene != Scene.FOOD) return null
    return key(item.id) {
        val context = LocalContext.current.applicationContext
        val photo by produceState(FeaturedFoodPhotos.cached(item.id), context, item.id) {
            value = FeaturedFoodPhotos.photo(context, item.id)
        }
        photo?.let { (ref, image) ->
            FoodPhoto(image, FoodPhotoCredit(ref.subject, ref.author, ref.sourceUrl, featuredSource = ref.source))
        }
    }
}

private object FoodPhotos {
    private val bitmaps = object : LruCache<FoodPicture, FoodPhoto>(12 * 1024 * 1024) {
        override fun sizeOf(key: FoodPicture, value: FoodPhoto): Int = value.bitmap.asAndroidBitmap().allocationByteCount
    }
    private val lock = Mutex()
    private var credits: JSONObject? = null

    fun cached(picture: FoodPicture): FoodPhoto? = bitmaps.get(picture)

    suspend fun load(context: Context, picture: FoodPicture): FoodPhoto? = cached(picture) ?: lock.withLock {
        cached(picture) ?: withContext(Dispatchers.IO) {
            try {
                val index = credits ?: context.assets.open("food-photo-credits.json").bufferedReader(Charsets.UTF_8).use {
                    JSONObject(it.readText()).also { document -> credits = document }
                }
                val row = index.getJSONObject(picture.asset)
                val credit = FoodPhotoCredit(
                    subject = row.getString("subject"),
                    originalTitle = row.getString("originalTitle"),
                    author = row.getString("author"),
                    sourceUrl = row.getString("sourceUrl"),
                    license = row.getString("license"),
                    licenseUrl = row.getString("licenseUrl"),
                    exactProduct = picture.exactProduct,
                )
                context.assets.open("food-photos/${picture.asset}.jpg").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()?.let { FoodPhoto(it, credit) }
                }?.also { bitmaps.put(picture, it) }
            } catch (_: JSONException) {
                null
            } catch (_: IOException) {
                null
            }
        }
    }
}

@Composable
internal fun FoodFeedCover(item: RecommendationItem, modifier: Modifier = Modifier) {
    val picture = foodPictureFor(item)
    val fallback = if (picture?.exactProduct == true) categoryPictureFor(item) else null
    key(item.id, picture) {
        val context = LocalContext.current.applicationContext
        val featured = rememberFeaturedFoodPhoto(item)
        val sheet = rememberMenuSheetMatch(item)
        val offline by produceState(
            picture?.let(FoodPhotos::cached) ?: fallback?.let(FoodPhotos::cached),
            context, picture, fallback,
        ) {
            value = picture?.let { FoodPhotos.load(context, it) } ?: fallback?.let { FoodPhotos.load(context, it) }
        }
        val photo = featured ?: offline
        val sheetImage = rememberMenuSheetImage(
            sheet?.sheet.takeIf { featured == null && offline?.credit?.exactProduct != true },
        )
        var selectedCredit by remember { mutableStateOf<FoodPhotoCredit?>(null) }
        var showSheet by remember { mutableStateOf(false) }
        val tint = if (item.foodCategory == null || item.foodCategory == FoodCategory.MEAL) Butter else Salmon
        Box(modifier.background(tint), contentAlignment = Alignment.Center) {
            val loaded = photo
            if (sheet != null && sheetImage != null) {
                Column(Modifier.fillMaxSize().background(WhitePaper)) {
                    MenuSheetProductCrop(sheet, sheetImage, Modifier.fillMaxWidth().weight(1f))
                    TextButton(onClick = { showSheet = true }, modifier = Modifier.align(Alignment.End)) {
                        Text("图鉴单品图 · 查看整页")
                    }
                }
            } else if (loaded == null) {
                Mark(if (tint == Butter) Glyph.Food else Glyph.Drink, color = Plum)
            } else {
                val photoLabel = photoBadge(item, loaded.credit)
                Image(
                    bitmap = loaded.bitmap,
                    contentDescription = "${loaded.credit.subject}，$photoLabel",
                    modifier = Modifier.fillMaxSize(),
                    alignment = if (featured == null && picture == FoodPicture.MATCHA_BOBA) {
                        BiasAlignment(0f, 0.6f)
                    } else {
                        Alignment.Center
                    },
                    contentScale = ContentScale.Crop,
                    alpha = 0.92f,
                )
                val shape = RoundedCornerShape(10.dp)
                Text(
                    "$photoLabel · 图片来源",
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        .clip(shape).background(Color.Black.copy(alpha = 0.72f))
                        .clickable(role = Role.Button, onClickLabel = "查看图片来源") { selectedCredit = loaded.credit }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            selectedCredit?.let { credit ->
                FoodPhotoCreditDialog(credit, photoBadge(item, credit)) { selectedCredit = null }
            }
            if (showSheet && sheet != null) {
                MenuPhotoGallery(sheet.sheet.scene, sheet.sheet.brand, sheet.sheet.id) { showSheet = false }
            }
        }
    }
}

private fun photoBadge(item: RecommendationItem, credit: FoodPhotoCredit): String =
    credit.featuredSource?.badge ?: when {
        credit.exactProduct -> "单品实拍"
        item.deal == null -> "同类实拍"
        else -> "主品实拍参考"
    }

@Composable
private fun FoodPhotoCreditDialog(
    credit: FoodPhotoCredit,
    photoLabel: String,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var failedLink by remember { mutableStateOf<String?>(null) }
    val open = { address: String ->
        try {
            uriHandler.openUri(address)
            failedLink = null
        } catch (_: IllegalArgumentException) {
            failedLink = address
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("图片来源") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${credit.subject} · $photoLabel")
                credit.originalTitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (credit.featuredSource == null) {
                    Text("摄影 ${credit.author}")
                    credit.license?.let { Text("$it · 缩放、压缩及显示裁切") }
                } else {
                    Text("来源 ${credit.featuredSource.label}")
                    Text("发布者 ${credit.author}")
                }
                TextButton(onClick = { open(credit.sourceUrl) }) {
                    Text(credit.featuredSource?.linkLabel ?: "查看原图")
                }
                credit.licenseUrl?.let { url -> TextButton(onClick = { open(url) }) { Text("查看许可") } }
                failedLink?.let { Text("浏览器暂不可用\n$it", style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}
