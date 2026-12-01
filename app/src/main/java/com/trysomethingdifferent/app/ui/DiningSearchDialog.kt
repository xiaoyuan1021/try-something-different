package com.trysomethingdifferent.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.trysomethingdifferent.app.data.FoodCategory

@Composable
internal fun DiningSearchDialog(brand: String?, city: String?, category: FoodCategory, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val subject = brand ?: if (category == FoodCategory.MEAL) "餐饮" else category.label
    val query = listOfNotNull(city, subject, "团购").joinToString(" ")
    var status by remember { mutableStateOf("") }
    fun visit(link: String) {
        if (!openLink(context, link)) status = "暂时打不开链接，可以复制关键词后到平台搜索。"
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("查附近团购") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(query)
            MutedText("选择具体门店后，核对整份售价、有效期和加价项目。")
            Secondary("在抖音搜套餐", { visit("https://www.douyin.com/search/${Uri.encode(query)}") })
            Secondary("打开美团美食团购入口", { visit("https://i.meituan.com/mttouch/page/category") })
            Secondary("在高德查门店团购", {
                val link = Uri.parse("https://uri.amap.com/search").buildUpon().appendQueryParameter("keyword", subject)
                if (city != null) link.appendQueryParameter("city", city)
                visit(link.build().toString())
            })
            TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("团购关键词", query))
                status = "关键词已复制，可到美团或支付宝口碑搜索。"
            }) { Text("复制关键词") }
            if (status.isNotEmpty()) MutedText(status)
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } })
}
