package com.trysomethingdifferent.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val paper = Color(0xFFFAF7EF)
private val whitePaper = Color(0xFFFFFDF7)
private val ink = Color(0xFF271D2C)
private val plum = Color(0xFF402548)
private val muted = Color(0xFF6D626D)
private val butter = Color(0xFFF8EABB)
private val salmon = Color(0xFFF6C8B3)
private val lilac = Color(0xFFEDE2F4)
private val corner = RoundedCornerShape(22.dp)
private enum class Screen { Home, Browse, Atlas, History, Search, Outings }

/** Renders the offline catalog. The host supplies bundle images and persists explicit choices. */
@Composable
fun MenuApp(
    catalog: FoodCatalog,
    outings: OutingCatalog?,
    initialHistory: List<String>,
    saveHistory: (List<String>) -> Unit,
    photo: @Composable (assetPath: String, modifier: Modifier) -> Unit,
) {
    var screen by remember { mutableStateOf(Screen.Home) }
    val searchState = rememberSaveableStateHolder()
    var returnScreen by remember { mutableStateOf(Screen.Home) }
    var drinks by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf<FoodCategory?>(null) }
    var illustratedOnly by remember { mutableStateOf(false) }
    var history by remember(catalog) { mutableStateOf(initialHistory) }
    var pictures by remember { mutableStateOf<List<Picture>>(emptyList()) }
    var pictureIndex by remember { mutableIntStateOf(0) }
    val openPicture = { images: List<Picture>, index: Int ->
        pictures = images
        pictureIndex = index
    }
    val openFeed = { wantDrinks: Boolean ->
        drinks = wantDrinks
        category = null
        illustratedOnly = false
        screen = Screen.Browse
    }
    val choices = remember(catalog, drinks) {
        catalog.items.filter { !it.archived && (it.category != FoodCategory.MEAL) == drinks }.shuffled()
    }
    val deck = remember(choices, category, illustratedOnly) {
        choices.filter { item ->
            (category == null || item.category == category) &&
                (!illustratedOnly || item.photo != null || item.sheets.isNotEmpty())
        }
    }
    val pager = key(catalog, drinks, category, illustratedOnly) { rememberPagerState { deck.size } }
    fun openSecondary(next: Screen) {
        returnScreen = screen
        screen = next
    }
    val atlas = remember(catalog) { catalog.sheets.map { it.picture() } }
    MaterialTheme(colorScheme = lightColorScheme(primary = plum, onPrimary = Color.White,
        background = paper, surface = whitePaper, onSurface = ink, secondaryContainer = lilac)) {
        Column(
            Modifier.fillMaxSize().background(paper).safeDrawingPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (pictures.isNotEmpty()) {
                Header("查看图片", onBack = { pictures = emptyList() }, backTag = "pictureBack")
                val index = pictureIndex.coerceIn(pictures.indices)
                key(pictures[index].asset) { PictureView(pictures[index], photo, Modifier.weight(1f)) }
                if (pictures.size > 1) {
                    Paging(index, pictures.size, "picture") { pictureIndex = it }
                }
            } else when (screen) {
                Screen.Home -> {
                    Header("换一点")
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.fillMaxWidth().clip(corner).background(plum).padding(24.dp)) {
                            Text("今天换点\n什么？", style = MaterialTheme.typography.headlineLarge,
                                color = whitePaper, fontWeight = FontWeight.Black)
                        }
                        HomeEntry("今天吃什么", "连锁正餐", butter, "homeMeals") { openFeed(false) }
                        HomeEntry("今天喝什么", "果茶、奶茶、纯茶、咖啡", salmon, "homeDrinks") { openFeed(true) }
                        HomeEntry("菜单图鉴", "${atlas.size} 张随包菜单", lilac, "homeAtlas") { openSecondary(Screen.Atlas) }
                        HomeEntry("体验历史", "回看点过「就这个」的选择", whitePaper, "homeHistory") { openSecondary(Screen.History) }
                        HomeEntry("查菜单", "搜索品牌和商品", butter, "homeSearch") { screen = Screen.Search }
                        HomeEntry("周末去哪", "按城市浏览景点和实拍", lilac, "homeOutings") { screen = Screen.Outings }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Screen.Browse -> {
                    Header(if (drinks) "今天喝什么" else "今天吃什么", { screen = Screen.Home })
                    if (drinks) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = category == null, onClick = { category = null }, label = { Text("全部") })
                        FoodCategory.entries.filter { it != FoodCategory.MEAL }.forEach { type ->
                            FilterChip(selected = category == type, onClick = { category = type }, label = { Text(type.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = illustratedOnly, onClick = { illustratedOnly = !illustratedOnly }, modifier = Modifier.testTag("foodFilterImages"),
                            label = { Text("有配图") })
                        TextButton(onClick = { openSecondary(Screen.Atlas) }) { Text("菜单图鉴") }
                    }
                    if (deck.isEmpty()) {
                        Text(if (illustratedOnly) "这个分类还没有配图，可关闭「有配图」查看其他推荐。" else "这个分类暂无随包推荐。")
                    } else key(pager) {
                        BrowseCards(deck, pager, Modifier.weight(1f), photo, onOpen = { openPicture(it, 0) }, onPick = { item ->
                            val updated = recordChoice(history, item.id)
                            saveHistory(updated)
                            history = updated
                            openSecondary(Screen.History)
                        })
                    }
                }
                Screen.Atlas -> {
                    Header("菜单图鉴", { screen = returnScreen })
                    if (atlas.isEmpty()) Text("暂无随包菜单图鉴。")
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(atlas.size, key = { atlas[it].asset }) { index ->
                            val picture = atlas[index]
                            HomeEntry(picture.title, picture.caption, whitePaper, "atlasRow-$index") { openPicture(atlas, index) }
                        }
                    }
                }
                Screen.Search -> {
                    Header("查菜单", { screen = Screen.Home })
                    searchState.SaveableStateProvider("search") {
                        FoodSearchScreen(catalog) { item -> openPicture(item.pictures(), 0) }
                    }
                }
                Screen.Outings -> {
                    if (outings != null) {
                        OutingScreen(outings, photo) { screen = Screen.Home }
                    } else {
                        Header("周末去哪", { screen = Screen.Home })
                        Text("暂时无法读取随包景点。")
                    }
                }
                Screen.History -> {
                    Header("体验历史", { screen = returnScreen })
                    val entries = remember(catalog, history) { history.mapNotNull(catalog::find) }
                    if (entries.isEmpty()) Text("还没有选择。在推荐卡上点「就这个」后，会在这里留下记录。")
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(entries) { index, item ->
                            Column(Modifier.testTag("historyRow-$index").fillMaxWidth().clip(corner).background(whitePaper).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(item.brand, color = muted)
                                Text(item.title, Modifier.testTag("historyTitle-$index"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(item.priceLabel)
                                val images = remember(item) { item.pictures() }
                                if (images.isNotEmpty()) TextButton(onClick = { openPicture(images, 0) }) { Text("查看配图") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(title: String, onBack: (() -> Unit)? = null, backTag: String = "screenBack") {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.testTag(backTag)) { Text("返回") }
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
            color = ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HomeEntry(title: String, subtitle: String, tint: Color, tag: String, onClick: () -> Unit) {
    Row(Modifier.testTag(tag).fillMaxWidth().clip(corner).background(tint).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = plum, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        Text("›", color = plum, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun BrowseCards(deck: List<FoodItem>, pager: PagerState, modifier: Modifier, photo: @Composable (String, Modifier) -> Unit,
    onOpen: (List<Picture>) -> Unit, onPick: (FoodItem) -> Unit) {
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 10.dp, key = { deck[it].id }) { index ->
            val item = deck[index]
            val tint = if (item.category == FoodCategory.MEAL) butter else salmon
            Column(Modifier.fillMaxSize().clip(corner).background(tint).verticalScroll(rememberScrollState())
                .padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${item.brand} · ${item.category.label}", color = plum)
                val active = index == pager.currentPage
                Text(item.title, (if (active) Modifier.testTag("foodTitle") else Modifier).semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
                    color = ink, fontWeight = FontWeight.Bold)
                val images = remember(item) { item.pictures() }
                item.photo?.let { shot ->
                    photo(shot.asset, Modifier.fillMaxWidth().height(150.dp).clip(corner).background(whitePaper)
                        .clickable(role = Role.Button, onClickLabel = "查看实拍与来源") { onOpen(images) }
                        .semantics { contentDescription = "${item.title} · ${shot.displayServing}" })
                    Text("实拍 · ${shot.displayServing}", style = MaterialTheme.typography.bodySmall, color = plum)
                }
                Text(item.priceLabel, color = plum, fontWeight = FontWeight.SemiBold)
                if (item.change.isNotBlank()) Text(item.change, color = ink)
                if (item.firstStep.isNotBlank()) Text(item.firstStep, color = muted)
                if (images.isNotEmpty()) OutlinedButton(onClick = { onOpen(images) }, modifier = if (active) Modifier.testTag("foodOpenImages") else Modifier) {
                    Text(if (item.photo == null) "查看对应图鉴" else "查看实拍与来源")
                }
            }
        }
        val index = pager.currentPage.coerceIn(deck.indices)
        Paging(index, deck.size, "feed") { target -> scope.launch { pager.animateScrollToPage(target) } }
        Button(onClick = { onPick(deck[index]) }, enabled = !pager.isScrollInProgress,
            modifier = Modifier.testTag("foodPick").fillMaxWidth().padding(bottom = 6.dp)) { Text("就这个") }
    }
}

@Composable
private fun Paging(index: Int, size: Int, tagPrefix: String, onPage: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onPage(index - 1) }, enabled = index > 0, modifier = Modifier.testTag("${tagPrefix}Previous")) { Text("上一张") }
        Text("${index + 1} / $size", color = muted)
        TextButton(onClick = { onPage(index + 1) }, enabled = index + 1 < size, modifier = Modifier.testTag("${tagPrefix}Next")) { Text("下一张") }
    }
}

private data class Picture(
    val asset: String, val title: String, val caption: String, val credit: String,
    val width: Int = 0, val height: Int = 0, val rect: SheetRect? = null,
    val sourceUrl: String = "", val licenseUrl: String = "",
)

private fun FoodSheet.picture(match: FoodSheetMatch? = null) = Picture(asset, "$brand · $title",
    listOfNotNull(kind, match?.caption).filter(String::isNotBlank).joinToString(" · "),
    credit, width, height, match?.rect)

private fun FoodItem.pictures(): List<Picture> = buildList {
    photo?.let { shot ->
        add(Picture(shot.asset, "$brand · $title", "实拍 · ${shot.serving}",
            listOf(shot.photoTitle, shot.author, shot.license, shot.changes).filter(String::isNotBlank).joinToString(" · "),
            sourceUrl = shot.sourceUrl, licenseUrl = shot.licenseUrl))
    }
    sheets.forEach { add(it.sheet.picture(it)) }
}

@Composable
private fun PictureView(picture: Picture, photo: @Composable (String, Modifier) -> Unit, modifier: Modifier) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    fun setZoom(next: Float, pan: Offset) {
        scale = next.coerceIn(1f, 6f)
        val limitX = viewport.width * (scale - 1f) / 2f
        val limitY = viewport.height * (scale - 1f) / 2f
        offset = Offset(pan.x.coerceIn(-limitX, limitX), pan.y.coerceIn(-limitY, limitY))
    }
    val gestures = rememberTransformableState { zoom, pan, _ ->
        val next = (scale * zoom).coerceIn(1f, 6f)
        setZoom(next, offset * (next / scale) + pan)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(picture.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(picture.caption, color = muted, style = MaterialTheme.typography.bodySmall)
        Box(Modifier.testTag("pictureArea").fillMaxWidth().weight(1f).clipToBounds().background(whitePaper)
            .border(1.dp, lilac).onSizeChanged { viewport = it }.transformable(gestures),
            contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }) {
                photo(picture.asset, Modifier.fillMaxSize().semantics { contentDescription = picture.title })
                picture.rect?.let { rect ->
                    Canvas(Modifier.matchParentSize()) {
                        val fit = minOf(size.width / picture.width, size.height / picture.height)
                        val w = fit * picture.width
                        val h = fit * picture.height
                        val origin = Offset((size.width - w) / 2 + w * rect.x.toFloat(),
                            (size.height - h) / 2 + h * rect.y.toFloat())
                        val bounds = Size(w * rect.w.toFloat(), h * rect.h.toFloat())
                        drawRect(Color.White, origin, bounds, style = Stroke(4.dp.toPx() / scale))
                        drawRect(plum, origin, bounds, style = Stroke(2.dp.toPx() / scale))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            TextButton(onClick = { setZoom((scale * 1.6f).coerceAtMost(6f), offset) }, enabled = scale < 6f, modifier = Modifier.testTag("pictureZoom")) { Text("放大") }
            TextButton(onClick = { setZoom(1f, Offset.Zero) }, enabled = scale > 1f, modifier = Modifier.testTag("pictureReset")) { Text("还原") }
            val rect = picture.rect
            if (rect != null) TextButton(enabled = viewport.width > 0 && viewport.height > 0, onClick = {
                val fit = minOf(viewport.width.toFloat() / picture.width, viewport.height.toFloat() / picture.height)
                val width = picture.width * fit
                val height = picture.height * fit
                val zoom = minOf(viewport.width / (width * rect.w.toFloat()),
                    viewport.height / (height * rect.h.toFloat())).times(0.85f).coerceIn(1f, 6f)
                val center = Offset((0.5f - (rect.x + rect.w / 2).toFloat()) * width,
                    (0.5f - (rect.y + rect.h / 2).toFloat()) * height)
                setZoom(zoom, center * zoom)
            }) { Text("定位此款") }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 110.dp).verticalScroll(rememberScrollState())) {
            Text(picture.credit, color = muted, style = MaterialTheme.typography.bodySmall)
            if (picture.sourceUrl.isNotEmpty() || picture.licenseUrl.isNotEmpty()) {
                val links = LocalUriHandler.current
                Row {
                    if (picture.sourceUrl.isNotEmpty()) TextButton(onClick = { links.openUri(picture.sourceUrl) }) { Text("原图来源") }
                    if (picture.licenseUrl.isNotEmpty()) TextButton(onClick = { links.openUri(picture.licenseUrl) }) { Text("使用许可") }
                }
            }
        }
    }
}
