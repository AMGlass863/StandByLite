package app.standbylite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import app.standbylite.core.rememberSlotTheme
import app.standbylite.core.TabSettings
import app.standbylite.core.WidgetRegistry
import app.standbylite.widgets.Accent
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

/** Places 1..4 cells. Wide screens split left/right, tall screens split top/bottom. */
@Composable
fun LayoutGrid(count: Int, landscape: Boolean, gap: Dp, cell: @Composable (Int) -> Unit) {
    // portrait: every slot is a full-width horizontal strip, never side by side
    if (!landscape) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(count.coerceIn(1, 4)) { i -> Box(Modifier.weight(1f).fillMaxWidth()) { cell(i) } }
        }
        return
    }
    when (count.coerceIn(1, 4)) {
        1 -> Box(Modifier.fillMaxSize()) { cell(0) }
        2 -> if (landscape) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(0) }
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(1) }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.weight(1f).fillMaxWidth()) { cell(0) }
                Box(Modifier.weight(1f).fillMaxWidth()) { cell(1) }
            }
        }
        3 -> if (landscape) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(0) }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { cell(1) }
                    Box(Modifier.weight(1f).fillMaxWidth()) { cell(2) }
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.weight(1f).fillMaxWidth()) { cell(0) }
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { cell(1) }
                    Box(Modifier.weight(1f).fillMaxHeight()) { cell(2) }
                }
            }
        }
        else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(0) }
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(1) }
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(2) }
                Box(Modifier.weight(1f).fillMaxHeight()) { cell(3) }
            }
        }
    }
}

/**
 * The whole widget area. Zoom / Horizontal / Vertical only change the size of this box.
 * Every cell is laid out from the space it gets, so nothing can be cut off.
 */
@Composable
fun WidgetArea(
    tab: TabSettings,
    onAdd: (Int) -> Unit,
    onTap: () -> Unit,
    onLongPress: (slot: Int, page: Int) -> Unit,
    onSettings: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(tab.outerSpacing.value.dp)) {
        val w = maxWidth * (tab.zoom.value * tab.hScale.value)
        val h = maxHeight * (tab.zoom.value * tab.vScale.value)
        Box(Modifier.align(Alignment.Center).size(w, h)) {
            LayoutGrid(count = tab.layoutCount.value, landscape = w >= h, gap = tab.innerSpacing.value.dp) { i ->
                SlotView(
                    tab, i, Modifier.fillMaxSize(),
                    onAdd = { onAdd(i) }, onSettings = onSettings,
                    onTap = onTap, onLongPress = { page -> onLongPress(i, page) }
                )
            }
        }
    }
}

fun Modifier.slotBorder(s: TabSettings, accent: Color, shape: Shape): Modifier {
    if (!s.borderOn.value || s.borderThickness.value <= 0.05f) return this
    val a = s.borderOpacity.value.coerceIn(0f, 1f)
    val brush: Brush = when (s.borderStyle.value) {
        1 -> Brush.sweepGradient(
            listOf(Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFFFFB74D), Color(0xFFE57373)).map { it.copy(alpha = a) }
        )
        2 -> SolidColor(Color.White.copy(alpha = a))
        else -> SolidColor(accent.copy(alpha = a))
    }
    return this.border(s.borderThickness.value.dp, brush, shape)
}

/** One slot: widgets stacked vertically (swipe up/down), last page is "Add Widgets". */
@Composable
fun SlotView(
    s: TabSettings, index: Int, modifier: Modifier, onAdd: () -> Unit, onSettings: () -> Unit,
    onTap: () -> Unit, onLongPress: (page: Int) -> Unit
) {
    // every slot has its own card colour, text colour, font and thickness
    val th = rememberSlotTheme(s, index)
    val ids = s.slotLists[index]
    val shape = RoundedCornerShape(s.roundness.value.dp)
    val pager = rememberPagerState(pageCount = { ids.size + 1 })

    Box(
        modifier
            .clip(shape)
            .background(th.card)
            .slotBorder(s, th.accent, shape)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress(pager.currentPage) })
            }
    ) {
        ThemeScope(th, s) {
            VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val w = WidgetRegistry.get(ids.getOrNull(page))
                if (w != null) w.Content(Modifier.fillMaxSize()) else AddPage(onAdd, onSettings)
            }
        }
    }
}

@Composable
private fun AddPage(onAdd: () -> Unit, onSettings: () -> Unit) {
    Fit(340, 180) {
    Column(
        Modifier.fillMaxSize().padding(4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Customize this space", color = Fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            "Add your favorite widgets to make this slot yours. Long-press to edit the layout.",
            color = Dim, fontSize = 13.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Button(onClick = onAdd) { Text("Add Widgets") }
        TextButton(onClick = onSettings) { Text("App Settings") }
    }
    }
}

/**
 * Yoga mode: after some idle time the chosen slot fills the screen.
 * Tapping it brings back the normal 2, 3 or 4 slot layout.
 */
@Composable
fun FullscreenSlot(tab: TabSettings, index: Int, onExit: () -> Unit) {
    val ids = tab.slotLists[index]
    TabThemed(tab, index) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) { detectTapGestures(onTap = { onExit() }) }
        ) {
            TabBackground(tab)
            if (ids.isEmpty()) {
                LaunchedEffect(Unit) { onExit() }
            } else {
                val pager = rememberPagerState(pageCount = { ids.size })
                VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    WidgetRegistry.get(ids.getOrNull(page))?.Content(Modifier.fillMaxSize())
                }
            }
        }
    }
}
