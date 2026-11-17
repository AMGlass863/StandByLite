package app.standbylite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

private val Palette = listOf(
    0xFF000000, 0xFF1E1E1E, 0xFF263238, 0xFF3E2723, 0xFF1A237E, 0xFF1B5E20, 0xFF4A148C, 0xFFB71C1C,
    0xFFFFFFFF, 0xFFE8EAED, 0xFFFFD54F, 0xFFFF8A65, 0xFF81D4FA, 0xFFA5D6A7, 0xFFF48FB1, 0xFFCE93D8, 0xFF80CBC4
).map { it.toInt() }

private fun withAlpha(c: Int, a: Int) = (a.coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
private fun hsvToInt(h: Float, s: Float, v: Float) = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))

@Composable
private fun Swatch(selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .then(modifier)
            .border(if (selected) 3.dp else 1.dp, if (selected) Color(0xFFFFD54F) else Color(0xFF555B66), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Slider with a coloured track and a round thumb. value 0..1 */
@Composable
private fun TrackSlider(value: Float, colors: List<Color>, checker: Boolean, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    var w by remember { mutableIntStateOf(1) }
    Box(
        modifier
            .height(40.dp)
            .onSizeChanged { w = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) { detectTapGestures { onChange((it.x / w).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { ch, _ -> ch.consume(); onChange((ch.position.x / w).coerceIn(0f, 1f)) }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height
            val r = CornerRadius(h / 2f)
            if (checker) {
                val cell = h / 4f
                var x = 0f; var col = 0
                while (x < size.width) {
                    for (row in 0 until 4) {
                        val c = if ((col + row) % 2 == 0) Color(0xFF3A3A3A) else Color(0xFF1C1C1C)
                        drawRect(c, Offset(x, row * cell), Size(minOf(cell, size.width - x), cell))
                    }
                    x += cell; col++
                }
            }
            drawRoundRect(Brush.horizontalGradient(colors), size = size, cornerRadius = r)
            val cx = (value * size.width).coerceIn(h / 2f, size.width - h / 2f)
            drawCircle(Color.White, h / 2f - 1f, Offset(cx, h / 2f))
            val inner = androidx.compose.ui.graphics.lerp(colors.first().copy(alpha = 1f), colors.last().copy(alpha = 1f), value)
            drawCircle(inner, h / 2f - 6f, Offset(cx, h / 2f))
        }
    }
}

@Composable
private fun ValueBox(text: String, modifier: Modifier = Modifier.width(76.dp)) {
    Box(modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        Text(text, color = Fg, fontSize = 18.sp)
    }
}

/**
 * Colour row: rainbow circle (opens Grid / Spectra / Slide), optional "default" and "no card" circles,
 * then a ready made palette. Colours are ARGB ints, opacity is part of the colour.
 */
@Composable
fun ColorChooser(
    title: String,
    current: Int,
    onPick: (Int) -> Unit,
    defaultValue: Int? = null,
    noneValue: Int? = null
) {
    var open by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) }   // 0 Grid (opens first), 1 Spectra, 2 Slide
    var selX by remember { mutableFloatStateOf(0f) }
    var selY by remember { mutableFloatStateOf(0f) }

    val usable = (current ushr 24) != 0
    val base = if (usable) current else 0xFFFFFFFF.toInt()
    val alpha = (base ushr 24) and 255
    val r = (base shr 16) and 255
    val g = (base shr 8) and 255
    val b = base and 255

    fun setRgb(nr: Int, ng: Int, nb: Int) = onPick((alpha shl 24) or (nr.coerceIn(0, 255) shl 16) or (ng.coerceIn(0, 255) shl 8) or nb.coerceIn(0, 255))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Swatch(
                selected = open,
                onClick = {
                    if (!open) {
                        val hsv = FloatArray(3)
                        android.graphics.Color.colorToHSV(base, hsv)
                        selY = hsv[0] / 360f
                        selX = if (hsv[1] < 0.999f) (1f - hsv[1]) / 2f else 0.5f + (1f - hsv[2]) / 2f
                    }
                    open = !open
                },
                modifier = Modifier.background(
                    Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
                )
            )
            if (defaultValue != null) {
                Swatch(current == defaultValue, { onPick(defaultValue) }, Modifier.background(Color(0xFF2A2A2A))) {
                    Text("A", color = Color(0xFFE8EAED), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (noneValue != null) {
                Swatch(current == noneValue, { onPick(noneValue) }, Modifier.background(Color(0xFF2A2A2A))) {
                    Text("\u2298", color = Color(0xFFE8EAED), fontSize = 22.sp)
                }
            }
            Palette.forEach { c -> Swatch(current == c, { onPick(c) }, Modifier.background(Color(c))) }
        }

        if (open) {
            // Grid | Spectra | Slide
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF181818)).padding(4.dp)
            ) {
                listOf("Grid", "Spectra", "Slide").forEachIndexed { i, name ->
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (i == mode) Color(0xFF2A2A2A) else Color.Transparent)
                            .clickable { mode = i }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(name, color = if (i == mode) Fg else Dim, fontSize = 17.sp) }
                }
            }

            when (mode) {
                0 -> {
                    val hues = (0 until 12).map { it * 30f }
                    val greys = (0 until 12).map { 1f - it / 11f }
                    val rows = listOf(0.25f to 1f, 0.5f to 1f, 0.75f to 1f, 1f to 1f, 1f to 0.75f, 1f to 0.5f, 1f to 0.3f)
                    Column(Modifier.clip(RoundedCornerShape(14.dp)), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            greys.forEach { gv ->
                                val c = hsvToInt(0f, 0f, gv)
                                Box(Modifier.weight(1f).height(30.dp).background(Color(c)).clickable { onPick(withAlpha(c, alpha)) })
                            }
                        }
                        rows.forEach { (sa, v) ->
                            Row(Modifier.fillMaxWidth()) {
                                hues.forEach { hu ->
                                    val c = hsvToInt(hu, sa, v)
                                    Box(Modifier.weight(1f).height(30.dp).background(Color(c)).clickable { onPick(withAlpha(c, alpha)) })
                                }
                            }
                        }
                    }
                }
                1 -> {
                    var sz by remember { mutableStateOf(Size(1f, 1f)) }
                    fun pick(o: Offset) {
                        selX = (o.x / sz.width).coerceIn(0f, 1f)
                        selY = (o.y / sz.height).coerceIn(0f, 1f)
                        val hue = selY * 359.9f
                        val c = if (selX <= 0.5f) hsvToInt(hue, 1f - selX * 2f, 1f) else hsvToInt(hue, 1f, 1f - (selX - 0.5f) * 2f)
                        onPick(withAlpha(c, alpha))
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .onSizeChanged { sz = Size(it.width.toFloat().coerceAtLeast(1f), it.height.toFloat().coerceAtLeast(1f)) }
                            .pointerInput(Unit) { detectTapGestures { pick(it) } }
                            .pointerInput(Unit) { detectDragGestures { ch, _ -> ch.consume(); pick(ch.position) } }
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                                )
                            )
                            drawRect(
                                Brush.horizontalGradient(
                                    0f to Color.White, 0.5f to Color.Transparent, 1f to Color.Black
                                )
                            )
                            val c = Offset(selX * size.width, selY * size.height)
                            drawCircle(Color.White, 12.dp.toPx(), c, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                        }
                    }
                }
                else -> {
                    val hex = "%02X%02X%02X".format(r, g, b)
                    var text by remember(hex) { mutableStateOf(hex) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Red", color = Dim, fontSize = 15.sp)
                            TrackSlider(r / 255f, listOf(Color(0, g, b), Color(255, g, b)), false, { setRgb((it * 255f).toInt(), g, b) }, Modifier.fillMaxWidth())
                        }
                        ValueBox("$r")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Green", color = Dim, fontSize = 15.sp)
                            TrackSlider(g / 255f, listOf(Color(r, 0, b), Color(r, 255, b)), false, { setRgb(r, (it * 255f).toInt(), b) }, Modifier.fillMaxWidth())
                        }
                        ValueBox("$g")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Blue", color = Dim, fontSize = 15.sp)
                            TrackSlider(b / 255f, listOf(Color(r, g, 0), Color(r, g, 255)), false, { setRgb(r, g, (it * 255f).toInt()) }, Modifier.fillMaxWidth())
                        }
                        ValueBox("$b")
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                        Text("Hex Color#", color = Color(0xFFFFC107), fontSize = 18.sp)
                        Box(
                            Modifier.padding(start = 10.dp).width(120.dp).height(44.dp)
                                .clip(RoundedCornerShape(12.dp)).background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicTextField(
                                value = text,
                                onValueChange = { v ->
                                    val clean = v.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                                    text = clean
                                    if (clean.length == 6) {
                                        val n = clean.toInt(16)
                                        onPick((alpha shl 24) or n)
                                    }
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = Fg, fontSize = 18.sp),
                                cursorBrush = SolidColor(Fg)
                            )
                        }
                    }
                }
            }

            // opacity
            val rgbOnly = Color(r, g, b)
            Text("Opacity", color = Dim, fontSize = 15.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TrackSlider(
                    alpha / 255f, listOf(rgbOnly.copy(alpha = 0f), rgbOnly), true,
                    { onPick(withAlpha(base, (it * 255f).toInt().coerceAtLeast(13))) }, Modifier.weight(1f)
                )
                ValueBox("${(alpha * 100 / 255f).toInt()}%")
            }
            Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(Color(base)))
        }
    }
}
