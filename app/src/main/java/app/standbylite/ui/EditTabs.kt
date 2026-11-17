package app.standbylite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

/** Change the order of the tabs (arrows) or delete one (X, tap twice). */
@Composable
fun EditTabsScreen(onDone: () -> Unit) {
    val s = LocalSettings.current
    var sureId by remember { mutableStateOf(-1) }
    Box(Modifier.fillMaxSize().background(Color(0xFF131A1A)).blockTouches()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Edit tabs", color = Fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            PillButton(onClick = onDone) { Text("Done", color = Color(0xFFCCCCCC), fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(top = 90.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(s.tabs, key = { _, t -> t.id }) { idx, t ->
                val names = t.slotLists.mapNotNull { l -> WidgetRegistry.get(l.firstOrNull())?.title }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF202124)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        IconButton(onClick = { s.moveTab(idx, idx - 1) }) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move earlier", tint = Fg)
                        }
                        IconButton(onClick = { s.moveTab(idx, idx + 1) }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move later", tint = Fg)
                        }
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Tab ${idx + 1}", color = Fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(if (names.isEmpty()) "Empty" else names.joinToString(", "), color = Dim, fontSize = 14.sp, maxLines = 2)
                        if (sureId == t.id) Text("Tap X again to delete", color = Color(0xFFFFB4AB), fontSize = 13.sp)
                    }
                    if (s.tabs.size > 1) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF4A3A3C)), contentAlignment = Alignment.Center) {
                            IconButton(onClick = {
                                if (sureId == t.id) { sureId = -1; s.removeTab(idx) } else sureId = t.id
                            }) { Icon(Icons.Rounded.Close, contentDescription = "Delete tab", tint = Color(0xFFFFB4AB)) }
                        }
                    }
                }
            }
        }
    }
}
