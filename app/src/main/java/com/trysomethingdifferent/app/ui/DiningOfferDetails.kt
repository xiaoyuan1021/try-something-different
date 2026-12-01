package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.chinaDate
import com.trysomethingdifferent.app.data.hasCurrentOffer

@Composable
internal fun DiningOfferDetails(item: RecommendationItem) {
    val deal = item.deal ?: return
    val context = LocalContext.current
    var failed by remember(item.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MutedText(deal.contents)
        MutedText("适用范围 · ${deal.scope}")
        MutedText(deal.restrictions)
        val date = deal.validUntil?.let { " · 有效至 $it" }.orEmpty()
        MutedText("报价核对 ${item.verifiedOn}$date")
        if (!item.hasCurrentOffer(chinaDate(System.currentTimeMillis()))) MutedText("这条报价已过核对期，请重新确认。")
        item.sourceUrl?.let { url ->
            TextButton(onClick = { failed = !openLink(context, url) }) { Text("查看${deal.platform.label}套餐来源") }
        }
        if (failed) MutedText("暂时无法打开链接。可在平台内按套餐名称查询。")
    }
}
