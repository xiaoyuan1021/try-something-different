package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class Glyph {
    Arrow, Back, Home, History, Settings, Food, Drink, Weekend, Game, Spark, Crown, Time, Money, Map, Check, Refresh, Share, Filter, Copy, Location, Close,
    Search, Bookmark, Bookmarked, Shuffle, Chevron, Ticket,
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
            drawPath(path, color, style = Stroke(1.7f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        fun circle(x: Float, y: Float, radius: Float, solid: Boolean = false) {
            if (solid) drawCircle(color, radius * unit, at(x, y))
            else drawCircle(color, radius * unit, at(x, y), style = Stroke(1.7f * unit))
        }
        when (kind) {
            Glyph.Chevron -> route(9f, 5.5f, 15.5f, 12f, 9f, 18.5f)
            Glyph.Search -> { circle(10.6f, 10.6f, 7f); line(15.6f, 15.6f, 21f, 21f, 2f) }
            Glyph.Ticket -> {
                route(3f, 5f, 21f, 5f, 21f, 9f, 18.5f, 11f, 18.5f, 13f, 21f, 15f, 21f, 19f,
                    3f, 19f, 3f, 15f, 5.5f, 13f, 5.5f, 11f, 3f, 9f, closed = true)
                line(13f, 8.5f, 13f, 10f); line(13f, 14f, 13f, 15.5f)
            }
            Glyph.Bookmark, Glyph.Bookmarked -> {
                val mark = Path().apply {
                    moveTo(at(5f, 21f).x, at(5f, 21f).y)
                    for ((x, y) in listOf(5f to 4.5f, 6.5f to 3f, 17.5f to 3f, 19f to 4.5f, 19f to 21f, 12f to 16.5f)) {
                        val point = at(x, y)
                        lineTo(point.x, point.y)
                    }
                    close()
                }
                if (kind == Glyph.Bookmarked) drawPath(mark, color)
                drawPath(mark, color, style = Stroke(1.7f * unit, join = StrokeJoin.Round))
            }
            Glyph.Shuffle -> {
                route(3f, 6f, 6f, 6f, 8.5f, 8.5f)
                route(15f, 15f, 18f, 18f, 21f, 18f); route(18f, 15f, 21f, 18f, 18f, 21f)
                route(3f, 18f, 6f, 18f, 17f, 6f, 21f, 6f); route(18f, 3f, 21f, 6f, 18f, 9f)
            }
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
