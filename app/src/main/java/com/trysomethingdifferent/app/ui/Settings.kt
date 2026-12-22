package com.trysomethingdifferent.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.AppState
import com.trysomethingdifferent.app.AppViewModel
import com.trysomethingdifferent.app.data.FamiliarPlace
import com.trysomethingdifferent.app.data.Novelty
import com.trysomethingdifferent.app.data.PlaceType
import com.trysomethingdifferent.app.data.Scene
import com.trysomethingdifferent.app.data.outingCityKey
import com.trysomethingdifferent.app.data.yuanText
import com.trysomethingdifferent.app.data.yuanToFen
import com.trysomethingdifferent.app.update.AppUpdatePanel
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ConditionDialog(
    state: AppState,
    weekend: Boolean,
    initialMinutes: Int?,
    initialBudgetFen: Int?,
    initialCity: String?,
    initialDistrict: String?,
    initialNovelty: Novelty,
    initialPlaceType: PlaceType?,
    onDismiss: () -> Unit,
    onSave: (Int?, Int?, String?, String?, Novelty, PlaceType?) -> Unit,
) {
    var minutes by rememberSaveable { mutableStateOf(initialMinutes?.toString().orEmpty()) }
    var budget by rememberSaveable { mutableStateOf(initialBudgetFen?.yuanText().orEmpty()) }
    val startingCity = initialCity.takeIf { weekend && !state.settings.genericWeekend }
    var city by rememberSaveable { mutableStateOf(startingCity.orEmpty()) }
    var district by rememberSaveable { mutableStateOf(initialDistrict.takeIf { !startingCity.isNullOrBlank() }.orEmpty()) }
    var noveltyName by rememberSaveable { mutableStateOf(initialNovelty.name) }
    var placeTypeName by rememberSaveable { mutableStateOf(initialPlaceType?.name) }
    val selectedCity = outingCityKey(city)
    val districts = state.availableItems.asSequence()
        .filter { it.scene == Scene.WEEKEND && it.city != null && outingCityKey(it.city) == selectedCity }
        .mapNotNull { it.district }.distinct().sorted().toList()
    val validMinutes = minutes.isEmpty() || (minutes.toIntOrNull() ?: 0) > 0
    val validBudget = budget.isEmpty() || (yuanToFen(budget) != null && (!weekend || !budget.contains('.')))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("推荐条件") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (weekend) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { if (it != city) { city = it.take(25); district = "" } },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("城市") },
                        placeholder = { Text("输入城市名") },
                        singleLine = true,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        state.outingCities.forEach { option ->
                            Choice(option, selectedCity == option, { if (selectedCity != option) { city = option; district = "" } })
                        }
                        Choice("不设城市", selectedCity == null, { city = ""; district = "" })
                    }
                    if (city.isNotBlank()) {
                        OutlinedTextField(
                            value = district,
                            onValueChange = { district = it.take(25) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("常活动的区域（可选）") },
                            singleLine = true,
                        )
                        if (districts.isNotEmpty()) FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            districts.forEach { label -> Choice(label, district == label, { district = if (district == label) "" else label }) }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Eyebrow("室内外")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Choice("不限", placeTypeName == null, { placeTypeName = null })
                            PlaceType.entries.forEach { type -> Choice(type.label(), placeTypeName == type.name, { placeTypeName = type.name }) }
                        }
                    }
                }

                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { char -> char in '0'..'9' }.take(5) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("可用时间（分钟）") },
                    placeholder = { Text("不限") },
                    isError = !validMinutes,
                    supportingText = if (!validMinutes) ({ Text("请输入大于 0 的分钟数") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = budget,
                    onValueChange = { budget = it.take(10) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (weekend) "预算上限（元）" else "实付预算上限（元）") },
                    isError = !validBudget,
                    supportingText = {
                        if (!validBudget) Text(if (weekend) "请输入整数金额" else "请输入有效金额，最多两位小数")
                        else if (!weekend) Text("按整份套餐比较，可精确到分")
                    },
                    placeholder = { Text("不限") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = if (weekend) KeyboardType.Number else KeyboardType.Decimal),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Eyebrow("新鲜程度")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Novelty.entries.forEach { novelty ->
                            Choice(novelty.label(), noveltyName == novelty.name, { noveltyName = novelty.name }, Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = validMinutes && validBudget,
                onClick = {
                    onSave(
                        minutes.toIntOrNull(), yuanToFen(budget), selectedCity,
                        district.trim().takeIf { it.isNotBlank() && selectedCity != null },
                        Novelty.valueOf(noveltyName), placeTypeName?.let { PlaceType.valueOf(it) },
                    )
                },
            ) { Text("应用条件") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsScreen(state: AppState, viewModel: AppViewModel) {
    val settings = state.settings
    val outingCity = (settings.city ?: state.outingCities.firstOrNull()).takeUnless { settings.genericWeekend }
    var editConditions by rememberSaveable { mutableStateOf(false) }
    var addingPlace by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var placeName by rememberSaveable { mutableStateOf("") }

    val food = remember(state.availableItems) { state.availableItems.filter { it.scene == Scene.FOOD } }
    val weekend = remember(state.availableItems) { state.availableItems.filter { it.scene == Scene.WEEKEND } }
    Panel {
        Column {
            PreferenceGroup(Glyph.Food, "排除的食物", "不推荐含这些食材的餐饮", food.flatMap { it.dietTags }.toSet(), settings.dietExclusions) { tag ->
                viewModel.updateSettings { it.toggleDietExclusion(tag) }
            }
            PreferenceGroup(Glyph.Drink, "偏爱的口味", "优先推荐喜欢的口味", food.map { it.primaryTag }.toSet(), settings.foodLikes) { tag ->
                viewModel.updateSettings { it.toggleFoodLike(tag) }
            }
            PreferenceGroup(Glyph.Weekend, "周末兴趣", "选择喜欢的活动", weekend.map { it.primaryTag }.toSet(), settings.weekendLikes) { tag ->
                viewModel.updateSettings { it.toggleWeekendLike(tag) }
            }
            SettingsRow(Glyph.Location, "常去的店", settings.familiarPlaces.joinToString("、") { it.name }
                .ifEmpty { "添加熟悉的店，试试新吃法" }, divider = false) {
                settings.familiarPlaces.forEach { place ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(place.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = {
                            viewModel.updateSettings { latest ->
                                latest.copy(familiarPlaces = latest.familiarPlaces.filterNot { it.id == place.id })
                            }
                        }) { Text("移除") }
                    }
                }
                Secondary("添加常去的店", { placeName = ""; addingPlace = true }, glyph = Glyph.Location)
            }
        }
    }

    Panel(color = Mist) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("出游条件")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                val area = listOfNotNull(outingCity, settings.district).joinToString(" · ")
                Tag(area.takeUnless { settings.genericWeekend || it.isBlank() } ?: "通用活动", Glyph.Location)
                Tag(settings.minutes?.let(::formatMinutes) ?: "不限时间", Glyph.Time)
                Tag(settings.budget?.let { "周末 ¥$it 以内" } ?: "周末不限预算", Glyph.Money)
                Tag(settings.novelty.label(), Glyph.Spark)
                settings.placeType?.let { Tag(it.label()) }
            }
            Secondary("修改出游条件", { editConditions = true }, glyph = Glyph.Filter)
        }
    }

    AppUpdatePanel()

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("推荐学习")
            MutedText("清除后将从当前偏好重新学习，足迹和感受都会保留。")
            Secondary("清除学习记录", { confirmReset = true }, glyph = Glyph.Refresh)
        }
    }

    if (editConditions) ConditionDialog(
        state, true, settings.minutes, settings.budget?.times(100), outingCity, settings.district, settings.novelty, settings.placeType,
        onDismiss = { editConditions = false },
        onSave = { minutes, budget, city, district, novelty, placeType ->
            viewModel.updateSettings {
                it.copy(minutes = minutes, budget = budget?.div(100), city = city, district = district,
                    novelty = novelty, placeType = placeType, genericWeekend = city == null)
            }
            editConditions = false
        },
    )
    if (addingPlace) AlertDialog(
        onDismissRequest = { addingPlace = false },
        title = { Text("添加常去的店") },
        text = {
            OutlinedTextField(
                value = placeName,
                onValueChange = { placeName = it.take(40) },
                label = { Text("店名") },
                isError = settings.familiarPlaces.any { it.name == placeName.trim() },
                supportingText = {
                    if (settings.familiarPlaces.any { it.name == placeName.trim() }) Text("这家店已经添加过了")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = placeName.isNotBlank() && settings.familiarPlaces.none { it.name == placeName.trim() }, onClick = {
                val added = FamiliarPlace(id = UUID.randomUUID().toString(), name = placeName.trim())
                viewModel.updateSettings { latest ->
                    if (latest.familiarPlaces.any { it.name == added.name }) latest
                    else latest.copy(familiarPlaces = latest.familiarPlaces + added)
                }
                addingPlace = false
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = { addingPlace = false }) { Text("取消") } },
    )
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("清除学习记录？") },
        text = { Text("已有的尝试和感受仍可在足迹中查看。之后的新反馈将用于推荐。") },
        confirmButton = { TextButton(onClick = { confirmReset = false; viewModel.resetLearning() }) { Text("清除学习记录") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferenceGroup(
    glyph: Glyph,
    title: String,
    hint: String,
    options: Set<String>,
    selected: Set<String>,
    change: (String) -> Unit,
) {
    if (options.isEmpty() && selected.isEmpty()) return
    SettingsRow(glyph, title, selected.joinToString("、").ifEmpty { hint }) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            (options + selected).sorted().forEach { label ->
                Choice(label, label in selected, { change(label) })
            }
        }
    }
}

@Composable
private fun SettingsRow(
    glyph: Glyph,
    title: String,
    summary: String,
    divider: Boolean = true,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
            .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).background(Mist, CircleShape), contentAlignment = Alignment.Center) {
            Mark(glyph, color = Forest)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(summary, color = Muted, style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
        }
        Mark(Glyph.Chevron, Modifier.size(18.dp).rotate(if (expanded) -90f else 90f), Muted)
    }
    AnimatedVisibility(visible = expanded) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
    }
    if (divider) HorizontalDivider(Modifier.padding(start = 68.dp), color = Line)
}
