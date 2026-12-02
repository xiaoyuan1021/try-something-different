package com.trysomethingdifferent.shared

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
import platform.posix.memcpy
import org.jetbrains.skia.Image as SkiaImage

private const val HistoryKey = "menu.choiceHistory.v1"

private data class BundledCatalogs(val menu: FoodCatalog, val outings: OutingCatalog?)

fun MainViewController(): UIViewController = ComposeUIViewController {
    val catalogs by produceState<Result<BundledCatalogs>?>(null) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val menu = parseFoodCatalog(
                    bundledBytes("chain-menu.json").decodeToString(),
                    bundledBytes("verified-food-photos.json").decodeToString(),
                    bundledBytes("menu-sheets.json").decodeToString(),
                )
                val outings = runCatching {
                    parseOutingCatalog(
                        bundledBytes("content.json").decodeToString(),
                        bundledBytes("outing-guides.json").decodeToString(),
                    )
                }.getOrNull()
                BundledCatalogs(menu, outings)
            }
        }
    }

    val loaded = catalogs?.getOrNull()
    if (loaded != null) {
        val defaults = NSUserDefaults.standardUserDefaults
        val initialHistory = remember { decodeChoiceHistory(defaults.stringForKey(HistoryKey)) }
        MenuApp(
            catalog = loaded.menu,
            outings = loaded.outings,
            initialHistory = initialHistory,
            saveHistory = { ids -> defaults.setObject(encodeChoiceHistory(ids), forKey = HistoryKey) },
            photo = { path, modifier -> BundlePhoto(path, modifier) },
        )
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (catalogs == null) CircularProgressIndicator() else Text("离线菜单资源读取失败")
        }
    }
}

@Composable
private fun BundlePhoto(path: String, modifier: Modifier) = key(path) {
    val image by produceState<Result<ImageBitmap>?>(null) {
        value = withContext(Dispatchers.Default) {
            runCatching { SkiaImage.makeFromEncoded(bundledBytes(path)).toComposeImageBitmap() }
        }
    }
    val bitmap = image?.getOrNull()
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = modifier.testTag("loadedBundleImage"),
            contentScale = ContentScale.Fit)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            if (image == null) CircularProgressIndicator() else Text("图片读取失败")
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun bundledBytes(relativePath: String): ByteArray {
    val resourceRoot = requireNotNull(NSBundle.mainBundle.resourcePath)
    val data = requireNotNull(NSFileManager.defaultManager.contentsAtPath("$resourceRoot/$relativePath")) {
        "Missing bundled resource: $relativePath"
    }
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    return bytes
}
