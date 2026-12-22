package com.trysomethingdifferent.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.BrowseStatus
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.outings.OutingPhoto
import com.trysomethingdifferent.app.outings.OutingPhotoCover
import com.trysomethingdifferent.app.outings.rememberOutingGuide
import kotlin.math.abs
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
internal fun RecommendationFeed(
    state: AppState,
    viewModel: AppViewModel,
    sessionId: String,
    onReject: (String) -> Unit,
    onAdjust: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = state.feedItems
    val exhausted = state.browseStatus == BrowseStatus.EXHAUSTED
    val indexById = remember(entries) { entries.mapIndexed { index, ranked -> ranked.item.id to index }.toMap() }
    val currentId = state.card?.id
    val newestEntries by rememberUpdatedState(entries)
    val newestId by rememberUpdatedState(currentId)
    val initialPage = if (exhausted) entries.size else currentId?.let(indexById::get) ?: 0
    val pager = rememberPagerState(initialPage = initialPage, pageCount = { newestEntries.size + 1 })
    val scope = rememberCoroutineScope()
    var requestedId by remember { mutableStateOf<String?>(null) }
    val page = pager.settledPage
    val settledId = entries.getOrNull(page)?.item?.id
    val idle = !pager.isScrollInProgress
    val current = idle && settledId != null && settledId == currentId && !exhausted
    fun settledItemId(): String? = newestEntries.getOrNull(pager.settledPage)?.item?.id

    fun actOnSettledPage(id: String, action: () -> Unit) {
        if (pager.isScrollInProgress || id != settledItemId()) return
        if (id != newestId) requestedId = id
        action()
    }

    BackHandler { viewModel.backFromFeed(sessionId, settledItemId()) }
    fun movePage(step: Int): Boolean {
        val target = pager.settledPage + step
        if (pager.isScrollInProgress || target !in 0 until pager.pageCount) return false
        scope.launch { pager.animateScrollToPage(target) }
        return true
    }

    LaunchedEffect(pager, sessionId) {
        snapshotFlow { pager.settledPage }.drop(1).collect { position ->
            // A later drag can settle while Room is still saving an earlier selection.
            val id = newestEntries.getOrNull(position)?.item?.id ?: return@collect
            if (id != (requestedId ?: newestId)) {
                requestedId = id
                viewModel.selectFeedItem(sessionId, id)
            }
        }
    }
    LaunchedEffect(currentId, entries, exhausted) {
        val pending = requestedId
        if (pending != null && pending == currentId) {
            // An acknowledgement never moves the viewport. Another drag may already be settling.
            requestedId = null
            return@LaunchedEffect
        }
        if (pending != null && pending in indexById) return@LaunchedEffect
        requestedId = null
        val target = if (exhausted) entries.size else currentId?.let(indexById::get) ?: return@LaunchedEffect
        // Reopening on the end marker can still swipe down into the last real recommendation.
        if (target == entries.lastIndex && pager.settledPage == entries.size) return@LaunchedEffect
        if (pager.settledPage != target) pager.scrollToPage(target)
    }
    LaunchedEffect(sessionId, settledId, current) {
        if (current) viewModel.presented(sessionId, settledId)
    }

    Column(
        modifier.fillMaxWidth().onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionUp, Key.PageUp -> movePage(-1)
                Key.DirectionDown, Key.PageDown -> movePage(1)
                else -> false
            }
        },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        VerticalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().weight(1f).focusable()
                .semantics {
                    contentDescription = "纵向推荐"
                    customActions = buildList {
                        if (page > 0) add(CustomAccessibilityAction("上一条") { movePage(-1) })
                        if (page < entries.size) add(CustomAccessibilityAction("下一条") { movePage(1) })
                    }
                },
            key = { index -> newestEntries.getOrNull(index)?.item?.id ?: "end-of-recommendations" },
            beyondViewportPageCount = 1,
            pageSpacing = 10.dp,
        ) { index ->
            val entry = newestEntries.getOrNull(index)
            if (entry == null) {
                Panel {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    ) {
                        Mark(Glyph.Check, Modifier.size(64.dp).background(Mint, Corner).padding(16.dp), Forest)
                        SectionTitle("这组建议看完了")
                        MutedText("下滑回看，或者换个条件找新灵感。")
                        Secondary("调整筛选", onAdjust, glyph = Glyph.Filter)
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f)
                    scaleX = 1f - distance * 0.024f
                    scaleY = scaleX
                }) {
                    FeedPage(
                        item = entry.item,
                        position = "${index + 1} / ${entries.size}",
                        canOpen = idle && index == page,
                        onOpen = { actOnSettledPage(entry.item.id) { viewModel.openFeedItem(sessionId, entry.item.id) } },
                        onReject = {
                            actOnSettledPage(entry.item.id) {
                                viewModel.selectFeedItem(sessionId, entry.item.id)
                                onReject(entry.item.id)
                            }
                        },
                    )
                }
            }
        }
        if (page < entries.size) {
            val accepted = state.attempt?.item?.id == settledId && settledId != null
            FeedActions(
                first = page == 0,
                single = entries.size == 1,
                last = page == entries.lastIndex,
                accepted = accepted,
                enabled = idle && settledId != null,
                previous = { movePage(-1) },
                next = {
                    when {
                        !idle -> Unit
                        entries.size == 1 -> onAdjust()
                        page == entries.lastIndex -> movePage(-page)
                        else -> movePage(1)
                    }
                },
                confirm = {
                    settledId?.let { id ->
                        actOnSettledPage(id) {
                            if (accepted) viewModel.openFeedItem(sessionId, id)
                            else viewModel.acceptFeedItem(sessionId, id)
                        }
                    }
                },
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Secondary("上一张", { movePage(-1) }, Modifier.weight(1f), Glyph.Back)
                Primary("重新浏览", viewModel::restartBrowse, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FeedActions(
    first: Boolean,
    single: Boolean,
    last: Boolean,
    accepted: Boolean,
    enabled: Boolean,
    previous: () -> Unit,
    next: () -> Unit,
    confirm: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val available = maxWidth.value / LocalDensity.current.fontScale
        val nextLabel = when {
            single -> "改筛选"
            last -> "从头看"
            else -> "换一张"
        }
        val nextIcon = if (single) Glyph.Filter else Glyph.Refresh
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!single) {
                IconButton(
                    onClick = previous, enabled = enabled && !first,
                    modifier = Modifier.size(52.dp).background(WhitePaper, Corner)
                        .semantics { contentDescription = "上一张" },
                ) {
                    Mark(Glyph.Back, color = if (first) Muted.copy(alpha = .45f) else Forest)
                }
            }
            if (available < 228f) {
                IconButton(
                    onClick = next, enabled = enabled,
                    modifier = Modifier.size(52.dp).background(Mint, Corner)
                        .semantics { contentDescription = nextLabel },
                ) { Mark(nextIcon, color = Forest) }
            } else {
                Secondary(
                    nextLabel, next, Modifier.weight(1f).heightIn(min = 52.dp),
                    glyph = nextIcon.takeIf { available > 300f },
                )
            }
            Primary(
                if (accepted) "查看记录" else "就这个", confirm, Modifier.weight(1.15f),
                glyph = Glyph.Check.takeIf { available > 300f && !accepted }, enabled = enabled,
            )
        }
    }
}

