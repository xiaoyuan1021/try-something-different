package com.trysomethingdifferent.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform

internal data class TeaStage(val name: String, val light: Color, val dark: Color)

internal val teaStages = listOf(
    TeaStage("嫩茶芽", Color(0xFFEFF9C6), Color(0xFF9FD494)),
    TeaStage("茉莉茶包", Color(0xFFFFF4C6), Color(0xFFE0C092)),
    TeaStage("琥珀红茶", Color(0xFFFFE7AF), Color(0xFFF2A86E)),
    TeaStage("柠檬绿茶", Color(0xFFF6F8AA), Color(0xFFC5D96E)),
    TeaStage("珍珠奶茶", Color(0xFFFFDEC0), Color(0xFFD99D80)),
    TeaStage("草莓乳茶", Color(0xFFFEE3E8), Color(0xFFEAA0AD)),
    TeaStage("抹茶拿铁", Color(0xFFDAF1C9), Color(0xFF7BB394)),
    TeaStage("葡萄冰沙", Color(0xFFF0E2FA), Color(0xFFB19ACF)),
    TeaStage("桂花乌龙", Color(0xFFFAF4B9), Color(0xFFD7AA45)),
    TeaStage("云顶奶盖", Color(0xFFD8F2EF), Color(0xFF7FBEC3)),
    TeaStage("星光茶盏", Color(0xFFB0AFEC), Color(0xFF5B5693)),
    TeaStage("月桂茶壶", Color(0xFFD2EFF9), Color(0xFF6591B6)),
)

private val porcelain = Color(0xFFFFF5DE)
private val warmGold = Color(0xFFFBB64F)
private val teaInk = Color(0xFF47343E)

private fun teaStageIndex(value: Int): Int = (Integer.numberOfTrailingZeros(value) - 1).coerceAtLeast(0)

internal fun teaName(value: Int): String {
    val index = teaStageIndex(value)
    return teaStages.getOrNull(index)?.name ?: "星藏茶席·第${index + 1}阶"
}

@Composable
internal fun TeaTilePreview(value: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawTeaTile(value, center, size.minDimension) }
}

internal fun DrawScope.drawTeaTile(value: Int, center: Offset, edge: Float, zoom: Float = 1f) {
    val index = teaStageIndex(value)
    val stage = teaStages.getOrElse(index) { teaStages.last() }
    val factor = edge * zoom / 96f
    withTransform({
        translate(center.x - 48f * factor, center.y - 48f * factor)
        scale(factor, factor, Offset.Zero)
    }) {
        val panel = Size(96f, 96f)
        val corner = CornerRadius(15f)
        drawRoundRect(
            Brush.linearGradient(listOf(stage.light, stage.dark), start = Offset.Zero, end = Offset(87f, 95f)),
            size = panel, cornerRadius = corner,
        )
        drawCircle(Color.White.copy(alpha = 0.20f), 33f, Offset(46f, 42f))
        drawOval(teaInk.copy(alpha = 0.15f), Offset(19f, 76f), Size(58f, 9f))
        when (index) {
            0 -> teaLeaves()
            1 -> teaBag()
            2 -> amberTea()
            3 -> lemonTea()
            4 -> pearlTea()
            5 -> strawberryTea()
            6 -> matcha()
            7 -> grapeIce()
            8 -> osmanthus()
            9 -> cloudTea()
            10 -> starTea()
            else -> moonPot(index)
        }
        drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(1f, 1f), Size(94f, 94f), corner, style = Stroke(1.25f))
    }
}

private fun DrawScope.shape(color: Color, build: Path.() -> Unit) {
    drawPath(Path().apply(build), color)
}

private fun DrawScope.leaf(x: Float, y: Float, width: Float, height: Float, green: Color) {
    shape(green) {
        moveTo(x, y)
        cubicTo(x + width * 0.25f, y - height, x + width * 0.8f, y - height, x + width, y - height * 0.84f)
        cubicTo(x + width * 0.84f, y - height * 0.15f, x + width * 0.38f, y + height * 0.12f, x, y)
        close()
    }
    drawLine(porcelain.copy(alpha = 0.72f), Offset(x, y), Offset(x + width * 0.76f, y - height * 0.62f), 2f, StrokeCap.Round)
}

private fun DrawScope.sparkle(x: Float, y: Float, radius: Float, color: Color = porcelain) {
    shape(color) {
        moveTo(x, y - radius)
        quadraticTo(x + radius * 0.18f, y - radius * 0.2f, x + radius, y)
        quadraticTo(x + radius * 0.18f, y + radius * 0.2f, x, y + radius)
        quadraticTo(x - radius * 0.18f, y + radius * 0.2f, x - radius, y)
        quadraticTo(x - radius * 0.18f, y - radius * 0.2f, x, y - radius)
        close()
    }
}

