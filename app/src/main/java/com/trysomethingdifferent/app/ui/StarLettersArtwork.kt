package com.trysomethingdifferent.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope

internal data class LetterConstellation(
    val name: String,
    val message: String,
    val light: Color,
    val stars: List<Offset>,
    val lines: List<List<Int>>,
)

internal val letterConstellations = listOf(
    LetterConstellation(
        "寄月舟", "今晚的月色很慢，刚好够我们把话说完。", Color(0xFF89E7E1),
        listOf(Offset(.08f, .60f), Offset(.25f, .77f), Offset(.68f, .77f), Offset(.90f, .59f),
            Offset(.47f, .16f), Offset(.47f, .58f), Offset(.72f, .49f), Offset(.24f, .49f)),
        listOf(listOf(0, 1, 2, 3, 0), listOf(5, 4, 6, 7, 4)),
    ),
    LetterConstellation(
        "引潮鲸", "你走得再远，我也听得见那一点回声。", Color(0xFF8EC6FF),
        listOf(Offset(.07f, .46f), Offset(.23f, .28f), Offset(.47f, .28f), Offset(.69f, .45f),
            Offset(.86f, .22f), Offset(.94f, .44f), Offset(.75f, .57f), Offset(.53f, .73f),
            Offset(.25f, .70f), Offset(.21f, .45f), Offset(.48f, .86f)),
        listOf(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 0), listOf(7, 10, 8)),
    ),
    LetterConstellation(
        "雾里伞", "若你想歇一会儿，我把星光留在伞下。", Color(0xFFFFB2D4),
        listOf(Offset(.10f, .51f), Offset(.25f, .27f), Offset(.50f, .17f), Offset(.75f, .27f),
            Offset(.90f, .51f), Offset(.50f, .47f), Offset(.50f, .75f), Offset(.58f, .85f), Offset(.70f, .79f)),
        listOf(listOf(0, 1, 2, 3, 4, 5, 0), listOf(2, 5, 6, 7, 8)),
    ),
    LetterConstellation(
        "晚风翼", "愿你每一次启程，都有轻盈的归途。", Color(0xFFC3B1FF),
        listOf(Offset(.08f, .24f), Offset(.27f, .36f), Offset(.50f, .53f), Offset(.73f, .37f),
            Offset(.92f, .23f), Offset(.78f, .58f), Offset(.61f, .71f), Offset(.50f, .85f),
            Offset(.39f, .71f), Offset(.24f, .59f)),
        listOf(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 0), listOf(2, 7)),
    ),
    LetterConstellation(
        "微光灯", "等天暗下来，就让我的一点光陪你走。", Color(0xFFFFDB90),
        listOf(Offset(.35f, .23f), Offset(.50f, .10f), Offset(.65f, .23f), Offset(.27f, .33f),
            Offset(.72f, .33f), Offset(.77f, .79f), Offset(.23f, .79f), Offset(.50f, .46f),
            Offset(.59f, .64f), Offset(.41f, .64f)),
        listOf(listOf(0, 1, 2), listOf(3, 4, 5, 6, 3), listOf(7, 8, 9, 7)),
    ),
    LetterConstellation(
        "折页书", "我们把说不出口的话，先写给今晚。", Color(0xFFA5E4FF),
        listOf(Offset(.09f, .31f), Offset(.30f, .28f), Offset(.50f, .40f), Offset(.71f, .27f),
            Offset(.91f, .30f), Offset(.91f, .74f), Offset(.71f, .68f), Offset(.50f, .80f),
            Offset(.28f, .68f), Offset(.09f, .75f)),
        listOf(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 0), listOf(2, 7)),
    ),
    LetterConstellation(
        "听海螺", "今晚无事可赶，听一会儿海就很好。", Color(0xFFFFB49F),
        listOf(Offset(.32f, .82f), Offset(.12f, .58f), Offset(.15f, .31f), Offset(.37f, .15f),
            Offset(.67f, .19f), Offset(.87f, .40f), Offset(.75f, .68f), Offset(.51f, .70f),
            Offset(.38f, .52f), Offset(.47f, .37f), Offset(.64f, .44f), Offset(.62f, .55f)),
        listOf(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)),
    ),
    LetterConstellation(
        "银河花", "你抬头的时候，花和星星正一同醒来。", Color(0xFFBDECA7),
        listOf(Offset(.49f, .10f), Offset(.62f, .33f), Offset(.88f, .27f), Offset(.75f, .49f),
            Offset(.88f, .72f), Offset(.62f, .68f), Offset(.49f, .91f), Offset(.36f, .68f),
            Offset(.10f, .72f), Offset(.23f, .49f), Offset(.10f, .27f), Offset(.36f, .33f), Offset(.49f, .50f)),
        listOf(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 0)),
    ),
)

internal fun DrawScope.drawConstellation(constellation: LetterConstellation, lit: Boolean) {
    val scale = size.minDimension * .88f
    val origin = center - Offset(scale / 2f, scale / 2f)
    val points = constellation.stars.map { origin + it * scale }
    val color = constellation.light
    if (lit) {
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .26f), Color.Transparent), center, scale * .66f),
            radius = scale * .66f)
    }
    for (line in constellation.lines) {
        for (index in 1 until line.size) {
            val start = points[line[index - 1]]
            val end = points[line[index]]
            if (lit) drawLine(color.copy(alpha = .21f), start, end, strokeWidth = scale * .085f, cap = StrokeCap.Round)
            drawLine(color.copy(alpha = if (lit) .88f else .67f), start, end, strokeWidth = scale * .024f, cap = StrokeCap.Round)
        }
    }
    points.forEachIndexed { index, point ->
        if (lit && (index == 0 || index == points.lastIndex)) {
            drawLetterSpark(point, scale * .065f, color)
        } else {
            drawCircle(color, radius = scale * .031f, center = point)
        }
    }
}

internal fun DrawScope.drawLetterSpark(point: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(point.x, point.y - radius)
        lineTo(point.x + radius * .24f, point.y - radius * .24f)
        lineTo(point.x + radius * .72f, point.y)
        lineTo(point.x + radius * .24f, point.y + radius * .24f)
        lineTo(point.x, point.y + radius)
        lineTo(point.x - radius * .24f, point.y + radius * .24f)
        lineTo(point.x - radius * .72f, point.y)
        lineTo(point.x - radius * .24f, point.y - radius * .24f)
        close()
    }
    drawPath(path, color)
}
