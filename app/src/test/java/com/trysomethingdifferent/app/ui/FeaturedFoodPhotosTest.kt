package com.trysomethingdifferent.app.ui

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeaturedFoodPhotosTest {
    @Test
    fun indexUsesExactIdsAndKeepsSocialSourcesInManifestOrder() {
        val brand = ref("brand", FeaturedFoodSource.BRAND, "meal", "meal_combo")
        val first = ref("first", FeaturedFoodSource.XIAOHONGSHU, "meal", "meal")
        val second = ref("second", FeaturedFoodSource.DOUYIN, "meal")
        val third = ref("third", FeaturedFoodSource.DOUYIN, "meal")
        val result = indexFeaturedFoodPhotos(listOf(brand, first, second, third))
        assertEquals(listOf(first, second, third, brand), result["meal"])
        assertEquals(listOf(brand), result["meal_combo"])
        assertNull(result["meal_other"])
    }

    @Test
    fun triesTheNextSourceAfterAFailedDownload() = runBlocking {
        val social = ref("social", FeaturedFoodSource.XIAOHONGSHU, "meal")
        val brand = ref("brand", FeaturedFoodSource.BRAND, "meal")
        val candidates = indexFeaturedFoodPhotos(listOf(brand, social)).getValue("meal")
        val tried = mutableListOf<FeaturedFoodPhotoRef>()
        val loaded = firstFeaturedFoodPhoto(candidates) { photo ->
            tried.add(photo)
            if (photo == brand) "brand bitmap" else null
        }
        assertEquals(listOf(social, brand), tried)
        assertEquals(brand to "brand bitmap", loaded)
        val offline = firstFeaturedFoodPhoto<String>(candidates) { null }?.second ?: "offline bitmap"
        assertEquals("offline bitmap", offline)
    }

    @Test
    fun keepsTheSuccessfulSocialImageAndItsSourceTogether() = runBlocking {
        val social = ref("social", FeaturedFoodSource.DOUYIN, "meal")
        val brand = ref("brand", FeaturedFoodSource.BRAND, "meal")
        val loaded = firstFeaturedFoodPhoto(listOf(social, brand)) { photo ->
            assertEquals(social, photo)
            "social bitmap"
        }
        assertEquals(social to "social bitmap", loaded)
        assertEquals("抖音实拍", loaded?.first?.source?.badge)
    }

    @Test
    fun skipsRowsWithMissingAttributionOrUnsafeUrlsAndDoesNotLoadAnEmptyIndex() = runBlocking {
        val photo = ref("example", FeaturedFoodSource.BRAND, "meal")
        val rows = listOf(
            photo.copy(author = ""),
            photo.copy(subject = ""),
            photo.copy(itemIds = emptyList()),
            photo.copy(imageUrl = "http://cdn.brand.example/example.jpg"),
            photo.copy(imageUrl = "https://user:secret@cdn.brand.example/example.jpg"),
            photo.copy(imageUrl = "https://127.0.0.1/example.jpg"),
            photo.copy(sourceUrl = "/example"),
        )
        assertEquals(emptyMap<String, List<FeaturedFoodPhotoRef>>(), indexFeaturedFoodPhotos(rows))
        assertEquals(emptyMap<String, List<FeaturedFoodPhotoRef>>(), indexFeaturedFoodPhotos(emptyList()))
        assertNull(firstFeaturedFoodPhoto<String>(emptyList()) { error("empty index triggered a request") })
    }

    @Test
    fun permitsBinaryPhotoDownloadsWithoutTreatingAnHtmlResponseAsAPhoto() {
        assertTrue(supportsFeaturedFoodMediaType("application/octet-stream"))
        assertTrue(supportsFeaturedFoodMediaType("Image/JPEG"))
        assertFalse(supportsFeaturedFoodMediaType("text/html; charset=UTF-8"))
        assertFalse(supportsFeaturedFoodMediaType(null))
    }

    private fun ref(name: String, source: FeaturedFoodSource, vararg ids: String) = FeaturedFoodPhotoRef(
        itemIds = ids.toList(),
        subject = "单品",
        source = source,
        author = "作者",
        sourceUrl = "https://brand.example/menu/$name",
        imageUrl = "https://cdn.brand.example/$name.jpg",
    )
}
