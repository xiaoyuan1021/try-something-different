package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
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
    val startingCity = initialCity.takeUnless { weekend && state.settings.genericWeekend }
    var city by rememberSaveable { mutableStateOf(startingCity.orEmpty()) }
    var district by rememberSaveable { mutableStateOf(initialDistrict.takeIf { !startingCity.isNullOrBlank() }.orEmpty()) }
    var noveltyName by rememberSaveable { mutableStateOf(initialNovelty.name) }
    var placeTypeName by rememberSaveable { mutableStateOf(initialPlaceType?.name) }
    val selectedCity = outingCityKey(city)
    val districts = state.availableItems.asSequence()
        .filter { it.scene == Scene.WEEKEND && it.city != null && outingCityKey(it.city) == selectedCity }
        .mapNotNull { it.district }.distinct().sorted().toList()
    val validMinutes = minutes.isEmpty() || (minutes.toIntOrNull() ?: 0) > 0
    val validBudget = budget.isEmpty() || yuanToFen(budget) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("推荐条件") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!weekend) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(25) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("团购城市") },
                        placeholder = { Text("不限地区") },
                        singleLine = true,
                    )
                    val offerCities = state.availableItems.flatMap { it.deal?.cities.orEmpty() }.distinct().sorted()
                    if (offerCities.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice("不限地区", selectedCity == null, { city = "" })
                        offerCities.forEach { name -> Choice(name, selectedCity == name, { city = name }) }
                    }
                }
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
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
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
                    isError = !validBudget || (weekend && budget.contains('.')),
                    supportingText = { if (!weekend) Text("按整份套餐比较，可精确到分") },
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
                enabled = validMinutes && validBudget && (!weekend || !budget.contains('.')),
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

    AppUpdatePanel()

    Panel(color = Lilac) {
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

    val food = state.availableItems.filter { it.scene == Scene.FOOD }
    val weekend = state.availableItems.filter { it.scene == Scene.WEEKEND }
    PreferenceGroup("排除的食物", "选中的食物会从吃饭建议中筛掉。", food.flatMap { it.dietTags }.toSet(), settings.dietExclusions) {
        viewModel.updateSettings(settings.copy(dietExclusions = settings.dietExclusions.toggled(it)))
    }
    PreferenceGroup("偏爱的口味", null, food.map { it.primaryTag }.toSet(), settings.foodLikes) {
        viewModel.updateSettings(settings.copy(foodLikes = settings.foodLikes.toggled(it)))
    }
    PreferenceGroup("感兴趣的周末活动", null, weekend.map { it.primaryTag }.toSet(), settings.weekendLikes) {
        viewModel.updateSettings(settings.copy(weekendLikes = settings.weekendLikes.toggled(it)))
    }

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            SectionTitle("常去的店")
            MutedText("手动添加后，可以收到在熟悉店里换个吃法的建议。")
            settings.familiarPlaces.forEach { place ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(place.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = { viewModel.updateSettings(settings.copy(familiarPlaces = settings.familiarPlaces.filterNot { it.id == place.id })) }) {
                        Text("移除")
                    }
                }
            }
            Secondary("添加常去的店", { placeName = ""; addingPlace = true }, glyph = Glyph.Location)
        }
    }

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("推荐学习")
            MutedText("清除后，推荐会从当前设置重新开始。体验历史仍可回看。")
            Secondary("清除学习记录", { confirmReset = true }, glyph = Glyph.Refresh)
        }
    }

    if (editConditions) ConditionDialog(
        state, true, settings.minutes, settings.budget?.times(100), outingCity, settings.district, settings.novelty, settings.placeType,
        onDismiss = { editConditions = false },
        onSave = { minutes, budget, city, district, novelty, placeType ->
            viewModel.updateSettings(settings.copy(
                minutes = minutes, budget = budget?.div(100), city = city, district = district,
                novelty = novelty, placeType = placeType, genericWeekend = city == null,
            ))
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
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = placeName.isNotBlank() && settings.familiarPlaces.none { it.name == placeName.trim() }, onClick = {
                val added = FamiliarPlace(id = UUID.randomUUID().toString(), name = placeName.trim())
                viewModel.updateSettings(settings.copy(familiarPlaces = settings.familiarPlaces + added))
                addingPlace = false
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = { addingPlace = false }) { Text("取消") } },
    )
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("清除学习记录？") },
        text = { Text("已有的尝试和感受仍可在历史中查看。之后的新反馈将用于推荐。") },
        confirmButton = { TextButton(onClick = { confirmReset = false; viewModel.resetLearning() }) { Text("清除学习记录") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferenceGroup(title: String, guidance: String?, options: Set<String>, selected: Set<String>, change: (String) -> Unit) {
    if (options.isEmpty() && selected.isEmpty()) return
    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(title)
            if (guidance != null) MutedText(guidance)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                (options + selected).sorted().forEach { label -> Choice(label, label in selected, { change(label) }) }
            }
        }
    }
}

private fun Set<String>.toggled(item: String): Set<String> = if (item in this) this - item else this + item