private fun DrawScope.petals(x: Float, y: Float, radius: Float, color: Color = porcelain) {
    drawCircle(color, radius, Offset(x - radius * 0.65f, y))
    drawCircle(color, radius, Offset(x + radius * 0.65f, y))
    drawCircle(color, radius, Offset(x, y - radius * 0.65f))
    drawCircle(color, radius, Offset(x, y + radius * 0.65f))
    drawCircle(warmGold, radius * 0.60f, Offset(x, y))
}

private fun DrawScope.teaLeaves() {
    drawLine(Color(0xFF3C6A3F), Offset(34f, 78f), Offset(54f, 45f), 4f, StrokeCap.Round)
    leaf(44f, 60f, -29f, 31f, Color(0xFF528C48))
    leaf(46f, 57f, 37f, 41f, Color(0xFF367D50))
    leaf(38f, 71f, 34f, 19f, Color(0xFF83B450))
    sparkle(29f, 22f, 5f)
    drawCircle(Color.White.copy(alpha = 0.75f), 2.4f, Offset(66f, 50f))
}

private fun DrawScope.teaBag() {
    val line = Path().apply {
        moveTo(48f, 24f)
        cubicTo(49f, 10f, 71f, 12f, 73f, 28f)
        lineTo(74f, 41f)
    }
    drawPath(line, Color(0xFF986A47), style = Stroke(2.6f, cap = StrokeCap.Round))
    shape(porcelain) {
        moveTo(33f, 24f)
        lineTo(53f, 24f)
        lineTo(63f, 37f)
        lineTo(63f, 72f)
        quadraticTo(62f, 78f, 55f, 78f)
        lineTo(30f, 78f)
        quadraticTo(23f, 78f, 23f, 70f)
        lineTo(23f, 37f)
        close()
    }
    drawRoundRect(Color(0xFFDDB685), Offset(25f, 58f), Size(36f, 17f), CornerRadius(6f))
    drawRoundRect(Color(0xFF728A4B), Offset(65f, 35f), Size(18f, 20f), CornerRadius(4f))
    petals(74f, 45f, 3.2f)
    drawCircle(Color(0xFFA17D53), 2f, Offset(48f, 29f))
    leaf(40f, 63f, 15f, 15f, Color(0xFF649052))
}

private fun DrawScope.amberTea() {
    drawRoundRect(Color(0xFFBA693A), Offset(25f, 73f), Size(46f, 7f), CornerRadius(4f))
    shape(Color(0xFFE18940)) {
        moveTo(17f, 47f)
        lineTo(79f, 47f)
        quadraticTo(75f, 69f, 61f, 75f)
        lineTo(35f, 75f)
        quadraticTo(21f, 68f, 17f, 47f)
        close()
    }
    drawOval(porcelain, Offset(16f, 37f), Size(64f, 20f))
    drawOval(Color(0xFFB76838), Offset(21f, 40f), Size(54f, 14f))
    drawOval(warmGold, Offset(32f, 43f), Size(30f, 5f))
    steam(38f, 34f)
    steam(54f, 29f)
    sparkle(76f, 25f, 5f)
}

private fun DrawScope.steam(x: Float, y: Float) {
    val curl = Path().apply {
        moveTo(x, y)
        cubicTo(x + 9f, y - 6f, x - 4f, y - 12f, x + 3f, y - 20f)
    }
    drawPath(curl, porcelain.copy(alpha = 0.95f), style = Stroke(3f, cap = StrokeCap.Round))
}

private fun DrawScope.glass(y: Float, drink: Color, bottom: Color) {
    val body = Path().apply {
        moveTo(26f, y)
        lineTo(71f, y)
        lineTo(64f, 74f)
        quadraticTo(63f, 79f, 58f, 79f)
        lineTo(39f, 79f)
        quadraticTo(34f, 79f, 33f, 74f)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(drink, bottom), startY = y, endY = 79f))
    drawPath(body, porcelain.copy(alpha = 0.74f), style = Stroke(2f))
    drawLine(porcelain.copy(alpha = 0.63f), Offset(33f, y + 8f), Offset(38f, 69f), 2.6f, StrokeCap.Round)
}

private fun DrawScope.lemonTea() {
    drawLine(Color(0xFF617C3B), Offset(59f, 49f), Offset(69f, 17f), 5f, StrokeCap.Round)
    glass(35f, Color(0xFFF9E877), Color(0xFFB39D3F))
    drawRoundRect(porcelain, Offset(24f, 32f), Size(49f, 7f), CornerRadius(3f))
    drawRoundRect(Color.White.copy(alpha = 0.40f), Offset(51f, 48f), Size(11f, 10f), CornerRadius(3f))
    drawRoundRect(Color.White.copy(alpha = 0.38f), Offset(43f, 61f), Size(9f, 9f), CornerRadius(3f))
    val lemon = Offset(28f, 41f)
    drawCircle(Color(0xFF80A247), 13f, lemon)
    drawCircle(porcelain, 10.5f, lemon)
    drawCircle(Color(0xFFF5D969), 8.6f, lemon)
    drawLine(porcelain, lemon.copy(x = 20f), lemon.copy(x = 36f), 1.5f)
    drawLine(porcelain, lemon.copy(y = 33f), lemon.copy(y = 49f), 1.5f)
}

