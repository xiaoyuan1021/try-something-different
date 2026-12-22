package com.trysomethingdifferent.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trysomethingdifferent.app.AppScreen
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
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
    val tabs = rememberSaveableStateHolder()
    val cardKey = state.card?.id?.takeIf { state.screen == AppScreen.DETAIL }

    Scaffold(
        containerColor = Paper,
        snackbarHost = { SnackbarHost(snackbars) },
        bottomBar = {
            if (state.screen.isTab && !state.editingBrowseSettings) {
                BottomBar(state.screen, viewModel)
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                if (state.screen != AppScreen.HOME) {
                    if (state.screen.isTab && !state.editingBrowseSettings) {
                        Text(state.header(), Modifier.padding(horizontal = 20.dp, vertical = 10.dp).semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium, color = Ink)
                    } else ScreenBar(state.header(), viewModel::back)
                }

                when {
                    state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(32.dp), color = Forest, strokeWidth = 3.dp)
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
                        if (state.screen.isTab && !state.editingBrowseSettings) {
                            tabs.SaveableStateProvider(state.screen.name) {
                                ScreenContent(state, viewModel)
                            }
                        } else ScreenContent(state, viewModel)
                    }
                }
            }
        }
    }
}

private val AppScreen.isTab: Boolean
    get() = this == AppScreen.HOME || this == AppScreen.HISTORY || this == AppScreen.DEALS || this == AppScreen.SETTINGS

@Composable
private fun ScreenContent(state: AppState, viewModel: AppViewModel) {
    val feed = state.screen == AppScreen.BROWSE
    val list = state.screen == AppScreen.DEALS || state.screen == AppScreen.HISTORY
    val scrolling = if (feed || list || state.screen == AppScreen.RELAX) Modifier
        else Modifier.verticalScroll(rememberScrollState())
    val margin = if (feed) 12.dp else 20.dp
    Column(
        Modifier.fillMaxSize().then(scrolling).padding(
            start = margin, end = margin,
            top = if (feed) 4.dp else 8.dp,
            bottom = when {
                feed -> 8.dp
                list -> 0.dp
                else -> 28.dp
            },
        ),
        verticalArrangement = Arrangement.spacedBy(if (state.screen.isTab) 16.dp else 20.dp),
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
                Triple(AppScreen.DEALS, Glyph.Ticket, viewModel::openDeals),
                Triple(AppScreen.HISTORY, Glyph.History, viewModel::openHistory),
                Triple(AppScreen.SETTINGS, Glyph.Settings, viewModel::openSettings),
            )
            destinations.forEach { (screen, glyph, click) ->
                val active = screen == current
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).clickable(role = Role.Tab) { if (!active) click() }
                        .semantics { selected = active }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        Modifier.size(width = 52.dp, height = 30.dp).clip(RoundedCornerShape(20.dp))
                            .background(if (active) Mint else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Mark(glyph, Modifier.size(22.dp), if (active) Forest else Muted) }
                    Text(screen.header(), style = MaterialTheme.typography.bodySmall, color = if (active) Forest else Muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

internal fun formatMinutes(minutes: Int): String = when {
    minutes < 60 -> "$minutes 分钟"
    minutes % 60 == 0 -> "${minutes / 60} 小时"
    else -> "${minutes / 60} 小时 ${minutes % 60} 分钟"
}

private fun AppScreen.header(): String = when (this) {
    AppScreen.HOME -> "发现"
    AppScreen.BROWSE -> "换一点"
    AppScreen.DETAIL -> "建议详情"
    AppScreen.GAMES -> "玩一局"
    AppScreen.GARDEN_QUEENS -> "花园皇后"
    AppScreen.RELAX -> "戳泡泡"
    AppScreen.MERGE -> "茶饮进化 · 2048"
    AppScreen.STAR_LETTERS -> "星河来信"
    AppScreen.DEALS -> "福利"
    AppScreen.HISTORY -> "足迹"
    AppScreen.SETTINGS -> "设置"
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
