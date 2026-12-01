package com.trysomethingdifferent.app.outings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.RecommendationItem
import com.trysomethingdifferent.app.ui.Butter
import com.trysomethingdifferent.app.ui.Glyph
import com.trysomethingdifferent.app.ui.Ink
import com.trysomethingdifferent.app.ui.Lilac
import com.trysomethingdifferent.app.ui.MutedText
import com.trysomethingdifferent.app.ui.Panel
import com.trysomethingdifferent.app.ui.Secondary
import com.trysomethingdifferent.app.ui.SectionTitle
import com.trysomethingdifferent.app.ui.Tag
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private enum class TravelMode(val title: String, val parameter: String) {
    TRANSIT("公交 / 地铁", "transit"), WALK("步行", "walking"), DRIVE("驾车", "driving"),
}

private var searchKey by mutableStateOf("")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OutingGuidePanel(
    item: RecommendationItem,
    local: OutingGuide?,
    visitCity: String?,
    visitDistrict: String? = null,
    purposeHint: String? = null,
) {
    val context = LocalContext.current
    val city = item.city ?: visitCity
    val district = item.district ?: visitDistrict
    val place = item.placeName ?: local?.topic ?: item.mapKeyword ?: item.title
    val area = if (item.placeName == null) district else null
    val terms = listOfNotNull(city, area, place, purposeHint, "路线攻略").distinct().joinToString(" ").take(120)
    val query = GuideQuery(terms, city ?: item.placeName ?: "中国")
    val scope = rememberCoroutineScope()
    var results by remember(query) { mutableStateOf<List<GuideResult>?>(null) }
    var busy by remember(query) { mutableStateOf(false) }
    var configureSearch by remember { mutableStateOf(false) }
    var failedLink by rememberSaveable { mutableStateOf<String?>(null) }
    fun open(link: Uri) {
        if (!openExternal(context, link)) failedLink = link.toString()
    }
    fun openTravel(destination: String, region: String, mode: TravelMode) {
        if (!openExternal(context, route(destination, region, mode, inApp = true))) {
            open(route(destination, region, mode, inApp = false))
        }
    }
    fun search(key: String) {
        if (busy) return
        busy = true
        results = null
        scope.launch {
            try {
                val public = async { GuideSearch.publicGuides(query) }
                val shared = if (key.isNotBlank()) async { GuideSearch.webGuides(query, key) } else null
                results = listOf(public.await()) + shared?.await().orEmpty()
            } finally {
                busy = false
            }
        }
    }

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("地图攻略")
            MutedText(local?.transport ?: "先在地图上选定地点，再核对公交、步行或驾车路线。")
            local?.tip?.let { MutedText(it) }
            if (item.placeName != null && city != null) {
                val destination = item.mapKeyword ?: item.placeName
                MutedText("可以在地图里使用定位，或手动填写出发点。")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TravelMode.entries.forEach { mode ->
                        Secondary(mode.title, { openTravel(destination, city, mode) }, glyph = Glyph.Map)
                    }
                }
            }
        }
    }

    val socialRoutes = local?.socialRoutes.orEmpty()
    if (socialRoutes.isNotEmpty()) Panel(color = Lilac) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            SectionTitle("公开路线")
            socialRoutes.forEach { guide ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(guide.platform.title)
                    Text(guide.title, style = MaterialTheme.typography.titleMedium, color = Ink)
                    MutedText(guide.tip)
                    if (city != null && guide.stops.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            guide.stops.forEach { stop ->
                                Secondary(stop, { openTravel(stop, city, TravelMode.WALK) }, glyph = Glyph.Location)
                            }
                        }
                    }
                    TextButton(onClick = { open(Uri.parse(guide.url)) }) {
                        Text("打开${guide.platform.title}原帖")
                    }
                }
            }
        }
    }

    val food = local?.food.orEmpty()
    if (food.isNotEmpty()) Panel(color = Butter) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("顺路吃什么")
            food.forEach { dish ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(dish.name, style = MaterialTheme.typography.titleMedium, color = Ink)
                    MutedText(dish.description)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        TextButton(onClick = {
                            val term = listOfNotNull(city, item.placeName, dish.name).joinToString(" ")
                            open(Uri.parse("geo:0,0?q=${Uri.encode(term)}"))
                        }) { Text("地图找店") }
                        TextButton(onClick = { open(Uri.parse(dish.sourceUrl)) }) {
                            Text(dish.sourceLabel.ifBlank { "查看出处" })
                        }
                    }
                }
            }
        }
    }

    Panel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionTitle("更多攻略")
            local?.links.orEmpty().filterNot { link -> socialRoutes.any { it.url == link.url } }
                .forEach { link -> GuideLinkButton(link, ::open) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GuideSource.entries.forEach { source ->
                    Secondary("${source.title}搜索", {
                        val native = query.nativeSearchLink(source)
                        if (native == null || !openExternal(context, native)) open(query.browserLink(source))
                    })
                }
            }
            if (busy) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                    MutedText("正在搜索公开攻略…")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Secondary(if (searchKey.isEmpty()) "搜在线攻略" else "搜公开帖子", { search(searchKey) })
                    TextButton(onClick = { configureSearch = true }) {
                        Text(if (searchKey.isEmpty()) "接入全网检索" else "搜索配置")
                    }
                }
                if (searchKey.isEmpty() && results == null) {
                    MutedText("在线攻略来自维基导游。抖音和小红书可直接在各自平台搜索。")
                }
            }
            results?.forEach { section ->
                SectionTitle(section.title)
                if (section.links.isEmpty()) MutedText(section.problem ?: "这次没有找到公开结果。")
                section.links.forEach { link -> GuideLinkButton(link, ::open) }
            }
        }
    }

    if (configureSearch) SearchKeyDialog(searchKey) { newKey ->
        configureSearch = false
        if (newKey != null) {
            searchKey = newKey
            if (newKey.isNotBlank()) search(newKey) else results = null
        }
    }
    failedLink?.let { link ->
        AlertDialog(
            onDismissRequest = { failedLink = null },
            title = { Text("没有可打开链接的应用") },
            text = { Text("可以复制链接，稍后在浏览器里打开。") },
            confirmButton = {
                TextButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("攻略或路线链接", link))
                    failedLink = null
                }) { Text("复制链接") }
            },
            dismissButton = { TextButton(onClick = { failedLink = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun GuideLinkButton(link: GuideLink, open: (Uri) -> Unit) {
    TextButton(onClick = { open(Uri.parse(link.url)) }, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Text(link.title)
            MutedText(link.publisher)
        }
    }
}

@Composable
private fun SearchKeyDialog(previous: String, dismiss: (String?) -> Unit) {
    var value by remember { mutableStateOf(previous) }
    val token = value.trim()
    val valid = remember(token) { token.matches(Regex("[A-Za-z0-9_-]{10,160}")) }
    AlertDialog(
        onDismissRequest = { dismiss(null) },
        title = { Text("接入 Brave 全网搜索") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                MutedText("每次搜索分别查询全网、抖音和小红书，并使用你的 Brave API 配额。密钥在本次 App 运行期间可复用，也可以在这里随时清除。")
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.take(180) },
                    label = { Text("个人 API 密钥") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                )
                if (previous.isNotEmpty()) TextButton(onClick = { dismiss("") }) { Text("清除本次密钥") }
            }
        },
        confirmButton = { TextButton(onClick = { dismiss(token) }, enabled = valid) { Text("开始检索") } },
        dismissButton = { TextButton(onClick = { dismiss(null) }) { Text("取消") } },
    )
}

private fun route(destination: String, city: String, mode: TravelMode, inApp: Boolean): Uri {
    val target = if (inApp) Uri.Builder().scheme("baidumap").authority("map").appendPath("direction")
    else httpsUri("api.map.baidu.com", "direction").appendQueryParameter("output", "html")
    return target.appendQueryParameter("origin", "我的位置")
        .appendQueryParameter("destination", destination)
        .appendQueryParameter("region", city)
        .appendQueryParameter("mode", mode.parameter)
        .appendQueryParameter("src", if (inApp) "andr.trysomethingdifferent.outings" else "webapp.trysomethingdifferent.outings")
        .build()
}

private fun openExternal(context: Context, uri: Uri): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