private fun DrawScope.pearlTea() {
    drawLine(Color(0xFF754F68), Offset(56f, 40f), Offset(67f, 13f), 7f, StrokeCap.Round)
    glass(32f, Color(0xFFF6CB9D), Color(0xFFC88962))
    drawRoundRect(Color(0xFFFCEDD9), Offset(23f, 27f), Size(51f, 8f), CornerRadius(4f))
    for ((x, y) in listOf(43f to 61f, 55f to 64f, 41f to 72f, 51f to 73f, 60f to 70f)) {
        drawCircle(teaInk, 4.1f, Offset(x, y))
        drawCircle(porcelain.copy(alpha = 0.46f), 1f, Offset(x - 1, y - 1))
    }
    sparkle(22f, 45f, 4f)
}

private fun DrawScope.strawberryTea() {
    drawLine(Color(0xFFB14F68), Offset(48f, 55f), Offset(48f, 77f), 5f, StrokeCap.Round)
    drawOval(porcelain, Offset(32f, 73f), Size(32f, 7f))
    shape(Color(0xFFDF7595)) {
        moveTo(22f, 35f)
        lineTo(74f, 35f)
        cubicTo(72f, 63f, 59f, 68f, 48f, 67f)
        cubicTo(34f, 67f, 24f, 57f, 22f, 35f)
        close()
    }
    shape(porcelain) {
        moveTo(23f, 37f)
        cubicTo(26f, 25f, 38f, 25f, 47f, 29f)
        cubicTo(57f, 21f, 70f, 26f, 74f, 37f)
        quadraticTo(48f, 47f, 23f, 37f)
        close()
    }
    shape(Color(0xFFE85864)) {
        moveTo(66f, 23f)
        cubicTo(78f, 11f, 90f, 22f, 85f, 29f)
        quadraticTo(80f, 41f, 71f, 38f)
        close()
    }
    leaf(76f, 22f, -12f, 9f, Color(0xFF669448))
    drawCircle(porcelain, 1.2f, Offset(78f, 29f))
    drawCircle(porcelain, 1.2f, Offset(76f, 34f))
    sparkle(21f, 23f, 5f)
}

private fun DrawScope.matcha() {
    drawCircle(Color(0xFF577E65), 13f, Offset(70f, 52f), style = Stroke(6.5f))
    drawOval(Color(0xFFB4CB99), Offset(13f, 69f), Size(67f, 11f))
    shape(Color(0xFF6A986D)) {
        moveTo(19f, 38f)
        lineTo(69f, 38f)
        lineTo(67f, 59f)
        quadraticTo(66f, 73f, 53f, 75f)
        lineTo(36f, 75f)
        quadraticTo(23f, 74f, 21f, 58f)
        close()
    }
    drawOval(porcelain, Offset(18f, 28f), Size(52f, 21f))
    drawOval(Color(0xFF82AB53), Offset(24f, 31f), Size(40f, 15f))
    drawOval(porcelain, Offset(33f, 34f), Size(22f, 9f))
    leaf(45f, 41f, 9f, 6f, Color(0xFF82AB53))
    steam(43f, 28f)
}

private fun DrawScope.grapeIce() {
    drawLine(Color(0xFF598C7C), Offset(64f, 43f), Offset(74f, 16f), 5.5f, StrokeCap.Round)
    shape(Color(0xFF8876B7)) {
        moveTo(23f, 45f)
        lineTo(73f, 45f)
        cubicTo(71f, 61f, 67f, 76f, 58f, 78f)
        lineTo(37f, 78f)
        cubicTo(31f, 77f, 26f, 62f, 23f, 45f)
        close()
    }
    shape(Color(0xFFC8B0E2)) {
        moveTo(24f, 45f)
        cubicTo(29f, 33f, 30f, 23f, 44f, 21f)
        cubicTo(56f, 18f, 65f, 32f, 72f, 45f)
        close()
    }
    drawRoundRect(porcelain, Offset(20f, 42f), Size(55f, 7f), CornerRadius(3.5f))
    drawCircle(Color(0xFF6C4D99), 6f, Offset(43f, 57f))
    drawCircle(Color(0xFFA778C4), 6.5f, Offset(54f, 56f))
    drawCircle(Color(0xFF6C4D99), 6f, Offset(49f, 65f))
    sparkle(24f, 21f, 5f)
}

