package app.standbylite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalSettings
import app.standbylite.core.WidgetRegistry
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

/** Long-press panel: Layout, Yoga, Design, Border, Options, Help and X to close. */
@Composable
fun EditSheet(modifier: Modifier, onClose: () -> Unit, onOpenSettings: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Layout", "Yoga", "Design", "Border", "Options", "Help")

    Column(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xF01B1C1E))
            .blockTouches()
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEachIndexed { i, t ->
                    FilterChip(selected = i == tab, onClick = { tab = i }, label = { Text(t, fontSize = 16.sp) })
                }
            }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Fg) }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (tab) {
                0 -> LayoutTab()
                1 -> YogaTab()
                2 -> DesignTab()
                3 -> BorderTab()
                4 -> OptionsTab(onOpenSettings)
                else -> HelpTab()
            }
        }
    }
}

@Composable
private fun LayoutTab() {
    val s = LocalSettings.current
    val n = s.layoutCount.value
    Text("Widgets on screen: $n  (choose 1 to 4)", color = Dim, fontSize = 14.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (k in 1..4) {
            val sel = k == n
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (sel) Color(0xFF3A4150) else Color.Transparent)
                    .border(1.dp, Color(0xFF555B66), RoundedCornerShape(16.dp))
                    .clickable { s.layoutCount.set(k) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LayoutIcon(k)
                Spacer(Modifier.height(4.dp))
                Text("$k", color = Fg, fontSize = 15.sp)
            }
        }
    }
    SliderRow("Zoom", s.zoom, 0.5f..1f)
    SliderRow("Horizontal", s.hScale, 0.5f..1f)
    SliderRow("Vertical", s.vScale, 0.5f..1f)
}

@Composable
private fun YogaTab() {
    val s = LocalSettings.current
    SwitchRow("Yoga slot", "After the idle time the chosen slot fills the screen. Tap it to show all slots again.", s.yogaEnabled)
    Text("Primary widget slot", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    val names = (0 until s.layoutCount.value).map { i ->
        "${i + 1}: " + (WidgetRegistry.get(s.slotLists[i].firstOrNull())?.title ?: "Empty")
    }
    ChipRow(names, s.yogaSlot.value) { s.yogaSlot.set(it) }
    Text("Idle time", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    val secs = listOf(15, 30, 60, 120)
    ChipRow(listOf("15 s", "30 s", "1 min", "2 min"), secs.indexOf(s.yogaSeconds.value).coerceAtLeast(0)) {
        s.yogaSeconds.set(secs[it])
    }
}

@Composable
private fun DesignTab() {
    val s = LocalSettings.current
    SliderRow("Roundness", s.roundness, 0f..48f)
    SliderRow("Inner Spacing", s.innerSpacing, 0f..32f)
    SliderRow("Outer Spacing", s.outerSpacing, 0f..48f)
}

@Composable
private fun BorderTab() {
    val s = LocalSettings.current
    SwitchRow("Border", "", s.borderOn)
    ChipRow(listOf("Material Theme", "Legacy", "White"), s.borderStyle.value) { s.borderStyle.set(it) }
    SliderRow("Border Opacity", s.borderOpacity, 0f..1f)
    SliderRow("Border Thickness", s.borderThickness, 0f..8f)
}

@Composable
private fun OptionsTab(onOpenSettings: () -> Unit) {
    val s = LocalSettings.current
    SwitchRow(
        "Show Edit Icon hint",
        "Shows the pencil button for a few seconds when the app opens. Tapping any widget shows it again.",
        s.showEditHint
    )
    SwitchRow("Top Space", "Adds space at the top so widgets stay clear of the camera or status area.", s.topSpace)
    Button(onClick = onOpenSettings) { Text("App settings") }
}

@Composable
private fun HelpTab() {
    Text("• Tap a widget to show the pencil. Tap the pencil to open this panel.", color = Dim, fontSize = 15.sp)
    Text("• Long-press a widget to edit the widgets in that slot: + add, pencil reorder, − remove, arrows swap.", color = Dim, fontSize = 15.sp)
    Text("• Swipe up or down inside a slot to move to its next widget. The last page is Add Widgets.", color = Dim, fontSize = 15.sp)
    Text("• Layout sets how many widgets are shown (1 to 4). Zoom, Horizontal and Vertical resize everything together so nothing is cut off.", color = Dim, fontSize = 15.sp)
    Text("• Yoga: when idle, the slot you chose expands to full screen. Tap it to go back to all slots.", color = Dim, fontSize = 15.sp)
}
