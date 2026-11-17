package app.standbylite.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import app.standbylite.core.LocalSettings
import app.standbylite.core.StandbyWidget
import app.standbylite.core.rememberMinuteTick
import java.time.LocalTime

/**
 * Chunky, rounded, colorful digits with two grey balls as the colon.
 * Drawn from paths, so no font file is needed.
 */
object ChunkyClockWidget : StandbyWidget {
    override val id = "chunky_clock"
    override val title = "Colorful clock"
    override val category = "Digital clocks"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val tick by rememberMinuteTick()
        val time = remember(tick) { LocalTime.now() }
        val use24 = s.use24h.value
        val hour = if (use24) time.hour else (time.hour % 12).let { if (it == 0) 12 else it }
        val hourText = if (use24) "%02d".format(hour) else hour.toString()
        val text = hourText + "%02d".format(time.minute)
        val th = app.standbylite.core.LocalTabTheme.current
        val only: Color? = if (th.customFont) th.fg else null
        // pen width: the middle of the thickness slider (50) = the normal 28, thinner or thicker from there
        val f = ((th.thick - 50) / 50f).coerceIn(-1f, 1f)
        val pen = if (f < 0f) 28f + f * 20f else 28f + f * 14f
        Canvas(modifier.padding(8.dp)) { drawClock(text, hourText.length, only, pen) }
    }
}

private val DigitColors = listOf(Color(0xFFFFCDD2), Color(0xFFF8BBD0), Color(0xFFFFF59D), Color(0xFFD1C4E9))

private val Digits: List<Path> by lazy { (0..9).map { digitPath(it) } }

/** Skeleton of each digit in a 100 x 160 box. It is drawn with a thick round pen. */
private fun digitPath(d: Int): Path = Path().apply {
    when (d) {
        0 -> addOval(Rect(26f, 32f, 74f, 128f))
        1 -> { moveTo(34f, 56f); lineTo(58f, 32f); lineTo(58f, 128f) }
        2 -> {
            moveTo(26f, 56f); cubicTo(26f, 14f, 76f, 14f, 76f, 58f)
            cubicTo(76f, 88f, 44f, 104f, 26f, 128f); lineTo(78f, 128f)
        }
        3 -> {
            moveTo(28f, 38f); cubicTo(40f, 20f, 76f, 24f, 74f, 52f)
            cubicTo(72f, 74f, 52f, 78f, 44f, 80f); cubicTo(66f, 82f, 78f, 98f, 74f, 112f)
            cubicTo(68f, 138f, 36f, 140f, 24f, 122f)
        }
        4 -> { moveTo(62f, 128f); lineTo(62f, 32f); lineTo(24f, 98f); lineTo(80f, 98f) }
        5 -> {
            moveTo(72f, 32f); lineTo(32f, 32f); lineTo(28f, 76f)
            cubicTo(44f, 64f, 76f, 68f, 76f, 100f); cubicTo(76f, 136f, 40f, 140f, 24f, 120f)
        }
        6 -> {
            moveTo(68f, 36f); cubicTo(40f, 30f, 26f, 64f, 26f, 96f)
            cubicTo(26f, 124f, 40f, 134f, 52f, 134f); cubicTo(66f, 134f, 76f, 122f, 76f, 106f)
            cubicTo(76f, 90f, 64f, 80f, 50f, 80f); cubicTo(38f, 80f, 28f, 90f, 26f, 100f)
        }
        7 -> { moveTo(26f, 34f); lineTo(76f, 34f); lineTo(44f, 130f) }
        8 -> { addOval(Rect(30f, 30f, 70f, 76f)); addOval(Rect(26f, 82f, 74f, 132f)) }
        else -> {   // 9 is the 6 turned upside down
            moveTo(32f, 124f); cubicTo(60f, 130f, 74f, 96f, 74f, 64f)
            cubicTo(74f, 36f, 60f, 26f, 48f, 26f); cubicTo(34f, 26f, 24f, 38f, 24f, 54f)
            cubicTo(24f, 70f, 36f, 80f, 50f, 80f); cubicTo(62f, 80f, 72f, 70f, 74f, 60f)
        }
    }
}

private fun DrawScope.drawClock(text: String, hourCount: Int, only: Color?, pen: Float) {
    val cellW = 100f
    val colonW = 44f
    val totalW = text.length * cellW + colonW
    val k = minOf(size.width / totalW, size.height / 170f)
    var x = (size.width - totalW * k) / 2f
    val y = (size.height - 160f * k) / 2f

    text.forEachIndexed { i, ch ->
        if (i == hourCount) {
            val cx = x + colonW * k / 2f
            val r = 15f * k
            for (cy in listOf(y + 160f * k * 0.36f, y + 160f * k * 0.68f)) {
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFE6E6E6), Color(0xFF9A9A9A)), Offset(cx, cy - r * 0.3f), r * 1.4f),
                    r, Offset(cx, cy)
                )
            }
            x += colonW * k
        }
        val color = only ?: DigitColors[i % DigitColors.size]
        val digit = Digits[ch - '0']
        withTransform({
            translate(x, y)
            scale(k, k, Offset.Zero)
        }) {
            drawPath(digit, color, style = Stroke(width = pen, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        x += cellW * k
    }
}
