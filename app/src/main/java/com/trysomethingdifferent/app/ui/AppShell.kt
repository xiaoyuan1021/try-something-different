package com.trysomethingdifferent.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trysomethingdifferent.app.AppScreen
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.data.AttemptStatus
import com.trysomethingdifferent.app.data.FoodCategory
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.deals.DealsScreen

@Composable
internal fun DifferentApp(viewModel: AppViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbars.showSnackbar(it)
            viewModel.clearNotice()
        }
    }
    BackHandler(enabled = state.screen != AppScreen.HOME, onBack = viewModel::back)
    val cardKey = state.card?.id?.takeIf { state.screen == AppScreen.DETAIL }

    Scaffold(
        containerColor = Paper,
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            if (state.screen in listOf(AppScreen.HOME, AppScreen.DEALS, AppScreen.HISTORY, AppScreen.SETTINGS)) {
                BottomBar(state.screen, viewModel)
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                if (state.screen == AppScreen.HOME) BrandBar()
                else ScreenBar(state.header(), viewModel::back)

                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(32.dp), color = Plum, strokeWidth = 3.dp)
                    }
                    state.error != null -> Column(
                        Modifier.fillMaxWidth().padding(25.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SectionTitle("加载遇到问题")
                        MutedText(state.error.orEmpty())
                        Primary("重试", viewModel::retry, glyph = Glyph.Refresh)
                    }
                    else -> key(state.screen, cardKey) {
                        val feed = state.screen == AppScreen.BROWSE
                        val scrolling = if (feed || state.screen == AppScreen.RELAX || state.screen == AppScreen.DEALS) {
                            Modifier
                        } else {
                            Modifier.verticalScroll(rememberScrollState())
                        }
                        Column(
                            Modifier.fillMaxWidth().weight(1f).then(scrolling)
                                .padding(
                                    start = if (feed) 12.dp else 20.dp, end = if (feed) 12.dp else 20.dp,
                                    top = if (feed) 4.dp else 12.dp, bottom = if (feed) 8.dp else 28.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            when (state.screen) {
                                AppScreen.HOME -> HomeScreen(state, viewModel)
                                AppScreen.BROWSE -> BrowseScreen(state, viewModel)
                                AppScreen.DETAIL -> DetailScreen(state, viewModel)
                                AppScreen.GAMES -> GameHub(
                                    onRelax = viewModel::startRelax,
                                    onMerge = viewModel::startMerge,
                                    onStarLetters = viewModel::startStarLetters,
                                    onGardenQueens = viewModel::startGardenQueens,
                                )
                                AppScreen.GARDEN_QUEENS -> GardenQueensScreen()
                                AppScreen.RELAX -> RelaxScreen()
                                AppScreen.MERGE -> MergeScreen()
                                AppScreen.STAR_LETTERS -> StarLettersScreen()
                                AppScreen.DEALS -> DealsScreen()
                                AppScreen.HISTORY -> HistoryScreen(state, viewModel)
                                AppScreen.SETTINGS -> SettingsScreen(state, viewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandBar() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Spruce),
            contentAlignment = Alignment.Center,
        ) { Mark(Glyph.Spark, Modifier.size(20.dp), Citrus) }
        Text("Try Something Different", color = Ink, fontSize = 16.sp, letterSpacing = (-0.37).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScreenBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = "返回" },
            contentAlignment = Alignment.Center,
        ) { Mark(Glyph.Back) }
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
    }
}

@Composable
private fun BottomBar(current: AppScreen, viewModel: AppViewModel) {
    Column(Modifier.fillMaxWidth().background(WhitePaper).navigationBarsPadding()) {
        HorizontalDivider(color = Line)
        Row(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                .padding(horizontal = 18.dp, vertical = 5.dp),
        ) {
            val destinations = listOf(
                Triple(AppScreen.HOME, Glyph.Home, viewModel::goHome),
                Triple(AppScreen.DEALS, Glyph.Money, viewModel::openDeals),
                Triple(AppScreen.HISTORY, Glyph.History, viewModel::openHistory),
                Triple(AppScreen.SETTINGS, Glyph.Settings, viewModel::openSettings),
            )
            destinations.forEach { (screen, glyph, click) ->
                val active = screen == current
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).clickable(role = Role.Tab, onClick = click)
                        .semantics { selected = active }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        Modifier.size(width = 48.dp, height = 28.dp).clip(RoundedCornerShape(9.dp))
                            .background(if (active) Lilac else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Mark(glyph, Modifier.size(19.dp), if (active) Plum else Muted) }
                    Text(if (screen == AppScreen.DEALS) "羊毛" else screen.header(), style = MaterialTheme.typography.bodySmall, color = if (active) Plum else Muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(state: AppState, viewModel: AppViewModel) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(PlumDark, Plum))),
    ) {
        if (LocalDensity.current.fontScale <= 1.35f) HeroArt(Modifier.matchParentSize())
        Column(
            Modifier.fillMaxWidth().padding(23.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("今天换点\n什么？", Modifier.semantics { heading() }, color = WhitePaper, style = MaterialTheme.typography.headlineLarge)
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < 310.dp || LocalDensity.current.fontScale > 1.3f
        val entries = listOf(
            HomeEntry("今天吃什么", "连锁正餐", Glyph.Food, Butter, viewModel::openMeals),
            HomeEntry("今天喝什么", "果茶、奶茶、纯茶、咖啡", Glyph.Drink, Salmon, viewModel::openDrinks),
            HomeEntry("周末去哪", "景点、路线、当地美食", Glyph.Weekend, Mint, viewModel::openOutings),
            HomeEntry("玩一局", "花园皇后、星河来信等", Glyph.Game, Lilac, viewModel::startGame),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (compact) {
                entries.forEach { entry -> CompactHomeTile(entry) }
            } else {
                entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { entry ->
                            GlyphTile(entry.title, entry.description, entry.glyph, entry.color, entry.open)
                        }
                    }
                }
            }
        }
    }

    val pending = state.history.firstOrNull { it.status == AttemptStatus.PENDING }
    if (pending != null) {
        Panel(Modifier.clip(Corner).clickable(role = Role.Button) { viewModel.openAttempt(pending.id) }) {
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Mark(Glyph.History, color = Berry)
                Column(Modifier.weight(1f)) {
                    Text("试过了吗？", style = MaterialTheme.typography.labelLarge, color = Ink)
                    MutedText(pending.item.title)
                }
                Mark(Glyph.Arrow, color = Plum)
            }
        }
    }
}

