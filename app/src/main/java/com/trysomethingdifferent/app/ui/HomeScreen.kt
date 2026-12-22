package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.R
import com.trysomethingdifferent.app.data.AttemptStatus
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.outings.OutingPhotoCover
import com.trysomethingdifferent.app.outings.rememberOutingGuides
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun HomeScreen(state: AppState, viewModel: AppViewModel) {
    var menu by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_launcher), null, Modifier.size(36.dp))
        Text("换一点", Modifier.weight(1f).padding(start = 9.dp).semantics { heading() },
            color = Ink, fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black)
        Secondary("查菜单", { menu = true }, glyph = Glyph.Search)
    }
    DiscoveryBanner(viewModel::surpriseMe)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("随心挑", Modifier.weight(1f))
            val today by produceState(LocalDate.now()) {
                while (true) {
                    val now = ZonedDateTime.now()
                    value = now.toLocalDate()
                    val midnight = value.plusDays(1).atStartOfDay(now.zone)
                    delay(Duration.between(now, midnight).toMillis().coerceAtLeast(1000L))
                }
            }
            val format = remember { DateTimeFormatter.ofPattern("M月d日  E", Locale.CHINA) }
            Text(today.format(format), color = Muted, style = MaterialTheme.typography.labelMedium)
        }
        CategoryGrid(state, viewModel)
    }

    state.history.firstOrNull { it.status == AttemptStatus.PENDING }?.let { pending ->
        Panel(Modifier.clip(Corner).clickable(role = Role.Button) { viewModel.openAttempt(pending.id) }) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Mark(Glyph.History, color = Forest)
                Column(Modifier.weight(1f)) {
                    Text("试过了吗？", style = MaterialTheme.typography.titleMedium)
                    Text(pending.item.title, color = Muted, style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Mark(Glyph.Chevron, color = Forest)
            }
        }
    }
    if (state.featuredPlaces.isNotEmpty()) {
        PlacesRow(state.featuredPlaces, viewModel::openFeaturedPlace, viewModel::openOutings)
    }
    if (menu) ChainMenuBrowser(
        items = state.availableItems, category = null, initialBrand = null, budgetFen = null,
        includeMemberOffers = state.settings.includeMemberOffers, dietExclusions = state.settings.dietExclusions,
        onDismiss = { menu = false },
    )
}

@Composable
private fun DiscoveryBanner(onPick: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Citrus)
            .clickable(role = Role.Button, onClickLabel = "随机推荐正餐、饮品或出游", onClick = onPick),
    ) {
        val scaledWidth = maxWidth.value / LocalDensity.current.fontScale
        val small = scaledWidth < 306f
        val compact = scaledWidth < 340f
        val titleSize = if (compact) 27.sp else 32.sp
        val illustrationWidth = when {
            scaledWidth < 200f -> maxWidth * .34f
            small -> maxWidth * .43f
            else -> maxWidth * .58f
        }
        Image(painterResource(R.drawable.art_explorer), null,
            Modifier.matchParentSize().padding(start = maxWidth - illustrationWidth),
            contentScale = ContentScale.Fit, alignment = Alignment.BottomEnd)
        Column(
            Modifier.padding(start = if (small) 14.dp else 20.dp, top = 18.dp, bottom = 20.dp,
                end = if (small) illustrationWidth else 0.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val title = when {
                scaledWidth < 180f -> "今天\n试什么？"
                scaledWidth < 245f -> "今天换点\n什么？"
                else -> "今天，\n换点什么？"
            }
            Text(title, style = MaterialTheme.typography.headlineLarge,
                fontSize = titleSize, lineHeight = titleSize * 1.2f, color = Ink)
            Row(
                Modifier.clip(CircleShape).background(Forest).padding(horizontal = if (small) 12.dp else 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (scaledWidth >= 195f) Mark(Glyph.Shuffle, Modifier.size(19.dp), WhitePaper)
                Text(if (small) "帮我选" else "随机来一个", style = MaterialTheme.typography.labelLarge, color = WhitePaper)
            }
        }
    }
}

private data class Category(val title: String, val caption: String, val kind: Glyph, val open: () -> Unit)

@Composable
private fun CategoryGrid(state: AppState, viewModel: AppViewModel) {
    val choices = listOf(
        Category("今天吃什么", state.settings.foodBrand ?: "正餐 · 小吃", Glyph.Food, viewModel::openMeals),
        Category("今天喝什么", state.settings.drinkBrand ?: "茶饮 · 咖啡", Glyph.Drink, viewModel::openDrinks),
        Category("周末去哪", state.featuredPlaces.firstOrNull()?.city?.let { "$it · 漫步" } ?: "散步 · 看景", Glyph.Weekend, viewModel::openOutings),
        Category("玩一局", "4 款小游戏", Glyph.Game, viewModel::startGame),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val single = maxWidth.value / LocalDensity.current.fontScale < 292f
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            choices.chunked(if (single) 1 else 2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { item ->
                        Box(
                            Modifier.weight(1f).clip(Corner).background(item.kind.categoryTint)
                                .clickable(role = Role.Button, onClick = item.open),
                        ) {
                            CategoryArt(item.kind, Modifier.align(Alignment.BottomEnd)
                                .padding(end = 5.dp, bottom = 2.dp).size(if (single) 80.dp else 78.dp))
                            Column(Modifier.padding(start = 15.dp, top = 14.dp, bottom = 14.dp, end = if (single) 86.dp else 8.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, fontSize = 18.sp, color = Ink)
                                Text(item.caption, style = MaterialTheme.typography.bodySmall, color = Spruce,
                                    modifier = Modifier.padding(top = 2.dp).width(if (single) 180.dp else 72.dp),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!single) Box(Modifier.padding(top = 22.dp).size(28.dp)
                                    .background(WhitePaper.copy(alpha = .72f), CircleShape), contentAlignment = Alignment.Center) {
                                    Mark(Glyph.Arrow, Modifier.size(17.dp), Ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlacesRow(places: List<RecommendationItem>, onOpen: (String) -> Unit, onAll: () -> Unit) {
    val guides = rememberOutingGuides(places.map { it.id })
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("城市漫游", Modifier.weight(1f))
            Row(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onAll)
                .heightIn(min = 48.dp).padding(start = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(places.first().city.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Forest)
                Mark(Glyph.Chevron, Modifier.size(16.dp), Forest)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(places, key = { it.id }) { place ->
                Box(Modifier.width(192.dp).heightIn(min = 126.dp).clip(Corner).background(Forest)
                    .clickable(role = Role.Button) { onOpen(place.id) }) {
                    guides[place.id]?.photo?.let {
                        OutingPhotoCover(it, detailed = false, thumbnail = true, modifier = Modifier.matchParentSize())
                    }
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        0f to Color.Transparent, .32f to Color.Transparent, 1f to Color(0xE40B221C))))
                    Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                        Text(place.placeName ?: place.title, color = WhitePaper,
                            style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(place.district.orEmpty(), color = WhitePaper, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