@Composable
internal fun rememberFoodCover(item: RecommendationItem): FoodCoverImage? {
    if (item.scene != Scene.FOOD || item.brand == null || item.deal != null) return null
    val photo = rememberVerifiedPhoto(item)
    val image = photo?.let { rememberVerifiedBitmap(it) }
    if (photo != null && image != null) return FoodCoverImage(image, Color(0xFFF8F5F1), photo.caption)
    return rememberMenuSheetCatalog()?.coverFor(item)?.let { rememberMenuCoverImage(it) }
}

internal val RecommendationItem.categoryGlyph: Glyph
    get() = if (scene == Scene.FOOD && foodCategory != null && foodCategory != FoodCategory.MEAL) Glyph.Drink else scene.glyph()

@Composable
private fun FeedPage(
    item: RecommendationItem,
    position: String,
    canOpen: Boolean,
    onOpen: () -> Unit,
    onReject: () -> Unit,
) {
    val guide = if (item.scene == Scene.WEEKEND) rememberOutingGuide(item.id) else null
    val foodCover = rememberFoodCover(item)
    val title = item.recommendationTitle
    val subtitle = listOfNotNull(item.deal?.platform?.label?.plus("团购"), item.brand, item.city, item.district,
        item.theme.takeIf { item.familiarPlaceId != null })
        .distinct().joinToString(" · ").ifBlank { item.scene.label() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = LocalDensity.current.fontScale
        val compact = maxHeight < 404.dp * scale || maxWidth < 260.dp * scale || scale > 1.3f
        val tiny = maxHeight < 245.dp * scale
        val showHint = maxWidth > 284.dp * scale
        Panel(
            Modifier.fillMaxSize().clip(Corner)
                .combinedClickable(
                    enabled = canOpen, role = Role.Button, onClickLabel = "查看${title}详情", onClick = onOpen,
                    onLongClickLabel = "这次不合适", onLongClick = onReject,
                ),
        ) {
            Column(Modifier.fillMaxSize()) {
                if (!compact) {
                    RecommendationCover(item, title, guide?.photo, foodCover, Modifier.fillMaxWidth().weight(1f))
                }
                // Thumbnails keep the title and source together when height is scarce.
                // Overflow can be scrolled before the pager consumes the remaining drag.
                Column(
                    Modifier.fillMaxWidth()
                        .then(if (compact) Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier)
                        .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 10.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp, Alignment.CenterVertically),
                ) {
                    Row(
                        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (compact) {
                            RecommendationCover(
                                item, title, guide?.photo, foodCover,
                                Modifier.size(if (tiny) 48.dp else 68.dp).clip(RoundedCornerShape(14.dp)), thumbnail = true,
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(subtitle, color = Forest, style = MaterialTheme.typography.labelLarge,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (compact) FeedTitle(title, true)
                            if (foodCover != null) {
                                Text(foodCover.caption, color = Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (!compact) FeedTitle(title, false)
                    RecommendationFacts(item, compact)
                    if (!tiny) {
                        Text(
                            item.deal?.contents ?: guide?.intro ?: item.change,
                            color = Ink, style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    item.deal?.scope?.let {
                        Text(it, color = Muted, style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (tiny) FeedFooter(position, showHint = false)
                }
                if (!tiny) {
                    HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = Line)
                    FeedFooter(position, showHint)
                }
            }
        }
    }
}

@Composable
private fun FeedFooter(position: String, showHint: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(position, color = Forest, style = MaterialTheme.typography.labelMedium)
        if (showHint) Text("上下滑动切换", color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.weight(1f))
        Text(if (showHint) "查看详情" else "详情", color = Forest, style = MaterialTheme.typography.labelLarge)
        Mark(Glyph.Arrow, Modifier.size(17.dp), Forest)
    }
}

@Composable
private fun FeedTitle(title: String, compact: Boolean) {
    Text(
        title, Modifier.semantics { heading() }, color = Ink,
        style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
        maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun RecommendationCover(
    item: RecommendationItem,
    title: String,
    photo: OutingPhoto?,
    food: FoodCoverImage?,
    modifier: Modifier,
    thumbnail: Boolean = false,
) {
    when {
        photo != null -> OutingPhotoCover(photo, detailed = false, thumbnail = thumbnail, modifier = modifier)
        food != null -> FoodFeedCover(food, title, modifier, thumbnail = thumbnail)
        else -> {
            // This decorative category emblem is deliberately separate from verified product images.
            Box(
                modifier.background(item.categoryGlyph.categoryTint).drawBehind {
                    val radius = size.minDimension * .42f
                    drawCircle(WhitePaper.copy(alpha = .28f), radius * 1.22f)
                    drawCircle(WhitePaper.copy(alpha = .52f), radius)
                },
                contentAlignment = Alignment.Center,
            ) {
                CategoryArt(item.categoryGlyph, Modifier.size(if (thumbnail) 48.dp else 180.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecommendationFacts(item: RecommendationItem, compact: Boolean = false) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tag(if (item.brand == null) item.priceLabel() else item.foodPriceCaption(), Glyph.Money, Butter)
        item.minutes?.let { Tag(formatMinutes(it), Glyph.Time, Mint) }
        if (!compact && item.primaryTag.isNotBlank() && item.scene != Scene.WEEKEND) {
            Tag(item.primaryTag, color = Salmon)
        }
    }
}
