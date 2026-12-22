package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trysomethingdifferent.app.data.RecommendationItem
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun MenuPhotoSheetsButton(
    scene: MenuSheetScene,
    initialBrand: String?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val catalog = rememberMenuSheetCatalog()
    if (catalog?.pages(scene)?.any { initialBrand == null || it.brand == initialBrand } != true) return
    var open by rememberSaveable(scene, initialBrand) { mutableStateOf(false) }
    TextButton(modifier = modifier, onClick = { open = true }) { Text(if (compact) "图鉴" else "菜单图鉴") }
    if (open) MenuPhotoGallery(scene, initialBrand, onDismiss = { open = false })
}

@Composable
internal fun MenuSheetProductButton(item: RecommendationItem) {
    val catalog = rememberMenuSheetCatalog()
    val sources = remember(catalog, item) { catalog?.sourcesFor(item).orEmpty() }
    val first = sources.firstOrNull() ?: return
    var openSheetId by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    var expanded by remember(item.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { openSheetId = first.sheet.id }) { Text("查看图鉴整页") }
        if (sources.size > 1) {
            Box {
                TextButton(onClick = { expanded = true }) { Text("其他来源") }
                DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                    sources.drop(1).forEach { source ->
                        DropdownMenuItem(text = { Text(source.sheet.title) }, onClick = {
                            expanded = false
                            openSheetId = source.sheet.id
                        })
                    }
                }
            }
        }
    }
    sources.firstOrNull { it.sheet.id == openSheetId }?.let { match ->
        MenuPhotoGallery(
            match.sheet.scene, match.sheet.brand, match.sheet.id,
            selectedProduct = match.product.takeIf { it.label == item.title && item.deal == null },
        ) { openSheetId = null }
    }
}

@Composable
internal fun MenuPhotoGallery(
    scene: MenuSheetScene,
    initialBrand: String?,
    initialSheetId: String? = null,
    selectedProduct: MenuSheetProduct? = null,
    onDismiss: () -> Unit,
) {
    val catalog = rememberMenuSheetCatalog()
    val available = remember(catalog, scene) { catalog?.pages(scene).orEmpty() }
    val brands = remember(available) { available.map { it.brand }.distinct() }
    var requestedBrand by rememberSaveable(scene, initialSheetId) { mutableStateOf(initialBrand) }
    val brand = requestedBrand?.takeIf { it in brands }
    val pages = remember(available, brand) { available.filter { brand == null || it.brand == brand } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
            Surface(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().fillMaxHeight(),
                shape = Corner,
                color = WhitePaper,
            ) {
                BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    val wide = maxWidth > maxHeight && maxWidth >= 360.dp
                    if (pages.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MenuSheetGalleryHeader(scene, compact = false, onDismiss = onDismiss)
                            MutedText(if (catalog == null) "正在读取菜单图鉴…" else "这个分类暂未收录菜单图片。")
                        }
                    } else {
                        key(brand) {
                            MenuSheetPager(
                                pages, initialSheetId, selectedProduct, wide,
                                header = { MenuSheetGalleryHeader(scene, compact = wide, onDismiss = onDismiss) },
                                brandPicker = { MenuSheetBrandPicker(brands, brand) { requestedBrand = it } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuSheetGalleryHeader(scene: MenuSheetScene, compact: Boolean, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "${scene.label}菜单图鉴",
                modifier = Modifier.semantics { heading() },
                color = Ink,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                maxLines = if (compact) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) MutedText("图片中的口味、热量和价格供参考。")
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.semantics { contentDescription = "关闭图鉴" },
        ) { Mark(Glyph.Close, color = Forest) }
    }
}

@Composable
private fun MenuSheetBrandPicker(brands: List<String>, brand: String?, select: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(
            modifier = Modifier.semantics { stateDescription = if (expanded) "已展开" else "已收起" },
            onClick = { expanded = true },
        ) { Text("品牌 · ${brand ?: "全部品牌"}") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("全部品牌") }, onClick = { select(null); expanded = false })
            brands.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { select(option); expanded = false })
            }
        }
    }
}

