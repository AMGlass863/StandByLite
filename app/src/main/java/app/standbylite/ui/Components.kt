package app.standbylite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.BoolPref
import app.standbylite.core.FloatPref
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

/** Stops touches from reaching whatever is drawn underneath an overlay. */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) { detectTapGestures { } }

/** Pill style slider (rounded track, vertical thumb bar), like the original app. */
@Composable
fun PillSlider(
    value: Float,
    onChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    val span = range.endInclusive - range.start
    val frac = if (span <= 0f) 0f else ((value - range.start) / span).coerceIn(0f, 1f)
    var widthPx by remember { mutableIntStateOf(1) }
    val latest by rememberUpdatedState(onChange)

    Box(
        modifier
            .height(44.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(span) {
                detectTapGestures { o ->
                    latest(range.start + (o.x / widthPx).coerceIn(0f, 1f) * span)
                }
            }
            .pointerInput(span) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    latest(range.start + (change.position.x / widthPx).coerceIn(0f, 1f) * span)
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val barH = 28.dp.toPx()
            val top = (size.height - barH) / 2f
            val tx = frac * size.width
            val gap = 8.dp.toPx()
            val filled = Color(0xFFBFC8D9)
            val leftEnd = (tx - gap).coerceAtLeast(0f)
            if (leftEnd > 0f) {
                drawRoundRect(filled, Offset(0f, top), Size(leftEnd, barH), CornerRadius(barH / 2f))
            }
            val rs = (tx + gap).coerceAtMost(size.width)
            if (size.width - rs > 0f) {
                drawRoundRect(Color(0xFF3A3F47), Offset(rs, top), Size(size.width - rs, barH), CornerRadius(barH / 2f))
                drawCircle(Color(0xFFBFC8D9), 3.dp.toPx(), Offset(size.width - 12.dp.toPx(), size.height / 2f))
            }
            val tw = 5.dp.toPx()
            drawRoundRect(
                filled,
                Offset((tx - tw / 2f).coerceIn(0f, size.width - tw), 0f),
                Size(tw, size.height),
                CornerRadius(tw / 2f)
            )
        }
    }
}

@Composable
fun SliderRow(title: String, pref: FloatPref, range: ClosedFloatingPointRange<Float>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillSlider(pref.value, { pref.set(it) }, range, Modifier.weight(1f))
            OutlinedButton(onClick = { pref.reset() }) { Text("Reset") }
        }
    }
}

@Composable
fun SwitchRow(title: String, sub: String, pref: BoolPref) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (sub.isNotEmpty()) Text(sub, color = Dim, fontSize = 13.sp)
        }
        Switch(checked = pref.value, onCheckedChange = { pref.set(it) })
    }
}

@Composable
fun ChipRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(label) })
        }
    }
}

@Composable
fun PillButton(onClick: () -> Unit, highlighted: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier
            .height(52.dp)
            .defaultMinSize(minWidth = 76.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (highlighted) Color(0xFF3E4A59) else Color(0xFF3A3A3C))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun RoundIconButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(Color(0xCCDDDDDD)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = desc, tint = Color.Black) }
}

@Composable
private fun MiniCell(modifier: Modifier) {
    Box(modifier.border(1.5.dp, Color(0xFFDDE3EC), RoundedCornerShape(3.dp)))
}

/** Tiny picture of a layout with 1..4 widgets. */
@Composable
fun LayoutIcon(n: Int, modifier: Modifier = Modifier.size(44.dp, 34.dp)) {
    when (n) {
        1 -> MiniCell(modifier.fillMaxSize())
        2 -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            MiniCell(Modifier.weight(1f).fillMaxHeight())
            MiniCell(Modifier.weight(1f).fillMaxHeight())
        }
        3 -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            MiniCell(Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniCell(Modifier.weight(1f).fillMaxWidth())
                MiniCell(Modifier.weight(1f).fillMaxWidth())
            }
        }
        else -> Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniCell(Modifier.weight(1f).fillMaxHeight())
                MiniCell(Modifier.weight(1f).fillMaxHeight())
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniCell(Modifier.weight(1f).fillMaxHeight())
                MiniCell(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

private val SwatchColors = listOf(
    0xFF000000, 0xFF1E1E1E, 0xFF263238, 0xFF3E2723, 0xFF1A237E, 0xFF1B5E20, 0xFF4A148C, 0xFFB71C1C,
    0xFFFFFFFF, 0xFFE8EAED, 0xFFFFD54F, 0xFFFF8A65, 0xFF81D4FA, 0xFFA5D6A7, 0xFFF48FB1, 0xFFCE93D8, 0xFF80CBC4
).map { it.toInt() }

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

/**
 * Row of colour circles. First the rainbow circle (opens Hue / Saturation / Brightness sliders),
 * then the special ones, then a ready made palette.
 * defaultValue: value that means "default" (shown as a circle with A). noneValue: value that means "no card".
 */
@Composable
fun ColorChooser(
    title: String,
    current: Int,
    onPick: (Int) -> Unit,
    defaultValue: Int? = null,
    noneValue: Int? = null
) {
    var custom by remember { mutableStateOf(false) }
    val hsv = remember { floatArrayOf(0f, 0f, 1f) }
    var h by remember { mutableFloatStateOf(0f) }
    var sa by remember { mutableFloatStateOf(0f) }
    var v by remember { mutableFloatStateOf(1f) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Swatch(
                selected = custom,
                onClick = {
                    if (!custom) {
                        val base = if (current != 0 && (current ushr 24) != 0) current else 0xFFFFFFFF.toInt()
                        android.graphics.Color.colorToHSV(base, hsv)
                        h = hsv[0]; sa = hsv[1]; v = hsv[2]
                    }
                    custom = !custom
                },
                modifier = Modifier.background(
                    androidx.compose.ui.graphics.Brush.sweepGradient(
                        listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                    )
                )
            )
            if (defaultValue != null) {
                Swatch(selected = current == defaultValue, onClick = { onPick(defaultValue) }, modifier = Modifier.background(Color(0xFF2A2A2A))) {
                    Text("A", color = Color(0xFFE8EAED), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (noneValue != null) {
                Swatch(selected = current == noneValue, onClick = { onPick(noneValue) }, modifier = Modifier.background(Color(0xFF2A2A2A))) {
                    Text("\u2298", color = Color(0xFFE8EAED), fontSize = 22.sp)
                }
            }
            SwatchColors.forEach { c ->
                Swatch(selected = current == c, onClick = { onPick(c) }, modifier = Modifier.background(Color(c)))
            }
        }
        if (custom) {
            fun push() {
                onPick(android.graphics.Color.HSVToColor(floatArrayOf(h, sa, v)))
            }
            Text("Hue", color = Dim, fontSize = 14.sp)
            PillSlider(h, { h = it; push() }, 0f..360f, Modifier.fillMaxWidth())
            Text("Saturation", color = Dim, fontSize = 14.sp)
            PillSlider(sa, { sa = it; push() }, 0f..1f, Modifier.fillMaxWidth())
            Text("Brightness", color = Dim, fontSize = 14.sp)
            PillSlider(v, { v = it; push() }, 0f..1f, Modifier.fillMaxWidth())
        }
    }
}
