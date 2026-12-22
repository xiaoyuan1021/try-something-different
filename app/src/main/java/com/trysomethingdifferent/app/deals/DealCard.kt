package com.trysomethingdifferent.app.deals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.ui.Butter
import com.trysomethingdifferent.app.ui.Corner
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Line
import com.trysomethingdifferent.app.ui.Mark
import com.trysomethingdifferent.app.ui.Mint
import com.trysomethingdifferent.app.ui.Muted
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.Forest
import com.trysomethingdifferent.app.ui.Salmon
import com.trysomethingdifferent.app.ui.Tag
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal val localDateTime: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    .withZone(ZoneId.systemDefault())

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DealCard(
    deal: Deal,
    directory: RadarDirectory,
    saved: Boolean,
    archived: Boolean,
    now: Instant,
    canSave: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    onCopyCode: (String) -> Unit,
) {
    var expanded by rememberSaveable(deal.id) { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }
    val status = when {
        deal.expiredAt(now) -> "已过期"
        archived -> "历史收藏"
        deal.publishedAt < now.minus(Duration.ofDays(7)) -> "时效待确认"
        else -> null
    }
    val tone = when (deal.obtain) {
        ObtainMode.FREE -> Mint
        ObtainMode.TRIAL, ObtainMode.LOTTERY -> Butter
        else -> Salmon
    }
    val toggle = if (expanded) "收起详情" else "资源详情"

    Panel(
        Modifier.clip(Corner)
            .clickable(role = Role.Button, onClickLabel = toggle) { expanded = !expanded }
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Tag(deal.obtain.label, color = tone)
                    Text(directory.category(deal.category), style = MaterialTheme.typography.labelMedium, color = Muted)
                    if (status != null) Text(status, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                IconToggleButton(
                    checked = saved,
                    onCheckedChange = { onSave() },
                    enabled = canSave,
                    modifier = Modifier.semantics { contentDescription = if (saved) "取消收藏" else "收藏" },
                ) {
                    Mark(if (saved) Glyph.Bookmarked else Glyph.Bookmark, color = if (canSave) Forest else Muted)
                }
            }
            Column(Modifier.padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    deal.title, style = MaterialTheme.typography.titleMedium, color = Ink,
                    maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
                )
                if (deal.summary.isNotBlank() && deal.summary != deal.title) {
                    Text(
                        deal.summary, style = MaterialTheme.typography.bodyMedium, color = Muted,
                        maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (expanded) {
                    HorizontalDivider(color = Line, modifier = Modifier.padding(vertical = 4.dp))
                    MutedText(directory.source(deal))
                    MutedText("发布于 ${localDateTime.format(deal.publishedAt)}")
                    deal.expiresAt?.let { MutedText("截止于 ${localDateTime.format(it)}") }
                    if (deal.codes.isNotEmpty()) {
                        Text("兑换码", style = MaterialTheme.typography.labelLarge, color = Ink)
                        deal.codes.forEach { code ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                SelectionContainer(Modifier.weight(1f)) { Text(code, color = Ink) }
                                IconButton(
                                    onClick = { onCopyCode(code) },
                                    modifier = Modifier.semantics { contentDescription = "复制兑换码 $code" },
                                ) { Mark(Glyph.Copy, color = Forest) }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (expanded) {
                    TextButton(onClick = { expanded = false }, modifier = Modifier.weight(1f)) { Text(toggle) }
                } else {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            directory.source(deal), modifier = Modifier.weight(1f, fill = false), color = Muted,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Mark(Glyph.Chevron, Modifier.size(16.dp).rotate(90f), Muted)
                    }
                }
                TextButton(onClick = onOpen) {
                    Text("查看原文")
                    Mark(Glyph.Arrow, Modifier.size(18.dp).rotate(-45f), Forest)
                }
            }
        }
    }
}
