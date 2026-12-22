package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.trysomethingdifferent.app.R

internal val Glyph.categoryTint: Color
    get() = when (this) {
        Glyph.Food -> Salmon
        Glyph.Drink -> Color(0xFFFFE2E8)
        Glyph.Weekend -> Mint
        Glyph.Game -> Color(0xFFE9E4FF)
        else -> Mist
    }

@Composable
internal fun CategoryArt(kind: Glyph, modifier: Modifier = Modifier) {
    val image = when (kind) {
        Glyph.Food -> R.drawable.art_meal
        Glyph.Drink -> R.drawable.art_drink
        Glyph.Weekend -> R.drawable.art_weekend
        Glyph.Game -> R.drawable.art_game
        else -> return Mark(kind, modifier)
    }
    Image(painterResource(image), contentDescription = null, modifier = modifier)
}