private fun DrawScope.osmanthus() {
    drawArc(Color(0xFF9F6B36), -104f, 245f, false, Offset(54f, 40f), Size(26f, 28f), style = Stroke(4.5f))
    shape(Color(0xFFD78745)) {
        moveTo(30f, 56f)
        quadraticTo(18f, 47f, 16f, 38f)
        lineTo(26f, 40f)
        quadraticTo(31f, 45f, 36f, 46f)
        close()
    }
    drawOval(Color(0xFFBF7A41), Offset(26f, 37f), Size(44f, 40f))
    drawOval(Color(0xFFF6C367), Offset(30f, 40f), Size(35f, 30f))
    drawRoundRect(Color(0xFF966034), Offset(32f, 31f), Size(32f, 7f), CornerRadius(4f))
    drawCircle(Color(0xFF966034), 4f, Offset(48f, 29f))
    petals(43f, 53f, 3.4f)
    petals(54f, 60f, 4.2f)
    petals(63f, 24f, 3.1f)
    petals(20f, 67f, 3.3f)
}

private fun DrawScope.cloudTea() {
    glass(43f, Color(0xFF78B29D), Color(0xFF3F7E77))
    shape(porcelain) {
        moveTo(23f, 44f)
        cubicTo(16f, 38f, 22f, 30f, 34f, 31f)
        cubicTo(29f, 22f, 39f, 17f, 47f, 23f)
        cubicTo(45f, 18f, 50f, 15f, 56f, 16f)
        quadraticTo(54f, 23f, 62f, 26f)
        quadraticTo(68f, 27f, 68f, 33f)
        cubicTo(84f, 32f, 80f, 46f, 68f, 48f)
        quadraticTo(44f, 54f, 23f, 44f)
        close()
    }
    drawLine(Color(0xFFC9DCC7), Offset(33f, 38f), Offset(61f, 37f), 2f, StrokeCap.Round)
    drawLine(Color(0xFFD9E6CE), Offset(42f, 28f), Offset(56f, 27f), 2f, StrokeCap.Round)
    sparkle(76f, 20f, 6f)
    sparkle(23f, 57f, 4f)
}

private fun DrawScope.starTea() {
    drawArc(porcelain.copy(alpha = 0.75f), 175f, 202f, false, Offset(12f, 25f), Size(71f, 39f), style = Stroke(2f))
    drawRoundRect(warmGold, Offset(34f, 75f), Size(28f, 6f), CornerRadius(3f))
    shape(Color(0xFF555384)) {
        moveTo(23f, 47f)
        lineTo(73f, 47f)
        quadraticTo(70f, 66f, 54f, 72f)
        lineTo(54f, 76f)
        lineTo(42f, 76f)
        lineTo(42f, 72f)
        quadraticTo(26f, 66f, 23f, 47f)
        close()
    }
    drawOval(warmGold, Offset(20f, 37f), Size(56f, 19f))
    drawOval(Color(0xFF363B66), Offset(25f, 40f), Size(46f, 12f))
    sparkle(47f, 43f, 10f, warmGold)
    sparkle(70f, 27f, 7f)
    sparkle(23f, 63f, 6f)
    drawCircle(porcelain, 2f, Offset(28f, 26f))
    drawCircle(warmGold, 2f, Offset(77f, 64f))
}

private fun DrawScope.moonPot(index: Int) {
    val ornament = if (index % 2 == 0) Color(0xFFA4EDD6) else warmGold
    drawCircle(porcelain, 10f, Offset(63f, 23f))
    drawCircle(Color(0xFF9CBBDC), 9f, Offset(67f, 20f))
    drawArc(Color(0xFF384F69), -90f, 245f, false, Offset(56f, 45f), Size(21f, 24f), style = Stroke(4f))
    shape(Color(0xFF557CA2)) {
        moveTo(38f, 47f)
        quadraticTo(20f, 50f, 19f, 35f)
        lineTo(26f, 34f)
        quadraticTo(30f, 44f, 41f, 39f)
        close()
    }
    drawOval(Color(0xFF4E7297), Offset(27f, 39f), Size(45f, 38f))
    drawOval(porcelain, Offset(30f, 42f), Size(38f, 30f))
    drawRoundRect(Color(0xFF42607F), Offset(33f, 34f), Size(31f, 7f), CornerRadius(4f))
    drawCircle(ornament, 3f, Offset(48f, 32f))
    leaf(40f, 66f, 18f, 19f, Color(0xFF668879))
    sparkle(24f, 57f, 4f, ornament)
    for (star in 0..(index - teaStages.lastIndex).coerceIn(0, 4)) {
        sparkle(72f + (star % 2) * 9f, 38f + star * 8f, 3f, ornament)
    }
}
