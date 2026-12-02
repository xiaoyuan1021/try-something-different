package com.trysomethingdifferent.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun OutingScreen(
    catalog: OutingCatalog,
    photo: @Composable (String, Modifier) -> Unit,
    onBack: () -> Unit,
) {
    var city by rememberSaveable { mutableStateOf(catalog.cities.firstOrNull().orEmpty()) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val places = remember(catalog, city) { catalog.places(city) }
    val selected = places.find { it.id == selectedId }
    val listState = key(city) { rememberLazyListState() }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = { if (selected == null) onBack() else selectedId = null },
                modifier = Modifier.testTag("outingBack"),
            ) { Text("返回") }
            Text(selected?.title ?: "周末去哪", Modifier.testTag("outingTitle").semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (selected == null) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                catalog.cities.forEach { name ->
                    FilterChip(selected = city == name, onClick = { city = name },
                        label = { Text(name) }, modifier = Modifier.testTag("outingCity-$name"))
                }
            }
            if (places.isEmpty()) Text("这座城市暂无随包地点。")
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(places, key = { _, place -> place.id }) { index, place ->
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.fillMaxWidth().testTag("outingRow-$index")
                            .clickable(role = Role.Button) { selectedId = place.id }.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            place.photos.firstOrNull()?.let { image ->
                                Box(Modifier.size(76.dp).clip(RoundedCornerShape(10.dp))) {
                                    photo(image.asset, Modifier.fillMaxSize())
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(place.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val detail = if (place.photos.isEmpty()) place.district else "${place.district} · ${place.photos.size} 张照片"
                                Text(detail, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        } else key(selected.id) {
            OutingDetail(selected, photo)
        }
    }
}

@Composable
private fun OutingDetail(place: OutingPlace, photo: @Composable (String, Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${place.city} · ${place.district}", style = MaterialTheme.typography.bodyMedium)
        if (place.photos.isEmpty()) {
            Text("这个地点暂无随包照片。")
            return@Column
        }
        val pager = rememberPagerState { place.photos.size }
        val scope = rememberCoroutineScope()
        HorizontalPager(state = pager, key = { place.photos[it].asset },
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(18.dp))) { index ->
            val image = place.photos[index]
            Box(if (pager.currentPage == index) Modifier.testTag("outingPhoto") else Modifier) {
                photo(image.asset, Modifier.fillMaxSize().semantics { contentDescription = image.caption })
            }
        }
        val page = pager.currentPage
        if (place.photos.size > 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(page - 1) } },
                    enabled = page > 0 && !pager.isScrollInProgress, modifier = Modifier.testTag("outingPrevious")) { Text("上一张") }
                Text("${page + 1} / ${place.photos.size}", Modifier.testTag("outingPhotoCount"))
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(page + 1) } },
                    enabled = page < place.photos.lastIndex && !pager.isScrollInProgress,
                    modifier = Modifier.testTag("outingNext")) { Text("下一张") }
            }
        }
        key(place.photos[page].asset) { OutingCredit(place.photos[page]) }
    }
}

@Composable
private fun OutingCredit(image: OutingImage) {
    val links = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    fun open(url: String) {
        linkError = runCatching { links.openUri(url) }.isFailure
    }
    Text(image.caption, Modifier.testTag("outingCaption"), style = MaterialTheme.typography.titleMedium)
    Text(image.originalTitle, style = MaterialTheme.typography.bodySmall)
    Text("${image.author} · ${image.license}", Modifier.testTag("outingCredit"), style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (image.sourceUrl.isNotBlank()) TextButton(onClick = { open(image.sourceUrl) }) { Text("查看原图") }
        if (image.licenseUrl.isNotBlank()) TextButton(onClick = { open(image.licenseUrl) }) { Text("使用许可") }
    }
    if (linkError) Text("暂时无法打开这个链接。", color = MaterialTheme.colorScheme.error)
}