@Composable
private fun MenuSheetPager(
    pages: List<MenuPhotoSheet>,
    initialSheetId: String?,
    selectedProduct: MenuSheetProduct?,
    wide: Boolean,
    header: @Composable () -> Unit,
    brandPicker: @Composable () -> Unit,
) {
    val initial = pages.indexOfFirst { it.id == initialSheetId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = initial, pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val current = pager.currentPage.coerceIn(pages.indices)
    val page = pages[current]
    var zoomedSheet by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(page.id) {
        if (zoomedSheet != page.id) zoomedSheet = null
    }
    fun move(delta: Int): Boolean {
        val target = pager.currentPage + delta
        if (target !in pages.indices || pager.isScrollInProgress) return false
        scope.launch { pager.animateScrollToPage(target) }
        return true
    }
    val viewer: @Composable (Modifier) -> Unit = { modifier ->
        HorizontalPager(
            state = pager,
            key = { pages[it].id },
            userScrollEnabled = zoomedSheet != page.id,
            modifier = modifier.focusable().onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                    Key.DirectionLeft -> move(-1)
                    Key.DirectionRight -> move(1)
                    else -> false
                }
            }.semantics {
                contentDescription = "菜单整页"
                customActions = buildList {
                    if (current > 0) add(CustomAccessibilityAction("上一张") { move(-1) })
                    if (current < pages.lastIndex) add(CustomAccessibilityAction("下一张") { move(1) })
                }
            },
        ) { index ->
            val sheet = pages[index]
            MenuSheetZoomPage(sheet, selectedProduct.takeIf { sheet.id == initialSheetId },
                active = index == current, compact = wide) { zoomed ->
                if (zoomed) zoomedSheet = sheet.id
                else if (zoomedSheet == sheet.id) zoomedSheet = null
            }
        }
    }
    val locationCaption = selectedProduct?.locationCaption?.takeIf { page.id == initialSheetId }
    val paging: @Composable () -> Unit = {
        MenuSheetPaging(current, pages.size, compact = wide, onMove = { move(it) })
    }
    if (wide) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                Modifier.weight(0.36f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                header()
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    brandPicker()
                    MenuSheetDetails(page, locationCaption, compact = true)
                    MutedText("图片中的口味、热量和价格供参考。")
                }
                paging()
            }
            viewer(Modifier.weight(0.64f).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            header()
            brandPicker()
            viewer(Modifier.fillMaxWidth().weight(1f))
            MenuSheetDetails(page, locationCaption, compact = false)
            paging()
        }
    }
}

@Composable
private fun MenuSheetDetails(page: MenuPhotoSheet, locationCaption: String?, compact: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            page.title, Modifier.semantics { heading() }, color = Ink,
            style = MaterialTheme.typography.titleMedium,
            maxLines = if (compact) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
        MutedText("${page.brand} · ${locationCaption ?: page.kind.label}")
        MutedText(page.credit)
    }
}

@Composable
private fun MenuSheetPaging(current: Int, count: Int, compact: Boolean, onMove: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (compact) {
            IconButton(
                onClick = { onMove(-1) }, enabled = current > 0,
                modifier = Modifier.semantics { contentDescription = "上一张" },
            ) { Mark(Glyph.Back, color = if (current > 0) Forest else Muted) }
        } else {
            TextButton(onClick = { onMove(-1) }, enabled = current > 0) { Text("上一张") }
        }
        if (compact) {
            Text(
                "${current + 1} / $count",
                Modifier.weight(1f),
                color = Muted,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        } else {
            MutedText("${current + 1} / $count")
        }
        if (compact) {
            IconButton(
                onClick = { onMove(1) }, enabled = current < count - 1,
                modifier = Modifier.semantics { contentDescription = "下一张" },
            ) { Mark(Glyph.Arrow, color = if (current < count - 1) Forest else Muted) }
        } else {
            TextButton(onClick = { onMove(1) }, enabled = current < count - 1) { Text("下一张") }
        }
    }
}

private fun fitted(width: Int, height: Int, viewport: IntSize): IntSize {
    val ratio = minOf(viewport.width.toFloat() / width, viewport.height.toFloat() / height)
    return IntSize((width * ratio).roundToInt().coerceAtLeast(1), (height * ratio).roundToInt().coerceAtLeast(1))
}

internal fun menuSheetPan(offset: Offset, zoom: Float, fit: IntSize, viewport: IntSize): Offset {
    val horizontal = ((fit.width * zoom - viewport.width) / 2).coerceAtLeast(0f)
    val vertical = ((fit.height * zoom - viewport.height) / 2).coerceAtLeast(0f)
    return Offset(
        if (horizontal == 0f) 0f else offset.x.coerceIn(-horizontal, horizontal),
        if (vertical == 0f) 0f else offset.y.coerceIn(-vertical, vertical),
    )
}

internal fun menuSheetFocus(rect: MenuSheetRect, fit: IntSize, viewport: IntSize, menuRow: Boolean = false): Pair<Float, Offset> {
    if (viewport.width <= 0 || viewport.height <= 0) return 1f to Offset.Zero
    val zoom = minOf(viewport.width / (fit.width * rect.w), viewport.height / (fit.height * rect.h))
        .times(if (menuRow) 0.88 else 0.65).toFloat().coerceIn(1f, 5f)
    val center = Offset(((0.5 - rect.x - rect.w / 2) * fit.width * zoom).toFloat(),
        ((0.5 - rect.y - rect.h / 2) * fit.height * zoom).toFloat())
    return zoom to menuSheetPan(center, zoom, fit, viewport)
}

