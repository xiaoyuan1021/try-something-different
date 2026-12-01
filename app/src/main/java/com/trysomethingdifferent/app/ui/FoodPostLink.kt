package com.trysomethingdifferent.app.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private data class FoodPost(val videoId: String, val subject: String)

// These public originals are references for the dish. Prices in past posts do not feed the menu.
private val foodPosts = mapOf(
    "chain_guming_cheese_grape" to FoodPost("7505965880725196084", "古茗超A芝士葡萄"),
    "chain_chagee_boya" to FoodPost("7708580728682954331", "大朗门店的伯牙绝弦"),
    "chain_coco_pearl_milk_tea" to FoodPost("7670494575114528422", "CoCo 步行街门店饮品合集"),
    "chain_mixue_lemonade" to FoodPost("7413668937520434495", "蜜雪冰城冰鲜柠檬水"),
    "chain_luckycup_green_grape_iced_coffee" to FoodPost("7710815720838257835", "幸运咖青提冰萃咖"),
    "chain_luckycup_guava_iced_latte" to FoodPost("7624473741791120683", "幸运咖芭乐冰拿铁"),
    "chain_shaxian_noodles" to FoodPost("7613814953767134385", "面滋初门店的沙县拌面"),
    "chain_shaxian_wonton" to FoodPost("7709769296189522843", "沙县馄饨与蒸饺套餐"),
)

@Composable
internal fun FoodPostLink(itemId: String) {
    val post = foodPosts[itemId] ?: return
    val context = LocalContext.current
    var failed by remember(itemId) { mutableStateOf(false) }
    val url = "https://www.douyin.com/video/${post.videoId}"
    TextButton(onClick = { failed = !openLink(context, url) }) {
        Text("抖音原帖 · ${post.subject}")
    }
    if (failed) MutedText("暂时无法打开抖音原帖。")
}
