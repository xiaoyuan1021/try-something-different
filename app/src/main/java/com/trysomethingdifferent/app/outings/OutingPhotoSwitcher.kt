package com.trysomethingdifferent.app.outings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.ui.MutedText
import kotlinx.coroutines.launch

@Composable
internal fun OutingPhotoSwitcher(
    photos: List<OutingPhoto>,
    credit: @Composable (OutingPhoto) -> Unit,
) {
    val pager = rememberPagerState(pageCount = { photos.size })
    val scope = rememberCoroutineScope()
    val currentPage = pager.currentPage.coerceIn(photos.indices)
    val photo = photos[currentPage]
    Column {
        HorizontalPager(state = pager, key = { photos[it].asset }) { index ->
            OutingPhotoCover(photos[index], detailed = true)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            MutedText(photo.caption, Modifier.padding(top = 10.dp))
            if (photos.size > 1) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { scope.launch { pager.animateScrollToPage(currentPage - 1) } },
                        enabled = currentPage > 0,
                    ) { Text("上一张") }
                    MutedText("${currentPage + 1} / ${photos.size}")
                    TextButton(
                        onClick = { scope.launch { pager.animateScrollToPage(currentPage + 1) } },
                        enabled = currentPage < photos.lastIndex,
                    ) { Text("下一张") }
                }
            }
            credit(photo)
        }
    }
}
