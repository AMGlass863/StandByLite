package app.standbylite.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import app.standbylite.core.LocalTabTheme

/** Draws on a w x h dp canvas and scales it to the slot, so nothing is cut. */
@Composable
fun Fit(w: Int, h: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val d = LocalDensity.current
        val k = minOf(maxWidth / w.dp, maxHeight / h.dp)
        CompositionLocalProvider(
            LocalDensity provides Density(d.density * k, d.fontScale),
            LocalTextStyle provides LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)
        ) { Box(Modifier.requiredSize(w.dp, h.dp), contentAlignment = Alignment.Center, content = content) }
    }
}

/** Text whose thickness goes beyond the font's own weights: an outline is added or cut away. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontWeight: FontWeight? = null, fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE, style: TextStyle = LocalTextStyle.current
) {
    @Composable
    fun Raw(m: Modifier, c: Color, s: TextStyle) = androidx.compose.material3.Text(
        text, m, color = c, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily,
        textAlign = textAlign, overflow = overflow, softWrap = softWrap, maxLines = maxLines, style = s
    )
    val t = (LocalTabTheme.current.thick - 50) / 50f
    if (t == 0f) { Raw(modifier, color, style); return }
    val size = if (fontSize != TextUnit.Unspecified) fontSize else if (style.fontSize != TextUnit.Unspecified) style.fontSize else 14.sp
    val pen = with(LocalDensity.current) { size.toPx() } * (if (t > 0) 0.10f * t else -0.065f * t)
    val outline = style.copy(drawStyle = Stroke(width = pen, join = StrokeJoin.Round))
    Box(modifier.graphicsLayer(alpha = 0.99f), propagateMinConstraints = true) {
        Raw(Modifier, color, style)
        if (t > 0) Raw(Modifier, color, outline)
        else Raw(Modifier.drawWithContent {
            drawContext.canvas.saveLayer(Rect(Offset.Zero, this.size), Paint().apply { blendMode = BlendMode.DstOut })
            drawContent()
            drawContext.canvas.restore()
        }, Color.Black, outline)
    }
}
