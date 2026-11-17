package app.standbylite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import app.standbylite.core.TabSettings
import app.standbylite.core.WidgetRegistry
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

/**
 * Shown after "Add Widgets": the widget in the middle, + (add more) at the top left,
 * pencil (reorder) and Done at the top right. The round buttons on the widget remove or swap it.
 */
@Composable
fun SlotEditor(
    tab: TabSettings,
    slot: Int,
    startPage: Int,
    onAdd: () -> Unit,
    onReplace: (Int) -> Unit,
    onReorder: () -> Unit,
    onDone: () -> Unit
) {
    val ids = tab.slotLists[slot]
    val pager = rememberPagerState(
        initialPage = startPage.coerceIn(0, (ids.size - 1).coerceAtLeast(0)),
        pageCount = { ids.size }
    )
    var lastSize by remember { mutableIntStateOf(ids.size) }
    LaunchedEffect(ids.size) {
        if (ids.size > lastSize) pager.scrollToPage(ids.size - 1)
        lastSize = ids.size
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF141414)).blockTouches()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillButton(onClick = onAdd) { Icon(Icons.Rounded.Add, contentDescription = "Add widget", tint = Color(0xFFCCCCCC)) }
            Box(Modifier.weight(1f))
            PillButton(onClick = onReorder, highlighted = true) {
                Icon(Icons.Rounded.Edit, contentDescription = "Reorder", tint = Color(0xFFD6E3F5))
            }
            PillButton(onClick = onDone) { Text("Done", color = Color(0xFFCCCCCC), fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }

        if (ids.isEmpty()) {
            Text("No widgets yet. Tap + to add one.", color = Dim, modifier = Modifier.align(Alignment.Center))
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().padding(top = 90.dp, bottom = 24.dp, start = 16.dp, end = 16.dp)) {
                val side = minOf(maxWidth, maxHeight)
                Box(Modifier.align(Alignment.Center).size(side)) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(Color(0xFF101010))) {
                        TabThemed(tab, slot) {
                            VerticalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                                WidgetRegistry.get(ids.getOrNull(page))?.Content(Modifier.fillMaxSize())
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RoundIconButton(Icons.Rounded.Remove, "Remove widget") { tab.removeWidget(slot, pager.currentPage) }
                        RoundIconButton(Icons.Rounded.SwapHoriz, "Replace widget") { onReplace(pager.currentPage) }
                    }
                }
            }
        }
    }
}

/** Reorder list: arrows move a widget up or down, X removes it. */
@Composable
fun ReorderScreen(tab: TabSettings, slot: Int, onDone: () -> Unit) {
    val ids = tab.slotLists[slot]
    Box(Modifier.fillMaxSize().background(Color(0xFF131A1A)).blockTouches()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
            PillButton(onClick = onDone) { Text("Done", color = Color(0xFFCCCCCC), fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(top = 90.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(ids) { idx, id ->
                val w = WidgetRegistry.get(id)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF202124)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        IconButton(onClick = { if (idx > 0) tab.moveWidget(slot, idx, idx - 1) }) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up", tint = Fg)
                        }
                        IconButton(onClick = { if (idx < ids.size - 1) tab.moveWidget(slot, idx, idx + 1) }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down", tint = Fg)
                        }
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(w?.title ?: id, color = Fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(w?.category ?: "", color = Dim, fontSize = 15.sp)
                    }
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF4A3A3C)),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = { tab.removeWidget(slot, idx) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color(0xFFFFB4AB))
                        }
                    }
                }
            }
        }
    }
}