@Composable
private fun MenuSheetZoomPage(
    sheet: MenuPhotoSheet,
    product: MenuSheetProduct?,
    active: Boolean,
    compact: Boolean,
    onZoomChanged: (Boolean) -> Unit,
) {
    val bitmap = rememberMenuSheetImage(sheet)
    var zoom by remember(sheet.id) { mutableFloatStateOf(1f) }
    var offset by remember(sheet.id) { mutableStateOf(Offset.Zero) }
    var viewport by remember(sheet.id) { mutableStateOf(IntSize.Zero) }
    val fit = remember(viewport, sheet.id) { fitted(sheet.width, sheet.height, viewport) }
    LaunchedEffect(active) {
        if (!active) {
            zoom = 1f
            offset = Offset.Zero
        }
    }
    fun transform(scale: Float, pan: Offset) {
        zoom = scale.coerceIn(1f, 5f)
        offset = menuSheetPan(offset + pan, zoom, fit, viewport)
        onZoomChanged(zoom > 1f)
    }
    val gesture = rememberTransformableState { scale, pan, _ -> transform(zoom * scale, pan) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val image = bitmap
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(Corner).background(Mist),
            contentAlignment = Alignment.Center,
        ) {
            if (image == null) {
                MutedText("菜单图片")
            } else {
                Canvas(
                    Modifier.fillMaxSize().clipToBounds().onSizeChanged { viewport = it }
                        .transformable(gesture, canPan = { zoom > 1f })
                        .semantics {
                            contentDescription = product?.let { "${sheet.title} · ${it.locationCaption}" } ?: sheet.title
                            stateDescription = "${(zoom * 100).roundToInt()}% 缩放"
                            customActions = if (zoom > 1f) listOf(
                                CustomAccessibilityAction("查看左侧") { transform(zoom, Offset(viewport.width * .3f, 0f)); true },
                                CustomAccessibilityAction("查看右侧") { transform(zoom, Offset(-viewport.width * .3f, 0f)); true },
                                CustomAccessibilityAction("查看上方") { transform(zoom, Offset(0f, viewport.height * .3f)); true },
                                CustomAccessibilityAction("查看下方") { transform(zoom, Offset(0f, -viewport.height * .3f)); true },
                            ) else emptyList()
                        },
                ) {
                    val target = fitted(image.width, image.height, IntSize(size.width.roundToInt(), size.height.roundToInt()))
                    val width = (target.width * zoom).roundToInt().coerceAtLeast(1)
                    val height = (target.height * zoom).roundToInt().coerceAtLeast(1)
                    val pan = menuSheetPan(offset, zoom, target, viewport)
                    val origin = IntOffset(((size.width - width) / 2 + pan.x).roundToInt(),
                        ((size.height - height) / 2 + pan.y).roundToInt())
                    drawImage(
                        image,
                        dstOffset = origin,
                        dstSize = IntSize(width, height),
                        filterQuality = FilterQuality.Medium,
                    )
                    product?.rect?.let { rect ->
                        val bounds = rect.pixels(width, height)
                        val topLeft = Offset((origin.x + bounds.left).toFloat(), (origin.y + bounds.top).toFloat())
                        val outline = Size(bounds.width.toFloat(), bounds.height.toFloat())
                        drawRect(Color.White, topLeft, outline, style = Stroke(4.dp.toPx()))
                        drawRect(Pine, topLeft, outline, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MenuSheetZoomButton("缩小", "−", compact, enabled = image != null && zoom > 1f) {
                transform(zoom / 1.5f, Offset.Zero)
            }
            if (product != null && zoom == 1f) {
                MenuSheetZoomButton(if (product.menuRow) "定位价目行" else "定位此款", "◎", compact, enabled = image != null && viewport.width > 0) {
                    val (scale, pan) = menuSheetFocus(product.rect, fit, viewport, product.menuRow)
                    offset = Offset.Zero
                    transform(scale, pan)
                }
            } else {
                MenuSheetZoomButton("还原", "↺", compact, enabled = image != null && zoom > 1f) {
                    offset = Offset.Zero
                    transform(1f, Offset.Zero)
                }
            }
            MenuSheetZoomButton("放大", "+", compact, enabled = image != null && zoom < 5f) {
                transform(zoom * 1.5f, Offset.Zero)
            }
        }
    }
}

@Composable
private fun MenuSheetZoomButton(label: String, symbol: String, compact: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (compact) {
        IconButton(
            onClick = onClick, enabled = enabled,
            modifier = Modifier.semantics { contentDescription = label },
        ) {
            Text(symbol, color = if (enabled) Forest else Muted, style = MaterialTheme.typography.titleLarge)
        }
    } else {
        TextButton(onClick = onClick, enabled = enabled) { Text(label) }
    }
}
