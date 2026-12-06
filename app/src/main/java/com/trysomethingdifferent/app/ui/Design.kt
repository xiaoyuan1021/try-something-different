package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val Paper = Color(0xFFFAF7EF)
internal val WhitePaper = Color(0xFFFFFDF7)
internal val Ink = Color(0xFF271D2C)
internal val Muted = Color(0xFF6D626D)
internal val Line = Color(0xFFE4DDD8)
internal val Plum = Color(0xFF402548)
internal val PlumDark = Color(0xFF2D1735)
internal val Lilac = Color(0xFFEDE2F4)
internal val Citrus = Color(0xFFF4DE72)
internal val Butter = Color(0xFFF8EABB)
internal val Salmon = Color(0xFFF6C8B3)
internal val Mint = Color(0xFFDBE8D7)
internal val Spruce = Color(0xFF283E2E)
internal val Berry = Color(0xFF893E70)
internal val Corner = RoundedCornerShape(22.dp)

@Composable
internal fun DifferentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Plum,
            onPrimary = Color.White,
            primaryContainer = Lilac,
            onPrimaryContainer = Ink,
            secondary = Berry,
            background = Paper,
            onBackground = Ink,
            surface = WhitePaper,
            onSurface = Ink,
            surfaceVariant = Lilac,
            onSurfaceVariant = Muted,
            outline = Line,
        ),
        typography = Typography(
            headlineLarge = TextStyle(fontWeight = FontWeight.Black, fontSize = 35.sp, lineHeight = 44.sp, letterSpacing = (-0.8).sp),
            headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 37.sp, letterSpacing = (-0.35).sp),
            titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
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

internal enum class Glyph {
    Arrow, Back, Home, History, Settings, Food, Drink, Weekend, Game, Spark, Crown, Time, Money, Map, Check, Refresh, Share, Filter, Copy, Location, Close,
}

