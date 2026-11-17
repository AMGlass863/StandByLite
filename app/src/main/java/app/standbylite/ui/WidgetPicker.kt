package app.standbylite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import app.standbylite.core.StandbyWidget
import app.standbylite.core.WidgetRegistry
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

/** "Add a widget" / "Replace a widget": search, category chips and a grid of cards. */
@Composable
fun WidgetPicker(title: String, onPick: (StandbyWidget) -> Unit, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("All") }
    val all = WidgetRegistry.all()
    val cats = listOf("All") + all.map { it.category }.distinct()
    val shown = all.filter {
        (cat == "All" || it.category == cat) &&
            (query.isBlank() || it.title.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF121212)).blockTouches().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Fg) }
            Text(title, color = Fg, fontSize = 24.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search widgets") },
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
        }
        Spacer(Modifier.height(8.dp))
        ChipRow(cats, cats.indexOf(cat).coerceAtLeast(0)) { cat = cats[it] }
        Spacer(Modifier.height(8.dp))
        Text("${shown.size} widgets", color = Dim, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(shown, key = { it.id }) { w ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1C1C1E))
                        .clickable { onPick(w) }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(w.title, color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(w.category, color = Dim, fontSize = 14.sp)
                }
            }
        }
    }
}
