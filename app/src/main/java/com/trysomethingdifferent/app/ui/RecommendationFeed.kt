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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.trysomethingdifferent.app.data.RankedRecommendation
import com.trysomethingdifferent.app.data.Scene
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
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                Panel(Modifier.fillMaxSize(), color = Lilac) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        SectionTitle("这组建议看完了")
                        Primary("重新浏览", viewModel::restartBrowse)
                    }
                }
            } else {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f)
                    scaleX = 1f - distance * 0.024f
                    scaleY = scaleX
                }) {
                    FeedPage(
                        entry = entry,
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
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (page < entries.size) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MutedText(if (page == 0) "上滑看下一条" else "上下滑切换")
                    Text("${page + 1} / ${entries.size}", color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                Primary("就这个", {
                    settledId?.let { id -> actOnSettledPage(id) { viewModel.acceptFeedItem(sessionId, id) } }
                }, Modifier.weight(1f), enabled = idle && settledId != null)
            } else {
                MutedText("下滑回看", Modifier.weight(1f))
            }
            state.session?.takeIf { it.scene == Scene.FOOD && it.foodCategory != FoodCategory.COFFEE }?.let { session ->
                MenuPhotoSheetsButton(MenuSheetScene.forCategory(session.foodCategory), session.foodBrand)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedPage(entry: RankedRecommendation, canOpen: Boolean, onOpen: () -> Unit, onReject: () -> Unit) {
    val item = entry.item
    val guide = if (item.scene == Scene.WEEKEND) rememberOutingGuide(item.id) else null
    val photo = guide?.photo
    val productPhoto = rememberVerifiedPhoto(item)?.let { source ->
        rememberVerifiedBitmap(source)?.let { FoodCoverImage(it, Color(0xFFF8F5F1), source.caption) }
    }
    val foodCover = productPhoto ?: if (item.scene == Scene.FOOD && item.brand != null && item.deal == null) {
        rememberMenuSheetCatalog()?.coverFor(item)?.let { rememberMenuCoverImage(it) }
    } else null
    val tint = when {
        item.scene == Scene.WEEKEND -> Mint
        item.foodCategory == FoodCategory.MEAL -> Butter
        else -> Salmon
    }
    val title = item.placeName ?: item.title
    val subtitle = listOfNotNull(item.deal?.platform?.label?.plus("团购"), item.brand, item.city, item.district)
        .distinct().joinToString(" · ").ifBlank { item.scene.label() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 340.dp || LocalDensity.current.fontScale > 1.3f
        val hasHero = !compact && (photo != null || foodCover != null)
        Panel(
            Modifier.fillMaxSize().clip(Corner)
                .combinedClickable(
                    enabled = canOpen, role = Role.Button, onClickLabel = "查看${title}详情", onClick = onOpen,
                    onLongClickLabel = "这次不合适", onLongClick = onReject,
                ),
            color = tint,
        ) {
            Column {
                if (hasHero && photo != null) {
                    OutingPhotoCover(photo, detailed = false, modifier = Modifier.fillMaxWidth().weight(1f))
                } else if (hasHero && foodCover != null) {
                    FoodFeedCover(foodCover, title, Modifier.fillMaxWidth().weight(1f))
                }
                Column(
                    Modifier.fillMaxWidth().then(if (hasHero) Modifier else Modifier.weight(1f))
                        .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 12.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp, Alignment.CenterVertically),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (photo != null && compact) {
                            OutingPhotoCover(photo, detailed = false, thumbnail = true, modifier = Modifier.size(46.dp).clip(Corner))
                        } else if (compact && foodCover != null) {
                            FoodFeedCover(foodCover, title, Modifier.size(46.dp).clip(Corner), thumbnail = true)
                        } else if (!hasHero) {
                            Box(
                                Modifier.size(35.dp).clip(RoundedCornerShape(11.dp)).background(WhitePaper),
                                contentAlignment = Alignment.Center,
                            ) {
                                val glyph = if (item.scene == Scene.FOOD && item.foodCategory != FoodCategory.MEAL) Glyph.Drink else item.scene.glyph()
                                Mark(glyph, Modifier.size(22.dp), Plum)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(subtitle, color = Plum, style = MaterialTheme.typography.labelMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (foodCover != null) {
                                Text(foodCover.caption, color = PlumDark, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(
                        title, Modifier.semantics { heading() }, color = Ink,
                        style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        item.deal?.contents ?: guide?.intro ?: item.change, color = Ink, style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Tag(if (item.brand == null) item.priceLabel() else item.foodPriceCaption(), Glyph.Money)
                        item.minutes?.let { Tag(formatMinutes(it), Glyph.Time) }
                        if (!compact && item.primaryTag.isNotBlank() && item.scene != Scene.WEEKEND) Tag(item.primaryTag)
                    }
                    val extra = item.deal?.scope ?: item.firstStep.takeIf { !compact && photo == null }
                    if (extra != null) {
                        Text(
                            extra, color = PlumDark,
                            style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