@Composable
internal fun Mark(kind: Glyph, modifier: Modifier = Modifier, color: Color = Ink) {
    Canvas(modifier.size(22.dp)) {
        val unit = minOf(size.width, size.height) / 24f
        fun at(x: Float, y: Float) = Offset(x * unit + (size.width - 24 * unit) / 2, y * unit + (size.height - 24 * unit) / 2)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 1.7f) {
            drawLine(color, at(x1, y1), at(x2, y2), width * unit, StrokeCap.Round)
        }
        fun route(vararg coords: Float, closed: Boolean = false) {
            val path = Path().apply {
                val start = at(coords[0], coords[1]); moveTo(start.x, start.y)
                for (i in 2 until coords.size step 2) {
                    val point = at(coords[i], coords[i + 1]); lineTo(point.x, point.y)
                }
                if (closed) close()
            }
            drawPath(path, color, style = Stroke(1.7f * unit, cap = StrokeCap.Round))
        }
        fun circle(x: Float, y: Float, radius: Float, solid: Boolean = false) {
            if (solid) drawCircle(color, radius * unit, at(x, y))
            else drawCircle(color, radius * unit, at(x, y), style = Stroke(1.7f * unit))
        }
        when (kind) {
            Glyph.Crown -> {
                route(3f, 7f, 8f, 11.5f, 12f, 4f, 16f, 11.5f, 21f, 7f, 18.5f, 17f, 5.5f, 17f, closed = true)
                line(6.5f, 20f, 17.5f, 20f, 2f)
            }
            Glyph.Arrow -> { line(4f, 12f, 20f, 12f); route(14f, 6f, 20f, 12f, 14f, 18f) }
            Glyph.Back -> { line(4f, 12f, 20f, 12f); route(10f, 6f, 4f, 12f, 10f, 18f) }
            Glyph.Home -> { route(3f, 11f, 12f, 3.5f, 21f, 11f); route(5.5f, 10f, 5.5f, 20.5f, 10f, 20.5f, 10f, 15f, 14f, 15f, 14f, 20.5f, 18.5f, 20.5f, 18.5f, 10f) }
            Glyph.History -> { circle(12f, 12f, 8.5f); route(12f, 7f, 12f, 12.5f, 16f, 14.5f) }
            Glyph.Settings -> {
                line(4f, 6f, 20f, 6f); line(4f, 12f, 20f, 12f); line(4f, 18f, 20f, 18f)
                circle(9f, 6f, 2.1f, true); circle(15f, 12f, 2.1f, true); circle(7f, 18f, 2.1f, true)
            }
            Glyph.Food -> {
                line(3f, 11f, 21f, 11f); route(4f, 11f, 5.5f, 16f, 8.5f, 18f, 15.5f, 18f, 18.5f, 16f, 20f, 11f)
                line(8f, 21f, 16f, 21f); line(8f, 7f, 15f, 3f); line(12f, 8.5f, 20f, 4f)
            }
            Glyph.Drink -> {
                line(5f, 8f, 19f, 8f)
                route(6f, 8f, 8f, 21f, 16f, 21f, 18f, 8f)
                route(12f, 15f, 14f, 4f, 18f, 3f)
                line(7f, 13f, 17f, 13f)
            }
            Glyph.Weekend -> {
                route(3f, 17f, 9.5f, 8.5f, 13f, 13.5f, 15.5f, 10.5f, 21f, 17f, closed = true)
                circle(17.5f, 5.7f, 2.3f); line(2.5f, 20.5f, 21.5f, 20.5f)
            }
            Glyph.Game -> {
                route(12f, 2.5f, 21.5f, 8f, 21.5f, 16f, 12f, 21.5f, 2.5f, 16f, 2.5f, 8f, closed = true)
                route(2.5f, 8f, 12f, 13.5f, 21.5f, 8f); line(12f, 13.5f, 12f, 21.5f)
                circle(12f, 8f, 1f, true); circle(7f, 14.2f, .9f, true); circle(17f, 14.2f, .9f, true)
            }
            Glyph.Spark -> route(12f, 2.5f, 14.8f, 9.2f, 21.5f, 12f, 14.8f, 14.8f, 12f, 21.5f, 9.2f, 14.8f, 2.5f, 12f, 9.2f, 9.2f, closed = true)
            Glyph.Time -> { circle(12f, 12f, 8.5f); route(12f, 7f, 12f, 12f, 15.5f, 14.2f) }
            Glyph.Money -> { circle(12f, 12f, 8.5f); route(8.5f, 8f, 12f, 12f, 15.5f, 8f); line(9f, 12f, 15f, 12f); line(9f, 15f, 15f, 15f); line(12f, 12f, 12f, 17f) }
            Glyph.Map -> { route(3f, 5.5f, 9f, 3f, 15f, 6f, 21f, 3.5f, 21f, 18.5f, 15f, 21f, 9f, 18f, 3f, 20.5f, closed = true); line(9f, 3f, 9f, 18f); line(15f, 6f, 15f, 21f) }
            Glyph.Check -> route(4.5f, 12.5f, 9.5f, 17.5f, 19.5f, 7f)
            Glyph.Refresh -> { drawArc(color, 35f, 280f, false, at(4f, 4f), Size(16f * unit, 16f * unit), style = Stroke(1.7f * unit, cap = StrokeCap.Round)); route(20f, 4.5f, 20f, 10.5f, 14f, 10.5f) }
            Glyph.Share -> { route(7f, 10f, 4f, 10f, 4f, 21f, 20f, 21f, 20f, 10f, 17f, 10f); line(12f, 2.5f, 12f, 15f); route(8f, 6.5f, 12f, 2.5f, 16f, 6.5f) }
            Glyph.Filter -> { route(3f, 5f, 21f, 5f, 14.5f, 12.5f, 14.5f, 18f, 9.5f, 20f, 9.5f, 12.5f, closed = true) }
            Glyph.Copy -> { route(7f, 16f, 3.5f, 16f, 3.5f, 3.5f, 16f, 3.5f, 16f, 7f); route(8f, 8f, 20.5f, 8f, 20.5f, 20.5f, 8f, 20.5f, closed = true) }
            Glyph.Location -> { route(12f, 21f, 6f, 14f, 5f, 9f, 7.4f, 5f, 12f, 3f, 16.6f, 5f, 19f, 9f, 18f, 14f, closed = true); circle(12f, 9.8f, 2.2f) }
            Glyph.Close -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
        }
    }
}

@Composable
internal fun Eyebrow(text: String, color: Color = Berry) {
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
    color: Color = Plum,
    foreground: Color = Color.White,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 52.dp),
        shape = RoundedCornerShape(15.dp),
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
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            Mark(glyph, Modifier.size(18.dp), Plum); Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Plum)
    }
}