private data class HomeEntry(
    val title: String,
    val description: String,
    val glyph: Glyph,
    val color: Color,
    val open: () -> Unit,
)

@Composable
private fun CompactHomeTile(entry: HomeEntry) {
    Row(
        Modifier.fillMaxWidth().clip(Corner).background(entry.color)
            .clickable(role = Role.Button, onClick = entry.open).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Mark(entry.glyph, Modifier.size(24.dp), Plum)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium, color = PlumDark)
            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = PlumDark)
        }
        Mark(Glyph.Arrow, color = Plum)
    }
}

internal fun formatMinutes(minutes: Int): String = when {
    minutes < 60 -> "$minutes 分钟"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分钟"
}

private fun AppScreen.header(): String = when (this) {
    AppScreen.HOME -> "首页"
    AppScreen.BROWSE -> "换一点"
    AppScreen.DETAIL -> "建议详情"
    AppScreen.GAMES -> "玩一局"
    AppScreen.GARDEN_QUEENS -> "花园皇后"
    AppScreen.RELAX -> "戳泡泡"
    AppScreen.MERGE -> "茶饮进化 · 2048"
    AppScreen.STAR_LETTERS -> "星河来信"
    AppScreen.DEALS -> "羊毛搜集"
    AppScreen.HISTORY -> "历史"
    AppScreen.SETTINGS -> "偏好设置"
}

private fun AppState.header(): String = when (screen) {
    AppScreen.BROWSE -> when (session?.scene) {
        Scene.FOOD -> if (session.foodCategory == FoodCategory.MEAL) "今天吃什么" else "今天喝什么"
        Scene.WEEKEND -> "周末去哪"
        else -> screen.header()
    }
    AppScreen.DETAIL -> when (card?.scene) {
        Scene.FOOD -> if (card.foodCategory == null || card.foodCategory == FoodCategory.MEAL) "餐饮详情" else "饮品详情"
        Scene.WEEKEND -> "景点详情"
        else -> screen.header()
    }
    else -> screen.header()
}
