package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.data.chinaDate
import com.trysomethingdifferent.app.data.hasCurrentOffer

@Composable
internal fun DiningOfferDetails(item: RecommendationItem) {
    val deal = item.deal ?: return
    val today = chinaDate(System.currentTimeMillis())
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Eyebrow("套餐内容", Forest)
        MutedText(deal.contents)
        MutedText("适用门店 · ${deal.scope}")
        MutedText("使用条件 · ${deal.restrictions}")
        if (deal.requiresMembership) MutedText("会员限定价")
        deal.validFrom?.let { MutedText("活动开始 · $it") }
        deal.validUntil?.let { MutedText("活动截止 · $it") }
        MutedText("报价来源 · ${deal.platform.label}到店团购 · ${item.verifiedOn}")
        if (!item.hasCurrentOffer(today)) {
            MutedText(if (deal.validUntil?.isBefore(today) == true) "活动已结束，仅供查看。" else "历史报价，当前售价待核对。")
        }
    }
}