@Composable
internal fun Tag(text: String, glyph: Glyph? = null, color: Color = WhitePaper) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(color).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (glyph != null) Mark(glyph, Modifier.size(15.dp), Plum)
        Text(text, style = MaterialTheme.typography.labelMedium, color = Plum)
    }
}

@Composable
internal fun Choice(text: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier.defaultMinSize(minHeight = 48.dp).clip(shape)
            .background(if (isSelected) Plum else WhitePaper)
            .border(1.dp, if (isSelected) Plum else Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (isSelected) Color.White else Ink, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun RowScope.GlyphTile(
    title: String,
    description: String,
    glyph: Glyph,
    color: Color,
    onClick: () -> Unit,
) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(17.dp)).background(color)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 15.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Mark(glyph, Modifier.size(25.dp), Plum)
            Mark(Glyph.Arrow, Modifier.size(18.dp), Plum)
        }
        Text(title, color = PlumDark, style = MaterialTheme.typography.titleMedium)
        Text(description, color = PlumDark, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun HeroArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = minOf(size.width / 170f, size.height / 220f)
        val start = Offset(size.width - 170f * u, (size.height - 220f * u) / 2)
        fun at(x: Float, y: Float) = start + Offset(x * u, y * u)
        fun polygon(color: Color, vararg coordinates: Float) {
            val path = Path().apply {
                val first = at(coordinates[0], coordinates[1]); moveTo(first.x, first.y)
                for (index in 2 until coordinates.size step 2) {
                    val next = at(coordinates[index], coordinates[index + 1]); lineTo(next.x, next.y)
                }
                close()
            }
            drawPath(path, color)
        }
        fun spark(x: Float, y: Float, radius: Float, color: Color) {
            polygon(color, x, y - radius, x + radius * .18f, y - radius * .18f, x + radius, y, x + radius * .18f, y + radius * .18f, x, y + radius, x - radius * .18f, y + radius * .18f, x - radius, y, x - radius * .18f, y - radius * .18f)
        }
        drawCircle(Color(0xFF47294F), 92f * u, at(115f, 112f))
        drawCircle(Color(0xFF604269), 76f * u, at(116f, 110f), style = Stroke(1f * u))
        drawCircle(Color(0xFF604269), 63f * u, at(116f, 110f), style = Stroke(.8f * u))
        drawCircle(Color(0xFF604269), 50f * u, at(116f, 110f), style = Stroke(.8f * u))
        polygon(Color(0xFF705174), 65f, 153f, 121f, 153f, 164f, 192f, 106f, 193f)
        polygon(Color(0xFFBE9CC7), 66f, 69f, 121f, 69f, 121f, 155f, 66f, 155f)
        polygon(Color(0xFF33213A), 71f, 74f, 116f, 74f, 116f, 154f, 71f, 154f)
        drawRect(Brush.verticalGradient(listOf(Color(0xFFEBA985), Color(0xFFF8DB9F)), startY = at(71f, 74f).y, endY = at(71f, 154f).y), at(71f, 74f), Size(45f * u, 80f * u))
        drawCircle(Color(0xFFFFE8AC), 12f * u, at(99f, 100f))
        polygon(Color(0xFFC67583), 71f, 132f, 92f, 116f, 116f, 135f, 116f, 154f, 71f, 154f)
        polygon(Color(0xFFAA86BB), 71f, 75f, 98f, 60f, 98f, 169f, 71f, 154f)
        polygon(Color(0xFFD1AFD8), 75f, 77f, 94f, 67f, 94f, 160f, 75f, 150f)
        drawCircle(Plum, 2.4f * u, at(90f, 115f))
        spark(139f, 54f, 15f, Citrus)
        spark(146f, 121f, 9f, Color(0xFFF8CEAE))
        spark(53f, 52f, 7f, Color(0xFFE2C4E3))
        spark(41f, 167f, 11f, Color(0xFFE2C4E3))
        drawCircle(Color(0xFFDAB3E0), 1.8f * u, at(126f, 35f))
        drawCircle(Color(0xFFDAB3E0), 2.2f * u, at(155f, 139f))
    }
}
