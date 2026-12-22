package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Paper = Color(0xFFF8F9F4)
internal val WhitePaper = Color.White
internal val Ink = Color(0xFF142F27)
internal val Muted = Color(0xFF566B63)
internal val Line = Color(0xFFDDE6DE)
internal val Forest = Color(0xFF145844)
internal val Pine = Color(0xFF102F28)
internal val Mist = Color(0xFFE2F2E8)
internal val Citrus = Color(0xFFFFE484)
internal val Butter = Color(0xFFFFF0C4)
internal val Salmon = Color(0xFFFFE2D1)
internal val Mint = Color(0xFFD4EEDF)
internal val Spruce = Color(0xFF164A3A)
internal val Leaf = Color(0xFF23684C)
internal val Corner = RoundedCornerShape(20.dp)

@Composable
internal fun DifferentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Forest,
            onPrimary = Color.White,
            primaryContainer = Mist,
            onPrimaryContainer = Ink,
            secondary = Leaf,
            background = Paper,
            onBackground = Ink,
            surface = WhitePaper,
            onSurface = Ink,
            surfaceVariant = Mist,
            onSurfaceVariant = Muted,
            outline = Color(0xFF798C83),
            outlineVariant = Line,
            surfaceContainer = Paper,
            surfaceContainerHigh = WhitePaper,
            surfaceContainerHighest = Mist,
            secondaryContainer = Mint,
            onSecondaryContainer = Ink,
            inverseSurface = Pine,
            inverseOnSurface = WhitePaper,
            inversePrimary = Citrus,
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontWeight = FontWeight.Black, fontSize = 35.sp, lineHeight = 44.sp, letterSpacing = (-0.8).sp),
            headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 37.sp, letterSpacing = (-0.35).sp),
            titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
            titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 27.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
            bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
            labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
        ),
        content = content,
    )
}

@Composable
internal fun Eyebrow(text: String, color: Color = Leaf) {
    Text(text, color = color, style = MaterialTheme.typography.labelMedium, letterSpacing = 0.7.sp)
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = Ink)
}

@Composable
internal fun MutedText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = Muted)
}

@Composable
internal fun Panel(
    modifier: Modifier = Modifier,
    color: Color = WhitePaper,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = color,
        contentColor = Ink,
        shape = Corner,
        border = if (color == WhitePaper) androidx.compose.foundation.BorderStroke(1.dp, Line) else null,
        content = content,
    )
}

@Composable
internal fun Primary(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    color: Color = Forest,
    foreground: Color = Color.White,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 52.dp),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = foreground),
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (glyph != null) {
            Spacer(Modifier.width(8.dp)); Mark(glyph, Modifier.size(18.dp), foreground)
        }
    }
}

@Composable
internal fun Secondary(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
) {
    Row(
        modifier.defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(28.dp))
            .border(1.dp, Line, RoundedCornerShape(28.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            Mark(glyph, Modifier.size(18.dp), Forest); Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Forest)
    }
}

@Composable
internal fun Tag(text: String, glyph: Glyph? = null, color: Color = WhitePaper) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(color).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (glyph != null) Mark(glyph, Modifier.size(15.dp), Forest)
        Text(text, style = MaterialTheme.typography.labelMedium, color = Forest)
    }
}

@Composable
internal fun Choice(text: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier.defaultMinSize(minHeight = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(vertical = 4.dp).clip(shape)
            .background(if (isSelected) Forest else WhitePaper)
            .border(1.dp, if (isSelected) Forest else Line, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (isSelected) Color.White else Ink, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}
