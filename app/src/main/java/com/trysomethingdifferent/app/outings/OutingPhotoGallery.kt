package com.trysomethingdifferent.app.outings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Lilac
import com.trysomethingdifferent.app.ui.Muted
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.SectionTitle

@Composable
internal fun OutingPhotoGallery(
    city: String,
    places: List<RecommendationItem>,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val guides = rememberOutingGuides(places.map { it.id })
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Panel(Modifier.widthIn(max = 560.dp).fillMaxWidth(.94f)) {
            Column(
                Modifier.fillMaxHeight(.84f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("${city}景点图集", Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                if (places.isEmpty()) {
                    MutedText("当前条件下没有匹配的地点。")
                } else {
                    MutedText("${places.size} 个符合当前条件的地点")
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(places, key = RecommendationItem::id) { place ->
                            val guide = guides[place.id]
                            Panel(Modifier.clickable(role = Role.Button, onClickLabel = "查看地点详情") { onOpen(place.id) }) {
                                Column {
                                    val photo = guide?.photo
                                    if (photo != null) {
                                        OutingPhotoCover(photo, detailed = false, thumbnail = true)
                                    } else {
                                        Box(
                                            Modifier.fillMaxWidth().aspectRatio(2.2f).background(Lilac),
                                            contentAlignment = Alignment.Center,
                                        ) { MutedText("暂无实拍") }
                                    }
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            place.placeName ?: place.title,
                                            color = Ink,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            guide?.intro ?: place.change,
                                            color = Muted,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
