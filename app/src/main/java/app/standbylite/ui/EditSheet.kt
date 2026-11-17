package app.standbylite.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.AppFonts
import app.standbylite.core.DEFAULT_CARD
import app.standbylite.core.LocalSettings
import app.standbylite.core.TabSettings
import app.standbylite.core.WidgetRegistry
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

/** Long-press panel: Layout, Yoga, Design, Border, Options, Help and X to close. */
@Composable
fun EditSheet(
    modifier: Modifier,
    t: TabSettings,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onDeleteTab: (() -> Unit)?,
    onEditPhoto: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Layout", "Yoga", "Design", "Border", "Options", "Help", "Theme")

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
                0 -> LayoutTab(t)
                1 -> YogaTab(t)
                2 -> DesignTab(t)
                3 -> BorderTab(t)
                4 -> OptionsTab(onOpenSettings, onDeleteTab)
                5 -> HelpTab()
                else -> ThemeTab(t, onEditPhoto)
            }
        }
    }
}

@Composable
private fun LayoutTab(s: TabSettings) {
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
private fun YogaTab(s: TabSettings) {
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
private fun DesignTab(s: TabSettings) {
    SliderRow("Roundness", s.roundness, 0f..48f)
    SliderRow("Inner Spacing", s.innerSpacing, 0f..32f)
    SliderRow("Outer Spacing", s.outerSpacing, 0f..48f)
}

@Composable
private fun BorderTab(s: TabSettings) {
    SwitchRow("Border", "", s.borderOn)
    ChipRow(listOf("Material Theme", "Legacy", "White"), s.borderStyle.value) { s.borderStyle.set(it) }
    SliderRow("Border Opacity", s.borderOpacity, 0f..1f)
    SliderRow("Border Thickness", s.borderThickness, 0f..8f)
}

@Composable
private fun OptionsTab(onOpenSettings: () -> Unit, onDeleteTab: (() -> Unit)?) {
    val s = LocalSettings.current
    var sure by remember { mutableStateOf(false) }
    SwitchRow(
        "Show Edit Icon hint",
        "Shows the pencil button for a few seconds when the app opens. Tapping any widget shows it again.",
        s.showEditHint
    )
    SwitchRow("Top Space", "Adds space at the top so widgets stay clear of the camera or status area.", s.topSpace)
    Button(onClick = onOpenSettings) { Text("App settings") }
    if (onDeleteTab != null) {
        OutlinedButton(onClick = { if (sure) onDeleteTab() else sure = true }) {
            Text(if (sure) "Tap again to delete this tab" else "Delete this tab")
        }
    }
}

@Composable
private fun HelpTab() {
    Text("• Tap a widget to show the pencil. Tap the pencil to open this panel.", color = Dim, fontSize = 15.sp)
    Text("• Long-press a widget to edit the widgets in that slot: + add, pencil reorder, − remove, arrows swap.", color = Dim, fontSize = 15.sp)
    Text("• Swipe up or down inside a slot to move to its next widget. The last page is Add Widgets.", color = Dim, fontSize = 15.sp)
    Text("• Layout sets how many widgets are shown (1 to 4). Zoom, Horizontal and Vertical resize everything together so nothing is cut off.", color = Dim, fontSize = 15.sp)
    Text("• Yoga: when idle, the slot you chose expands to full screen. Tap it to go back to all slots.", color = Dim, fontSize = 15.sp)
    Text("• Swipe sideways to change tab. The page on the left is Settings, the page after the last tab has + for a new tab. Every tab has its own widgets, layout and theme.", color = Dim, fontSize = 15.sp)
    Text("• Theme: background colour or a picture from your phone, font style, font colour and card colour for this tab.", color = Dim, fontSize = 15.sp)
}

@Composable
private fun ThemeTab(t: TabSettings, onEditPhoto: () -> Unit) {
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            t.changeBgUri(uri.toString())
            t.bgMode.set(1)
            onEditPhoto()
        }
    }

    Text("Background", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    ChipRow(listOf("Solid color", "Picture"), t.bgMode.value) { t.bgMode.set(it) }
    if (t.bgMode.value == 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { picker.launch(arrayOf("image/*")) }) { Text("Pick from phone") }
            if (t.bgUri.isNotBlank()) {
                OutlinedButton(onClick = onEditPhoto) { Text("Edit photo") }
                OutlinedButton(onClick = { t.changeBgUri(""); t.bgMode.set(0) }) { Text("Remove") }
            }
        }
        if (t.bgUri.isBlank()) Text("No picture chosen yet.", color = Dim, fontSize = 13.sp)
    } else {
        ColorChooser("Background color", t.bgColor.value, { t.bgColor.set(it) })
    }

    // ---- text and card: separate for every slot of this tab
    Text("Text and card of each slot", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    val slotCount = t.layoutCount.value.coerceIn(1, 4)
    var slotSel by remember { mutableIntStateOf(0) }
    val sl = slotSel.coerceIn(0, slotCount - 1)
    ChipRow((1..slotCount).map { n ->
        val w = WidgetRegistry.get(t.slotLists[n - 1].firstOrNull())?.title
        if (w == null) "Slot $n" else "Slot $n: $w"
    }, sl) { slotSel = it }

    key(sl) {
        val fontStyle = t.slotFontStyle[sl]
        Text("Font style", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFonts.names.forEachIndexed { i, name ->
                val sel = i == fontStyle.value
                Column(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (sel) Color(0xFF3A4150) else Color.Transparent)
                        .border(if (sel) 2.dp else 1.dp, if (sel) Color(0xFFFFD54F) else Color(0xFF555B66), RoundedCornerShape(16.dp))
                        .clickable { fontStyle.set(i) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("07:16", color = Fg, fontSize = 22.sp, fontFamily = AppFonts.family(i, AppFonts.intrinsic(i) ?: 700), fontWeight = FontWeight.Bold)
                    Text(name, color = Dim, fontSize = 12.sp)
                }
            }
        }
        Text("The colorful clock is drawn as shapes, so it does not change with the font.", color = Dim, fontSize = 12.sp)

        // thickness of the text of this slot: the middle is the original look of every text
        val thick = t.slotThickness[sl]
        val tv = thick.value.coerceIn(0, 100)
        val state = when {
            tv == 50 -> "Original"
            tv < 50 -> "Thinner (${50 - tv})"
            else -> "Thicker (${tv - 50})"
        }
        Text("Text thickness: $state", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillSlider(tv.toFloat(), { thick.set((Math.round(it / 5f) * 5).coerceIn(0, 100)) }, 0f..100f, Modifier.weight(1f))
            OutlinedButton(onClick = { thick.set(50) }) { Text("Reset") }
        }
        Text("Middle = the original look. Move left for thinner text, right for thicker text.", color = Dim, fontSize = 12.sp)

        ColorChooser("Font color", t.slotFontColor[sl].value, { t.slotFontColor[sl].set(it) }, defaultValue = 0)
        ColorChooser("Card color", t.slotCardColor[sl].value, { t.slotCardColor[sl].set(it) }, defaultValue = DEFAULT_CARD, noneValue = 0)
        OutlinedButton(onClick = { t.resetSlotTheme(sl) }) { Text("Reset slot ${sl + 1}") }
    }

    OutlinedButton(onClick = { t.resetTheme() }) { Text("Reset theme") }
}
